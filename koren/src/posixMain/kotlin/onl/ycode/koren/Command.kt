@file:OptIn(ExperimentalForeignApi::class)
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren

import kotlinx.cinterop.*
import platform.linux.*
import platform.posix.*

actual class Command actual constructor(vararg args: String) : BaseCommand(*args) {
    private var stdinW: Int = -1
    private var stdoutR: Int = -1
    private var stderrR: Int = -1

    // lifecycle
    actual fun exec(): Command {
        check(state == CommandState.NEW || state == CommandState.EXITED) { "Already started" }
        require(argv.isNotEmpty()) { "No program" }
        state = CommandState.STARTING
        if (debug) println(toString())

        // parent ends we keep: inPipe[1], outPipe[0], errPipe[0]
        val inPipe = IntArray(2)
        val outPipe = IntArray(2)
        val errPipe = IntArray(2)

        fun mkPipe(arr: IntArray) {
            if (pipe(arr.refTo(0)) != 0) posixFail("pipe")
            setCloexec(arr[0]); setCloexec(arr[1])
        }

        mkPipe(inPipe); mkPipe(outPipe); mkPipe(errPipe)

        memScoped {
            val fa = alloc<posix_spawn_file_actions_t>()
            val at = alloc<posix_spawnattr_t>()
            posixCheck(posix_spawn_file_actions_init(fa.ptr), "file_actions_init")
            posixCheck(posix_spawnattr_init(at.ptr), "attr_init")

            try {
                // stdio dup in child
                posixCheck(posix_spawn_file_actions_adddup2(fa.ptr, inPipe[0], STDIN_FILENO), "dup2 stdin")
                posixCheck(posix_spawn_file_actions_adddup2(fa.ptr, outPipe[1], STDOUT_FILENO), "dup2 stdout")
                posixCheck(posix_spawn_file_actions_adddup2(fa.ptr, errPipe[1], STDERR_FILENO), "dup2 stderr")
                // close extra in child
                posixCheck(posix_spawn_file_actions_addclose(fa.ptr, inPipe[1]), "close child stdinW")
                posixCheck(posix_spawn_file_actions_addclose(fa.ptr, outPipe[0]), "close child stdoutR")
                posixCheck(posix_spawn_file_actions_addclose(fa.ptr, errPipe[0]), "close child stderrR")

                // working dir (if supported)
                workDir?.let { posixSpawnChdirIfAvailable(fa.ptr, it) }

                // argv
                val argvC = argv.map { it.cstr.getPointer(this) } + listOf<CPointer<ByteVar>?>(null)
                val argvPtr = allocArray<CPointerVar<ByteVar>>(argvC.size).also { arr ->
                    for (i in argvC.indices) arr[i] = argvC[i]
                }

                // env (null => inherit)
                val envp = buildEnvp(this)

                val childPid = alloc<pid_tVar>()

                // spawn
                val rc = posix_spawnp(childPid.ptr, argv[0], fa.ptr, at.ptr, argvPtr, envp)
                if (rc != 0) {
                    // cleanup pipes before throwing
                    safeClose(inPipe[0]); safeClose(inPipe[1])
                    safeClose(outPipe[0]); safeClose(outPipe[1])
                    safeClose(errPipe[0]); safeClose(errPipe[1])
                    spawnFailed(rc, "posix_spawnp")
                }

                pid = childPid.value.toLong()
                state = CommandState.RUNNING

                // parent keeps these ends
                safeClose(inPipe[0]); safeClose(outPipe[1]); safeClose(errPipe[1])
                stdinW = inPipe[1]
                stdoutR = outPipe[0]
                stderrR = errPipe[0]
            } catch (t: Throwable) {
                state = CommandState.FAILED
                onExit.forEach { it.invoke(exitCode) }
                startError = t.message ?: t.toString()
                if (t is CommandException) throw t else throw CommandException("Process spawn failed: $startError", t)
            } finally {
                posix_spawn_file_actions_destroy(fa.ptr)
                posix_spawnattr_destroy(at.ptr)
            }
        }

        // readers
        tOut = Thread("cmd[${pid}]-stdout") { readLoop(stdoutR, onOut) }.also { it.start() }
        tErr = Thread("cmd[${pid}]-stderr") { readLoop(stderrR, onErr) }.also { it.start() }

        return this
    }

    actual fun waitFor(): Int {
        when (state) {
            CommandState.NEW -> throw CommandException("exec() was not called")
            CommandState.STARTING -> throw CommandException("Process is still starting")
            CommandState.FAILED -> throw CommandException("Process failed to start: $startError")
            CommandState.EXITED -> return exitCode!!
            else -> {}
        }

        memScoped {
            val st = alloc<IntVar>()
            while (true) {
                val r = waitpid(pid.toInt(), st.ptr, 0)
                if (r == pid.toInt()) break
                if (errno != EINTR) posixFail("waitpid")
            }
            exitCode = waitStatusToExitCode(st.value)
        }
        state = CommandState.EXITING

        // ensure EOF to child stdin, then drain readers
        closeInput()
        tOut?.join()
        tErr?.join()

        safeClose(stdoutR); stdoutR = -1
        safeClose(stderrR); stderrR = -1

        state = CommandState.EXITED
        onExit.forEach { it.invoke(exitCode) }
        return exitCode!!
    }

    // sendData ONLY when RUNNING
    actual fun sendData(bytes: ByteArray): Boolean {
        if (state != CommandState.RUNNING) return false
        val fd = stdinW
        if (fd == -1) return false
        var off = 0
        while (off < bytes.size) {
            val n = write(fd, bytes.refTo(off), (bytes.size - off).convert())
            if (n < 0) {
                if (errno == EINTR) continue
                return false
            }
            off += n.toInt()
        }
        return true
    }

    actual fun closeInput(): Boolean {
        val fd = stdinW
        if (fd == -1) return false
        stdinW = -1
        safeClose(fd)
        return true
    }

    actual fun terminate(graceMs: Int) {
        if (state == CommandState.RUNNING) state = CommandState.TERMINATING_SOFT
        val pid = pid
        if (pid != 0L) kill(pid.toInt(), SIGTERM)
        Thread.sleep(graceMs.toLong())
        // if still running, hard kill
        if (isStillAlive(pid.toInt())) {
            state = CommandState.TERMINATING_HARD
            if (pid != 0L) kill(pid.toInt(), SIGKILL)
        }
    }

    // --- helpers ---

    private fun readLoop(fd: Int, handlers: Collection<(ByteArray) -> Unit>) {
        if (fd == -1) return
        val bufSize = 8192
        memScoped {
            val buf = allocArray<ByteVar>(bufSize)
            while (true) {
                val n = read(fd, buf, bufSize.convert())
                if (n == 0L) break
                if (n < 0) {
                    if (errno == EINTR) continue
                    break
                }
                if (handlers.isEmpty()) continue
                val arr = ByteArray(n.toInt())
                arr.usePinned { dst -> memcpy(dst.addressOf(0), buf, n.convert()) }
                try {
                    handlers.forEach { it(arr) }
                } catch (_: Throwable) { /* swallow */
                }
            }
        }
        safeClose(fd)
    }

    private fun isStillAlive(pid: pid_t): Boolean {
        if (pid == 0) return false
        // kill(pid, 0) returns 0 if running or -1 with ESRCH if not
        val r = kill(pid, 0)
        return !(r != 0 && errno == ESRCH)
    }

    private fun waitStatusToExitCode(status: Int): Int {
        val signaled = (status and 0x7F) != 0
        return if (!signaled) (status shr 8) and 0xFF else 128 + (status and 0x7F)
    }

    private fun buildEnvp(scope: MemScope): CPointer<CPointerVar<ByteVar>>? {
        val overrides = envMap ?: return null  // inherit parent
        if (!inheritEnv) {
            val pairs = overrides.map { "${it.key}=${it.value}" } + listOf<String?>(null)
            val arr = scope.allocArray<CPointerVar<ByteVar>>(pairs.size)
            for (i in pairs.indices) arr[i] = pairs[i]?.cstr?.getPointer(scope)
            return arr
        }
        // inherit + override not wired yet (needs environ/_NSGetEnviron)
        throw UnsupportedOperationException("env merge (inherit+override) not implemented")
    }

    private fun posixSpawnChdirIfAvailable(fa: CPointer<posix_spawn_file_actions_t>, path: String) {
        // Optional: wire posix_spawn_file_actions_addchdir_np where available.
        // Left as no-op for broad POSIX compatibility.
    }

    private fun setCloexec(fd: Int) {
        val cur = fcntl(fd, F_GETFD, 0)
        fcntl(fd, F_SETFD, cur or FD_CLOEXEC)
    }

    private fun posixCheck(code: Int, where: String) {
        if (code != 0) spawnFailed(code, where)
    }

    private fun spawnFailed(code: Int, where: String): Nothing {
        val msg = strerror(code)?.toKString() ?: "errno=$code"
        startError = "$where: $msg"
        throw CommandException("Process spawn failed: $startError")
    }

    private fun posixFail(where: String): Nothing =
        throw CommandException("$where failed: ${strerror(errno)?.toKString() ?: errno.toString()}")

    private fun safeClose(fd: Int) {
        if (fd >= 0) while (true) {
            val r = close(fd)
            if (r == 0) break
            if (errno != EINTR) break
        }
    }
}

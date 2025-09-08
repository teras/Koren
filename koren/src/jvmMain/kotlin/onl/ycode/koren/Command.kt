@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren

import java.io.*
import java.util.concurrent.TimeUnit

actual class Command actual constructor(vararg args: String) : BaseCommand(*args) {

    // --- runtime ---
    private var process: Process? = null
    private var stdin: OutputStream? = null
    private var stdout: InputStream? = null
    private var stderr: InputStream? = null

    actual fun exec(): Command {
        check(state == CommandState.NEW || state == CommandState.EXITED) { "Already started" }
        require(argv.isNotEmpty()) { "No program" }
        state = CommandState.STARTING
        if (debug) println(toString())

        try {
            val pb = ProcessBuilder(argv).redirectErrorStream(false)
            workDir?.let { pb.directory(File(it)) }
            envMap?.let { overrides ->
                val env = pb.environment()
                if (!inheritEnv) env.clear()
                env.putAll(overrides)
            }

            val p = pb.start()
            process = p
            pid = try {
                p.pid()
            } catch (_: Throwable) {
                -1L
            }

            stdin = BufferedOutputStream(p.outputStream)
            stdout = BufferedInputStream(p.inputStream)
            stderr = BufferedInputStream(p.errorStream)

            // start readers
            tOut = Thread("cmd[$pid]-stdout") { readLoop(stdout, onOut) }.also { it.start() }
            tErr = Thread("cmd[$pid]-stderr") { readLoop(stderr, onErr) }.also { it.start() }

            state = CommandState.RUNNING
            return this
        } catch (t: Throwable) {
            state = CommandState.FAILED
            onExit.forEach { it.invoke(exitCode) }
            safeClose(stdout); safeClose(stderr); safeClose(stdin)
            process?.destroyForcibly()
            process = null
            startError = t.message ?: t.toString()
            if (t is CommandException) throw t else throw CommandException("Process spawn failed: $startError", t)
        }
    }

    actual fun waitFor(): Int {
        when (state) {
            CommandState.NEW -> throw CommandException("exec() was not called")
            CommandState.STARTING -> throw CommandException("Process is still starting")
            CommandState.FAILED -> throw CommandException("Process failed to start: $startError")
            CommandState.EXITED -> return exitCode!!
            else -> {} // RUNNING / TERMINATING_* / EXITING
        }

        val p = process ?: throw CommandException("Internal error: no process")
        p.waitFor() // blocks until child exits
        exitCode = p.exitValue()
        state = CommandState.EXITING

        // close stdin to send EOF (in case caller didn't)
        closeInput()

        // join readers to drain
        tOut?.join()
        tErr?.join()

        // close read streams
        safeClose(stdout); stdout = null
        safeClose(stderr); stderr = null

        // close process resources
        try {
            p.inputStream.close()
        } catch (_: IOException) {
        }
        try {
            p.errorStream.close()
        } catch (_: IOException) {
        }
        try {
            p.outputStream.close()
        } catch (_: IOException) {
        }
        process = null
        state = CommandState.EXITED
        onExit.forEach { it.invoke(exitCode) }
        return exitCode!!
    }

    // sendData ONLY in RUNNING
    actual fun sendData(bytes: ByteArray): Boolean {
        if (state != CommandState.RUNNING) return false
        val os = stdin ?: return false
        return try {
            synchronized(os) {
                os.write(bytes)
                os.flush()
            }
            true
        } catch (_: IOException) {
            false
        }
    }

    actual fun closeInput(): Boolean {
        val os = stdin ?: return false
        stdin = null
        return try {
            os.close()
            true
        } catch (_: IOException) {
            false
        }
    }

    actual fun terminate(graceMs: Int) {
        val p = process ?: return
        // soft
        if (state == CommandState.RUNNING) state = CommandState.TERMINATING_SOFT
        try {
            p.destroy()
        } catch (_: Throwable) {
        }
        val exited = try {
            p.waitFor(graceMs.toLong(), TimeUnit.MILLISECONDS)
        } catch (_: Throwable) {
            false
        }
        if (!exited) {
            state = CommandState.TERMINATING_HARD
            try {
                p.destroyForcibly()
            } catch (_: Throwable) {
            }
        }
    }

    // --- helpers ---

    private fun readLoop(stream: InputStream?, handlers: Collection<(ByteArray) -> Unit>) {
        if (stream == null) return
        val buf = ByteArray(8192)
        try {
            while (true) {
                val n = stream.read(buf)
                if (n < 0) break
                if (n == 0) continue
                if (handlers.isEmpty()) continue
                val chunk = buf.copyOf(n)
                try {
                    handlers.forEach { it(chunk) }
                } catch (_: Throwable) { /* swallow handler errors */
                }
            }
        } catch (_: IOException) {
            // stream closed or process died
        } finally {
            safeClose(stream)
        }
    }

    private fun safeClose(c: Closeable?) {
        try {
            c?.close()
        } catch (_: IOException) {
        }
    }
}
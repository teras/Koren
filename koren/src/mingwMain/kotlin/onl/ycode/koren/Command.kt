@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
@file:OptIn(ExperimentalForeignApi::class)

package onl.ycode.koren

import kotlinx.cinterop.*
import platform.posix.memcpy
import platform.windows.*

actual class Command actual constructor(vararg args: String) : BaseCommand(*args) {
    private var hProcess: HANDLE? = null
    private var hThread: HANDLE? = null

    private var hStdinW: HANDLE? = INVALID_HANDLE_VALUE
    private var hStdoutR: HANDLE? = INVALID_HANDLE_VALUE
    private var hStderrR: HANDLE? = INVALID_HANDLE_VALUE

    // --- lifecycle ---
    actual fun exec(): Command {
        check(state == CommandState.NEW || state == CommandState.EXITED) { "Already started" }
        require(argv.isNotEmpty()) { "No program" }
        state = CommandState.STARTING
        if (debug) println(toString())

        memScoped {
            // Create anonymous pipes; child ends must be inheritable.
            val sa = alloc<SECURITY_ATTRIBUTES>().apply {
                nLength = sizeOf<SECURITY_ATTRIBUTES>().toUInt()
                bInheritHandle = TRUE
                lpSecurityDescriptor = null
            }

            val stdinR = alloc<HANDLEVar>()
            val stdinW = alloc<HANDLEVar>()
            val stdoutR = alloc<HANDLEVar>()
            val stdoutW = alloc<HANDLEVar>()
            val stderrR = alloc<HANDLEVar>()
            val stderrW = alloc<HANDLEVar>()

            fun checkBOOL(ok: Int, where: String) {
                if (ok == 0) spawnFailedWin(where)
            }

            try {
                checkBOOL(CreatePipe(stdinR.ptr, stdinW.ptr, sa.ptr, 0U), "CreatePipe(stdin)")
                checkBOOL(CreatePipe(stdoutR.ptr, stdoutW.ptr, sa.ptr, 0U), "CreatePipe(stdout)")
                checkBOOL(CreatePipe(stderrR.ptr, stderrW.ptr, sa.ptr, 0U), "CreatePipe(stderr)")

                // Parent-side handles must NOT be inheritable.
                fun clearInherit(h: HANDLE?) {
                    SetHandleInformation(h, HANDLE_FLAG_INHERIT.toUInt(), 0u)
                }
                clearInherit(stdinW.value)
                clearInherit(stdoutR.value)
                clearInherit(stderrR.value)

                // Build command line according to Windows quoting rules.
                val cmdLineStr = buildString {
                    argv.forEachIndexed { i, a ->
                        if (i > 0) append(' ')
                        append(quoteWinArg(a))
                    }
                }
                val lpCommandLine = cmdLineStr.wcstr.getPointer(this)

                // Environment block
                val lpEnv: LPVOID? = when {
                    envMap == null && inheritEnv -> null // inherit parent's environment
                    envMap != null && !inheritEnv -> buildEnvBlockW(envMap!!, this)
                    envMap != null && inheritEnv -> throw UnsupportedOperationException("env merge (inherit+override) not implemented on Windows")
                    else -> null
                }

                // Startup info with std handles
                val si = alloc<STARTUPINFOW>().apply {
                    cb = sizeOf<STARTUPINFOW>().toUInt()
                    dwFlags = STARTF_USESTDHANDLES.toUInt()
                    hStdInput = stdinR.value
                    hStdOutput = stdoutW.value
                    hStdError = stderrW.value
                }
                val pi = alloc<PROCESS_INFORMATION>()

                val flags = CREATE_UNICODE_ENVIRONMENT.toUInt()
                val ok = CreateProcessW(
                    lpApplicationName = null,               // search PATH for argv[0]
                    lpCommandLine = lpCommandLine,      // mutable buffer owned by this scope
                    lpProcessAttributes = null,
                    lpThreadAttributes = null,
                    bInheritHandles = TRUE,             // child inherits our designated std handles
                    dwCreationFlags = flags,
                    lpEnvironment = lpEnv,
                    lpCurrentDirectory = workDir,
                    lpStartupInfo = si.ptr,
                    lpProcessInformation = pi.ptr
                )
                if (ok == 0) {
                    // close all created pipe handles before throwing
                    CloseHandle(stdinR.value); CloseHandle(stdinW.value)
                    CloseHandle(stdoutR.value); CloseHandle(stdoutW.value)
                    CloseHandle(stderrR.value); CloseHandle(stderrW.value)
                    spawnFailedWin("CreateProcessW")
                }

                // Parent keeps: stdinW, stdoutR, stderrR
                CloseHandle(stdinR.value)
                CloseHandle(stdoutW.value)
                CloseHandle(stderrW.value)

                if (pi.hProcess == null || pi.hProcess == INVALID_HANDLE_VALUE ||
                    pi.hThread == null || pi.hThread == INVALID_HANDLE_VALUE
                ) {
                    CloseHandle(pi.hProcess)  // safe even if null/invalid
                    CloseHandle(pi.hThread)
                    CloseHandle(stdinW.value)
                    CloseHandle(stdoutR.value)
                    CloseHandle(stderrR.value)
                    startError = "CreateProcessW returned invalid handles"
                    throw CommandException("Process spawn failed: $startError")
                }

                hProcess = pi.hProcess
                hThread = pi.hThread
                pid = pi.dwProcessId.toLong()

                hStdinW = stdinW.value
                hStdoutR = stdoutR.value
                hStderrR = stderrR.value

                state = CommandState.RUNNING
            } catch (t: Throwable) {
                state = CommandState.FAILED
                onExit.forEach { it.invoke(exitCode) }
                startError = t.message ?: t.toString()
                if (t is CommandException) throw t else throw CommandException("Process spawn failed: $startError", t)
            }
        }

        // Start readers (blocking)
        tOut = Thread("cmd[$pid]-stdout") { readLoop(hStdoutR, onOut) }.also { it.start() }
        tErr = Thread("cmd[$pid]-stderr") { readLoop(hStderrR, onErr) }.also { it.start() }

        return this
    }

    actual fun waitFor(): Int {
        when (state) {
            CommandState.NEW -> throw CommandException("exec() was not called")
            CommandState.STARTING -> throw CommandException("Process is still starting")
            CommandState.FAILED -> throw CommandException("Process failed to start: $startError")
            CommandState.EXITED -> return exitCode!!
            else -> {} // RUNNING / TERMINATING_* / EXITING
        }

        val hp = hProcess ?: throw CommandException("Internal error: no process handle")
        WaitForSingleObject(hp, INFINITE)

        memScoped {
            val code = alloc<DWORDVar>()
            exitCode = if (GetExitCodeProcess(hp, code.ptr) != 0) code.value.toInt() else -1
        }
        state = CommandState.EXITING

        // close stdin (EOF) and drain readers
        closeInput()
        tOut?.join()
        tErr?.join()

        // close read handles
        closeHandleSafe(hStdoutR); hStdoutR = INVALID_HANDLE_VALUE
        closeHandleSafe(hStderrR); hStderrR = INVALID_HANDLE_VALUE

        // close primary handles
        closeHandleSafe(hThread); hThread = null
        closeHandleSafe(hProcess); hProcess = null

        state = CommandState.EXITED
        onExit.forEach { it.invoke(exitCode) }
        return exitCode!!
    }

    // sendData ONLY when RUNNING
    actual fun sendData(bytes: ByteArray): Boolean {
        if (state != CommandState.RUNNING) return false
        val h = hStdinW ?: return false
        if (h == INVALID_HANDLE_VALUE) return false
        var off = 0
        memScoped {
            val lpWritten = alloc<DWORDVar>()
            while (off < bytes.size) {
                val remaining = bytes.size - off
                val ok = bytes.usePinned { p ->
                    WriteFile(h, p.addressOf(off), remaining.toUInt(), lpWritten.ptr, null)
                }
                if (ok == 0) return false
                val n = lpWritten.value.toInt()
                if (n <= 0) return false
                off += n
            }
        }
        return true
    }

    actual fun closeInput(): Boolean {
        val h = hStdinW ?: return false
        if (h == INVALID_HANDLE_VALUE) return false
        hStdinW = INVALID_HANDLE_VALUE
        return CloseHandle(h) != 0
    }

    actual fun terminate(graceMs: Int) {
        val hp = hProcess ?: return
        if (state == CommandState.RUNNING) state = CommandState.TERMINATING_SOFT
        // Soft "destroy": there is no SIGTERM; best-effort is just waiting.
        val waited = WaitForSingleObject(hp, graceMs.toUInt())
        if (waited == WAIT_TIMEOUT.toUInt()) {
            state = CommandState.TERMINATING_HARD
            // Hard kill
            TerminateProcess(hp, 137u)
        }
    }

    // --- helpers ---

    private fun readLoop(hRead: HANDLE?, handlers: Collection<(ByteArray) -> Unit>) {
        if (hRead == null || hRead == INVALID_HANDLE_VALUE) return
        memScoped {
            val bufSize = 8192
            val buf = allocArray<ByteVar>(bufSize)
            val lpRead = alloc<DWORDVar>()
            while (true) {
                val ok = ReadFile(hRead, buf, bufSize.toUInt(), lpRead.ptr, null)
                if (ok == 0) {
                    val err = GetLastError()
                    // EOF for pipes
                    if (err == ERROR_BROKEN_PIPE.toUInt()) break
                    // treat other errors as end-of-stream
                    break
                }
                val n = lpRead.value.toInt()
                if (n <= 0) break
                if (handlers.isEmpty()) continue
                val arr = ByteArray(n)
                arr.usePinned { dst -> memcpy(dst.addressOf(0), buf, n.convert()) }
                try {
                    handlers.forEach { it(arr) }
                } catch (_: Throwable) { /* swallow handler exceptions */
                }
            }
        }
        closeHandleSafe(hRead)
    }

    private fun quoteWinArg(a: String): String {
        if (a.isEmpty()) return "\"\""
        var needsQuotes = false
        for (ch in a) {
            if (ch == ' ' || ch == '\t' || ch == '"' || ch == '\n' || ch == '\r') {
                needsQuotes = true; break
            }
        }
        if (!needsQuotes) return a
        val sb = StringBuilder()
        sb.append('"')
        var backslashes = 0
        for (ch in a) {
            when (ch) {
                '\\' -> {
                    backslashes++; sb.append('\\')
                }

                '"' -> {
                    repeat(backslashes) { sb.append('\\') }
                    sb.append('\\').append('"')
                    backslashes = 0
                }

                else -> {
                    backslashes = 0; sb.append(ch)
                }
            }
        }
        repeat(backslashes) { sb.append('\\') }
        sb.append('"')
        return sb.toString()
    }

    private fun buildEnvBlockW(map: Map<String, String>, scope: MemScope): LPVOID? {
        // UTF-16LE: "k=v\0k=v\0...\0\0"
        val pairs = map.entries
            .sortedBy { it.key.uppercase() } // conventional sorting
            .joinToString("\u0000") { "${it.key}=${it.value}" } + "\u0000\u0000"
        return pairs.wcstr.getPointer(scope).reinterpret()
    }

    private fun spawnFailedWin(where: String): Nothing {
        val code = GetLastError()
        val msg = formatWinError(code)
        startError = "$where: $msg (code=$code)"
        throw CommandException("Process spawn failed: $startError")
    }

    private fun formatWinError(code: UInt): String = memScoped {
        val out = alloc<LPWSTRVar>()       // will receive pointer to allocated buffer
        out.value = null
        val flags =
            (FORMAT_MESSAGE_ALLOCATE_BUFFER or FORMAT_MESSAGE_FROM_SYSTEM or FORMAT_MESSAGE_IGNORE_INSERTS).toUInt()
        val len = FormatMessageW(flags, null, code, 0u, out.ptr.reinterpret(), 0u, null)
        val s = if (len != 0u && out.value != null) out.value!!.toKString().trim() else "Unknown"
        if (out.value != null) LocalFree(out.value!!.reinterpret())
        s
    }

    private fun closeHandleSafe(h: HANDLE?) {
        if (h != null && h != INVALID_HANDLE_VALUE) CloseHandle(h)
    }
}

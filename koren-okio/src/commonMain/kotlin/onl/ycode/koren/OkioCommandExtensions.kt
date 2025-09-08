package onl.ycode.koren

import okio.Buffer

fun Command.addOutLineListener(handler: (String) -> Unit): Command {
    val c = CommandLineCollector(handler)
    addOutListener { c.dataFound(it) }
    addExitListener { c.end() }
    return this
}

fun Command.addErrorLineListener(handler: (String) -> Unit): Command {
    val c = CommandLineCollector(handler)
    addErrorListener { c.dataFound(it) }
    addExitListener { c.end() }
    return this
}

/** Lock-free line collector for a single producer thread. */
private class CommandLineCollector(private val handler: (String) -> Unit) {
    private val buf = Buffer()
    private var draining = false // guards against re-entrancy if onLine calls back

    /** Feed a new chunk (UTF-8 bytes). Safe if called serially on one thread. */
    fun dataFound(chunk: ByteArray) {
        buf.write(chunk)
        if (draining) return
        draining = true
        try {
            while (true) {
                // Emits only when a full line ending in '\n' or "\r\n" is present.
                val line = buf.readUtf8Line() ?: break
                handler(line) // newline removed; CRLF normalized by Okio
            }
        } finally {
            draining = false
        }
    }

    /** Call when the stream ends. Optionally flush an unterminated tail as a line. */
    fun end() {
        if (buf.size > 0L)
            handler(buf.readUtf8()) // last partial line (no trailing '\n')
    }
}

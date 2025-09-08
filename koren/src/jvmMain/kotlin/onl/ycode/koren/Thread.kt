@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren

actual class Thread actual constructor(
    actual val name: String?,
    private val runnable: (() -> Unit)?
) {
    @Volatile
    private var _state: ThreadState = ThreadState.NEW
    actual val state: ThreadState get() = _state

    @Volatile
    private var interruptRequested = false
    private var jthread: java.lang.Thread? = null

    actual fun run() {
        runnable?.invoke()
    }

    actual fun start() {
        if (_state != ThreadState.NEW) return
        _state = ThreadState.RUNNING

        val t = java.lang.Thread {
            try {
                run()
                _state = if (interruptRequested) ThreadState.CANCELLED else ThreadState.COMPLETED
            } catch (_: Throwable) {
                _state = ThreadState.FAILED
            }
        }
        if (name != null) t.name = name
        t.isDaemon = false
        t.start()
        jthread = t
    }

    actual fun interrupt() {
        interruptRequested = true
        jthread?.interrupt() // cooperative; your runnable should check cancelRequested
    }

    actual fun join(timeoutMillis: Long): Boolean {
        val t = jthread ?: return true
        return if (timeoutMillis == Long.MAX_VALUE) {
            t.join(); true
        } else {
            t.join(timeoutMillis); !t.isAlive
        }
    }

    actual companion object {
        actual fun sleep(ms: Long) {
            java.lang.Thread.sleep(ms)
        }
    }
}

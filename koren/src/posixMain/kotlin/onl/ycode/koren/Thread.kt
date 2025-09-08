// src/linuxX64Main/kotlin/onl/ycode/jubpak/TaskPosix.kt
@file:OptIn(ExperimentalForeignApi::class)
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren

import kotlinx.cinterop.*
import platform.posix.*

actual class Thread actual constructor(
    actual val name: String?,
    private val runnable: (() -> Unit)?
) {
    // Simple cooperative cancel flag
    private var cancelRequested = false

    // Thread handle and lifecycle flags
    private var tidSet = false
    private var tid: pthread_t = memScoped { alloc<pthread_tVar>().also { it.value = 0UL }.value }

    // Coarse state (we avoid atomics here; if you need strict visibility, use Atomic* or atomicfu)
    private var _state: ThreadState = ThreadState.NEW
    actual val state: ThreadState get() = _state

    actual fun run() {
        runnable?.invoke()
    }

    actual fun start() {
        if (tidSet) return

        memScoped {
            val startRoutine = staticCFunction<COpaquePointer?, COpaquePointer?> { arg ->
                val selfRef = arg!!.asStableRef<onl.ycode.koren.Thread>()
                val self = selfRef.get()
                try {
                    self.run()
                    self._state = if (self.cancelRequested) ThreadState.CANCELLED else ThreadState.COMPLETED
                } catch (_: Throwable) {
                    self._state = ThreadState.FAILED
                } finally {
                    selfRef.dispose()
                }
                null
            }

            val tidVar = alloc<pthread_tVar>()
            val arg = StableRef.create(this@Thread).asCPointer()

            _state = ThreadState.RUNNING
            val rc = pthread_create(tidVar.ptr, null, startRoutine, arg)
            if (rc != 0) {
                _state = ThreadState.FAILED
                StableRef.create(this@Thread).dispose()
                return
            }
            tid = tidVar.value
            tidSet = true
        }
    }

    actual fun interrupt() {
        // POSIX async cancellation is unsafe for Kotlin; use cooperative cancel.
        cancelRequested = true
    }

    actual fun join(timeoutMillis: Long): Boolean {
        // If never started, treat as already done.
        if (!tidSet) return true

        if (timeoutMillis == Long.MAX_VALUE) {
            // Block until the thread exits
            pthread_join(tid, null)
            return true
        }

        // Timed join via polling (portable). If your libc supports it, you may use pthread_timedjoin_np.
        val deadline = System.currentTimeMillis() + maxOf(0L, timeoutMillis)
        while (System.currentTimeMillis() < deadline) {
            // Try a non-blocking “probe”: pthread_kill with signal 0 returns ESRCH if thread is gone.
            val alive = pthread_kill(tid, 0) == 0
            if (!alive) break
            sleep(10)
        }

        // If still alive, timeout.
        val stillAlive = pthread_kill(tid, 0) == 0
        if (stillAlive) return false

        // Reap the thread (join becomes non-blocking now that it has exited)
        pthread_join(tid, null)
        return true
    }

    actual companion object {
        actual fun sleep(ms: Long) {
            memScoped {
                val req = alloc<timespec>()
                req.tv_sec = (ms / 1000).convert()
                req.tv_nsec = ((ms % 1000) * 1_000_000L).convert()
                nanosleep(req.ptr, null)
            }
        }
    }
}

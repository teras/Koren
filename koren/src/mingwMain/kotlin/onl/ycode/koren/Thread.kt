// src/mingwX64Main/kotlin/onl/ycode/jubpak/ThreadWindows.kt
@file:OptIn(ExperimentalAtomicApi::class)
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.StableRef
import kotlinx.cinterop.asStableRef
import kotlinx.cinterop.staticCFunction
import platform.windows.*
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi

@OptIn(ExperimentalForeignApi::class)
actual class Thread actual constructor(
    actual val name: String?,
    private val runnable: (() -> Unit)?
) {
    // cross-thread visibility via atomics
    private val stateIdx = AtomicInt(ThreadState.NEW.ordinal)
    actual val state: ThreadState get() = ThreadState.entries[stateIdx.load()]
    private val cancelReq = AtomicInt(0)

    private var handle: HANDLE? = null

    actual fun run() {
        this@Thread.runnable?.invoke()
    }

    actual fun start() {
        if (state != ThreadState.NEW) return
        stateIdx.store(ThreadState.RUNNING.ordinal)

        // LPTHREAD_START_ROUTINE: (LPVOID) -> DWORD
        val proc = staticCFunction<LPVOID?, DWORD> { param ->
            val selfRef = param!!.asStableRef<onl.ycode.koren.Thread>()
            val self = selfRef.get()
            try {
                self.run()
                val cancelled = self.cancelReq.load() != 0
                self.stateIdx.store(if (cancelled) ThreadState.CANCELLED.ordinal else ThreadState.COMPLETED.ordinal)
            } catch (_: Throwable) {
                self.stateIdx.store(ThreadState.FAILED.ordinal)
            } finally {
                selfRef.dispose()
            }
            0u
        }

        val ref = StableRef.create(this) // safe to pass across thread boundary
        val h = CreateThread(
            lpThreadAttributes = null,
            dwStackSize = 0u,
            lpStartAddress = proc,
            lpParameter = ref.asCPointer(),
            dwCreationFlags = 0u,
            lpThreadId = null
        )
        if (h == null) {
            ref.dispose()
            stateIdx.store(ThreadState.FAILED.ordinal)
            return
        }
        handle = h
    }

    actual fun interrupt() {
        // cooperative only; your runnable should check this (capture `cancelReq` or `this`)
        cancelReq.store(1)
        // Do NOT call TerminateThread; it’s unsafe.
    }

    actual fun join(timeoutMillis: Long): Boolean {
        val h = handle ?: return true
        val signaled = if (timeoutMillis == Long.MAX_VALUE) {
            WaitForSingleObject(h, INFINITE) == WAIT_OBJECT_0
        } else {
            val dw = timeoutMillis
                .coerceAtLeast(0L)
                .coerceAtMost(0xFFFF_FFFFu.toLong())
                .toUInt()
            WaitForSingleObject(h, dw) == WAIT_OBJECT_0
        }
        if (signaled) {
            CloseHandle(h)
            handle = null
        }
        return signaled
    }

    actual companion object {
        actual fun sleep(ms: Long) {
            Sleep(ms.coerceAtLeast(0L).coerceAtMost(0xFFFF_FFFFu.toLong()).toUInt())
        }
    }
}

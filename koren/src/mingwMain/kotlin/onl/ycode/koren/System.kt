@file:OptIn(ExperimentalForeignApi::class)

package onl.ycode.koren

import kotlinx.cinterop.*
import platform.windows.*

internal actual fun platformCurrentTimeMillis(): Long = memScoped {
    val ft = alloc<FILETIME>()
    GetSystemTimeAsFileTime(ft.ptr)

    val hi = ft.dwHighDateTime.toULong() shl 32
    val lo = ft.dwLowDateTime.toULong()
    val filetime100ns = hi or lo                         // 100-ns ticks since 1601-01-01

    val epochDiff100ns = 116_444_736_000_000_000UL       // 1601→1970 offset
    val unix100ns = filetime100ns - epochDiff100ns
    (unix100ns / 10_000UL).toLong()                      // → milliseconds since Unix epoch
}

@Suppress("SpellCheckingInspection")
internal actual fun platformGetenv(name: String): String? = platform.posix.getenv(name)?.toKString()

internal actual fun installPlatformHandlers() {
    val handler = staticCFunction { ctrlType: DWORD ->
        when (ctrlType.toInt()) {
            CTRL_C_EVENT, CTRL_BREAK_EVENT, CTRL_CLOSE_EVENT, CTRL_LOGOFF_EVENT, CTRL_SHUTDOWN_EVENT -> {
                System.executeExitHooks()
                TRUE
            }
            else -> FALSE
        }
    }
    SetConsoleCtrlHandler(handler, TRUE)
}
@file:OptIn(ExperimentalForeignApi::class)

package onl.ycode.koren

import kotlinx.cinterop.*
import platform.posix.*

internal actual fun platformCurrentTimeMillis(): Long = memScoped {
    val ts = alloc<timespec>()
    clock_gettime(CLOCK_MONOTONIC, ts.ptr)
    ts.tv_sec * 1000L + ts.tv_nsec / 1_000_000L
}

@Suppress("SpellCheckingInspection")
internal actual fun platformGetenv(name: String): String? = platform.posix.getenv(name)?.toKString()

internal actual fun installPlatformHandlers() {
    val handler = staticCFunction { _: Int -> System.executeExitHooks(); exit(0) }
    signal(SIGTERM, handler)
    signal(SIGINT, handler)
    signal(SIGHUP, handler)
}
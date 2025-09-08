@file:OptIn(ExperimentalForeignApi::class)
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren

import kotlinx.cinterop.*
import platform.posix.atexit

// Platform-specific implementations must provide these
internal expect fun installPlatformHandlers()
internal expect fun platformCurrentTimeMillis(): Long
internal expect fun platformGetenv(name: String): String?

@Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
actual object System {
    private val exitHooks = mutableListOf<() -> Unit>()
    private var handlersInstalled = false
    private var hooksExecuted = false

    // Platform-specific implementations implemented in posixMain/mingwMain
    actual fun currentTimeMillis(): Long = platformCurrentTimeMillis()

    @Suppress("SpellCheckingInspection")
    actual fun getenv(name: String): String? = platformGetenv(name)

    actual fun addExitHook(hook: () -> Unit) {
        exitHooks.add(hook)

        // Install platform-specific handlers on first hook
        if (!handlersInstalled) {
            handlersInstalled = true
            installPlatformHandlers()
            // Register atexit for normal program termination (common across platforms)
            atexit(staticCFunction { -> executeExitHooks() })
        }
    }

    internal fun executeExitHooks() {
        // Prevent double execution
        if (hooksExecuted) return
        hooksExecuted = true

        // Execute hooks in reverse order (LIFO - like Java shutdown hooks)
        exitHooks.asReversed().forEach { hook ->
            try {
                hook()
            } catch (e: Exception) {
                // Ignore exceptions in exit hooks to prevent cascading failures
            }
        }
    }
}
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren.tui

actual object Input {
    actual fun readKey(): Key {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }
}

@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren.tui

actual object Terminal {
    actual fun enableRawMode() {
        // JVM implementation could use JLine or similar
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun disableRawMode() {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun clear() {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun moveCursor(row: Int, col: Int) {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun hideCursor() {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun showCursor() {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun getSize(): Pair<Int, Int> {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun clearLine() {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun saveCursor() {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun restoreCursor() {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun flush() {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }

    actual fun wasResized(): Boolean {
        throw UnsupportedOperationException("TUI is not supported on JVM platform")
    }
}

@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren.tui

/**
 * Terminal control abstraction.
 * Can be implemented using ANSI escape codes + termios, ncurses, or other terminal libraries.
 */
expect object Terminal {
    /**
     * Enable raw mode: disable line buffering, echo, and canonical mode.
     * Must be called before using other terminal functions.
     */
    fun enableRawMode()

    /**
     * Restore terminal to normal mode.
     * Should be called before program exits.
     */
    fun disableRawMode()

    /**
     * Clear the entire screen.
     */
    fun clear()

    /**
     * Move cursor to specified position (1-based).
     */
    fun moveCursor(row: Int, col: Int)

    /**
     * Hide the cursor.
     */
    fun hideCursor()

    /**
     * Show the cursor.
     */
    fun showCursor()

    /**
     * Get terminal size.
     * @return Pair of (rows, columns)
     */
    fun getSize(): Pair<Int, Int>

    /**
     * Clear from cursor to end of line.
     */
    fun clearLine()

    /**
     * Save current cursor position.
     */
    fun saveCursor()

    /**
     * Restore saved cursor position.
     */
    fun restoreCursor()

    /**
     * Flush output to terminal.
     */
    fun flush()

    /**
     * Check if terminal has been resized since last check.
     * This clears the resize flag.
     * @return true if terminal was resized
     */
    fun wasResized(): Boolean
}

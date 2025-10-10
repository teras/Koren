@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren.tui

/**
 * Keyboard input abstraction for terminal applications.
 */
expect object Input {
    /**
     * Read a single key press (blocking).
     * Terminal must be in raw mode.
     */
    fun readKey(): Key
}

/**
 * Represents a key press event.
 */
sealed class Key {
    data class Character(val char: Char) : Key()
    data object ArrowUp : Key()
    data object ArrowDown : Key()
    data object ArrowLeft : Key()
    data object ArrowRight : Key()
    data object Enter : Key()
    data object Escape : Key()
    data object Backspace : Key()
    data object Delete : Key()
    data object Home : Key()
    data object End : Key()
    data object PageUp : Key()
    data object PageDown : Key()
    data object Tab : Key()
    data class Unknown(val sequence: String) : Key()
}

package onl.ycode.koren.tui

/**
 * Terminal text styling using ANSI escape codes.
 * These are standard sequences that work across most terminals.
 */
object Style {
    // Reset
    const val RESET = "\u001B[0m"

    // Text attributes
    const val BOLD = "\u001B[1m"
    const val DIM = "\u001B[2m"
    const val ITALIC = "\u001B[3m"
    const val UNDERLINE = "\u001B[4m"
    const val REVERSE = "\u001B[7m"  // Swap foreground/background (for highlighting)

    // Foreground colors (standard)
    const val BLACK = "\u001B[30m"
    const val RED = "\u001B[31m"
    const val GREEN = "\u001B[32m"
    const val YELLOW = "\u001B[33m"
    const val BLUE = "\u001B[34m"
    const val MAGENTA = "\u001B[35m"
    const val CYAN = "\u001B[36m"
    const val WHITE = "\u001B[37m"

    // Background colors (standard)
    const val BG_BLACK = "\u001B[40m"
    const val BG_RED = "\u001B[41m"
    const val BG_GREEN = "\u001B[42m"
    const val BG_YELLOW = "\u001B[43m"
    const val BG_BLUE = "\u001B[44m"
    const val BG_MAGENTA = "\u001B[45m"
    const val BG_CYAN = "\u001B[46m"
    const val BG_WHITE = "\u001B[47m"

    // Bright foreground colors
    const val BRIGHT_BLACK = "\u001B[90m"
    const val BRIGHT_RED = "\u001B[91m"
    const val BRIGHT_GREEN = "\u001B[92m"
    const val BRIGHT_YELLOW = "\u001B[93m"
    const val BRIGHT_BLUE = "\u001B[94m"
    const val BRIGHT_MAGENTA = "\u001B[95m"
    const val BRIGHT_CYAN = "\u001B[96m"
    const val BRIGHT_WHITE = "\u001B[97m"

    /**
     * Create 256-color foreground color code.
     */
    fun fg256(color: Int): String = "\u001B[38;5;${color}m"

    /**
     * Create 256-color background color code.
     */
    fun bg256(color: Int): String = "\u001B[48;5;${color}m"

    /**
     * Create RGB foreground color code.
     */
    fun fgRgb(r: Int, g: Int, b: Int): String = "\u001B[38;2;${r};${g};${b}m"

    /**
     * Create RGB background color code.
     */
    fun bgRgb(r: Int, g: Int, b: Int): String = "\u001B[48;2;${r};${g};${b}m"
}

/**
 * Apply style to text and auto-reset.
 */
fun String.styled(vararg styles: String): String {
    return styles.joinToString("") + this + Style.RESET
}

/**
 * Apply highlight (reverse video) to text.
 */
fun String.highlighted(): String = styled(Style.REVERSE)

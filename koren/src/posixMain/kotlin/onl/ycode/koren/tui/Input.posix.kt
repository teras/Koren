@file:OptIn(ExperimentalForeignApi::class)
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren.tui

import kotlinx.cinterop.*
import platform.posix.*

actual object Input {
    actual fun readKey(): Key {
        val buffer = ByteArray(8)

        buffer.usePinned { pinned ->
            val bytesRead = read(STDIN_FILENO, pinned.addressOf(0), buffer.size.toULong()).toInt()

            if (bytesRead <= 0) {
                return Key.Unknown("")
            }

            // Single byte character
            if (bytesRead == 1) {
                return when (val char = buffer[0].toInt().toChar()) {
                    '\n', '\r' -> Key.Enter
                    '\u001B' -> Key.Escape
                    '\t' -> Key.Tab
                    '\u007F' -> Key.Backspace  // DEL
                    '\b' -> Key.Backspace      // BS
                    else -> Key.Character(char)
                }
            }

            // Escape sequence
            if (buffer[0] == '\u001B'.code.toByte()) {
                val sequence = buffer.take(bytesRead).map { it.toInt().toChar() }.joinToString("")

                return when {
                    // Arrow keys
                    sequence == "\u001B[A" -> Key.ArrowUp
                    sequence == "\u001B[B" -> Key.ArrowDown
                    sequence == "\u001B[C" -> Key.ArrowRight
                    sequence == "\u001B[D" -> Key.ArrowLeft

                    // Home/End
                    sequence == "\u001B[H" || sequence == "\u001B[1~" -> Key.Home
                    sequence == "\u001B[F" || sequence == "\u001B[4~" -> Key.End

                    // Page Up/Down
                    sequence == "\u001B[5~" -> Key.PageUp
                    sequence == "\u001B[6~" -> Key.PageDown

                    // Delete
                    sequence == "\u001B[3~" -> Key.Delete

                    else -> Key.Unknown(sequence)
                }
            }

            // Multi-byte character or unknown sequence
            val str = buffer.take(bytesRead).map { it.toInt().toChar() }.joinToString("")
            return Key.Unknown(str)
        }
    }
}

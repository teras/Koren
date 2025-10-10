@file:OptIn(ExperimentalForeignApi::class)
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren.tui

import kotlinx.cinterop.*
import platform.posix.*

actual object Input {
    actual fun readKey(): Key {
        val buffer = ByteArray(3)

        memScoped {
            val pinned = buffer.pin()
            val bytesRead = read(STDIN_FILENO, pinned.addressOf(0), 1u.convert())

            if (bytesRead <= 0) {
                return Key.Unknown("")
            }

            val firstByte = buffer[0].toInt()

            // Check for escape sequence
            if (firstByte == 27) {
                // Try to read the next byte
                val bytesRead2 = read(STDIN_FILENO, pinned.addressOf(1), 1u.convert())
                if (bytesRead2 <= 0) {
                    return Key.Escape
                }

                if (buffer[1].toInt() == 91) {  // '['
                    // Arrow key or other escape sequence
                    val bytesRead3 = read(STDIN_FILENO, pinned.addressOf(2), 1u.convert())
                    if (bytesRead3 > 0) {
                        when (buffer[2].toInt()) {
                            65 -> return Key.ArrowUp
                            66 -> return Key.ArrowDown
                            67 -> return Key.ArrowRight
                            68 -> return Key.ArrowLeft
                            else -> return Key.Unknown("\u001B[${buffer[2].toInt().toChar()}")
                        }
                    }
                }
                return Key.Escape
            }

            // Regular character
            return when (firstByte) {
                10, 13 -> Key.Enter
                127 -> Key.Backspace
                9 -> Key.Tab
                else -> Key.Character(firstByte.toChar())
            }
        }
    }
}

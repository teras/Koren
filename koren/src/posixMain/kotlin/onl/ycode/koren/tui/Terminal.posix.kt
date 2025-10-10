@file:OptIn(ExperimentalForeignApi::class)
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren.tui

import kotlinx.cinterop.*
import platform.posix.*

private val originalTermios = nativeHeap.alloc<termios>()
private var termiosSaved = false
private var resizeFlag = false

// Signal handler for SIGWINCH
@Suppress("UNUSED_PARAMETER")
private fun handleResize(sig: Int) {
    resizeFlag = true
}

actual object Terminal {
    actual fun enableRawMode() {
        memScoped {
            val termiosPtr = alloc<termios>()
            tcgetattr(STDIN_FILENO, termiosPtr.ptr)

            // Save original settings
            if (!termiosSaved) {
                originalTermios.c_iflag = termiosPtr.c_iflag
                originalTermios.c_oflag = termiosPtr.c_oflag
                originalTermios.c_cflag = termiosPtr.c_cflag
                originalTermios.c_lflag = termiosPtr.c_lflag
                for (i in 0 until NCCS) {
                    originalTermios.c_cc[i] = termiosPtr.c_cc[i]
                }
                termiosSaved = true

                // Set up SIGWINCH handler
                signal(SIGWINCH, staticCFunction(::handleResize))
            }

            // Modify for raw mode
            termiosPtr.c_lflag = termiosPtr.c_lflag and (ECHO or ICANON or ISIG).inv().toUInt()
            termiosPtr.c_iflag = termiosPtr.c_iflag and (IXON or ICRNL or BRKINT or INPCK or ISTRIP).inv().toUInt()
            termiosPtr.c_oflag = termiosPtr.c_oflag and OPOST.inv().toUInt()
            termiosPtr.c_cflag = termiosPtr.c_cflag or CS8.toUInt()

            // Set read timeout
            termiosPtr.c_cc[VMIN] = 0u
            termiosPtr.c_cc[VTIME] = 1u

            tcsetattr(STDIN_FILENO, TCSAFLUSH, termiosPtr.ptr)
        }
    }

    actual fun disableRawMode() {
        if (termiosSaved) {
            tcsetattr(STDIN_FILENO, TCSAFLUSH, originalTermios.ptr)
        }
    }

    actual fun clear() {
        print("\u001B[2J")
        flush()
    }

    actual fun moveCursor(row: Int, col: Int) {
        print("\u001B[${row};${col}H")
    }

    actual fun hideCursor() {
        print("\u001B[?25l")
    }

    actual fun showCursor() {
        print("\u001B[?25h")
    }

    actual fun getSize(): Pair<Int, Int> {
        memScoped {
            val ws = alloc<winsize>()
            ioctl(STDOUT_FILENO, TIOCGWINSZ.toULong(), ws.ptr)
            return Pair(ws.ws_row.toInt(), ws.ws_col.toInt())
        }
    }

    actual fun clearLine() {
        print("\u001B[K")
    }

    actual fun saveCursor() {
        print("\u001B[s")
    }

    actual fun restoreCursor() {
        print("\u001B[u")
    }

    actual fun flush() {
        fflush(stdout)
    }

    actual fun wasResized(): Boolean {
        val result = resizeFlag
        resizeFlag = false
        return result
    }
}

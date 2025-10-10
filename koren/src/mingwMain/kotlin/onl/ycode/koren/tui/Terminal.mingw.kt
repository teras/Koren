@file:OptIn(ExperimentalForeignApi::class)
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren.tui

import kotlinx.cinterop.*
import platform.posix.*
import platform.windows.*

private var originalConsoleMode: DWORD = 0u
private var consoleModeSaved = false
private var resizeFlag = false

actual object Terminal {
    actual fun enableRawMode() {
        val hStdout = GetStdHandle(STD_OUTPUT_HANDLE.convert())

        // Enable virtual terminal processing (ANSI escape codes) on Windows 10+
        memScoped {
            val mode = alloc<UIntVar>()
            if (GetConsoleMode(hStdout, mode.ptr) != 0) {
                if (!consoleModeSaved) {
                    originalConsoleMode = mode.value
                    consoleModeSaved = true
                }
                SetConsoleMode(hStdout, mode.value or 0x0004u)  // ENABLE_VIRTUAL_TERMINAL_PROCESSING
            }
        }
    }

    actual fun disableRawMode() {
        if (consoleModeSaved) {
            val hStdout = GetStdHandle(STD_OUTPUT_HANDLE.convert())
            SetConsoleMode(hStdout, originalConsoleMode)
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
            val csbi = alloc<_CONSOLE_SCREEN_BUFFER_INFO>()
            val hStdout = GetStdHandle(STD_OUTPUT_HANDLE.convert())
            if (GetConsoleScreenBufferInfo(hStdout, csbi.ptr) != 0) {
                val rows = (csbi.srWindow.Bottom - csbi.srWindow.Top + 1).toInt()
                val cols = (csbi.srWindow.Right - csbi.srWindow.Left + 1).toInt()
                return Pair(rows, cols)
            }
            return Pair(24, 80)  // Default fallback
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
        // Windows doesn't have a simple SIGWINCH equivalent
        val result = resizeFlag
        resizeFlag = false
        return result
    }
}

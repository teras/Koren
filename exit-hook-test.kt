import onl.ycode.koren.System

fun main() {
    println("Exit hook test starting...")

    // Add multiple exit hooks
    System.addExitHook {
        println("Exit hook 1: Cleaning up resources...")
    }

    System.addExitHook {
        println("Exit hook 2: Saving state...")
    }

    System.addExitHook {
        println("Exit hook 3: Final cleanup...")
    }

    println("Exit hooks registered. Press Ctrl+C to test signal handling, or wait 5 seconds for normal exit.")

    // Wait 5 seconds then exit normally
    Thread.sleep(5000)
    println("Normal exit...")
}
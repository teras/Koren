// commonMain/com/example/Kommand.kt
@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren

expect class Command(vararg args: String) : BaseCommand {
    fun exec(): Command                // non-blocking start; returns this for chaining
    fun waitFor(): Int                 // blocks until process exits AND pipes are drained
    fun sendData(bytes: ByteArray): Boolean   // blocking write; false if stdin closed/exited
    fun closeInput(): Boolean                 // idempotent
    fun terminate(graceMs: Int = 1000)        // soft→hard (group-aware)
}
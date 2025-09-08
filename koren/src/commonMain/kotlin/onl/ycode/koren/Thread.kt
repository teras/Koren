@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren

expect class Thread(name: String? = null, runnable: (() -> Unit)? = null) {
    val name: String?
    val state: ThreadState
    fun run()
    fun start()
    fun interrupt()
    fun join(timeoutMillis: Long = Long.MAX_VALUE): Boolean

    companion object {
        fun sleep(ms: Long)
    }
}


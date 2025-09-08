@file:Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

package onl.ycode.koren

expect object System {
    fun currentTimeMillis(): Long

    @Suppress("SpellCheckingInspection")
    fun getenv(name: String): String?

    /**
     * Adds a hook to be executed when the application is about to exit.
     * This includes both normal exit and termination signals (SIGTERM, SIGINT, etc.).
     * The hook will be called on a best-effort basis.
     *
     * Note: Like Java's Runtime.addShutdownHook(), hooks cannot be removed once added.
     *
     * @param hook The function to execute on exit
     */
    fun addExitHook(hook: () -> Unit)
}
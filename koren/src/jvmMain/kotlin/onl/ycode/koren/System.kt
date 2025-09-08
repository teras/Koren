package onl.ycode.koren


@Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")
actual object System {
    actual fun currentTimeMillis() = java.lang.System.currentTimeMillis()

    @Suppress("SpellCheckingInspection")
    actual fun getenv(name: String): String? = java.lang.System.getenv(name)

    actual fun addExitHook(hook: () -> Unit) {
        Runtime.getRuntime().addShutdownHook(java.lang.Thread {
            hook()
        })
    }
}
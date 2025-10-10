package onl.ycode.koren

import kotlin.random.Random

@Suppress("EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING")

expect object Files {
    fun addPermissions(file: String, vararg permissions: FilePermissions)
    fun removePermissions(file: String, vararg permissions: FilePermissions)
    fun setPermissions(file: String, vararg permissions: FilePermissions)
    fun getPermissions(file: String): Collection<FilePermissions>
    fun tempDir(prefix: String, suffix: String = ".tmp"): String
    fun createSymlink(target: String, linkPath: String)
    fun readSymlink(linkPath: String): String?
}

private const val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
internal fun randomName(capacity: Int): String =
    buildString(capacity) { repeat(capacity) { append(alphabet[Random.nextInt(alphabet.length)]) } }


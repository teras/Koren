@file:OptIn(ExperimentalForeignApi::class)

package onl.ycode.koren

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKString
import platform.windows.*

@Suppress(names = ["EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING"])
actual object Files {
    actual fun addPermissions(file: String, vararg permissions: FilePermissions) {
    }

    actual fun removePermissions(file: String, vararg permissions: FilePermissions) {
    }

    actual fun setPermissions(file: String, vararg permissions: FilePermissions) {
    }

    actual fun getPermissions(file: String): Collection<FilePermissions> = emptyList()

    actual fun tempDir(prefix: String, suffix: String): String = memScoped {
        val baseBuf = allocArray<WCHARVar>(MAX_PATH)
        if (GetTempPathW(
                MAX_PATH.toUInt(),
                baseBuf
            ) == 0u
        ) throw IllegalArgumentException("Failed to get temporary directory path")
        val base = baseBuf.toKString()

        repeat(128) { // retry loop
            val candidate = base + prefix + randomName(8)
            if (CreateDirectoryW(candidate, null) != 0)
                return candidate // success
            val err = GetLastError().toInt()
            if (err != ERROR_ALREADY_EXISTS) throw IllegalArgumentException("Failed to create temporary directory")
        }
        throw IllegalArgumentException("Too many collisions when creating temporary directory")
    }
}
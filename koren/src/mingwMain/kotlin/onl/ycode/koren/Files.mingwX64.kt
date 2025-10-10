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

    actual fun createSymlink(target: String, linkPath: String) {
        // Windows requires either admin privileges or Developer Mode for symlinks
        // Use SYMBOLIC_LINK_FLAG_ALLOW_UNPRIVILEGED_CREATE if available (Windows 10 build 14972+)
        val flags = SYMBOLIC_LINK_FLAG_ALLOW_UNPRIVILEGED_CREATE.toUInt()
        if (CreateSymbolicLinkW(linkPath, target, flags) == 0.toUByte()) {
            throw IllegalArgumentException("Failed to create symlink from $linkPath to $target (error: ${GetLastError()})")
        }
    }

    actual fun readSymlink(linkPath: String): String? = memScoped {
        val handle = CreateFileW(
            linkPath,
            0u, // No access required
            (FILE_SHARE_READ or FILE_SHARE_WRITE or FILE_SHARE_DELETE).toUInt(),
            null,
            OPEN_EXISTING.toUInt(),
            (FILE_FLAG_BACKUP_SEMANTICS or FILE_FLAG_OPEN_REPARSE_POINT).toUInt(),
            null
        )

        if (handle == INVALID_HANDLE_VALUE) return null

        try {
            val buffer = allocArray<WCHARVar>(MAX_PATH)
            val result = GetFinalPathNameByHandleW(handle, buffer, MAX_PATH.toUInt(), 0u)
            if (result == 0u || result > MAX_PATH.toUInt()) return null
            buffer.toKString()
        } finally {
            CloseHandle(handle)
        }
    }
}
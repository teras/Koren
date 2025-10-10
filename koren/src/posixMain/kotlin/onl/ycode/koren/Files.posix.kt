@file:OptIn(ExperimentalForeignApi::class)

package onl.ycode.koren

import kotlinx.cinterop.*
import platform.posix.*

@Suppress(names = ["EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING"])
actual object Files {
    private fun getPosixPermMask(path: String, followSymlink: Boolean = true): Int = memScoped {
        val st = alloc<stat>()
        val rc = if (followSymlink) stat(path, st.ptr) else lstat(path, st.ptr)
        if (rc != 0) throw IllegalArgumentException("Failed to get file permissions for $path")
        (st.st_mode.toInt() and 511) // rwx bits only, 511 is octal 777
    }

    private fun setPosixPermMask(path: String, mask: Int) {
        if (chmod(path, mask.convert()) != 0)
            throw IllegalArgumentException("Failed to set file permissions for $path")
    }

    actual fun addPermissions(file: String, vararg permissions: FilePermissions) {
        val orig = getPosixPermMask(file)
        val mask = permissions.filterIsInstance<PosixPermissions>()
            .map { it.numeric }.reduce { a, b -> a or b }
        setPosixPermMask(file, orig or mask)
    }

    actual fun removePermissions(file: String, vararg permissions: FilePermissions) {
        val orig = getPosixPermMask(file)
        val mask = permissions.filterIsInstance<PosixPermissions>()
            .map { it.numeric }.reduce { a, b -> a or b }
        setPosixPermMask(file, orig and mask.inv())
    }

    actual fun setPermissions(file: String, vararg permissions: FilePermissions) {
        val mask = permissions.filterIsInstance<PosixPermissions>()
            .map { it.numeric }.reduce { a, b -> a or b }
        setPosixPermMask(file, mask)
    }

    actual fun getPermissions(file: String): Collection<FilePermissions> {
        val mask = getPosixPermMask(file)
        return PosixPermissions.entries.filter { it.numeric and mask != 0 }
    }

    actual fun tempDir(prefix: String, suffix: String): String = memScoped {
        val base = System.getenv("TMPDIR") ?: "/tmp"
        repeat(128) {
            val path = "$base/$prefix${randomName(8)}$suffix"
            if (mkdir(path, 448U) == 0) return path // 448 is 0700
            if (errno != EEXIST) throw IllegalArgumentException("Failed to create temporary directory")
        }
        throw IllegalArgumentException("Too many collisions when creating temporary directory")
    }

    actual fun createSymlink(target: String, linkPath: String) {
        if (symlink(target, linkPath) != 0) {
            throw IllegalArgumentException("Failed to create symlink from $linkPath to $target: ${strerror(errno)?.toKString()}")
        }
    }

    actual fun readSymlink(linkPath: String): String? = memScoped {
        val buffer = allocArray<ByteVar>(PATH_MAX)
        val size = readlink(linkPath, buffer, PATH_MAX.convert())
        if (size < 0) {
            if (errno == EINVAL) return null // Not a symlink
            throw IllegalArgumentException("Failed to read symlink $linkPath: ${strerror(errno)?.toKString()}")
        }
        buffer[size.toInt()] = 0 // Null-terminate
        buffer.toKString()
    }
}
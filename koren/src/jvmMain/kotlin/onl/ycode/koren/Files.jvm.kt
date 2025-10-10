package onl.ycode.koren

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission as JdkPerm

@Suppress(names = ["EXPECT_ACTUAL_CLASSIFIERS_ARE_IN_BETA_WARNING"])
actual object Files {
    private fun PosixPermissions.toJdk(): JdkPerm = when (this) {
        PosixPermissions.OTHERS_EXECUTE -> JdkPerm.OTHERS_EXECUTE
        PosixPermissions.OTHERS_WRITE -> JdkPerm.OTHERS_WRITE
        PosixPermissions.OTHERS_READ -> JdkPerm.OTHERS_READ
        PosixPermissions.GROUP_EXECUTE -> JdkPerm.GROUP_EXECUTE
        PosixPermissions.GROUP_WRITE -> JdkPerm.GROUP_WRITE
        PosixPermissions.GROUP_READ -> JdkPerm.GROUP_READ
        PosixPermissions.OWNER_EXECUTE -> JdkPerm.OWNER_EXECUTE
        PosixPermissions.OWNER_WRITE -> JdkPerm.OWNER_WRITE
        PosixPermissions.OWNER_READ -> JdkPerm.OWNER_READ
    }

    private fun JdkPerm.toKorr(): PosixPermissions = when (this) {
        JdkPerm.OTHERS_EXECUTE -> PosixPermissions.OTHERS_EXECUTE
        JdkPerm.OTHERS_WRITE -> PosixPermissions.OTHERS_WRITE
        JdkPerm.OTHERS_READ -> PosixPermissions.OTHERS_READ
        JdkPerm.GROUP_EXECUTE -> PosixPermissions.GROUP_EXECUTE
        JdkPerm.GROUP_WRITE -> PosixPermissions.GROUP_WRITE
        JdkPerm.GROUP_READ -> PosixPermissions.GROUP_READ
        JdkPerm.OWNER_EXECUTE -> PosixPermissions.OWNER_EXECUTE
        JdkPerm.OWNER_WRITE -> PosixPermissions.OWNER_WRITE
        JdkPerm.OWNER_READ -> PosixPermissions.OWNER_READ
    }

    actual fun addPermissions(file: String, vararg permissions: FilePermissions) {
        val path = File(file).toPath()
        val perms = permissions.filterIsInstance<PosixPermissions>().map { it.toJdk() }
        val actual = java.nio.file.Files.getPosixFilePermissions(path).toMutableSet()
        actual.addAll(perms)
        Files.setPosixFilePermissions(path, actual)
    }

    actual fun removePermissions(file: String, vararg permissions: FilePermissions) {
        val path = File(file).toPath()
        val perms = permissions.filterIsInstance<PosixPermissions>().map { it.toJdk() }
        val actual = Files.getPosixFilePermissions(path).toMutableSet()
        actual.removeAll(perms)
        Files.setPosixFilePermissions(path, actual)
    }

    actual fun setPermissions(file: String, vararg permissions: FilePermissions) {
        val path = File(file).toPath()
        val perms = permissions.filterIsInstance<PosixPermissions>().mapTo(HashSet()) { it.toJdk() }
        Files.setPosixFilePermissions(path, perms)
    }

    actual fun getPermissions(file: String): Collection<FilePermissions> =
        Files.getPosixFilePermissions(File(file).toPath()).map { it.toKorr() }

    actual fun tempDir(prefix: String, suffix: String): String {
        repeat(128) {
            val file = File.createTempFile(prefix, suffix)
            file.delete()
            if (file.mkdir()) return file.absolutePath
        }
        throw IllegalArgumentException("Too many collisions when creating temporary directory")
    }

    actual fun createSymlink(target: String, linkPath: String) {
        java.nio.file.Files.createSymbolicLink(
            File(linkPath).toPath(),
            File(target).toPath()
        )
    }

    actual fun readSymlink(linkPath: String): String? {
        val path = File(linkPath).toPath()
        return if (java.nio.file.Files.isSymbolicLink(path)) {
            java.nio.file.Files.readSymbolicLink(path).toString()
        } else {
            null
        }
    }
}
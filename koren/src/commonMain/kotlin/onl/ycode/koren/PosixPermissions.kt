package onl.ycode.koren

enum class PosixPermissions(internal val numeric: Int) : FilePermissions {
    OTHERS_EXECUTE(1),
    OTHERS_WRITE(2),
    OTHERS_READ(4),
    GROUP_EXECUTE(8),
    GROUP_WRITE(16),
    GROUP_READ(32),
    OWNER_EXECUTE(64),
    OWNER_WRITE(128),
    OWNER_READ(256)
}
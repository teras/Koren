package onl.ycode.koren

enum class CommandState {
    NEW,
    STARTING,
    RUNNING,
    TERMINATING_SOFT,
    TERMINATING_HARD,
    EXITING,   // process exited; draining readers
    EXITED,    // fully done (readers joined)
    FAILED
}
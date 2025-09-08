package onl.ycode.koren

import kotlin.concurrent.Volatile

abstract class BaseCommand(vararg args: String) {
    // --- config (pre-exec) ---
    protected val argv = args.toList()
    protected val onOut: MutableCollection<(ByteArray) -> Unit> = mutableListOf()
    protected val onErr: MutableCollection<(ByteArray) -> Unit> = mutableListOf()
    protected val onExit: MutableCollection<(Int?) -> Unit> = mutableListOf()

    protected var workDir: String? = null
    protected var envMap: Map<String, String>? = null
    protected var inheritEnv: Boolean = true

    // --- runtime ---
    @Volatile
    var state: CommandState = CommandState.NEW
        protected set

    @Volatile
    var exitCode: Int? = null
        protected set

    @Volatile
    var pid: Long = -1
        protected set

    var debug = false

    @Volatile
    protected var startError: String? = null

    protected var tOut: Thread? = null
    protected var tErr: Thread? = null

    fun workingDir(path: String) = apply { workDir = path }

    fun env(vars: Map<String, String>, inheritParent: Boolean) = apply {
        envMap = vars;
        inheritEnv = inheritParent
    }

    fun addOutListener(handler: (ByteArray) -> Unit) = apply { onOut.add(handler) }
    fun addErrorListener(handler: (ByteArray) -> Unit) = apply { onErr.add(handler) }
    fun addExitListener(handler: (Int?) -> Unit) = apply { onExit.add(handler) }

    override fun toString() = "${workDir?.let { "cd $workDir; " } ?: ""}${argv.joinToString(" ")}"
}
import cli.*
import config.*
import layer.*
import pattern.*
import util.*
import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.core.subcommands
import kotlinx.cinterop.ExperimentalForeignApi

class GitLayers : CliktCommand(name = "git-layers") {
    override fun help(context: Context) = "Manage gitignored files as separate git repositories (layers)"
    override fun run() = Unit
}

fun main(args: Array<String>) {
    if (args.isEmpty()) {
        GitLayers().main(arrayOf("--help"))
        return
    }

    // Route --help/-h through clikt
    if (args.first() in listOf("--help", "-h")) {
        GitLayers()
            .subcommands(ConfigCommand().subcommands(ConfigValidateCommand()))
            .main(args)
        return
    }

    // Route "config" subcommand through clikt
    if (args.first() == "config") {
        val root = GitLayers()
            .subcommands(ConfigCommand().subcommands(ConfigValidateCommand()))
        root.main(args)
        return
    }

    // Everything else is layer-command routing: git-layers <layer> <command> [args...]
    if (args.size < 2) {
        printErr("Usage: git-layers <layer-name> <save|reset|git> [args...]")
        printErr("       git-layers config validate")
        kotlin.system.exitProcess(1)
    }

    val layerName = args[0]
    val command = args[1]
    val remainingArgs = args.drop(2).toTypedArray()

    // Load config
    val cwd = getCurrentDirectory()
    val repoRoot = findGitRoot(cwd)
    if (repoRoot == null) {
        printErr("Error: Not in a git repository")
        kotlin.system.exitProcess(1)
    }

    val configPath = findConfigFile(cwd) ?: findConfigFileFromGitRoot(cwd)
    if (configPath == null) {
        printErr("Error: No .git-layers.json found")
        kotlin.system.exitProcess(1)
    }

    val configResult = loadConfig(configPath)
    if (configResult.isFailure) {
        printErr("Error: ${configResult.exceptionOrNull()?.message}")
        kotlin.system.exitProcess(1)
    }

    val config = configResult.getOrThrow()
    val layer = config.layers.find { it.name == layerName }
    if (layer == null) {
        printErr("Error: Unknown layer '$layerName'. Available layers: ${config.layers.map { it.name }.joinToString(", ")}")
        kotlin.system.exitProcess(1)
    }

    // Validate no overlaps
    val overlaps = detectOverlaps(repoRoot, config.layers)
    if (overlaps.isNotEmpty()) {
        printErr("Error: Overlapping file patterns detected:")
        for (overlap in overlaps) {
            printErr("  Layers '${overlap.layerA}' and '${overlap.layerB}' both match: ${overlap.overlappingFiles.take(3).joinToString(", ")}")
        }
        kotlin.system.exitProcess(1)
    }

    when (command) {
        "save" -> SaveCommand(layerName, repoRoot, config).main(remainingArgs)
        "reset" -> ResetCommand(layerName, repoRoot, config).main(remainingArgs)
        "git" -> {
            if (remainingArgs.isEmpty()) {
                printErr("Usage: git-layers <layer-name> git <git-command> [args...]")
                kotlin.system.exitProcess(1)
            }
            val gitCommand = remainingArgs[0]
            val gitArgs = remainingArgs.drop(1).toTypedArray()
            gitProxy(layerName, repoRoot, config, gitCommand, gitArgs)
        }
        else -> {
            printErr("Error: Unknown command '$command'. Available commands: save, reset, git")
            kotlin.system.exitProcess(1)
        }
    }
}

private fun gitProxy(
    layerName: String,
    repoRoot: String,
    config: GitLayersConfig,
    gitCommand: String,
    gitArgs: Array<String>
) {
    val layer = config.layers.first { it.name == layerName }
    val repoName = deriveRepoName(repoRoot)
    val backingRepoPath = ensureBackingRepo(repoName, layer)

    // Pre-command sync: copy layer files to backing repo
    cleanLayerFilesInDir(backingRepoPath, layer)
    copyToBackingRepo(repoRoot, backingRepoPath, layer)

    // Execute git command in backing repo
    val fullArgs = listOf("git", gitCommand) + gitArgs.toList()
    val exitCode = runCommandPassthrough(fullArgs, workingDir = backingRepoPath)

    // Post-command sync for tree-modifying commands
    val treeModifyingCommands = setOf("checkout", "reset", "pull", "merge", "rebase", "stash", "switch", "restore")
    if (gitCommand in treeModifyingCommands) {
        cleanLayerFilesInDir(repoRoot, layer)
        copyFromBackingRepo(repoRoot, backingRepoPath, layer)
    }

    kotlin.system.exitProcess(exitCode)
}

@OptIn(ExperimentalForeignApi::class)
private fun printErr(msg: String) {
    val stderr = platform.posix.fdopen(2, "w")
    if (stderr != null) {
        platform.posix.fprintf(stderr, "%s\n", msg)
        platform.posix.fflush(stderr)
    }
}

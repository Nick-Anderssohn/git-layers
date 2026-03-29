package cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.ProgramResult
import config.*
import layer.*
import util.*
import kotlinx.cinterop.*
import platform.posix.*

class SaveCommand(
    private val layerName: String,
    private val repoRoot: String,
    private val config: GitLayersConfig
) : CliktCommand(name = "save") {

    override fun help(context: Context) = "Save layer files to the backing repository"

    override fun run() {
        val layer = config.layers.find { it.name == layerName }
        if (layer == null) {
            echo("Error: Unknown layer '$layerName'", err = true)
            throw ProgramResult(1)
        }

        val repoName = deriveRepoName(repoRoot)
        val backingRepoPath = ensureBackingRepo(repoName, layer)

        // Ensure remote origin is set
        val currentUrl = getGitRemoteOriginUrl(backingRepoPath)
        if (currentUrl == null || currentUrl.isBlank()) {
            runCommand(
                "git", "remote", "add", "origin", layer.backingRepository,
                workingDir = backingRepoPath
            )
        }

        // Clean backing repo working tree (except .git)
        cleanLayerFilesInDir(backingRepoPath, layer)

        // Copy files from main repo to backing repo
        copyToBackingRepo(repoRoot, backingRepoPath, layer)

        // Stage all changes
        runCommand("git", "add", "-A", workingDir = backingRepoPath)

        // Check if there are changes to commit
        val statusResult = runCommand("git", "status", "--porcelain", workingDir = backingRepoPath)
        if (statusResult.stdout.trim().isEmpty()) {
            echo("No changes to save for layer '${layer.name}'")
            return
        }

        // Commit with auto-generated message
        val timestamp = getCurrentTimestamp()
        val message = "git-layers: save layer '${layer.name}' at $timestamp"
        val commitResult = runCommand("git", "commit", "-m", message, workingDir = backingRepoPath)

        if (commitResult.exitCode != 0) {
            echo("Error committing changes: ${commitResult.stderr}", err = true)
            throw ProgramResult(1)
        }

        echo("Saved layer '${layer.name}' to backing repository")
    }
}

@OptIn(ExperimentalForeignApi::class)
fun getCurrentTimestamp(): String {
    memScoped {
        val timeVal = alloc<platform.posix.time_tVar>()
        time(timeVal.ptr)
        val tm = alloc<platform.posix.tm>()
        gmtime_r(timeVal.ptr, tm.ptr)
        val buffer = allocArray<ByteVar>(64)
        strftime(buffer, 64u, "%Y-%m-%dT%H:%M:%S", tm.ptr)
        return buffer.toKString()
    }
}

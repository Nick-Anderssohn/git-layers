package cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import config.*
import layer.*
import pattern.GitignorePattern
import pattern.resolveMatchedFiles
import util.*

class ResetCommand(
    private val layerName: String,
    private val repoRoot: String,
    private val config: GitLayersConfig
) : CliktCommand(name = "reset") {

    override fun help(context: Context) = "Reset layer files from the backing repository"

    private val force by option("--force", "-f", help = "Skip confirmation prompt").flag()

    override fun run() {
        val layer = config.layers.find { it.name == layerName }
        if (layer == null) {
            echo("Error: Unknown layer '$layerName'", err = true)
            throw ProgramResult(1)
        }

        val repoName = deriveRepoName(repoRoot)
        val backingRepoPath = ensureBackingRepo(repoName, layer)

        // If backing repo is empty, try pulling from remote
        val patterns = layer.files.map { GitignorePattern(it) }
        var backingFiles = resolveMatchedFiles(backingRepoPath, patterns)
        if (backingFiles.isEmpty()) {
            val remoteUrl = getGitRemoteOriginUrl(backingRepoPath)
            if (remoteUrl != null && remoteUrl.isNotBlank()) {
                echo("Backing repository is empty, pulling from remote...")
                val pullResult = runCommand("git", "pull", "origin", workingDir = backingRepoPath)
                if (pullResult.exitCode != 0) {
                    echo("Error: Could not pull from remote: ${pullResult.stderr.trim()}", err = true)
                    throw ProgramResult(1)
                }
                backingFiles = resolveMatchedFiles(backingRepoPath, patterns)
            }
        }

        if (backingFiles.isEmpty()) {
            echo("Backing repository for layer '${layer.name}' is empty. Nothing to reset.")
            return
        }

        // Confirm unless --force
        if (!force) {
            echo("Warning: This will overwrite local files for layer '${layer.name}'.")
            echo("  ${backingFiles.size} file(s) will be copied from the backing repository.")
            echo("  Any local changes to these files will be lost.")
            print("Continue? [y/N] ")
            val response = readlnOrNull()
            if (response?.trim()?.lowercase() != "y") {
                echo("Aborted.")
                return
            }
        }

        // Clean main repo layer files
        cleanLayerFilesInDir(repoRoot, layer)

        // Copy from backing repo to main repo
        copyFromBackingRepo(repoRoot, backingRepoPath, layer)

        echo("Reset layer '${layer.name}' from backing repository (${backingFiles.size} files)")
    }
}

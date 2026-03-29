package cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.ProgramResult
import config.*
import layer.*
import pattern.*
import util.*

class ConfigApplyCommand : CliktCommand(name = "apply") {
    override fun help(context: Context) = "Validate config and ensure backing repos have their upstream set"

    override fun run() {
        val cwd = getCurrentDirectory()
        val repoRoot = findGitRoot(cwd)
        if (repoRoot == null) {
            echo("Error: Not in a git repository", err = true)
            throw ProgramResult(1)
        }

        val configPath = findConfigFile(cwd) ?: findConfigFileFromGitRoot(cwd)
        if (configPath == null) {
            echo("Error: No .git-layers.json found", err = true)
            throw ProgramResult(1)
        }

        val configResult = loadConfig(configPath)
        if (configResult.isFailure) {
            echo("Error: ${configResult.exceptionOrNull()?.message}", err = true)
            throw ProgramResult(1)
        }

        val config = configResult.getOrThrow()

        // Validate
        val overlapErrors = detectOverlaps(repoRoot, config.layers)
            .map { overlap ->
                "Overlapping files between layers '${overlap.layerA}' and '${overlap.layerB}': " +
                    "patterns [${overlap.patternA}] and [${overlap.patternB}] both match: " +
                    overlap.overlappingFiles.take(5).joinToString(", ")
            }

        val allErrors = validateConfig(config, repoRoot) + overlapErrors

        if (allErrors.isNotEmpty()) {
            echo("Configuration errors found in $configPath:", err = true)
            allErrors.forEach { echo("  - $it", err = true) }
            throw ProgramResult(1)
        }

        echo("Configuration is valid ($configPath)")

        // Ensure backing repos exist and have upstream set
        val repoName = deriveRepoName(repoRoot)

        config.layers.forEach { layer ->
            val backingRepoPath = ensureBackingRepo(repoName, layer)
            val currentUrl = getGitRemoteOriginUrl(backingRepoPath)

            if (currentUrl == null || currentUrl.isBlank()) {
                runCommand(
                    "git", "remote", "add", "origin", layer.backingRepository,
                    workingDir = backingRepoPath
                )
                echo("Layer '${layer.name}': set upstream to ${layer.backingRepository}")
            } else if (currentUrl != layer.backingRepository) {
                runCommand(
                    "git", "remote", "set-url", "origin", layer.backingRepository,
                    workingDir = backingRepoPath
                )
                echo("Layer '${layer.name}': updated upstream to ${layer.backingRepository}")
            } else {
                echo("Layer '${layer.name}': upstream already set")
            }
        }
    }
}

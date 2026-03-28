package cli

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.ProgramResult
import config.*
import util.*

class ConfigCommand : CliktCommand(name = "config") {
    override fun help(context: Context) = "Configuration management commands"
    override fun run() = Unit
}

class ConfigValidateCommand : CliktCommand(name = "validate") {
    override fun help(context: Context) = "Validate the .git-layers.json configuration file"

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
        val allErrors = validateConfig(config, repoRoot).toMutableList()

        val overlaps = pattern.detectOverlaps(repoRoot, config.layers)
        for (overlap in overlaps) {
            allErrors.add(
                "Overlapping files between layers '${overlap.layerA}' and '${overlap.layerB}': " +
                    "patterns [${overlap.patternA}] and [${overlap.patternB}] both match: " +
                    overlap.overlappingFiles.take(5).joinToString(", ")
            )
        }

        if (allErrors.isEmpty()) {
            echo("Configuration is valid ($configPath)")
        } else {
            echo("Configuration errors found in $configPath:", err = true)
            for (error in allErrors) {
                echo("  - $error", err = true)
            }
            throw ProgramResult(1)
        }
    }
}

package config

import util.fileExists
import util.dirExists
import util.readFileText
import kotlinx.cinterop.*

private const val CONFIG_FILE_NAME = ".git-layers.json"

fun findConfigFile(startDir: String): String? {
    var dir = realpath(startDir) ?: startDir
    while (true) {
        val configPath = "$dir/$CONFIG_FILE_NAME"
        if (fileExists(configPath)) return configPath
        // Stop at git root or filesystem root
        if (fileExists("$dir/.git") || dirExists("$dir/.git")) return null
        val parent = dir.substringBeforeLast('/')
        if (parent == dir || parent.isEmpty()) return null
        dir = parent
    }
}

fun findConfigFileFromGitRoot(startDir: String): String? {
    var dir = realpath(startDir) ?: startDir
    // First find the git root
    while (true) {
        if (dirExists("$dir/.git") || fileExists("$dir/.git")) {
            val configPath = "$dir/$CONFIG_FILE_NAME"
            return if (fileExists(configPath)) configPath else null
        }
        val parent = dir.substringBeforeLast('/')
        if (parent == dir || parent.isEmpty()) return null
        dir = parent
    }
}

fun loadConfig(path: String): Result<GitLayersConfig> {
    val content = readFileText(path)
        ?: return Result.failure(Exception("Could not read config file: $path"))
    return try {
        val config = jsonParser.decodeFromString<GitLayersConfig>(content)
        Result.success(config)
    } catch (e: Exception) {
        Result.failure(Exception("Failed to parse $path: ${e.message}"))
    }
}

fun validateConfig(config: GitLayersConfig, repoRoot: String): List<String> {
    if (config.layers.isEmpty()) {
        return listOf("Configuration has no layers defined")
    }

    val fieldErrors = config.layers
        .asSequence()
        .withIndex()
        .flatMap { (index, layer) ->
            listOfNotNull(
                "Layer at index $index has an empty name"
                    .takeIf { layer.name.isBlank() },
                "Layer '${layer.name}' has an empty backingRepository"
                    .takeIf { layer.backingRepository.isBlank() },
                "Layer '${layer.name}' has no file patterns defined"
                    .takeIf { layer.files.isEmpty() },
            )
        }

    val duplicateErrors = config.layers
        .map { it.name }
        .groupBy { it }
        .filter { it.value.size > 1 }
        .keys
        .map { "Duplicate layer name: '$it'" }

    val gitignorePatterns = readGitignorePatterns("$repoRoot/.gitignore")
    val gitignoreErrors = config.layers
        .asSequence()
        .flatMap { layer ->
            layer.files
                .filterNot { isPatternInGitignore(it, gitignorePatterns) }
                .map { "Layer '${layer.name}': pattern '$it' is not listed in .gitignore" }
        }

    return (fieldErrors + duplicateErrors + gitignoreErrors).toList()
}

private fun readGitignorePatterns(path: String): Set<String> {
    val content = readFileText(path) ?: return emptySet()
    return content.lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith('#') }
        .toSet()
}

private fun isPatternInGitignore(pattern: String, gitignorePatterns: Set<String>): Boolean {
    // Check exact match or with/without leading slash/trailing slash variants
    val variants = setOf(
        pattern,
        "/$pattern",
        "$pattern/",
        "/$pattern/",
        pattern.trimStart('/'),
        pattern.trimEnd('/'),
        pattern.trim('/')
    )
    return variants.any { it in gitignorePatterns }
}

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
private fun realpath(path: String): String? {
    val resolved = platform.posix.realpath(path, null) ?: return null
    val result = resolved.toKString()
    platform.posix.free(resolved)
    return result
}

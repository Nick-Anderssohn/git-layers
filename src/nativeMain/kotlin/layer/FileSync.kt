package layer

import config.LayerConfig
import pattern.GitignorePattern
import pattern.resolveMatchedFiles
import util.*
import kotlinx.cinterop.*

fun copyToBackingRepo(repoRoot: String, backingRepoPath: String, layer: LayerConfig) {
    layer.files
        .map { GitignorePattern(it) }
        .let { resolveMatchedFiles(repoRoot, it) }
        .forEach { copyFile("$repoRoot/$it", "$backingRepoPath/$it") }
}

fun copyFromBackingRepo(repoRoot: String, backingRepoPath: String, layer: LayerConfig) {
    layer.files
        .map { GitignorePattern(it) }
        .let { resolveMatchedFiles(backingRepoPath, it) }
        .forEach { copyFile("$backingRepoPath/$it", "$repoRoot/$it") }
}

fun cleanLayerFilesInDir(dir: String, layer: LayerConfig) {
    val patterns = layer.files.map { GitignorePattern(it) }

    resolveMatchedFiles(dir, patterns)
        .forEach { platform.posix.remove("$dir/$it") }

    // Clean up empty directories
    patterns
        .map { "$dir/${it.raw.trim().trimEnd('/')}" }
        .filter { dirExists(it) }
        .forEach { removeEmptyDirsRecursive(it) }
}

@OptIn(ExperimentalForeignApi::class)
private fun removeEmptyDirsRecursive(path: String) {
    if (!dirExists(path)) return
    val dp = platform.posix.opendir(path) ?: return
    try {
        val entries = mutableListOf<String>()
        while (true) {
            val entry = platform.posix.readdir(dp) ?: break
            val name = entry.pointed.d_name.toKString()
            if (name == "." || name == "..") continue
            entries.add(name)
        }
        for (name in entries) {
            val fullPath = "$path/$name"
            if (dirExists(fullPath)) {
                removeEmptyDirsRecursive(fullPath)
            }
        }
    } finally {
        platform.posix.closedir(dp)
    }
    platform.posix.rmdir(path)
}

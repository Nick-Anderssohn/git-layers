package layer

import config.LayerConfig
import pattern.GitignorePattern
import pattern.resolveMatchedFiles
import util.*
import kotlinx.cinterop.*

fun copyToBackingRepo(repoRoot: String, backingRepoPath: String, layer: LayerConfig) {
    val patterns = layer.files.map { GitignorePattern(it) }
    val matchedFiles = resolveMatchedFiles(repoRoot, patterns)

    for (file in matchedFiles) {
        val src = "$repoRoot/$file"
        val dst = "$backingRepoPath/$file"
        copyFile(src, dst)
    }
}

fun copyFromBackingRepo(repoRoot: String, backingRepoPath: String, layer: LayerConfig) {
    val patterns = layer.files.map { GitignorePattern(it) }
    val backingFiles = resolveMatchedFiles(backingRepoPath, patterns)

    for (file in backingFiles) {
        val src = "$backingRepoPath/$file"
        val dst = "$repoRoot/$file"
        copyFile(src, dst)
    }
}

fun cleanLayerFilesInDir(dir: String, layer: LayerConfig) {
    val patterns = layer.files.map { GitignorePattern(it) }
    val matchedFiles = resolveMatchedFiles(dir, patterns)

    for (file in matchedFiles) {
        val path = "$dir/$file"
        platform.posix.remove(path)
    }

    // Clean up empty directories
    for (pattern in patterns) {
        val raw = pattern.raw.trim().trimEnd('/')
        val dirPath = "$dir/$raw"
        if (dirExists(dirPath)) {
            removeEmptyDirsRecursive(dirPath)
        }
    }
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

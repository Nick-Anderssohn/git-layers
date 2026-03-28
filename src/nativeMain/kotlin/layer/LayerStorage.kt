package layer

import config.LayerConfig
import util.*
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString

@OptIn(ExperimentalForeignApi::class)
fun getStorageBase(): String {
    val home = platform.posix.getenv("HOME")?.toKString() ?: error("HOME not set")
    return "$home/.git-layers/repositories"
}

fun getLayerRepoPath(repoName: String, layerName: String): String {
    return "${getStorageBase()}/$repoName/$layerName/repository"
}

fun ensureBackingRepo(repoName: String, layer: LayerConfig): String {
    val repoPath = getLayerRepoPath(repoName, layer.name)

    if (dirExists("$repoPath/.git")) {
        return repoPath
    }

    mkdirs(repoPath)

    val cloneResult = runCommand("git", "clone", layer.backingRepository, repoPath)

    if (cloneResult.exitCode == 0) {
        return repoPath
    }

    // Clone failed - init empty repo and set remote
    runCommand("git", "init", workingDir = repoPath)
    runCommand("git", "remote", "add", "origin", layer.backingRepository, workingDir = repoPath)

    return repoPath
}

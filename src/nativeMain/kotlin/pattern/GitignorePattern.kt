package pattern

import util.listFilesRecursive
import util.dirExists

/**
 * Matches files using gitignore-style patterns.
 */
class GitignorePattern(val raw: String) {
    private val regex: Regex
    private val matchesDirectory: Boolean

    init {
        var p = raw.trim()
        matchesDirectory = p.endsWith("/")
        if (matchesDirectory) p = p.dropLast(1)

        val rooted = p.startsWith("/")
        if (rooted) p = p.drop(1)

        val regexStr = buildString {
            if (rooted) {
                append("^")
            } else {
                append("(^|/)")
            }
            var i = 0
            while (i < p.length) {
                when {
                    p[i] == '*' && i + 1 < p.length && p[i + 1] == '*' -> {
                        if (i + 2 < p.length && p[i + 2] == '/') {
                            append("(.*/)?")
                            i += 3
                        } else {
                            append(".*")
                            i += 2
                        }
                    }
                    p[i] == '*' -> {
                        append("[^/]*")
                        i++
                    }
                    p[i] == '?' -> {
                        append("[^/]")
                        i++
                    }
                    p[i] == '.' -> {
                        append("\\.")
                        i++
                    }
                    else -> {
                        append(p[i])
                        i++
                    }
                }
            }
            // A simple name like ".planning" should match the directory and everything under it
            if (!p.contains('/') && !p.contains('*') && !p.contains('?')) {
                append("(/.*)?")
            }
            append("$")
        }
        regex = Regex(regexStr)
    }

    fun matches(relativePath: String): Boolean {
        val path = relativePath.trimStart('/')
        return regex.containsMatchIn("/$path") || regex.containsMatchIn(path)
    }
}

fun resolveMatchedFiles(repoRoot: String, patterns: List<GitignorePattern>): List<String> {
    val allFiles = listFilesRecursive(repoRoot)
    return allFiles.filter { file ->
        patterns.any { it.matches(file) }
    }
}

data class OverlapResult(
    val layerA: String,
    val layerB: String,
    val patternA: String,
    val patternB: String,
    val overlappingFiles: List<String>
)

fun detectOverlaps(
    repoRoot: String,
    layers: List<config.LayerConfig>
): List<OverlapResult> {
    val overlaps = mutableListOf<OverlapResult>()

    val layerFiles = layers.map { layer ->
        val patterns = layer.files.map { GitignorePattern(it) }
        layer to resolveMatchedFiles(repoRoot, patterns).toSet()
    }

    for (i in layerFiles.indices) {
        for (j in i + 1 until layerFiles.size) {
            val (layerA, filesA) = layerFiles[i]
            val (layerB, filesB) = layerFiles[j]
            val common = filesA.intersect(filesB)
            if (common.isNotEmpty()) {
                overlaps.add(
                    OverlapResult(
                        layerA = layerA.name,
                        layerB = layerB.name,
                        patternA = layerA.files.joinToString(", "),
                        patternB = layerB.files.joinToString(", "),
                        overlappingFiles = common.toList().sorted()
                    )
                )
            }
        }
    }

    return overlaps
}

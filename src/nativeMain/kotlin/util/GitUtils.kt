package util

import platform.posix.*
import kotlinx.cinterop.*

data class ProcessResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String
)

@OptIn(ExperimentalForeignApi::class)
fun runCommand(vararg args: String, workingDir: String? = null): ProcessResult {
    return runCommand(args.toList(), workingDir)
}

@OptIn(ExperimentalForeignApi::class)
fun runCommand(args: List<String>, workingDir: String? = null): ProcessResult {
    val cmd = args.joinToString(" ") { arg ->
        if (arg.any { it.isWhitespace() || it == '\'' || it == '"' || it == '\\' }) {
            "'" + arg.replace("'", "'\\''") + "'"
        } else {
            arg
        }
    }

    val fullCmd = if (workingDir != null) {
        "cd '${workingDir.replace("'", "'\\''")}' && $cmd"
    } else {
        cmd
    }

    // Use temporary files for stdout and stderr
    val stdoutFile = "/tmp/git-layers-stdout-${getpid()}"
    val stderrFile = "/tmp/git-layers-stderr-${getpid()}"

    val shellCmd = "$fullCmd >$stdoutFile 2>$stderrFile"
    val exitCode = system(shellCmd)
    val actualExit = if (exitCode >= 0) (exitCode shr 8) and 0xFF else exitCode

    val stdout = readFileText(stdoutFile) ?: ""
    val stderr = readFileText(stderrFile) ?: ""

    remove(stdoutFile)
    remove(stderrFile)

    return ProcessResult(actualExit, stdout, stderr)
}

fun runCommandPassthrough(args: List<String>, workingDir: String? = null): Int {
    val cmd = args.joinToString(" ") { arg ->
        if (arg.any { it.isWhitespace() || it == '\'' || it == '"' || it == '\\' }) {
            "'" + arg.replace("'", "'\\''") + "'"
        } else {
            arg
        }
    }

    val fullCmd = if (workingDir != null) {
        "cd '${workingDir.replace("'", "'\\''")}' && $cmd"
    } else {
        cmd
    }

    val exitCode = system(fullCmd)
    return if (exitCode >= 0) (exitCode shr 8) and 0xFF else exitCode
}

fun getGitRemoteOriginUrl(repoRoot: String): String? {
    val result = runCommand("git", "remote", "get-url", "origin", workingDir = repoRoot)
    return if (result.exitCode == 0) result.stdout.trim() else null
}

fun deriveRepoName(repoRoot: String): String {
    val remoteUrl = getGitRemoteOriginUrl(repoRoot)
    if (remoteUrl != null) {
        // Extract repo name from URL like git@github.com:user/repo.git or https://github.com/user/repo.git
        val name = remoteUrl
            .trimEnd('/')
            .removeSuffix(".git")
            .substringAfterLast('/')
            .substringAfterLast(':')
        if (name.isNotBlank()) return name
    }
    // Fallback to directory name
    return repoRoot.trimEnd('/').substringAfterLast('/')
}

fun findGitRoot(startDir: String): String? {
    val result = runCommand("git", "rev-parse", "--show-toplevel", workingDir = startDir)
    return if (result.exitCode == 0) result.stdout.trim() else null
}

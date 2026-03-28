package util

import platform.posix.*
import kotlinx.cinterop.*

@OptIn(ExperimentalForeignApi::class)
fun fileExists(path: String): Boolean {
    memScoped {
        val stat = alloc<stat>()
        return stat(path, stat.ptr) == 0 && (stat.st_mode.toInt() and S_IFMT) == S_IFREG
    }
}

@OptIn(ExperimentalForeignApi::class)
fun dirExists(path: String): Boolean {
    memScoped {
        val stat = alloc<stat>()
        return stat(path, stat.ptr) == 0 && (stat.st_mode.toInt() and S_IFMT) == S_IFDIR
    }
}

@OptIn(ExperimentalForeignApi::class)
fun readFileText(path: String): String? {
    val file = fopen(path, "r") ?: return null
    try {
        val chunks = mutableListOf<String>()
        val buffer = ByteArray(4096)
        buffer.usePinned { pinned ->
            while (true) {
                val bytesRead = fread(pinned.addressOf(0), 1u, buffer.size.toULong(), file)
                if (bytesRead == 0uL) break
                chunks.add(pinned.get().decodeToString(0, bytesRead.toInt()))
            }
        }
        return chunks.joinToString("")
    } finally {
        fclose(file)
    }
}

@OptIn(ExperimentalForeignApi::class)
fun writeFileText(path: String, content: String): Boolean {
    val file = fopen(path, "w") ?: return false
    try {
        val bytes = content.encodeToByteArray()
        bytes.usePinned { pinned ->
            fwrite(pinned.addressOf(0), 1u, bytes.size.toULong(), file)
        }
        return true
    } finally {
        fclose(file)
    }
}

@OptIn(ExperimentalForeignApi::class)
fun getCurrentDirectory(): String {
    memScoped {
        val buffer = allocArray<ByteVar>(4096)
        getcwd(buffer, 4096u)
        return buffer.toKString()
    }
}

@OptIn(ExperimentalForeignApi::class)
fun mkdirs(path: String): Boolean {
    val parts = path.split("/").filter { it.isNotEmpty() }
    var current = if (path.startsWith("/")) "/" else ""
    for (part in parts) {
        current = if (current.endsWith("/")) "$current$part" else "$current/$part"
        if (!dirExists(current)) {
            if (mkdir(current, 0b111111101u) != 0 && !dirExists(current)) {
                return false
            }
        }
    }
    return true
}

@OptIn(ExperimentalForeignApi::class)
fun listFilesRecursive(dir: String): List<String> {
    val results = mutableListOf<String>()
    listFilesRecursiveImpl(dir, dir, results)
    return results
}

@OptIn(ExperimentalForeignApi::class)
private fun listFilesRecursiveImpl(baseDir: String, currentDir: String, results: MutableList<String>) {
    val dp = opendir(currentDir) ?: return
    try {
        while (true) {
            val entry = readdir(dp) ?: break
            val name = entry.pointed.d_name.toKString()
            if (name == "." || name == "..") continue
            val fullPath = "$currentDir/$name"
            if (dirExists(fullPath)) {
                if (name != ".git") {
                    listFilesRecursiveImpl(baseDir, fullPath, results)
                }
            } else {
                // Return relative path from baseDir
                val relative = fullPath.removePrefix(baseDir).trimStart('/')
                results.add(relative)
            }
        }
    } finally {
        closedir(dp)
    }
}

@OptIn(ExperimentalForeignApi::class)
fun deleteRecursive(path: String): Boolean {
    if (fileExists(path)) {
        return remove(path) == 0
    }
    if (!dirExists(path)) return true

    val dp = opendir(path) ?: return false
    try {
        while (true) {
            val entry = readdir(dp) ?: break
            val name = entry.pointed.d_name.toKString()
            if (name == "." || name == "..") continue
            val fullPath = "$path/$name"
            if (dirExists(fullPath)) {
                deleteRecursive(fullPath)
            } else {
                remove(fullPath)
            }
        }
    } finally {
        closedir(dp)
    }
    return rmdir(path) == 0
}

@OptIn(ExperimentalForeignApi::class)
fun copyFile(src: String, dst: String): Boolean {
    // Ensure parent directory exists
    val parentDir = dst.substringBeforeLast('/')
    if (parentDir != dst) mkdirs(parentDir)

    val srcFile = fopen(src, "rb") ?: return false
    val dstFile = fopen(dst, "wb")
    if (dstFile == null) {
        fclose(srcFile)
        return false
    }
    try {
        val buffer = ByteArray(8192)
        buffer.usePinned { pinned ->
            while (true) {
                val bytesRead = fread(pinned.addressOf(0), 1u, buffer.size.toULong(), srcFile)
                if (bytesRead == 0uL) break
                fwrite(pinned.addressOf(0), 1u, bytesRead, dstFile)
            }
        }
        return true
    } finally {
        fclose(srcFile)
        fclose(dstFile)
    }
}

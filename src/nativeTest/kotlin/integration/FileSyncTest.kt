package integration

import config.LayerConfig
import layer.*
import pattern.GitignorePattern
import pattern.resolveMatchedFiles
import util.*
import kotlin.test.*

class FileSyncTest {

    private lateinit var mainRepo: String
    private lateinit var backingRepo: String

    @BeforeTest
    fun setup() {
        mainRepo = createTempTestDir("main")
        backingRepo = createTempTestDir("backing")

        // Init git in backing repo
        runCommand("git", "init", workingDir = backingRepo)
        runCommand("git", "config", "user.email", "test@test.com", workingDir = backingRepo)
        runCommand("git", "config", "user.name", "Test", workingDir = backingRepo)
    }

    @AfterTest
    fun teardown() {
        deleteRecursive(mainRepo)
        deleteRecursive(backingRepo)
    }

    @Test
    fun copyToBackingCopiesMatchedFiles() {
        // Create files in main repo
        mkdirs("$mainRepo/.planning")
        writeFileText("$mainRepo/.planning/notes.md", "hello")
        writeFileText("$mainRepo/.planning/todo.txt", "tasks")
        mkdirs("$mainRepo/src")
        writeFileText("$mainRepo/src/main.kt", "fun main() {}")

        val layer = LayerConfig("planning", "fake-url", listOf(".planning"))
        copyToBackingRepo(mainRepo, backingRepo, layer)

        assertTrue(fileExists("$backingRepo/.planning/notes.md"))
        assertTrue(fileExists("$backingRepo/.planning/todo.txt"))
        assertFalse(fileExists("$backingRepo/src/main.kt"))
        assertEquals("hello", readFileText("$backingRepo/.planning/notes.md"))
    }

    @Test
    fun copyFromBackingCopiesFilesBack() {
        // Create files in backing repo
        mkdirs("$backingRepo/.planning")
        writeFileText("$backingRepo/.planning/notes.md", "from backing")

        val layer = LayerConfig("planning", "fake-url", listOf(".planning"))
        copyFromBackingRepo(mainRepo, backingRepo, layer)

        assertTrue(fileExists("$mainRepo/.planning/notes.md"))
        assertEquals("from backing", readFileText("$mainRepo/.planning/notes.md"))
    }

    @Test
    fun cleanLayerFilesRemovesMatchedFiles() {
        mkdirs("$mainRepo/.planning")
        writeFileText("$mainRepo/.planning/notes.md", "hello")
        writeFileText("$mainRepo/.planning/todo.txt", "tasks")
        mkdirs("$mainRepo/src")
        writeFileText("$mainRepo/src/main.kt", "fun main() {}")

        val layer = LayerConfig("planning", "fake-url", listOf(".planning"))
        cleanLayerFilesInDir(mainRepo, layer)

        assertFalse(fileExists("$mainRepo/.planning/notes.md"))
        assertFalse(fileExists("$mainRepo/.planning/todo.txt"))
        assertTrue(fileExists("$mainRepo/src/main.kt"))
    }

    @Test
    fun resolveMatchedFilesFindsCorrectFiles() {
        mkdirs("$mainRepo/.planning/sub")
        writeFileText("$mainRepo/.planning/a.md", "a")
        writeFileText("$mainRepo/.planning/sub/b.md", "b")
        mkdirs("$mainRepo/src")
        writeFileText("$mainRepo/src/main.kt", "code")

        val patterns = listOf(GitignorePattern(".planning"))
        val matched = resolveMatchedFiles(mainRepo, patterns)

        assertTrue(matched.any { it.contains(".planning/a.md") })
        assertTrue(matched.any { it.contains(".planning/sub/b.md") })
        assertFalse(matched.any { it.contains("main.kt") })
    }

    @Test
    fun roundTripPreservesFileContent() {
        mkdirs("$mainRepo/.planning")
        writeFileText("$mainRepo/.planning/data.json", """{"key": "value"}""")

        val layer = LayerConfig("planning", "fake-url", listOf(".planning"))

        // Copy to backing
        copyToBackingRepo(mainRepo, backingRepo, layer)

        // Delete from main
        cleanLayerFilesInDir(mainRepo, layer)
        assertFalse(fileExists("$mainRepo/.planning/data.json"))

        // Copy back from backing
        copyFromBackingRepo(mainRepo, backingRepo, layer)
        assertTrue(fileExists("$mainRepo/.planning/data.json"))
        assertEquals("""{"key": "value"}""", readFileText("$mainRepo/.planning/data.json"))
    }
}

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
private fun createTempTestDir(prefix: String): String {
    val base = "/tmp/git-layers-test-$prefix-${platform.posix.getpid()}"
    mkdirs(base)
    return base
}

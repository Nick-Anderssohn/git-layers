package integration

import config.LayerConfig
import pattern.detectOverlaps
import util.*
import kotlin.test.*

class OverlapDetectionTest {

    private lateinit var testDir: String

    @BeforeTest
    fun setup() {
        testDir = "/tmp/git-layers-overlap-test-${platform.posix.getpid()}"
        mkdirs(testDir)
    }

    @AfterTest
    fun teardown() {
        deleteRecursive(testDir)
    }

    @Test
    fun noOverlapWithDistinctPatterns() {
        mkdirs("$testDir/.planning")
        writeFileText("$testDir/.planning/a.md", "a")
        mkdirs("$testDir/.cache")
        writeFileText("$testDir/.cache/data.bin", "data")

        val layers = listOf(
            LayerConfig("planning", "url1", listOf(".planning")),
            LayerConfig("cache", "url2", listOf(".cache"))
        )
        val overlaps = detectOverlaps(testDir, layers)
        assertTrue(overlaps.isEmpty())
    }

    @Test
    fun detectsOverlappingPatterns() {
        mkdirs("$testDir/.planning/notes")
        writeFileText("$testDir/.planning/notes/todo.md", "todo")

        val layers = listOf(
            LayerConfig("planning", "url1", listOf(".planning")),
            LayerConfig("notes", "url2", listOf(".planning/notes"))
        )
        val overlaps = detectOverlaps(testDir, layers)
        assertEquals(1, overlaps.size)
        assertEquals("planning", overlaps[0].layerA)
        assertEquals("notes", overlaps[0].layerB)
        assertTrue(overlaps[0].overlappingFiles.isNotEmpty())
    }

    @Test
    fun noOverlapWhenNoFilesExist() {
        // Patterns that would overlap but no files match either
        val layers = listOf(
            LayerConfig("a", "url1", listOf(".nonexistent1")),
            LayerConfig("b", "url2", listOf(".nonexistent2"))
        )
        val overlaps = detectOverlaps(testDir, layers)
        assertTrue(overlaps.isEmpty())
    }
}

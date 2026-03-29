package pattern

import kotlin.test.*

class GitignorePatternTest {

    // --- Simple directory patterns ---

    @Test
    fun simpleDirectoryMatchesDirectoryItself() {
        val pattern = GitignorePattern(".planning")
        assertTrue(pattern.matches(".planning"))
    }

    @Test
    fun simpleDirectoryMatchesFilesInside() {
        val pattern = GitignorePattern(".planning")
        assertTrue(pattern.matches(".planning/notes.md"))
        assertTrue(pattern.matches(".planning/sub/deep/file.txt"))
    }

    @Test
    fun simpleDirectoryDoesNotMatchSimilarNames() {
        val pattern = GitignorePattern(".planning")
        assertFalse(pattern.matches(".planning2"))
        assertFalse(pattern.matches("not-.planning"))
        assertFalse(pattern.matches("src/.planning-extra"))
    }

    @Test
    fun simpleDirectoryMatchesNestedOccurrence() {
        val pattern = GitignorePattern(".planning")
        assertTrue(pattern.matches("some/path/.planning"))
        assertTrue(pattern.matches("some/path/.planning/file.txt"))
    }

    // --- Wildcard patterns ---

    @Test
    fun singleStarMatchesFiles() {
        val pattern = GitignorePattern("*.log")
        assertTrue(pattern.matches("app.log"))
        assertTrue(pattern.matches("debug.log"))
        assertTrue(pattern.matches("dir/error.log"))
    }

    @Test
    fun singleStarDoesNotCrossDirectories() {
        val pattern = GitignorePattern("*.log")
        assertFalse(pattern.matches("dir/sub/not-a.log.bak"))
    }

    @Test
    fun singleStarDoesNotMatchWithoutExtension() {
        val pattern = GitignorePattern("*.log")
        assertFalse(pattern.matches("logfile"))
        assertFalse(pattern.matches("log"))
    }

    // --- Double-star patterns ---

    @Test
    fun doubleStarSlashMatchesAtAnyDepth() {
        val pattern = GitignorePattern("docs/**/*.md")
        assertTrue(pattern.matches("docs/readme.md"))
        assertTrue(pattern.matches("docs/api/guide.md"))
        assertTrue(pattern.matches("docs/api/v2/changelog.md"))
    }

    @Test
    fun doubleStarDoesNotMatchOutsidePrefix() {
        val pattern = GitignorePattern("docs/**/*.md")
        assertFalse(pattern.matches("src/readme.md"))
        assertFalse(pattern.matches("readme.md"))
    }

    // --- Rooted patterns ---

    @Test
    fun rootedPatternMatchesOnlyAtRoot() {
        val pattern = GitignorePattern("/build")
        assertTrue(pattern.matches("build"))
        assertTrue(pattern.matches("build/output.jar"))
    }

    @Test
    fun rootedPatternDoesNotMatchNested() {
        val pattern = GitignorePattern("/build")
        assertFalse(pattern.matches("src/build"))
        assertFalse(pattern.matches("src/build/output.jar"))
    }

    // --- Question mark ---

    @Test
    fun questionMarkMatchesSingleCharacter() {
        val pattern = GitignorePattern("file?.txt")
        assertTrue(pattern.matches("file1.txt"))
        assertTrue(pattern.matches("fileA.txt"))
    }

    @Test
    fun questionMarkDoesNotMatchSlash() {
        val pattern = GitignorePattern("file?.txt")
        assertFalse(pattern.matches("file/.txt"))
    }

    @Test
    fun questionMarkDoesNotMatchMultipleCharacters() {
        val pattern = GitignorePattern("file?.txt")
        assertFalse(pattern.matches("file12.txt"))
    }

    // --- Trailing slash ---

    @Test
    fun trailingSlashStillMatches() {
        val pattern = GitignorePattern(".cache/")
        assertTrue(pattern.matches(".cache"))
        assertTrue(pattern.matches(".cache/data.bin"))
    }

    // --- Edge cases ---

    @Test
    fun dotFilesMatchCorrectly() {
        val pattern = GitignorePattern(".claude")
        assertTrue(pattern.matches(".claude"))
        assertTrue(pattern.matches(".claude/settings.json"))
        assertFalse(pattern.matches("claude"))
    }

    @Test
    fun emptyPathDoesNotMatch() {
        val pattern = GitignorePattern(".planning")
        assertFalse(pattern.matches(""))
    }
}

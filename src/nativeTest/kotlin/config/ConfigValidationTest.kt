package config

import kotlin.test.*

class ConfigValidationTest {

    @Test
    fun validConfigProducesNoSchemaErrors() {
        val config = GitLayersConfig(
            layers = listOf(
                LayerConfig("planning", "git@github.com:user/repo.git", listOf(".planning"))
            )
        )
        // Use a nonexistent root so gitignore check produces an error, but filter to schema-only errors
        val errors = validateConfig(config, "/nonexistent")
        val schemaErrors = errors.filter { !it.contains(".gitignore") }
        assertTrue(schemaErrors.isEmpty(), "Expected no schema errors but got: $schemaErrors")
    }

    @Test
    fun emptyLayersReportsError() {
        val config = GitLayersConfig(layers = emptyList())
        val errors = validateConfig(config, "/nonexistent")
        assertTrue(errors.any { it.contains("no layers") }, "Expected 'no layers' error")
    }

    @Test
    fun blankLayerNameReportsError() {
        val config = GitLayersConfig(
            layers = listOf(
                LayerConfig("", "git@github.com:user/repo.git", listOf(".planning"))
            )
        )
        val errors = validateConfig(config, "/nonexistent")
        assertTrue(errors.any { it.contains("empty name") }, "Expected 'empty name' error")
    }

    @Test
    fun blankBackingRepositoryReportsError() {
        val config = GitLayersConfig(
            layers = listOf(
                LayerConfig("planning", "", listOf(".planning"))
            )
        )
        val errors = validateConfig(config, "/nonexistent")
        assertTrue(errors.any { it.contains("empty backingRepository") }, "Expected 'empty backingRepository' error")
    }

    @Test
    fun emptyFilePatternsReportsError() {
        val config = GitLayersConfig(
            layers = listOf(
                LayerConfig("planning", "git@github.com:user/repo.git", emptyList())
            )
        )
        val errors = validateConfig(config, "/nonexistent")
        assertTrue(errors.any { it.contains("no file patterns") }, "Expected 'no file patterns' error")
    }

    @Test
    fun duplicateLayerNamesReportsError() {
        val config = GitLayersConfig(
            layers = listOf(
                LayerConfig("planning", "git@github.com:user/repo1.git", listOf(".planning")),
                LayerConfig("planning", "git@github.com:user/repo2.git", listOf(".cache"))
            )
        )
        val errors = validateConfig(config, "/nonexistent")
        assertTrue(errors.any { it.contains("Duplicate layer name") }, "Expected 'Duplicate layer name' error")
    }

    @Test
    fun multipleErrorsAreAllReported() {
        val config = GitLayersConfig(
            layers = listOf(
                LayerConfig("", "", emptyList())
            )
        )
        val errors = validateConfig(config, "/nonexistent")
        val schemaErrors = errors.filter { !it.contains(".gitignore") }
        assertTrue(schemaErrors.size >= 3, "Expected at least 3 schema errors but got ${schemaErrors.size}: $schemaErrors")
    }
}

package config

import kotlin.test.*

class ConfigParsingTest {

    @Test
    fun parsesValidJson() {
        val json = """
        {
            "layers": [
                {
                    "name": "planning",
                    "backingRepository": "git@github.com:user/repo.git",
                    "files": [".planning"]
                }
            ]
        }
        """.trimIndent()
        val config = jsonParser.decodeFromString<GitLayersConfig>(json)
        assertEquals(1, config.layers.size)
        assertEquals("planning", config.layers[0].name)
        assertEquals("git@github.com:user/repo.git", config.layers[0].backingRepository)
        assertEquals(listOf(".planning"), config.layers[0].files)
    }

    @Test
    fun parsesMultipleLayers() {
        val json = """
        {
            "layers": [
                {
                    "name": "planning",
                    "backingRepository": "git@github.com:user/planning.git",
                    "files": [".planning"]
                },
                {
                    "name": "claude",
                    "backingRepository": "git@github.com:user/claude.git",
                    "files": [".claude"]
                }
            ]
        }
        """.trimIndent()
        val config = jsonParser.decodeFromString<GitLayersConfig>(json)
        assertEquals(2, config.layers.size)
        assertEquals("planning", config.layers[0].name)
        assertEquals("claude", config.layers[1].name)
    }

    @Test
    fun parsesMultipleFilePatterns() {
        val json = """
        {
            "layers": [
                {
                    "name": "logs",
                    "backingRepository": "git@github.com:user/logs.git",
                    "files": ["*.log", "logs/", ".debug"]
                }
            ]
        }
        """.trimIndent()
        val config = jsonParser.decodeFromString<GitLayersConfig>(json)
        assertEquals(3, config.layers[0].files.size)
    }

    @Test
    fun ignoresUnknownKeys() {
        val json = """
        {
            "version": 2,
            "layers": [
                {
                    "name": "test",
                    "backingRepository": "git@github.com:user/test.git",
                    "files": [".test"],
                    "extraField": true
                }
            ]
        }
        """.trimIndent()
        val config = jsonParser.decodeFromString<GitLayersConfig>(json)
        assertEquals("test", config.layers[0].name)
    }

    @Test
    fun throwsOnMalformedJson() {
        val json = "{ not valid json }"
        assertFails {
            jsonParser.decodeFromString<GitLayersConfig>(json)
        }
    }

    @Test
    fun throwsOnMissingRequiredField() {
        val json = """
        {
            "layers": [
                {
                    "name": "test",
                    "files": [".test"]
                }
            ]
        }
        """.trimIndent()
        assertFails {
            jsonParser.decodeFromString<GitLayersConfig>(json)
        }
    }
}

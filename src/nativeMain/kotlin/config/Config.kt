package config

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class LayerConfig(
    val name: String,
    val backingRepository: String,
    val files: List<String>
)

@Serializable
data class GitLayersConfig(
    val layers: List<LayerConfig>
)

val jsonParser = Json {
    ignoreUnknownKeys = true
    prettyPrint = true
}

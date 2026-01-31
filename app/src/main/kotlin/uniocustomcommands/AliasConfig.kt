package uniocustomcommands

import kotlinx.serialization.Serializable

@Serializable
data class AliasData(
    val command: String,
    val description: String = ""
)

@Serializable
data class AliasConfig(
    val aliases: Map<String, AliasData> = mapOf(
        "alias" to AliasData("target command", "Description of your command.")
    )
)

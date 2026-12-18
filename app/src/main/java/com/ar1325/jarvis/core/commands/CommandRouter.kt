package com.ar1325.jarvis.core.commands

import java.text.Normalizer
import java.util.Locale

sealed interface AssistantCommand {
    data object PlayMedia : AssistantCommand
    data class Unknown(val originalText: String) : AssistantCommand
}

/**
 * Fast, deterministic routing for commands that do not need an LLM.
 * Ambiguous requests can later use the local model without changing skills.
 */
object CommandRouter {
    private val playPhrases = setOf(
        "menea la chapa",
        "pon musica",
        "pon la musica",
        "pon algo de musica",
        "reproduce musica",
        "reproducir musica",
        "dale play",
        "pon play"
    )

    fun route(input: String): AssistantCommand {
        val command = normalize(input).removePrefix("jarvis ").trim()
        return if (command in playPhrases) {
            AssistantCommand.PlayMedia
        } else {
            AssistantCommand.Unknown(input)
        }
    }

    private fun normalize(input: String): String {
        val withoutAccents = Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return withoutAccents
            .lowercase(Locale.ROOT)
            .replace(Regex("""^[\\s,;:!¡¿?]+|[\\s,;:!¡¿?]+$"""), "")
            .replace(Regex("""[.!¡¿?,;:]+"""), " ")
            .replace(Regex("""\\s+"""), " ")
            .trim()
    }
}

package com.ar1325.jarvis.core.commands

import java.text.Normalizer
import java.util.Locale

sealed interface AssistantCommand {
    data object PlayMedia : AssistantCommand
    data object PauseMedia : AssistantCommand
    data object NextTrack : AssistantCommand
    data object PreviousTrack : AssistantCommand
    data object VolumeUp : AssistantCommand
    data object VolumeDown : AssistantCommand
    data class OpenApp(val appName: String) : AssistantCommand
    data class Unknown(val originalText: String) : AssistantCommand
}

/**
 * Deterministic fast path for common commands. Known actions never need an LLM.
 * Ambiguous or conversational text can be sent to the local model.
 */
object CommandRouter {
    private val playPhrases = setOf(
        "menea la chapa",
        "pon musica",
        "pon la musica",
        "pon algo de musica",
        "ponme musica",
        "ponme algo de musica",
        "reproduce musica",
        "reproducir musica",
        "dale play",
        "pon play",
        "sigue la musica",
        "continua la musica"
    )

    private val pausePhrases = setOf(
        "pausa",
        "pausa la musica",
        "pausa la reproduccion",
        "deten la musica",
        "para la musica",
        "deten la reproduccion",
        "stop"
    )

    private val nextPhrases = setOf(
        "siguiente",
        "siguiente cancion",
        "pasa la cancion",
        "pasa esa",
        "otra cancion",
        "cambia de cancion",
        "next"
    )

    private val previousPhrases = setOf(
        "anterior",
        "cancion anterior",
        "vuelve a la anterior",
        "regresa a la anterior",
        "previous"
    )

    private val volumeUpPhrases = setOf(
        "sube volumen",
        "sube el volumen",
        "subele",
        "mas volumen",
        "aumenta volumen",
        "aumenta el volumen"
    )

    private val volumeDownPhrases = setOf(
        "baja volumen",
        "baja el volumen",
        "bajale",
        "menos volumen",
        "disminuye volumen",
        "disminuye el volumen"
    )

    fun route(input: String): AssistantCommand {
        val command = normalize(input).removePrefix("jarvis ").trim()

        return when {
            command in playPhrases -> AssistantCommand.PlayMedia
            command in pausePhrases -> AssistantCommand.PauseMedia
            command in nextPhrases -> AssistantCommand.NextTrack
            command in previousPhrases -> AssistantCommand.PreviousTrack
            command in volumeUpPhrases -> AssistantCommand.VolumeUp
            command in volumeDownPhrases -> AssistantCommand.VolumeDown
            command.startsWith("abre la app ") ->
                openApp(command.removePrefix("abre la app "))
            command.startsWith("abre aplicacion ") ->
                openApp(command.removePrefix("abre aplicacion "))
            command.startsWith("abre ") ->
                openApp(command.removePrefix("abre "))
            command.startsWith("inicia ") ->
                openApp(command.removePrefix("inicia "))
            else -> AssistantCommand.Unknown(input)
        }
    }

    private fun openApp(name: String): AssistantCommand =
        name.trim().takeIf(String::isNotBlank)
            ?.let(AssistantCommand::OpenApp)
            ?: AssistantCommand.Unknown(name)

    private fun normalize(input: String): String {
        val withoutAccents = Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

        return withoutAccents
            .lowercase(Locale.ROOT)
            .replace(Regex("""[.!¡¿?,;:]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}

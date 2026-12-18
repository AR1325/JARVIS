package com.ar1325.jarvis.core.ai

import java.text.Normalizer
import java.util.Locale

/**
 * Deterministic answers for high-frequency conversational intents that a tiny
 * local model can otherwise answer inconsistently. These do not replace the LLM
 * for open-ended questions.
 */
object LocalConversationFallback {
    private val greetings = setOf(
        "hola",
        "hola jarvis",
        "buenas",
        "buenos dias",
        "buenas tardes",
        "buenas noches",
        "hey jarvis"
    )

    private val capabilityQuestions = setOf(
        "que puedes hacer",
        "que puedes hacer por mi",
        "que sabes hacer",
        "cuales son tus funciones",
        "que funciones tienes",
        "para que sirves",
        "que haces"
    )

    fun answerIfKnown(input: String): String? {
        val normalized = normalize(input)
            .removePrefix("jarvis ")
            .trim()

        return when {
            normalized in greetings ->
                "¡Hola! ¿Qué necesitas?"
            normalized in capabilityQuestions ->
                "Puedo conversar contigo, controlar la reproducción de música, ajustar el volumen y abrir aplicaciones instaladas. También puedo cambiar el Wi-Fi cuando Shizuku está conectado y autorizado. Todavía estoy en desarrollo y no puedo ejecutar cualquier acción del teléfono."
            else -> null
        }
    }

    private fun normalize(input: String): String {
        val withoutAccents = Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

        return withoutAccents
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9 ]"""), " ")
            .replace(Regex("""\\s+"""), " ")
            .trim()
    }
}

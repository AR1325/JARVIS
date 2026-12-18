package com.ar1325.jarvis.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LocalConversationFallbackTest {
    @Test
    fun answersSimpleSpanishGreetingsNaturally() {
        assertEquals("¡Hola! ¿Qué necesitas?", LocalConversationFallback.answerIfKnown("hola"))
        assertEquals("¡Hola! ¿Qué necesitas?", LocalConversationFallback.answerIfKnown("¡Hola, JARVIS!"))
    }

    @Test
    fun describesOnlyImplementedCapabilities() {
        val answer = LocalConversationFallback.answerIfKnown("¿Qué puedes hacer?")
        assertEquals(
            "Puedo conversar contigo, controlar la reproducción de música, ajustar el volumen y abrir aplicaciones instaladas. También puedo cambiar el Wi-Fi cuando Shizuku está conectado y autorizado. Todavía estoy en desarrollo y no puedo ejecutar cualquier acción del teléfono.",
            answer
        )
    }

    @Test
    fun doesNotReplaceOpenEndedQuestions() {
        assertNull(LocalConversationFallback.answerIfKnown("Explícame cómo funciona un agujero negro"))
    }

    @Test
    fun normalizesWakeWordPrefixAccentsAndWhitespace() {
        assertEquals(
            "¡Hola! ¿Qué necesitas?",
            LocalConversationFallback.answerIfKnown("  Jarvis: ¡HÓLA!  ")
        )
        assertEquals(
            LocalConversationFallback.answerIfKnown("¿Qué puedes hacer?"),
            LocalConversationFallback.answerIfKnown("JARVIS, que puedes hacer")
        )
    }
}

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
            "Puedo controlar la reproducción, el volumen, abrir aplicaciones, consultar la batería y ajustar el brillo, el ahorro de batería y la rotación. Para los ajustes del sistema necesito Shizuku conectado. También puedo conversar contigo, aunque sigo en desarrollo.",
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

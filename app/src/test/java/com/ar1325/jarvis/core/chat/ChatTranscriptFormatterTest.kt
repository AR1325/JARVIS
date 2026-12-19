package com.ar1325.jarvis.core.chat

import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class ChatTranscriptFormatterTest {
    @Test
    fun exportContainsEveryMessageInOrderWithSpeakerAndTimestamp() {
        val chat = JarvisChatThread(
            id = "chat-test",
            title = "Prueba de exportación",
            createdAt = 0L,
            updatedAt = 120_000L,
            messages = listOf(
                JarvisChatMessage("Hola, JARVIS.", fromUser = true, timestamp = 0L),
                JarvisChatMessage("Hola. ¿Qué necesitas?", fromUser = false, timestamp = 60_000L),
                JarvisChatMessage("Sube el brillo.", fromUser = true, timestamp = 120_000L)
            )
        )

        val transcript = ChatTranscriptFormatter.format(
            chat = chat,
            locale = Locale("es", "PA"),
            timeZone = TimeZone.getTimeZone("UTC")
        )

        val firstUser = transcript.indexOf("· Tú\nHola, JARVIS.")
        val assistant = transcript.indexOf("· JARVIS\nHola. ¿Qué necesitas?")
        val secondUser = transcript.indexOf("· Tú\nSube el brillo.")

        assertTrue(transcript.startsWith("JARVIS · Prueba de exportación"))
        assertTrue(transcript.contains("Mensajes: 3"))
        assertTrue(firstUser >= 0)
        assertTrue(assistant > firstUser)
        assertTrue(secondUser > assistant)
        assertTrue(transcript.contains("1970"))
    }
}

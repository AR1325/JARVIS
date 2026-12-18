package com.ar1325.jarvis.core.commands

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandRouterTest {
    @Test
    fun customPhraseRoutesToMediaPlayback() {
        assertEquals(AssistantCommand.PlayMedia, CommandRouter.route("Menea la chapa"))
    }

    @Test
    fun wakeWordPrefixAndPunctuationAreIgnored() {
        assertEquals(AssistantCommand.PlayMedia, CommandRouter.route("¡Jarvis, menea la chapa!"))
    }

    @Test
    fun accentsAreNormalized() {
        assertEquals(AssistantCommand.PlayMedia, CommandRouter.route("Pon música"))
    }

    @Test
    fun unsupportedCommandStaysUnknown() {
        assertEquals(
            AssistantCommand.Unknown("apaga el teléfono"),
            CommandRouter.route("apaga el teléfono")
        )
    }
}

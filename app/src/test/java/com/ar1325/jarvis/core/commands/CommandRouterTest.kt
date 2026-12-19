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
    fun accentsAndCommonSpanishPhrasesAreNormalized() {
        assertEquals(AssistantCommand.PlayMedia, CommandRouter.route("Pon música"))
        assertEquals(AssistantCommand.PlayMedia, CommandRouter.route("Ponme algo de música"))
        assertEquals(AssistantCommand.PauseMedia, CommandRouter.route("Jarvis, pausa la música"))
    }

    @Test
    fun nextAndPreviousCommandsAreRecognized() {
        assertEquals(AssistantCommand.NextTrack, CommandRouter.route("pasa la canción"))
        assertEquals(AssistantCommand.PreviousTrack, CommandRouter.route("canción anterior"))
    }

    @Test
    fun volumeCommandsAreRecognized() {
        assertEquals(AssistantCommand.VolumeUp, CommandRouter.route("súbele"))
        assertEquals(AssistantCommand.VolumeDown, CommandRouter.route("bájale"))
    }

    @Test
    fun appLaunchCommandExtractsApplicationNameWithoutBreakingLongerPrefix() {
        assertEquals(AssistantCommand.OpenApp("whatsapp"), CommandRouter.route("abre WhatsApp"))
        assertEquals(
            AssistantCommand.OpenApp("spotify"),
            CommandRouter.route("Jarvis, abre la app Spotify")
        )
        assertEquals(
            AssistantCommand.OpenApp("youtube"),
            CommandRouter.route("abre aplicacion YouTube")
        )
    }

    @Test
    fun wifiCommandsAreExplicitlyAllowlisted() {
        assertEquals(AssistantCommand.EnableWifi, CommandRouter.route("Jarvis, activa el Wi-Fi"))
        assertEquals(AssistantCommand.EnableWifi, CommandRouter.route("enciende el wifi"))
        assertEquals(AssistantCommand.DisableWifi, CommandRouter.route("desactiva el Wi-Fi"))
        assertEquals(AssistantCommand.DisableWifi, CommandRouter.route("apaga el wifi"))
    }

    @Test
    fun similarButUnapprovedSystemCommandsStayUnknown() {
        assertEquals(
            AssistantCommand.Unknown("activa los datos móviles"),
            CommandRouter.route("activa los datos móviles")
        )
    }

    @Test
    fun unsupportedCommandStaysUnknown() {
        assertEquals(
            AssistantCommand.Unknown("apaga el teléfono"),
            CommandRouter.route("apaga el teléfono")
        )
    }

    @Test
    fun repeatedWhitespaceAndPunctuationAreNormalized() {
        assertEquals(
            AssistantCommand.NextTrack,
            CommandRouter.route("  JARVIS,   pasa la canción!!  ")
        )
        assertEquals(
            AssistantCommand.EnableWifi,
            CommandRouter.route("Jarvis: ACTIVA   EL WI-FI.")
        )
    }

    @Test
    fun wifiAllowlistDoesNotAcceptCompoundOrUnrelatedRequests() {
        assertEquals(
            AssistantCommand.Unknown("activa el wifi y abre ajustes"),
            CommandRouter.route("activa el wifi y abre ajustes")
        )
        assertEquals(
            AssistantCommand.Unknown("apaga el teléfono"),
            CommandRouter.route("apaga el teléfono")
        )
    }

    @Test
    fun blankInputStaysUnknown() {
        assertEquals(
            AssistantCommand.Unknown(""),
            CommandRouter.route("")
        )
    }

    @Test
    fun brightnessPercentIsParsedAndBounded() {
        assertEquals(AssistantCommand.SetScreenBrightness(65), CommandRouter.route("Jarvis, pon el brillo al 65%"))
        assertEquals(AssistantCommand.SetScreenBrightness(35), CommandRouter.route("ajusta brillo a 35 por ciento"))
        assertEquals(AssistantCommand.Unknown("pon el brillo al 150%"), CommandRouter.route("pon el brillo al 150%"))
    }

    @Test
    fun batterySaverCommandsAreExplicitlyAllowlisted() {
        assertEquals(AssistantCommand.SetBatterySaverEnabled(true), CommandRouter.route("activa el ahorro de batería"))
        assertEquals(AssistantCommand.SetBatterySaverEnabled(false), CommandRouter.route("desactiva el modo ahorro de batería"))
    }

    @Test
    fun autoRotateCommandsAreExplicitlyAllowlisted() {
        assertEquals(AssistantCommand.SetAutoRotateEnabled(true), CommandRouter.route("activa la rotación automática"))
        assertEquals(AssistantCommand.SetAutoRotateEnabled(false), CommandRouter.route("bloquea la rotación"))
    }

    @Test
    fun autoBrightnessCanBeRestored() {
        assertEquals(AssistantCommand.SetAutoBrightnessEnabled(true), CommandRouter.route("activa el brillo automático"))
        assertEquals(AssistantCommand.SetAutoBrightnessEnabled(false), CommandRouter.route("desactiva el brillo automático"))
    }

    @Test
    fun batteryStatusQuestionsAreRecognized() {
        assertEquals(AssistantCommand.GetBatteryStatus, CommandRouter.route("¿Cuánta batería me queda?"))
    }

    @Test
    fun brightnessAdjustmentsAcceptNaturalPhrasesAndKeepCompoundCommandsOut() {
        assertEquals(
            AssistantCommand.Unknown("activa el ahorro de batería y apaga el wifi"),
            CommandRouter.route("activa el ahorro de batería y apaga el wifi")
        )
        assertEquals(
            AssistantCommand.AdjustScreenBrightness(15),
            CommandRouter.route("sube el brillo")
        )
        assertEquals(
            AssistantCommand.AdjustScreenBrightness(-15),
            CommandRouter.route("bájame un poco la luminosidad")
        )
        assertEquals(
            AssistantCommand.SetScreenBrightness(72),
            CommandRouter.route("aumenta el brillo de la pantalla a 72%")
        )
    }

    @Test
    fun mediaPlaybackAcceptsTrackOrPlaylistDetailsAfterTheCommand() {
        assertEquals(
            AssistantCommand.PlayMedia,
            CommandRouter.route("reproduce música de rock")
        )
        assertEquals(
            AssistantCommand.PlayMedia,
            CommandRouter.route("pon la música de mi lista")
        )
    }

    @Test
    fun brightnessCommandsAcceptCommonConversationalVariations() {
        assertEquals(
            AssistantCommand.AdjustScreenBrightness(15),
            CommandRouter.route("sube el brillo un poco")
        )
        assertEquals(
            AssistantCommand.AdjustScreenBrightness(-15),
            CommandRouter.route("baja la luminosidad un poco")
        )
        assertEquals(
            AssistantCommand.SetScreenBrightness(80),
            CommandRouter.route("pon la luminosidad de la pantalla al 80 por ciento")
        )
    }

    @Test
    fun playbackCommandsAcceptArtistAndPlaylistContext() {
        assertEquals(
            AssistantCommand.PlayMedia,
            CommandRouter.route("reproduce la música de Bad Bunny")
        )
        assertEquals(
            AssistantCommand.PlayMedia,
            CommandRouter.route("pon música de mi lista de reproducción")
        )
    }

    @Test
    fun politeConversationalRequestsStillReachTheExplicitCommandRouter() {
        assertEquals(
            AssistantCommand.AdjustScreenBrightness(15),
            CommandRouter.route("¿Me puedes subir un poco el brillo, por favor?")
        )
        assertEquals(
            AssistantCommand.AdjustScreenBrightness(15),
            CommandRouter.route("Quiero que subas el brillo")
        )
        assertEquals(
            AssistantCommand.AdjustScreenBrightness(-15),
            CommandRouter.route("¿Puedes bajar el brillo?")
        )
        assertEquals(
            AssistantCommand.PlayMedia,
            CommandRouter.route("¿Puedes reproducir música?")
        )
        assertEquals(
            AssistantCommand.VolumeUp,
            CommandRouter.route("Me puedes subir el volumen, por favor")
        )
    }

    @Test
    fun commandRouterDoesNotTurnGeneralQuestionsIntoActions() {
        assertEquals(
            AssistantCommand.Unknown("¿Cómo puedo subir el brillo?"),
            CommandRouter.route("¿Cómo puedo subir el brillo?")
        )
        assertEquals(
            AssistantCommand.Unknown("¿Qué es el brillo automático?"),
            CommandRouter.route("¿Qué es el brillo automático?")
        )
    }

    @Test
    fun blankAppNameIsUnknown() {
        assertEquals(
            AssistantCommand.Unknown("abre "),
            CommandRouter.route("abre ")
        )
    }
}

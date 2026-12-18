package com.ar1325.jarvis.platform.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Uses only an installed TTS voice that declares no network requirement.
 * If no Spanish offline voice exists, it remains silent and reports that state.
 */
class OfflineSpeechOutput(
    context: Context,
    private val onStatus: (String) -> Unit
) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                onStatus("No se pudo iniciar la síntesis de voz.")
                return@TextToSpeech
            }

            val offlineSpanishVoice = tts?.voices
                ?.filter { it.locale.language == "es" && !it.isNetworkConnectionRequired }
                ?.sortedBy { if (it.locale.country.equals("ES", true)) 0 else 1 }
                ?.firstOrNull()

            if (offlineSpanishVoice == null) {
                onStatus("No hay una voz española offline instalada. La respuesta seguirá apareciendo en pantalla.")
                return@TextToSpeech
            }

            val result = tts?.setVoice(offlineSpanishVoice)
            ready = result == TextToSpeech.SUCCESS
            onStatus(if (ready) "Voz de respuesta española offline lista." else "No pude activar la voz de respuesta offline.")
        }
    }

    fun speak(text: String) {
        if (!ready || text.isBlank()) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis-${System.nanoTime()}")
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun release() {
        stop()
        tts?.shutdown()
        tts = null
        ready = false
    }
}

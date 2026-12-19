package com.ar1325.jarvis.platform.voice

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class SpeechVoiceOption(
    val id: String,
    val label: String,
    val localeTag: String
)

/**
 * Uses only installed Spanish TTS voices that do not require a network connection.
 * The selected voice is persisted so the activity and wake-word service share it.
 */
class OfflineSpeechOutput(
    context: Context,
    private val onStatus: (String) -> Unit,
    private val onVoicesChanged: (List<SpeechVoiceOption>, String?) -> Unit = { _, _ -> }
) {
    companion object {
        private const val PREFS = "speech_output_settings"
        private const val KEY_VOICE_ID = "voice_id"
    }

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val completionCallbacks = ConcurrentHashMap<String, () -> Unit>()
    private val utteranceProgressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String) = Unit

        override fun onDone(utteranceId: String) {
            dispatchCompletion(utteranceId)
        }

        override fun onError(utteranceId: String) {
            dispatchCompletion(utteranceId)
        }

        override fun onError(utteranceId: String, errorCode: Int) {
            dispatchCompletion(utteranceId)
        }

        override fun onStop(utteranceId: String, interrupted: Boolean) {
            dispatchCompletion(utteranceId)
        }
    }

    private val preferences by lazy {
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    private var tts: TextToSpeech? = null
    private var ready = false
    private var selectedVoiceId: String? = null
    private var availableVoices: List<Voice> = emptyList()
    private var availableOptions: List<SpeechVoiceOption> = emptyList()

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                onStatus("No se pudo iniciar la síntesis de voz.")
                onVoicesChanged(emptyList(), null)
                return@TextToSpeech
            }

            engine.setOnUtteranceProgressListener(utteranceProgressListener)
            refreshVoices(reportStatus = true)
        }
    }

    fun refreshVoices() {
        refreshVoices(reportStatus = false)
    }

    private fun refreshVoices(reportStatus: Boolean) {
        val engine = tts ?: return
        val voices = runCatching { engine.voices.orEmpty() }
            .getOrDefault(emptySet())
            .filter { voice ->
                voice.locale.language.equals("es", ignoreCase = true) &&
                    !voice.isNetworkConnectionRequired &&
                    !voice.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            }
            .sortedWith(
                compareBy<Voice> { regionPriority(it.locale.country) }
                    .thenByDescending { it.quality }
                    .thenBy { it.name }
            )

        availableVoices = voices
        availableOptions = buildOptions(voices)

        if (voices.isEmpty()) {
            ready = false
            selectedVoiceId = null
            onVoicesChanged(emptyList(), null)
            if (reportStatus) {
                onStatus("No hay voces españolas offline instaladas. Puedes administrar las voces del teléfono.")
            }
            return
        }

        val savedId = preferences.getString(KEY_VOICE_ID, null)
        val preferred = voices.firstOrNull { it.name == savedId }
            ?: voices.first()
        val selected = engine.setVoice(preferred) == TextToSpeech.SUCCESS
        ready = selected
        selectedVoiceId = if (selected) preferred.name else null

        if (selected && savedId != preferred.name) {
            preferences.edit().putString(KEY_VOICE_ID, preferred.name).apply()
        }
        onVoicesChanged(availableOptions, selectedVoiceId)

        if (reportStatus || selected) {
            val label = availableOptions.firstOrNull { it.id == selectedVoiceId }?.label
            onStatus(
                if (selected) "Voz española offline lista" + (label?.let { ": $it" } ?: "") + "."
                else "No pude activar la voz española seleccionada."
            )
        }
    }

    fun selectVoice(voiceId: String): Boolean {
        val engine = tts ?: return false
        val voice = availableVoices.firstOrNull { it.name == voiceId } ?: return false
        val result = runCatching { engine.setVoice(voice) }.getOrDefault(TextToSpeech.ERROR)
        if (result != TextToSpeech.SUCCESS) {
            onStatus("No pude activar esa voz. Prueba otra opción.")
            return false
        }

        selectedVoiceId = voice.name
        ready = true
        preferences.edit().putString(KEY_VOICE_ID, voice.name).apply()
        onVoicesChanged(availableOptions, selectedVoiceId)
        val label = availableOptions.firstOrNull { it.id == voice.name }?.label ?: "voz española"
        onStatus("Voz de JARVIS cambiada: $label.")
        return true
    }

    fun speak(text: String, onDone: (() -> Unit)? = null): Boolean {
        if (!ready || text.isBlank()) return false
        val engine = tts ?: return false
        applySavedVoice(engine)

        val utteranceId = "jarvis-" + System.nanoTime()
        if (onDone != null) completionCallbacks[utteranceId] = onDone

        val started = runCatching {
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId) ==
                TextToSpeech.SUCCESS
        }.getOrDefault(false)

        if (!started) completionCallbacks.remove(utteranceId)
        return started
    }

    private fun dispatchCompletion(utteranceId: String) {
        val callback = completionCallbacks.remove(utteranceId) ?: return
        mainHandler.post { callback() }
    }

    private fun applySavedVoice(engine: TextToSpeech) {
        val savedId = preferences.getString(KEY_VOICE_ID, selectedVoiceId)
        if (savedId.isNullOrBlank() || savedId == selectedVoiceId) return
        val voice = runCatching { engine.voices.orEmpty().firstOrNull { it.name == savedId } }
            .getOrNull() ?: return
        if (runCatching { engine.setVoice(voice) }.getOrDefault(TextToSpeech.ERROR) ==
            TextToSpeech.SUCCESS
        ) {
            selectedVoiceId = voice.name
        }
    }

    fun stop() {
        runCatching { tts?.stop() }
    }

    fun release() {
        stop()
        completionCallbacks.clear()
        tts?.shutdown()
        tts = null
        ready = false
        selectedVoiceId = null
        availableVoices = emptyList()
        availableOptions = emptyList()
    }

    private fun regionPriority(country: String): Int = when (country.uppercase(Locale.ROOT)) {
        "419" -> 0
        "MX" -> 1
        "US" -> 2
        "CO" -> 3
        "AR" -> 4
        "ES" -> 5
        else -> 6
    }

    private fun buildOptions(voices: List<Voice>): List<SpeechVoiceOption> {
        val labels = voices.map { baseLabel(it.locale) }
        val totals = labels.groupingBy { it }.eachCount()
        val seen = mutableMapOf<String, Int>()

        return voices.mapIndexed { index, voice ->
            val base = labels[index]
            val occurrence = (seen[base] ?: 0) + 1
            seen[base] = occurrence
            SpeechVoiceOption(
                id = voice.name,
                label = if ((totals[base] ?: 0) > 1) "$base · voz $occurrence" else base,
                localeTag = voice.locale.toLanguageTag()
            )
        }
    }

    private fun baseLabel(locale: Locale): String = when (locale.country.uppercase(Locale.ROOT)) {
        "419" -> "Español (Latinoamérica)"
        "MX" -> "Español (México)"
        "US" -> "Español (Estados Unidos)"
        "ES" -> "Español (España)"
        "CO" -> "Español (Colombia)"
        "AR" -> "Español (Argentina)"
        else -> {
            val country = locale.getDisplayCountry(Locale("es"))
            if (country.isBlank()) "Español" else "Español ($country)"
        }
    }
}

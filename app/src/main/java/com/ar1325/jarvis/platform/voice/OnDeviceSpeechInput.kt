package com.ar1325.jarvis.platform.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Push-to-talk adapter for Android's explicitly on-device recognizer.
 * It never silently falls back to a cloud recognizer.
 */
class OnDeviceSpeechInput(context: Context) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    fun isAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)

    fun start(
        onReady: () -> Unit,
        onResult: (String) -> Unit,
        onFailure: (String) -> Unit,
        onFinished: () -> Unit
    ): Boolean {
        if (!isAvailable()) {
            onFailure("Este teléfono no ofrece un reconocedor local compatible. JARVIS no usará reconocimiento en la nube.")
            return false
        }

        var createdRecognizer: SpeechRecognizer? = null
        return try {
            val previous = recognizer
            recognizer = null
            runCatching { previous?.cancel() }
            runCatching { previous?.destroy() }

            val activeRecognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            createdRecognizer = activeRecognizer
            recognizer = activeRecognizer

            fun releaseIfCurrent() {
                if (recognizer === activeRecognizer) recognizer = null
                runCatching { activeRecognizer.destroy() }
            }

            activeRecognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (recognizer === activeRecognizer) onReady()
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    try {
                        if (recognizer === activeRecognizer) onFailure(errorMessage(error))
                    } finally {
                        releaseIfCurrent()
                        onFinished()
                    }
                }

                override fun onResults(results: Bundle?) {
                    try {
                        if (recognizer === activeRecognizer) {
                            val text = results
                                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                                ?.firstOrNull()
                            if (text.isNullOrBlank()) onFailure("No pude entender lo que dijiste.")
                            else onResult(text)
                        }
                    } finally {
                        releaseIfCurrent()
                        onFinished()
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-ES")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            activeRecognizer.startListening(intent)
            true
        } catch (exception: RuntimeException) {
            if (recognizer === createdRecognizer) recognizer = null
            runCatching { createdRecognizer?.destroy() }
            onFailure("No pude iniciar el micrófono: \${exception.message ?: "error del sistema"}.")
            onFinished()
            false
        }
    }

    fun cancel() {
        runCatching { recognizer?.cancel() }
    }

    fun release() {
        val active = recognizer
        recognizer = null
        runCatching { active?.cancel() }
        runCatching { active?.destroy() }
    }

    private fun errorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Error capturando el audio."
        SpeechRecognizer.ERROR_CLIENT -> "El reconocedor local se interrumpió."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta el permiso del micrófono."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "El servicio de voz no pudo completar la operación. Comprueba que el reconocedor local esté disponible."
        SpeechRecognizer.ERROR_NO_MATCH -> "No reconocí ninguna instrucción."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El reconocedor ya está ocupado."
        SpeechRecognizer.ERROR_SERVER -> "El reconocedor local devolvió un error."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No detecté voz."
        else -> "Error de reconocimiento (código $code)."
    }
}

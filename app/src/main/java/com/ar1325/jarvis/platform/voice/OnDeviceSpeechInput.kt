package com.ar1325.jarvis.platform.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

data class SpanishSpeechModelStatus(
    val installedLanguage: String? = null,
    val downloadableLanguage: String? = null,
    val pendingLanguage: String? = null,
    val message: String
)

/** Explicitly on-device speech input. It never silently falls back to cloud recognition. */
class OnDeviceSpeechInput(context: Context) {
    companion object {
        private const val PREFS = "speech_recognition_settings"
        private const val KEY_LANGUAGE = "language_tag"
        private const val DEFAULT_LANGUAGE = "es-ES"
    }

    private val appContext = context.applicationContext
    private val preferences by lazy {
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
    private var recognizer: SpeechRecognizer? = null

    fun isAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)

    fun languageTag(): String =
        preferences.getString(KEY_LANGUAGE, DEFAULT_LANGUAGE) ?: DEFAULT_LANGUAGE

    fun checkSpanishModelSupport(onResult: (SpanishSpeechModelStatus) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            onResult(SpanishSpeechModelStatus(
                message = "La comprobación y descarga del idioma requiere Android 13 o posterior."
            ))
            return
        }
        if (!isAvailable()) {
            onResult(SpanishSpeechModelStatus(
                message = "Este teléfono no ofrece un reconocedor de voz completamente offline."
            ))
            return
        }

        var supportRecognizer: SpeechRecognizer? = null
        try {
            val active = SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
            supportRecognizer = active
            active.checkRecognitionSupport(
                buildRecognitionIntent(language = DEFAULT_LANGUAGE),
                appContext.mainExecutor,
                object : RecognitionSupportCallback {
                    private var completed = false

                    override fun onSupportResult(recognitionSupport: RecognitionSupport) {
                        if (completed) return
                        completed = true
                        val installed = selectSpanishLanguage(
                            recognitionSupport.installedOnDeviceLanguages
                        )
                        val pending = selectSpanishLanguage(
                            recognitionSupport.pendingOnDeviceLanguages
                        )
                        val downloadable = selectSpanishLanguage(
                            recognitionSupport.supportedOnDeviceLanguages
                        )

                        if (installed != null) {
                            preferences.edit().putString(KEY_LANGUAGE, installed).apply()
                        }
                        val message = when {
                            installed != null ->
                                "Reconocimiento offline listo ($installed)."
                            pending != null ->
                                "El paquete español ($pending) ya está en cola de descarga."
                            downloadable != null ->
                                "Español ($downloadable) está disponible, pero falta descargarlo."
                            else ->
                                "El proveedor del teléfono no anuncia ningún modelo español offline disponible."
                        }
                        runCatching { active.destroy() }
                        onResult(SpanishSpeechModelStatus(
                            installedLanguage = installed,
                            downloadableLanguage = downloadable,
                            pendingLanguage = pending,
                            message = message
                        ))
                    }

                    override fun onError(error: Int) {
                        if (completed) return
                        completed = true
                        runCatching { active.destroy() }
                        onResult(SpanishSpeechModelStatus(
                            message = supportErrorMessage(error)
                        ))
                    }
                }
            )
        } catch (exception: RuntimeException) {
            runCatching { supportRecognizer?.destroy() }
            onResult(SpanishSpeechModelStatus(
                message = "No pude consultar los idiomas offline: ${exception.message ?: exception.javaClass.simpleName}."
            ))
        }
    }

    fun prepareSpanishOfflineModel(
        onStatus: (String) -> Unit,
        onFinished: (Boolean, String) -> Unit
    ) {
        checkSpanishModelSupport { status ->
            if (status.installedLanguage != null) {
                onFinished(true, status.message)
                return@checkSpanishModelSupport
            }

            val language = status.downloadableLanguage ?: status.pendingLanguage
            if (language == null) {
                onFinished(false, status.message)
                return@checkSpanishModelSupport
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                onFinished(
                    false,
                    "La descarga del modelo offline requiere Android 13 o posterior."
                )
                return@checkSpanishModelSupport
            }

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                var downloadRecognizer: SpeechRecognizer? = null
                try {
                    val active = SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                    downloadRecognizer = active
                    active.triggerModelDownload(buildRecognitionIntent(language))
                    runCatching { active.destroy() }
                    onStatus("Android recibió la solicitud de descarga de $language.")
                    onFinished(false,
                        "Android programó la descarga de $language. Vuelve a comprobar el idioma en un momento.")
                } catch (exception: RuntimeException) {
                    runCatching { downloadRecognizer?.destroy() }
                    onFinished(false,
                        "No pude solicitar la descarga de $language: ${exception.message ?: exception.javaClass.simpleName}.")
                }
                return@checkSpanishModelSupport
            }

            var downloadRecognizer: SpeechRecognizer? = null
            try {
                val active = SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                downloadRecognizer = active
                active.triggerModelDownload(
                    buildRecognitionIntent(language),
                    appContext.mainExecutor,
                    object : ModelDownloadListener {
                        private var completed = false

                        override fun onProgress(progress: Int) {
                            if (!completed) onStatus("Descargando modelo español ($language): $progress%.")
                        }

                        override fun onSuccess() {
                            if (completed) return
                            completed = true
                            preferences.edit().putString(KEY_LANGUAGE, language).apply()
                            runCatching { active.destroy() }
                            onFinished(true, "Modelo de reconocimiento offline instalado ($language).")
                        }

                        override fun onScheduled() {
                            if (completed) return
                            completed = true
                            runCatching { active.destroy() }
                            onFinished(false,
                                "Android dejó programada la descarga de $language. Puede requerir Wi-Fi y algo de tiempo.")
                        }

                        override fun onError(error: Int) {
                            if (completed) return
                            completed = true
                            runCatching { active.destroy() }
                            onFinished(false, downloadErrorMessage(error))
                        }
                    }
                )
            } catch (exception: RuntimeException) {
                runCatching { downloadRecognizer?.destroy() }
                onFinished(false,
                    "No pude iniciar la descarga del idioma: ${exception.message ?: exception.javaClass.simpleName}.")
            }
        }
    }

    fun start(
        onReady: () -> Unit,
        onResult: (String) -> Unit,
        onFailure: (String) -> Unit,
        onFinished: () -> Unit
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            onFailure("El reconocimiento completamente local requiere Android 12 o posterior. JARVIS no usará reconocimiento en la nube.")
            return false
        }
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)) {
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

            activeRecognizer.startListening(buildRecognitionIntent(languageTag()))
            true
        } catch (exception: RuntimeException) {
            if (recognizer === createdRecognizer) recognizer = null
            runCatching { createdRecognizer?.destroy() }
            onFailure("No pude iniciar el reconocimiento de voz: ${exception.message ?: "error del sistema"}.")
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

    private fun buildRecognitionIntent(language: String?): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            if (!language.isNullOrBlank()) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language)
            }
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }

    private fun selectSpanishLanguage(languages: List<String>): String? {
        val spanish = languages
            .map { it.replace('_', '-') }
            .filter { it.lowercase(Locale.ROOT).startsWith("es") }
        val priorities = listOf("es-419", "es-MX", "es-US", "es-ES", "es")
        return priorities.firstNotNullOfOrNull { preferred ->
            spanish.firstOrNull { it.equals(preferred, ignoreCase = true) }
        } ?: spanish.sorted().firstOrNull()
    }

    private fun supportErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_CANNOT_CHECK_SUPPORT ->
            "El proveedor de voz no permite consultar los idiomas instalados."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
            "El proveedor de voz no ofrece reconocimiento offline en español."
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "El paquete español todavía no está instalado en el proveedor de voz."
        else -> "No pude consultar los idiomas offline (código $error)."
    }

    private fun downloadErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "No se pudo descargar el paquete español. Comprueba la conexión a Internet."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
            "El proveedor no ofrece un paquete español descargable."
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "El paquete español no está disponible para descarga en este momento."
        else -> "Android no pudo descargar el modelo de voz (código $error)."
    }

    private fun errorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Error capturando el audio."
        SpeechRecognizer.ERROR_CLIENT -> "El reconocedor local se interrumpió."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta el permiso del micrófono."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "El servicio de voz no completó la operación. JARVIS no usará reconocimiento en la nube."
        SpeechRecognizer.ERROR_NO_MATCH -> "No reconocí ninguna instrucción."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "El reconocedor ya está ocupado."
        SpeechRecognizer.ERROR_SERVER -> "El proveedor de reconocimiento devolvió un error."
        SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> "Se perdió la conexión con el servicio de reconocimiento."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
            "El proveedor de voz no admite ese idioma offline."
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "Falta descargar el modelo de reconocimiento español. Prepara el idioma desde Herramientas."
        SpeechRecognizer.ERROR_TOO_MANY_REQUESTS ->
            "El proveedor recibió demasiadas solicitudes. Espera un momento y vuelve a intentar."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No detecté voz."
        else -> "Error de reconocimiento (código $code)."
    }
}

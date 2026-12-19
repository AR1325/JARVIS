package com.ar1325.jarvis.platform.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.ar1325.jarvis.MainActivity
import com.ar1325.jarvis.R
import com.ar1325.jarvis.core.commands.AssistantCommand
import com.ar1325.jarvis.core.commands.CommandRouter
import com.ar1325.jarvis.core.skills.AppLaunchSkill
import com.ar1325.jarvis.core.skills.AudioVolumeSkill
import com.ar1325.jarvis.core.skills.BatteryStatusSkill
import com.ar1325.jarvis.core.skills.MediaPlaybackSkill
import com.ar1325.jarvis.core.skills.SkillResult
import com.ar1325.jarvis.platform.media.MediaAction
import com.ar1325.jarvis.platform.media.MediaSessionGateway
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File
import java.util.UUID
import kotlin.concurrent.thread

/**
 * User-started foreground microphone service.
 *
 * The user explicitly enables this from the visible JARVIS screen after granting
 * RECORD_AUDIO. It listens only for the locally configured wake word. After
 * detecting it, the service hands the microphone to Android's on-device Spanish
 * recognizer for one command, executes an allowlisted skill, responds offline,
 * then resumes keyword spotting.
 */
class JarvisWakeWordService : Service() {

    companion object {
        const val ACTION_START = "com.ar1325.jarvis.action.START_WAKE_WORD"
        const val ACTION_STOP = "com.ar1325.jarvis.action.STOP_WAKE_WORD"
        const val ACTION_STATUS_CHANGED = "com.ar1325.jarvis.action.WAKE_WORD_STATUS_CHANGED"
        const val EXTRA_RUNNING = "running"
        const val EXTRA_STATUS = "status"
        const val ACTION_CONVERSATION_REQUEST = "com.ar1325.jarvis.action.CONVERSATION_REQUEST"
        const val ACTION_CONVERSATION_RESPONSE = "com.ar1325.jarvis.action.CONVERSATION_RESPONSE"
        const val EXTRA_CONVERSATION_ID = "conversation_request_id"
        const val EXTRA_CONVERSATION_TEXT = "conversation_text"

        private const val TAG = "JarvisWakeWord"
        private const val CHANNEL_ID = "jarvis_wake_word"
        private const val NOTIFICATION_ID = 7301
        private const val SAMPLE_RATE = 16_000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var modelRepository: WakeWordModelRepository
    private lateinit var mediaPlaybackSkill: MediaPlaybackSkill
    private lateinit var volumeSkill: AudioVolumeSkill
    private lateinit var appLaunchSkill: AppLaunchSkill
    private lateinit var speechOutput: OfflineSpeechOutput

    private val wakeWordCycle = WakeWordCycleState()
    @Volatile private var isDestroyed = false
    @Volatile private var terminalFailure = false
    @Volatile private var foregroundStarted = false

    @Volatile private var audioRecord: AudioRecord? = null
    private var spottingThread: Thread? = null
    private var recognizer: SpeechRecognizer? = null
    private var recognitionGeneration = 0L
    private var conversationReceiverRegistered = false
    private var pendingConversationRequestId: String? = null
    private var pendingConversationTimeout: Runnable? = null

    private val conversationResponseReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_CONVERSATION_RESPONSE) return
            val requestId = intent.getStringExtra(EXTRA_CONVERSATION_ID) ?: return
            if (requestId != pendingConversationRequestId || isDestroyed) return

            pendingConversationRequestId = null
            pendingConversationTimeout?.let(mainHandler::removeCallbacks)
            pendingConversationTimeout = null

            recordDiagnosticStage("reproducir respuesta conversacional por TTS")
            val response = intent.getStringExtra(EXTRA_CONVERSATION_TEXT)
                ?.trim()?.take(500)
                ?.takeIf(String::isNotBlank)
                ?: "No recibí una respuesta válida del modelo local."
            WakeWordRuntimeState.status = response
            updateNotification(response)
            speakAndResume(response)
        }
    }

    override fun onCreate() {
        super.onCreate()
        recordDiagnosticStage("crear servicio de activación")
        // Keep service creation lightweight. Android requires a microphone
        // foreground service to promote itself promptly after startForegroundService().
        createNotificationChannel()
        ContextCompat.registerReceiver(
            this,
            conversationResponseReceiver,
            IntentFilter(ACTION_CONVERSATION_RESPONSE),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        conversationReceiverRegistered = true
        Log.i(TAG, "Servicio de activación creado; inicialización diferida hasta entrar en primer plano.")
    }

    private fun initializeWakeWordDependencies() {
        if (!::modelRepository.isInitialized) {
            modelRepository = WakeWordModelRepository(this)
        }
        Log.i(TAG, "Repositorio del detector de activación inicializado.")
    }

    /**
     * These dependencies are not needed to detect the wake word. Delay their
     * initialization until a real activation so the microphone service has a
     * smaller startup surface, especially around TTS and Android media APIs.
     */
    private fun initializeCommandDependencies() {
        if (!::appLaunchSkill.isInitialized) {
            val appLaunch = AppLaunchSkill(this)
            appLaunchSkill = appLaunch
            mediaPlaybackSkill = MediaPlaybackSkill(MediaSessionGateway(this), appLaunch)
            volumeSkill = AudioVolumeSkill(this)
        }

        if (!::speechOutput.isInitialized) {
            speechOutput = OfflineSpeechOutput(this, onStatus = { })
        }

        Log.i(TAG, "Dependencias de respuesta inicializadas tras detectar la palabra de activación.")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        if (intent?.action != ACTION_START) {
            stopSelf(startId)
            return START_NOT_STICKY
        }

        return try {
            recordDiagnosticStage("promover servicio de micrófono a primer plano")
            // Promote before binding TTS or constructing platform helpers. This
            // avoids spending the foreground-service startup window on initialization.
            promoteToForeground("Preparando detector local…")
            Log.i(TAG, "Servicio promovido a primer plano; inicializando dependencias.")
            initializeWakeWordDependencies()
            startKeywordSpotting()
            START_NOT_STICKY
        } catch (linkage: LinkageError) {
            failAndStop(
                "No se pudo cargar un componente nativo del servicio de voz (${linkage.javaClass.simpleName}).",
                linkage,
                startId
            )
            START_NOT_STICKY
        } catch (exception: SecurityException) {
            failAndStop(
                "Android rechazó el acceso al micrófono. Revisa los permisos de micrófono y notificaciones.",
                exception,
                startId
            )
            START_NOT_STICKY
        } catch (exception: Exception) {
            failAndStop(
                "No pude preparar el servicio de escucha: ${exception.message ?: exception.javaClass.simpleName}.",
                exception,
                startId
            )
            START_NOT_STICKY
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(message: String, failed: Boolean = false): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            7303,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_jarvis_notification)
            .setContentTitle(if (failed) "JARVIS · Error de activación" else "JARVIS · Palabra de activación")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(contentPendingIntent)
            .setOngoing(!failed)
            .setOnlyAlertOnce(true)

        if (!failed) {
            val stopIntent = Intent(this, JarvisWakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            val stopPendingIntent = PendingIntent.getService(
                this,
                7302,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(R.drawable.ic_jarvis_notification, "Detener", stopPendingIntent)
        }
        return builder.build()
    }

    private fun promoteToForeground(message: String) {
        val notification = buildNotification(message)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        foregroundStarted = true
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(message))
        WakeWordRuntimeState.status = message
        persistDiagnosticStatus(message, WakeWordRuntimeState.isRunning)
        publishStatus()
    }

    private fun persistDiagnosticStatus(message: String, running: Boolean, failed: Boolean = false) {
        val editor = getSharedPreferences("wake_word_diagnostics", MODE_PRIVATE).edit()
            .putString("last_status", message)
            .putBoolean("service_running", running)
        if (failed) {
            editor.putBoolean("attempt_pending", false)
                .putBoolean("exit_reported", false)
        }
        editor.commit()
    }

    private fun recordDiagnosticStage(stage: String) {
        val now = System.currentTimeMillis()
        getSharedPreferences("wake_word_diagnostics", MODE_PRIVATE).edit()
            .putString("active_stage", stage)
            .putLong("active_stage_started_ms", now)
            .remove("failed_stage")
            .commit()
        Log.i(TAG, "Etapa de activación: $stage")
    }

    private fun failAndStop(message: String, cause: Throwable? = null, startId: Int? = null, stage: String? = null) {
        if (terminalFailure || isDestroyed) return
        terminalFailure = true
        wakeWordCycle.fail()
        WakeWordRuntimeState.isRunning = false
        WakeWordRuntimeState.status = message
        val preferences = getSharedPreferences("wake_word_diagnostics", MODE_PRIVATE)
        val failureStage = stage ?: preferences.getString("active_stage", null)
        preferences.edit()
            .putString("failed_stage", failureStage)
            .putLong("failure_timestamp_ms", System.currentTimeMillis())
            .commit()
        persistDiagnosticStatus(message, running = false, failed = true)
        Log.e(TAG, "Fallo durante la etapa: ${failureStage ?: "etapa no registrada"}. $message", cause)

        mainHandler.post {
            if (isDestroyed) return@post
            if (foregroundStarted) {
                stopForeground(STOP_FOREGROUND_DETACH)
                foregroundStarted = false
            }
            getSystemService(NotificationManager::class.java)
                .notify(NOTIFICATION_ID, buildNotification(message, failed = true))
            publishStatus()
            if (startId != null) stopSelf(startId) else stopSelf()
        }
    }

    private fun startKeywordSpotting() {
        if (isDestroyed || !wakeWordCycle.beginSpotting()) return
        if (!modelRepository.isDownloaded()) {
            failAndStop("Falta uno o más archivos del detector de activación. Vuelve a descargar el detector.")
            return
        }

        WakeWordRuntimeState.status = "Cargando el detector local…"
        updateNotification(WakeWordRuntimeState.status)

        spottingThread = thread(name = "jarvis-wake-word", start = true) {
            var spotter: KeywordSpotter? = null
            var stream: com.k2fsa.sherpa.onnx.OnlineStream? = null
            var recorder: AudioRecord? = null
            var wakeWordDetected = false
            var stage = "validar los archivos del detector"
            recordDiagnosticStage(stage)

            try {
                val directory = modelRepository.modelDirectory()
                val requiredFiles = listOf(
                    WakeWordModelRepository.ENCODER,
                    WakeWordModelRepository.DECODER,
                    WakeWordModelRepository.JOINER,
                    WakeWordModelRepository.TOKENS,
                    WakeWordModelRepository.KEYWORDS
                )
                requiredFiles.forEach { name ->
                    val file = File(directory, name)
                    check(file.isFile && file.canRead() && file.length() > 8L) {
                        "No se puede leer el archivo $name."
                    }
                }

                stage = "inicializar Sherpa-ONNX"
                recordDiagnosticStage(stage)
                val modelConfig = OnlineModelConfig(
                    transducer = OnlineTransducerModelConfig(
                        encoder = File(directory, WakeWordModelRepository.ENCODER).absolutePath,
                        decoder = File(directory, WakeWordModelRepository.DECODER).absolutePath,
                        joiner = File(directory, WakeWordModelRepository.JOINER).absolutePath
                    ),
                    tokens = File(directory, WakeWordModelRepository.TOKENS).absolutePath,
                    numThreads = 1,
                    provider = "cpu",
                    modelType = "zipformer2"
                )

                val kwsConfig = KeywordSpotterConfig(
                    featConfig = FeatureConfig(
                        sampleRate = SAMPLE_RATE,
                        featureDim = 80
                    ),
                    modelConfig = modelConfig,
                    keywordsFile = File(directory, WakeWordModelRepository.KEYWORDS).absolutePath,
                    keywordsScore = 1.0f,
                    keywordsThreshold = 0.20f
                )

                spotter = KeywordSpotter(config = kwsConfig)
                stream = spotter.createStream()

                stage = "calcular buffer e iniciar AudioRecord a 16 kHz"
                recordDiagnosticStage(stage)
                val minimumBuffer = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT
                )
                if (minimumBuffer <= 0) {
                    throw IllegalStateException(
                        "Android no pudo calcular el buffer de micrófono (código $minimumBuffer)."
                    )
                }

                val bufferSize = maxOf(minimumBuffer * 2, SAMPLE_RATE / 5 * 2)
                recorder = createStartedAudioRecord(bufferSize)
                audioRecord = recorder
                if (isDestroyed || !wakeWordCycle.isSpotting) return@thread
                WakeWordRuntimeState.isRunning = true
                WakeWordRuntimeState.status = "Escuchando «Jarvis» sin conexión."
                mainHandler.post { updateNotification(WakeWordRuntimeState.status) }

                stage = "procesar audio del micrófono"
                recordDiagnosticStage(stage)
                val buffer = ShortArray(SAMPLE_RATE / 10)
                while (wakeWordCycle.isSpotting && !isDestroyed) {
                    val count = recorder.read(buffer, 0, buffer.size)
                    if (count < 0) {
                        val detail = if (count == AudioRecord.ERROR_DEAD_OBJECT) {
                            "Android cerró el flujo de audio."
                        } else {
                            "AudioRecord devolvió el error $count."
                        }
                        throw IllegalStateException(detail)
                    }
                    if (count == 0) continue

                    val samples = FloatArray(count) { index ->
                        buffer[index] / 32768.0f
                    }
                    stream.acceptWaveform(samples, sampleRate = SAMPLE_RATE)

                    while (spotter.isReady(stream)) {
                        spotter.decode(stream)
                        val detected = spotter.getResult(stream).keyword
                        if (detected.isNotBlank()) {
                            spotter.reset(stream)
                            wakeWordDetected = wakeWordCycle.markWakeWordDetected()
                            break
                        }
                    }
                    if (wakeWordDetected) break
                }
            } catch (linkage: LinkageError) {
                if (!isDestroyed) {
                    failAndStop(
                        "No se pudo cargar la librería nativa de Sherpa-ONNX (${linkage.javaClass.simpleName}).",
                        linkage,
                        stage = stage
                    )
                }
            } catch (exception: Exception) {
                if (!isDestroyed) {
                    failAndStop(
                        "Detector detenido al $stage: ${exception.message ?: exception.javaClass.simpleName}.",
                        exception,
                        stage = stage
                    )
                }
            } finally {
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                audioRecord = null
                runCatching { stream?.release() }
                runCatching { spotter?.release() }
            }

            if (wakeWordDetected && !isDestroyed && !terminalFailure) {
                mainHandler.post {
                    if (!isDestroyed) onWakeWordDetected()
                }
            }
        }
    }

    private fun createStartedAudioRecord(bufferSize: Int): AudioRecord {
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            throw SecurityException("El permiso RECORD_AUDIO no está concedido.")
        }

        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        var lastFailure = "Android no dio detalles."

        for (source in sources) {
            val candidate = try {
                AudioRecord(
                    source,
                    SAMPLE_RATE,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT,
                    bufferSize
                )
            } catch (exception: SecurityException) {
                throw exception
            } catch (exception: RuntimeException) {
                lastFailure = exception.message ?: exception.javaClass.simpleName
                continue
            }

            if (candidate.state != AudioRecord.STATE_INITIALIZED) {
                lastFailure = "AudioRecord no pudo inicializar la fuente $source."
                runCatching { candidate.release() }
                continue
            }

            try {
                candidate.startRecording()
                if (candidate.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    Log.i(TAG, "Captura de audio iniciada con la fuente $source.")
                    return candidate
                }
                lastFailure = "Android no confirmó la captura con la fuente $source."
            } catch (exception: RuntimeException) {
                lastFailure = exception.message ?: exception.javaClass.simpleName
            }

            runCatching { candidate.stop() }
            runCatching { candidate.release() }
        }

        throw IllegalStateException(
            "No pude iniciar el micrófono con VOICE_RECOGNITION ni MIC. $lastFailure"
        )
    }

    private fun onWakeWordDetected() {
        if (isDestroyed || !wakeWordCycle.isRecognizing) return

        recordDiagnosticStage("inicializar componentes de respuesta y TTS")
        try {
            initializeCommandDependencies()
        } catch (linkage: LinkageError) {
            failAndStop(
                "No se pudo cargar un componente de respuesta (${linkage.javaClass.simpleName}).",
                linkage
            )
            return
        } catch (exception: Exception) {
            failAndStop(
                "No pude preparar los componentes de respuesta: ${exception.message ?: exception.javaClass.simpleName}.",
                exception
            )
            return
        }

        WakeWordRuntimeState.status = "Te escuché. Dime qué necesitas."
        updateNotification(WakeWordRuntimeState.status)
        startCommandRecognition()
    }

    private fun startCommandRecognition() {
        recordDiagnosticStage("crear reconocedor offline de Android")
        val generation = ++recognitionGeneration

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            !SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        ) {
            val message = "No hay reconocimiento de voz local disponible."
            WakeWordRuntimeState.status = message
            updateNotification(message)
            speakAndResume(message)
            return
        }

        try {
            val activeRecognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            recognizer = activeRecognizer
            activeRecognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: android.os.Bundle?) {
                    if (isDestroyed || generation != recognitionGeneration) return
                    recordDiagnosticStage("capturar orden con SpeechRecognizer")
                    WakeWordRuntimeState.status = "Escuchando tu orden…"
                    updateNotification(WakeWordRuntimeState.status)
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    if (isDestroyed || generation != recognitionGeneration) return
                    finishCommandRecognition(generation)
                    val message = recognitionFailureMessage(error)
                    WakeWordRuntimeState.status = message
                    updateNotification(message)
                    speakAndResume(message)
                }

                override fun onResults(results: android.os.Bundle?) {
                    if (isDestroyed || generation != recognitionGeneration) return
                    val command = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()

                    finishCommandRecognition(generation)
                    if (command.isNullOrBlank()) {
                        val message = "No entendí la orden."
                        WakeWordRuntimeState.status = message
                        updateNotification(message)
                        speakAndResume(message)
                    } else {
                        executeRecognizedCommand(command)
                    }
                }

                override fun onPartialResults(partialResults: android.os.Bundle?) = Unit
                override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                val languageTag = getSharedPreferences("speech_recognition_settings", MODE_PRIVATE)
                    .getString("language_tag", "es-ES") ?: "es-ES"
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }
            activeRecognizer.startListening(intent)
        } catch (exception: RuntimeException) {
            finishCommandRecognition(generation)
            val message =
                "No pude iniciar el reconocimiento de voz local: ${exception.message ?: exception.javaClass.simpleName}."
            WakeWordRuntimeState.status = message
            updateNotification(message)
            speakAndResume("No pude iniciar el reconocimiento de voz local.")
        }
    }

    private fun recognitionFailureMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO ->
            "El reconocedor no pudo capturar el audio."
        SpeechRecognizer.ERROR_CLIENT ->
            "Android interrumpió el reconocedor de voz."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "Android indicó que falta el permiso del micrófono."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "El servicio de reconocimiento no completó la operación. JARVIS no usará reconocimiento en la nube."
        SpeechRecognizer.ERROR_NO_MATCH ->
            "No reconocí ninguna instrucción. Vuelve a decir «Jarvis»."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            "El reconocedor de Android ya estaba ocupado."
        SpeechRecognizer.ERROR_SERVER ->
            "El servicio de reconocimiento devolvió un error."
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "Falta descargar el modelo de reconocimiento español. Prepara el idioma desde Herramientas."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
            "El proveedor de voz no admite ese idioma offline."
        SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
            "Se perdió la conexión con el servicio de reconocimiento."
        SpeechRecognizer.ERROR_TOO_MANY_REQUESTS ->
            "El proveedor recibió demasiadas solicitudes. Espera un momento y vuelve a intentar."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "No detecté una orden después de «Jarvis»."
        else ->
            "Error del reconocedor de voz (código $error)."
    }

    private fun finishCommandRecognition(expectedGeneration: Long? = null) {
        if (expectedGeneration != null && expectedGeneration != recognitionGeneration) return
        recognitionGeneration += 1L
        val activeRecognizer = recognizer
        recognizer = null
        runCatching { activeRecognizer?.cancel() }
        runCatching { activeRecognizer?.destroy() }
    }

    private fun executeRecognizedCommand(rawCommand: String) {
        recordDiagnosticStage("procesar transcripción reconocida")
        val routedCommand = CommandRouter.route(rawCommand)
        if (routedCommand is AssistantCommand.Unknown) {
            forwardToLocalConversation(rawCommand)
            return
        }

        val result = when (val command = routedCommand) {
            AssistantCommand.PlayMedia -> mediaPlaybackSkill.execute(MediaAction.PLAY)
            AssistantCommand.PauseMedia -> mediaPlaybackSkill.execute(MediaAction.PAUSE)
            AssistantCommand.NextTrack -> mediaPlaybackSkill.execute(MediaAction.NEXT)
            AssistantCommand.PreviousTrack -> mediaPlaybackSkill.execute(MediaAction.PREVIOUS)
            AssistantCommand.VolumeUp -> volumeSkill.raise()
            AssistantCommand.VolumeDown -> volumeSkill.lower()
            AssistantCommand.EnableWifi, AssistantCommand.DisableWifi,
            is AssistantCommand.SetScreenBrightness,
            is AssistantCommand.AdjustScreenBrightness,
            is AssistantCommand.SetBatterySaverEnabled,
            is AssistantCommand.SetAutoRotateEnabled,
            is AssistantCommand.SetAutoBrightnessEnabled -> SkillResult(
                false,
                "Para cambiar ajustes del sistema necesito que envíes esa orden desde el chat con Shizuku conectado."
            )
            AssistantCommand.GetBatteryStatus -> BatteryStatusSkill(this).read()
            is AssistantCommand.OpenApp -> appLaunchSkill.execute(command.appName)
            is AssistantCommand.Unknown -> SkillResult(
                false,
                "Todavía no tengo una habilidad para esa orden."
            )
        }

        WakeWordRuntimeState.status = result.message
        updateNotification(result.message)
        speakAndResume(result.message)
    }

    private fun forwardToLocalConversation(rawCommand: String) {
        if (pendingConversationRequestId != null) {
            speakAndResume("Todavía estoy procesando la consulta anterior.")
            return
        }

        val requestId = UUID.randomUUID().toString()
        pendingConversationRequestId = requestId
        recordDiagnosticStage("esperar respuesta del núcleo conversacional principal")
        WakeWordRuntimeState.status = "Procesando tu mensaje con la conversación local…"
        updateNotification(WakeWordRuntimeState.status)

        val timeout = Runnable {
            if (pendingConversationRequestId != requestId || isDestroyed) return@Runnable
            pendingConversationRequestId = null
            pendingConversationTimeout = null
            val message = "No pude conectar con el motor de conversación. Abre JARVIS y vuelve a intentarlo."
            WakeWordRuntimeState.status = message
            updateNotification(message)
            speakAndResume(message)
        }
        pendingConversationTimeout = timeout
        mainHandler.postDelayed(timeout, 40_000L)

        sendBroadcast(
            Intent(ACTION_CONVERSATION_REQUEST)
                .setPackage(packageName)
                .putExtra(EXTRA_CONVERSATION_ID, requestId)
                .putExtra(EXTRA_CONVERSATION_TEXT, rawCommand.take(700))
        )
        Log.i(TAG, "La transcripción se envió al núcleo conversacional local.")
    }

    private fun speakAndResume(message: String) {
        recordDiagnosticStage("reproducir respuesta mediante TextToSpeech")
        val expectedGeneration = wakeWordCycle.beginResponse() ?: return
        val started = speechOutput.speak(message) {
            completeSpeechResponse(expectedGeneration)
        }
        if (!started) {
            recordDiagnosticStage("TTS no inició; reanudar detector")
            completeSpeechResponse(expectedGeneration)
        } else {
            // TTS completion normally resumes immediately. This is only a safety
            // timeout in case the engine never sends onDone/onError.
            mainHandler.postDelayed({
                completeSpeechResponse(expectedGeneration)
            }, 60_000L)
        }
    }

    private fun completeSpeechResponse(expectedGeneration: Long) {
        if (isDestroyed || terminalFailure || !wakeWordCycle.completeResponse(expectedGeneration)) return
        recordDiagnosticStage("respuesta terminada; reanudar detector")
        resumeWakeWordAfterResponse()
    }

    private fun resumeWakeWordAfterResponse() {
        // Let the final audio buffer drain before reopening the microphone.
        mainHandler.postDelayed({
            if (!isDestroyed && !terminalFailure) startKeywordSpotting()
        }, 350L)
    }

    private fun publishStatus() {
        sendBroadcast(
            Intent(ACTION_STATUS_CHANGED)
                .setPackage(packageName)
                .putExtra(EXTRA_RUNNING, WakeWordRuntimeState.isRunning)
                .putExtra(EXTRA_STATUS, WakeWordRuntimeState.status)
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "JARVIS · Escucha de activación",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Servicio visible que detecta la palabra Jarvis localmente."
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        isDestroyed = true
        wakeWordCycle.stop()
        if (!terminalFailure) {
            WakeWordRuntimeState.isRunning = false
            WakeWordRuntimeState.status = "Escucha de activación detenida."
            persistDiagnosticStatus(WakeWordRuntimeState.status, running = false)
        }

        val recorderToStop = audioRecord
        audioRecord = null
        runCatching { recorderToStop?.stop() }

        recognitionGeneration += 1L
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null

        val worker = spottingThread
        worker?.interrupt()
        if (worker != null && worker !== Thread.currentThread()) {
            try {
                worker.join(1_000L)
                if (worker.isAlive) {
                    Log.w(TAG, "El hilo de detección siguió activo después de 1 segundo de cierre.")
                }
            } catch (exception: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        spottingThread = null

        if (::speechOutput.isInitialized) {
            runCatching { speechOutput.release() }
        }

        if (!terminalFailure) recordDiagnosticStage("servicio detenido normalmente")
        pendingConversationTimeout?.let(mainHandler::removeCallbacks)
        pendingConversationTimeout = null
        pendingConversationRequestId = null
        mainHandler.removeCallbacksAndMessages(null)
        if (conversationReceiverRegistered) {
            runCatching { unregisterReceiver(conversationResponseReceiver) }
            conversationReceiverRegistered = false
        }
        publishStatus()
        if (foregroundStarted) {
            if (terminalFailure) {
                stopForeground(STOP_FOREGROUND_DETACH)
            } else {
                stopForeground(STOP_FOREGROUND_REMOVE)
            }
            foregroundStarted = false
        }
        super.onDestroy()
    }
}

/** Process-local status for the activity dashboard. */
object WakeWordRuntimeState {
    @Volatile var isRunning: Boolean = false
    @Volatile var status: String = "La escucha permanente está apagada."
}

package com.ar1325.jarvis.platform.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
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
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File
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

    @Volatile private var isSpotting = false
    @Volatile private var isWaitingForCommand = false
    @Volatile private var isDestroyed = false
    @Volatile private var terminalFailure = false
    @Volatile private var foregroundStarted = false

    @Volatile private var audioRecord: AudioRecord? = null
    private var spottingThread: Thread? = null
    private var recognizer: SpeechRecognizer? = null

    override fun onCreate() {
        super.onCreate()
        modelRepository = WakeWordModelRepository(this)

        val appLaunch = AppLaunchSkill(this)
        appLaunchSkill = appLaunch
        mediaPlaybackSkill = MediaPlaybackSkill(MediaSessionGateway(this), appLaunch)
        volumeSkill = AudioVolumeSkill(this)
        speechOutput = OfflineSpeechOutput(this) { }
        createNotificationChannel()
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
            promoteToForeground("Preparando detector local…")
            startKeywordSpotting()
            START_NOT_STICKY
        } catch (exception: SecurityException) {
            failAndStop(
                "Android rechazó el acceso al micrófono. Revisa los permisos de micrófono y notificaciones.",
                exception,
                startId
            )
            START_NOT_STICKY
        } catch (exception: RuntimeException) {
            failAndStop(
                "No pude iniciar el servicio de escucha: ${exception.message ?: exception.javaClass.simpleName}.",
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
            .setSmallIcon(R.drawable.ic_jarvis)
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
            builder.addAction(R.drawable.ic_jarvis, "Detener", stopPendingIntent)
        }
        return builder.build()
    }

    private fun promoteToForeground(message: String) {
        val notification = buildNotification(message)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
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
        publishStatus()
    }

    private fun failAndStop(message: String, cause: Throwable? = null, startId: Int? = null) {
        if (terminalFailure || isDestroyed) return
        terminalFailure = true
        isSpotting = false
        isWaitingForCommand = false
        WakeWordRuntimeState.isRunning = false
        WakeWordRuntimeState.status = message
        Log.e(TAG, message, cause)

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
        if (isDestroyed || isSpotting || isWaitingForCommand) return
        if (!modelRepository.isDownloaded()) {
            failAndStop("Falta uno o más archivos del detector de activación. Vuelve a descargar el detector.")
            return
        }

        isSpotting = true
        WakeWordRuntimeState.status = "Cargando el detector local…"
        updateNotification(WakeWordRuntimeState.status)

        spottingThread = thread(name = "jarvis-wake-word", start = true) {
            var spotter: KeywordSpotter? = null
            var stream: com.k2fsa.sherpa.onnx.OnlineStream? = null
            var recorder: AudioRecord? = null
            var wakeWordDetected = false
            var stage = "validar los archivos del detector"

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

                stage = "abrir el micrófono a 16 kHz"
                val minimumBuffer = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT
                )
                if (minimumBuffer <= 0) {
                    throw IllegalStateException("Android no pudo calcular el buffer de micrófono.")
                }

                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    CHANNEL_CONFIG,
                    AUDIO_FORMAT,
                    maxOf(minimumBuffer * 2, SAMPLE_RATE / 5 * 2)
                )

                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    throw IllegalStateException("AudioRecord no pudo inicializar el micrófono.")
                }

                audioRecord = recorder
                if (isDestroyed || !isSpotting) return@thread
                stage = "activar la captura del micrófono"
                recorder.startRecording()
                if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                    throw IllegalStateException("Android no confirmó el inicio de la captura de audio.")
                }
                WakeWordRuntimeState.isRunning = true
                WakeWordRuntimeState.status = "Escuchando «Jarvis» sin conexión."
                mainHandler.post { updateNotification(WakeWordRuntimeState.status) }

                stage = "procesar el audio del micrófono"
                val buffer = ShortArray(SAMPLE_RATE / 10)
                while (isSpotting && !isDestroyed) {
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
                            wakeWordDetected = true
                            isSpotting = false
                            break
                        }
                    }
                    if (wakeWordDetected) break
                }
            } catch (linkage: LinkageError) {
                if (!isDestroyed) {
                    failAndStop(
                        "No se pudo cargar la librería nativa de Sherpa-ONNX (${linkage.javaClass.simpleName}).",
                        linkage
                    )
                }
            } catch (exception: Exception) {
                if (!isDestroyed) {
                    failAndStop(
                        "Detector detenido al $stage: ${exception.message ?: exception.javaClass.simpleName}.",
                        exception
                    )
                }
            } finally {
                isSpotting = false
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

    private fun onWakeWordDetected() {
        if (isDestroyed || isWaitingForCommand) return
        isWaitingForCommand = true
        WakeWordRuntimeState.status = "Te escuché. Dime qué necesitas."
        updateNotification(WakeWordRuntimeState.status)
        startCommandRecognition()
    }

    private fun startCommandRecognition() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            !SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
        ) {
            speechOutput.speak("No hay reconocimiento de voz local disponible.")
            isWaitingForCommand = false
            mainHandler.postDelayed({ startKeywordSpotting() }, 2_000L)
            return
        }

        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: android.os.Bundle?) {
                        WakeWordRuntimeState.status = "Escuchando tu orden…"
                        updateNotification(WakeWordRuntimeState.status)
                    }

                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit

                    override fun onError(error: Int) {
                        finishCommandRecognition()
                        speechOutput.speak("No pude entenderte. Vuelve a decir Jarvis.")
                        resumeWakeWordAfterResponse()
                    }

                    override fun onResults(results: android.os.Bundle?) {
                        val command = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()

                        finishCommandRecognition()
                        if (command.isNullOrBlank()) {
                            speechOutput.speak("No entendí la orden.")
                        } else {
                            executeRecognizedCommand(command)
                        }
                        resumeWakeWordAfterResponse()
                    }

                    override fun onPartialResults(partialResults: android.os.Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: android.os.Bundle?) = Unit
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-ES")
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                }
                startListening(intent)
            }
        } catch (exception: RuntimeException) {
            finishCommandRecognition()
            speechOutput.speak("No pude iniciar el reconocimiento de voz local.")
            resumeWakeWordAfterResponse()
        }
    }

    private fun finishCommandRecognition() {
        runCatching { recognizer?.destroy() }
        recognizer = null
        isWaitingForCommand = false
    }

    private fun executeRecognizedCommand(rawCommand: String) {
        val result = when (val command = CommandRouter.route(rawCommand)) {
            AssistantCommand.PlayMedia -> mediaPlaybackSkill.execute(MediaAction.PLAY)
            AssistantCommand.PauseMedia -> mediaPlaybackSkill.execute(MediaAction.PAUSE)
            AssistantCommand.NextTrack -> mediaPlaybackSkill.execute(MediaAction.NEXT)
            AssistantCommand.PreviousTrack -> mediaPlaybackSkill.execute(MediaAction.PREVIOUS)
            AssistantCommand.VolumeUp -> volumeSkill.raise()
            AssistantCommand.VolumeDown -> volumeSkill.lower()
            AssistantCommand.EnableWifi, AssistantCommand.DisableWifi,
            is AssistantCommand.SetScreenBrightness,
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
        speechOutput.speak(result.message)
    }

    private fun resumeWakeWordAfterResponse() {
        // Give offline TTS time to finish before reopening the microphone.
        mainHandler.postDelayed({
            if (!isDestroyed && !terminalFailure) startKeywordSpotting()
        }, 3_500L)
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
        isSpotting = false
        if (!terminalFailure) {
            WakeWordRuntimeState.isRunning = false
            WakeWordRuntimeState.status = "Escucha de activación detenida."
        }

        val recorderToStop = audioRecord
        audioRecord = null
        runCatching { recorderToStop?.stop() }

        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null

        runCatching { speechOutput.release() }

        spottingThread?.interrupt()
        mainHandler.removeCallbacksAndMessages(null)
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

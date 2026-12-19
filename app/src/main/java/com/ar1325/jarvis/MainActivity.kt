package com.ar1325.jarvis

import android.Manifest
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.app.Notification
import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.ar1325.jarvis.core.commands.AssistantCommand
import com.ar1325.jarvis.core.commands.CommandRouter
import com.ar1325.jarvis.core.chat.JarvisChatMessage
import com.ar1325.jarvis.core.memory.KnowledgeCandidateExtractor
import com.ar1325.jarvis.core.memory.KnowledgeGraphRepository
import com.ar1325.jarvis.core.memory.KnowledgeGraphSnapshot
import com.ar1325.jarvis.core.memory.KnowledgeMemoryContextFormatter
import com.ar1325.jarvis.core.ai.LocalConversationFallback
import com.ar1325.jarvis.core.skills.AppLaunchSkill
import com.ar1325.jarvis.core.skills.AudioVolumeSkill
import com.ar1325.jarvis.core.skills.BatteryStatusSkill
import com.ar1325.jarvis.core.skills.MediaPlaybackSkill
import com.ar1325.jarvis.core.skills.SkillResult
import com.ar1325.jarvis.core.shizuku.PendingCommandQueue
import com.ar1325.jarvis.platform.ai.LocalAiEngine
import com.ar1325.jarvis.platform.ai.LocalModelRepository
import com.ar1325.jarvis.platform.ai.LocalModelVariant
import com.ar1325.jarvis.platform.media.MediaAction
import com.ar1325.jarvis.platform.media.MediaSessionGateway
import com.ar1325.jarvis.platform.shizuku.IJarvisUserService
import com.ar1325.jarvis.platform.shizuku.JarvisUserService
import com.ar1325.jarvis.platform.shizuku.ShizukuGateway
import com.ar1325.jarvis.platform.shizuku.ShizukuState
import com.ar1325.jarvis.platform.voice.OfflineSpeechOutput
import com.ar1325.jarvis.platform.voice.SpeechVoiceOption
import com.ar1325.jarvis.platform.voice.OnDeviceSpeechInput
import com.ar1325.jarvis.platform.voice.JarvisWakeWordService
import com.ar1325.jarvis.platform.voice.WakeWordProcessIdentity
import com.ar1325.jarvis.platform.voice.WakeWordFailureClassifier
import com.ar1325.jarvis.platform.voice.WakeWordProcessRole
import com.ar1325.jarvis.platform.voice.WakeWordModelRepository
import com.ar1325.jarvis.ui.JarvisHome
import com.ar1325.jarvis.ui.theme.JarvisTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {
    private lateinit var mediaSessionGateway: MediaSessionGateway
    private lateinit var mediaPlaybackSkill: MediaPlaybackSkill
    private lateinit var volumeSkill: AudioVolumeSkill
    private lateinit var appLaunchSkill: AppLaunchSkill
    private lateinit var speechInput: OnDeviceSpeechInput
    private lateinit var speechOutput: OfflineSpeechOutput
    private lateinit var modelRepository: LocalModelRepository
    private lateinit var localAiEngine: LocalAiEngine
    private lateinit var wakeWordRepository: WakeWordModelRepository
    private lateinit var knowledgeRepository: KnowledgeGraphRepository
    private var knowledgeSnapshot by mutableStateOf(KnowledgeGraphSnapshot.empty())

    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeWordMonitorJob: Job? = null
    private var wakeWordServiceLaunchTimeMs = 0L
    private var wakeWordCrashReported = false
    private var wakeWordAttemptPending = false
    private var wakeWordLastReportedExitTimestamp = 0L
    private val wakeWordDiagnosticsPrefs by lazy {
        getSharedPreferences("wake_word_diagnostics", MODE_PRIVATE)
    }
    private var localResponseJob: Job? = null
    private var conversationResetJob: Job? = null
    private var currentChatHistory: List<JarvisChatMessage> = emptyList()
    private var shizukuBindRequested = false
    private var remoteShizukuService: IJarvisUserService? = null
    private data class PendingShizukuCommand(
        val label: String,
        val speakResponse: Boolean,
        val operation: (IJarvisUserService) -> String
    )
    private val pendingShizukuCommands = PendingCommandQueue<PendingShizukuCommand>(
        capacity = MAX_PENDING_SHIZUKU_COMMANDS
    )
    private var shizukuCommandDrainJob: Job? = null

    companion object {
        private const val MAX_PENDING_SHIZUKU_COMMANDS = 8
    }

    private val shizukuUserServiceArgs by lazy(LazyThreadSafetyMode.NONE) {
        Shizuku.UserServiceArgs(
            ComponentName(packageName, JarvisUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("jarvis")
            .debuggable(false)
            .version(5)
    }

    private var hasNotificationAccess by mutableStateOf(false)
    private var shizukuState by mutableStateOf(ShizukuState.NOT_RUNNING)
    private var hasAssistantRole by mutableStateOf(false)
    private var isShizukuServiceConnected by mutableStateOf(false)
    private var shizukuDiagnostics by mutableStateOf("El servicio privilegiado aún no está enlazado.")
    private var isListening by mutableStateOf(false)
    private var voiceRequestId = 0L
    private var voiceRecognitionEventId by mutableStateOf(0L)
    private var selectedModel by mutableStateOf(LocalModelVariant.GEMMA_4_E2B)
    private val modelSettingsPrefs by lazy { getSharedPreferences("local_model_settings", MODE_PRIVATE) }
    private var isPreparingModel by mutableStateOf(false)
    private var isModelDownloaded by mutableStateOf(false)
    private var isModelLoaded by mutableStateOf(false)
    private var modelProgress by mutableStateOf(0)
    private var modelStatus by mutableStateOf("No hay un modelo de conversación preparado.")
    private var feedback by mutableStateOf("JARVIS está listo. Prueba «menea la chapa».")
    private var voiceStatus by mutableStateOf("El reconocimiento por voz depende del servicio disponible en el teléfono.")
    private var speechStatus by mutableStateOf("Comprobando voz de respuesta…")
    private var speechVoiceOptions by mutableStateOf<List<SpeechVoiceOption>>(emptyList())
    private var selectedSpeechVoiceId by mutableStateOf("")
    private var speechRecognitionStatus by mutableStateOf("Comprobando paquetes españoles offline…")
    private var isSpeechRecognitionReady by mutableStateOf(false)
    private var isPreparingSpeechRecognition by mutableStateOf(false)
    private var isPreparingWakeWordModel by mutableStateOf(false)
    private var isWakeWordModelDownloaded by mutableStateOf(false)
    private var wakeWordModelProgress by mutableStateOf(0)
    private var wakeWordModelStatus by mutableStateOf("Detector de activación no descargado.")
    private var isWakeWordEnabled by mutableStateOf(false)
    private var wakeWordStatus by mutableStateOf("La escucha de activación está apagada.")

    private val microphonePermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startVoiceInput()
            else {
                voiceStatus = "Permiso de micrófono denegado."
                isListening = false
            }
        }

    private val wakeWordNotificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) requestWakeWordMicrophonePermission()
            else {
                isWakeWordEnabled = false
                wakeWordStatus = "Para la escucha continua necesito permiso de notificaciones, porque el servicio debe mostrar su estado."
                feedback = wakeWordStatus
            }
        }

    private val wakeWordMicPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startWakeWordService()
            else {
                isWakeWordEnabled = false
                wakeWordStatus = "Permiso de micrófono denegado."
                feedback = wakeWordStatus
            }
        }

    private val wakeWordStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != JarvisWakeWordService.ACTION_STATUS_CHANGED) return
            val running = intent.getBooleanExtra(JarvisWakeWordService.EXTRA_RUNNING, false)
            val status = intent.getStringExtra(JarvisWakeWordService.EXTRA_STATUS)
                ?: wakeWordStatus

            isWakeWordEnabled = running
            wakeWordStatus = status
            wakeWordDiagnosticsPrefs.edit()
                .putString("last_status", status)
                .apply()

            val stoppedNormally = status.startsWith("Escucha de activación detenida")
            val failedExplicitly = WakeWordFailureClassifier.isExplicitFailure(status)
            if (!running && (stoppedNormally || failedExplicitly)) {
                wakeWordAttemptPending = false
                wakeWordDiagnosticsPrefs.edit()
                    .putBoolean("attempt_pending", false)
                    .apply()
            }
        }
    }

    private val wakeWordConversationRequestReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != JarvisWakeWordService.ACTION_CONVERSATION_REQUEST) return
            val requestId = intent.getStringExtra(JarvisWakeWordService.EXTRA_CONVERSATION_ID)
                ?.takeIf(String::isNotBlank) ?: return
            val utterance = intent.getStringExtra(JarvisWakeWordService.EXTRA_CONVERSATION_TEXT)
                ?.trim()?.takeIf(String::isNotBlank) ?: return

            voiceStatus = "Te entendí: «$utterance»"
            voiceRecognitionEventId += 1L
            feedback = "Pensando…"

            askLocalModel(utterance, speakResponse = false) { response ->
                sendBroadcast(
                    Intent(JarvisWakeWordService.ACTION_CONVERSATION_RESPONSE)
                        .setPackage(packageName)
                        .putExtra(JarvisWakeWordService.EXTRA_CONVERSATION_ID, requestId)
                        .putExtra(JarvisWakeWordService.EXTRA_CONVERSATION_TEXT, response)
                )
            }
        }
    }

    private val assistantRoleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            refreshPermissionState()
            feedback = if (hasAssistantRole) {
                "JARVIS quedó seleccionado como asistente del sistema."
            } else {
                "No se cambió el asistente predeterminado."
            }
        }

    private val shizukuBinderReceivedListener =
        Shizuku.OnBinderReceivedListener {
            runOnUiThread {
                refreshPermissionState()
                if (shizukuState == ShizukuState.READY) {
                    feedback = "Shizuku está conectado y autorizado."
                    bindShizukuUserService()
                }
            }
        }

    private val shizukuBinderDeadListener =
        Shizuku.OnBinderDeadListener {
            runOnUiThread {
                refreshPermissionState()
                remoteShizukuService = null
                shizukuBindRequested = false
                isShizukuServiceConnected = false
                shizukuDiagnostics = "Shizuku se desconectó."
                discardPendingShizukuCommands("Shizuku se desconectó")
                feedback = "Shizuku se desconectó. Las habilidades Android normales siguen disponibles."
            }
        }

    private val shizukuUserServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service == null || !service.isBinderAlive) {
                shizukuBindRequested = false
                isShizukuServiceConnected = false
                shizukuDiagnostics = "Shizuku devolvió un binder inválido."
                discardPendingShizukuCommands("Shizuku devolvió una conexión inválida")
                return
            }

            val remote = IJarvisUserService.Stub.asInterface(service)
            remoteShizukuService = remote
            shizukuBindRequested = false
            isShizukuServiceConnected = true
            shizukuDiagnostics = "Servicio conectado. Consultando identidad remota…"

            activityScope.launch(Dispatchers.IO) {
                val result = runCatching { remote.getRuntimeInfo() }
                    .getOrElse { "El servicio respondió con error: ${it.message ?: "error remoto"}." }
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    if (!isDestroyed) {
                        shizukuDiagnostics = result
                        drainPendingShizukuCommands(remote)
                    }
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            remoteShizukuService = null
            shizukuBindRequested = false
            isShizukuServiceConnected = false
            shizukuDiagnostics = "El UserService se desconectó."
            discardPendingShizukuCommands("El UserService se desconectó")
        }
    }

    private val shizukuPermissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == ShizukuGateway.PERMISSION_REQUEST_CODE) {
                refreshPermissionState()
                feedback = if (grantResult == PackageManager.PERMISSION_GRANTED) {
                    "Shizuku autorizado. Enlazando el UserService seguro…"
                } else {
                    "Shizuku no recibió autorización. Las funciones Android normales siguen disponibles."
                }
                if (grantResult == PackageManager.PERMISSION_GRANTED) bindShizukuUserService()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        wakeWordServiceLaunchTimeMs = wakeWordDiagnosticsPrefs.getLong("attempt_started_ms", 0L)
        wakeWordAttemptPending = wakeWordDiagnosticsPrefs.getBoolean("attempt_pending", false)
        wakeWordLastReportedExitTimestamp =
            wakeWordDiagnosticsPrefs.getLong("reported_exit_timestamp", 0L)
        wakeWordCrashReported = !wakeWordAttemptPending
        wakeWordStatus = wakeWordDiagnosticsPrefs.getString("last_status", null)
            ?: wakeWordStatus
        if (wakeWordAttemptPending) {
            wakeWordStatus = "Revisando el resultado del último intento de activación…"
        }

        mediaSessionGateway = MediaSessionGateway(this)
        appLaunchSkill = AppLaunchSkill(this)
        mediaPlaybackSkill = MediaPlaybackSkill(mediaSessionGateway, appLaunchSkill)
        volumeSkill = AudioVolumeSkill(this)
        speechInput = OnDeviceSpeechInput(this)
        refreshSpeechRecognitionSupport()
        speechOutput = OfflineSpeechOutput(
            context = this,
            onStatus = { status ->
                runOnUiThread { speechStatus = status }
            },
            onVoicesChanged = { voices, selectedId ->
                runOnUiThread {
                    if (!isDestroyed) {
                        speechVoiceOptions = voices
                        selectedSpeechVoiceId = selectedId.orEmpty()
                    }
                }
            }
        )

        selectedModel = LocalModelVariant.fromId(modelSettingsPrefs.getString("selected_model", null))
            ?: LocalModelVariant.GEMMA_4_E2B
        modelRepository = LocalModelRepository(this, selectedModel)
        localAiEngine = LocalAiEngine(this, modelRepository)
        wakeWordRepository = WakeWordModelRepository(this)
        knowledgeRepository = KnowledgeGraphRepository(this)
        activityScope.launch {
            runCatching { knowledgeRepository.load() }
                .onSuccess { knowledgeSnapshot = it }
                .onFailure { feedback = "No pude leer la memoria local: ${it.message ?: "error de almacenamiento"}." }
        }
        isWakeWordModelDownloaded = wakeWordRepository.isDownloaded()
        if (isWakeWordModelDownloaded) {
            wakeWordModelStatus = "Detector descargado y listo para activar."
        }
        ContextCompat.registerReceiver(
            this,
            wakeWordStatusReceiver,
            IntentFilter(JarvisWakeWordService.ACTION_STATUS_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        ContextCompat.registerReceiver(
            this,
            wakeWordConversationRequestReceiver,
            IntentFilter(JarvisWakeWordService.ACTION_CONVERSATION_REQUEST),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isModelDownloaded = modelRepository.isDownloaded()
        modelStatus = if (isModelDownloaded) {
            "${selectedModel.displayName} descargado. Pulsa «Cargar modelo» para prepararlo."
        } else {
            "${selectedModel.displayName} aún no está descargado (${selectedModel.approximateSize})."
        }

        Shizuku.addBinderReceivedListenerSticky(shizukuBinderReceivedListener)
        Shizuku.addBinderDeadListener(shizukuBinderDeadListener)
        Shizuku.addRequestPermissionResultListener(shizukuPermissionListener)
        refreshPermissionState()

        setContent {
            JarvisTheme {
                JarvisHome(
                    hasNotificationAccess = hasNotificationAccess,
                    shizukuState = shizukuState,
                    hasAssistantRole = hasAssistantRole,
                    isShizukuServiceConnected = isShizukuServiceConnected,
                    shizukuDiagnostics = shizukuDiagnostics,
                    selectedModel = selectedModel,
                    isModelDownloaded = isModelDownloaded,
                    isModelLoaded = isModelLoaded,
                    isPreparingModel = isPreparingModel,
                    modelProgress = modelProgress,
                    modelStatus = modelStatus,
                    feedback = feedback,
                    voiceStatus = voiceStatus,
                    voiceRecognitionEventId = voiceRecognitionEventId,
                    speechStatus = speechStatus,
                    speechVoiceOptions = speechVoiceOptions,
                    selectedSpeechVoiceId = selectedSpeechVoiceId,
                    speechRecognitionStatus = speechRecognitionStatus,
                    isSpeechRecognitionReady = isSpeechRecognitionReady,
                    isPreparingSpeechRecognition = isPreparingSpeechRecognition,
                    isListening = isListening,
                    isPreparingWakeWordModel = isPreparingWakeWordModel,
                    isWakeWordModelDownloaded = isWakeWordModelDownloaded,
                    wakeWordModelProgress = wakeWordModelProgress,
                    wakeWordModelStatus = wakeWordModelStatus,
                    isWakeWordEnabled = isWakeWordEnabled,
                    wakeWordStatus = wakeWordStatus,
                    knowledgeSnapshot = knowledgeSnapshot,
                    onSetKnowledgeMemoryEnabled = ::setKnowledgeMemoryEnabled,
                    onDeleteKnowledgeNode = ::deleteKnowledgeNode,
                    onClearKnowledgeMap = ::clearKnowledgeMap,
                    onOpenNotificationSettings = {
                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onRequestShizuku = ::requestShizuku,
                    onRequestAssistantRole = ::requestAssistantRole,
                    onStartVoiceInput = ::requestVoiceInput,
                    onCancelVoiceInput = ::cancelVoiceInput,
                    onPrepareSpeechRecognition = ::prepareSpanishSpeechRecognition,
                    onSelectSpeechVoice = ::selectSpeechVoice,
                    onPreviewSpeechVoice = ::previewSpeechVoice,
                    onInstallSpeechVoiceData = ::openSpeechVoiceInstaller,
                    onPrepareLocalModel = ::prepareLocalModel,
                    onSelectModel = ::selectLocalModel,
                    onPrepareWakeWordModel = ::prepareWakeWordModel,
                    onToggleWakeWord = ::toggleWakeWord,
                    onResetConversation = ::startNewConversation,
                    onRestoreConversation = ::restoreConversation,
                    onChatHistoryChanged = { currentChatHistory = it },
                    onCopyResponse = ::copyResponse,
                    onSpeakResponse = ::speakResponse,
                    onExportChat = ::copyResponse,
                    onRunCommand = { command -> runCommand(command, speakResponse = false) }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        wakeWordMonitorJob?.cancel()
        wakeWordMonitorJob = activityScope.launch {
            while (isActive) {
                refreshWakeWordStateFromSystem()
                delay(2_500L)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::mediaSessionGateway.isInitialized) refreshPermissionState()
        if (::speechOutput.isInitialized) speechOutput.refreshVoices()
        if (::speechInput.isInitialized && !isPreparingSpeechRecognition &&
            !isListening && !isWakeWordEnabled
        ) refreshSpeechRecognitionSupport()
        if (::wakeWordRepository.isInitialized) {
            isWakeWordModelDownloaded = wakeWordRepository.isDownloaded()
            refreshWakeWordStateFromSystem()
        }
    }

    override fun onStop() {
        wakeWordMonitorJob?.cancel()
        wakeWordMonitorJob = null
        voiceRequestId += 1L
        if (isListening && ::speechInput.isInitialized) {
            speechInput.cancel()
            isListening = false
            voiceStatus = "Reconocimiento detenido al salir de JARVIS."
        }
        super.onStop()
    }

    @Suppress("DEPRECATION")
    private fun refreshWakeWordStateFromSystem() {
        val serviceRunning = runCatching {
            getSystemService(ActivityManager::class.java)
                ?.getRunningServices(Int.MAX_VALUE)
                ?.any { it.service.className == JarvisWakeWordService::class.java.name }
                ?: false
        }.getOrDefault(false)

        val notification = runCatching {
            getSystemService(NotificationManager::class.java)
                ?.activeNotifications
                ?.firstOrNull { it.id == 7301 }
                ?.notification
        }.getOrNull()

        val notificationText = notification?.extras
            ?.getCharSequence(Notification.EXTRA_TEXT)
            ?.toString()
            .orEmpty()

        isWakeWordEnabled = serviceRunning &&
            (notification == null ||
                notification.flags and Notification.FLAG_ONGOING_EVENT != 0)

        val latestExit = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            findLatestWakeWordRelatedExit()
        } else {
            null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && latestExit != null) {
            if (latestExit.timestamp > wakeWordLastReportedExitTimestamp) {
                val savedStatus = wakeWordDiagnosticsPrefs.getString("last_status", null)
                val specificFailure = savedStatus?.takeIf(
                    WakeWordFailureClassifier::isExplicitFailure
                )
                // Preserve the actual service error instead of replacing it with a generic process exit.
                wakeWordStatus = specificFailure ?: describeProcessExit(latestExit, serviceRunning)
                wakeWordLastReportedExitTimestamp = latestExit.timestamp
                wakeWordCrashReported = true
                wakeWordAttemptPending = false
                wakeWordDiagnosticsPrefs.edit()
                    .putLong("reported_exit_timestamp", latestExit.timestamp)
                    .putBoolean("attempt_pending", false)
                    .putBoolean("exit_reported", true)
                    .putString("last_status", wakeWordStatus)
                    .apply()
            } else {
                wakeWordStatus = wakeWordDiagnosticsPrefs.getString("last_status", wakeWordStatus)
                    ?: wakeWordStatus
            }
            return
        }

        if (notificationText.isNotBlank()) {
            wakeWordStatus = notificationText
            wakeWordDiagnosticsPrefs.edit().putString("last_status", notificationText).apply()
        } else if (!serviceRunning && wakeWordAttemptPending && !wakeWordCrashReported) {
            wakeWordStatus =
                "Android no conserva un motivo de cierre para el último intento. El servicio ya no está activo."
            wakeWordAttemptPending = false
            wakeWordCrashReported = true
            wakeWordDiagnosticsPrefs.edit()
                .putBoolean("attempt_pending", false)
                .putBoolean("exit_reported", true)
                .putString("last_status", wakeWordStatus)
                .apply()
        } else if (!serviceRunning && wakeWordStatus == "Deteniendo escucha…") {
            wakeWordStatus = "Escucha de activación detenida."
            wakeWordDiagnosticsPrefs.edit().putString("last_status", wakeWordStatus).apply()
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun findLatestWakeWordRelatedExit(): ApplicationExitInfo? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R ||
            wakeWordServiceLaunchTimeMs <= 0L ||
            (!wakeWordAttemptPending && wakeWordLastReportedExitTimestamp == 0L)
        ) {
            return null
        }

        return runCatching {
            getSystemService(ActivityManager::class.java)
                ?.getHistoricalProcessExitReasons(packageName, 0, 24)
                .orEmpty()
                .asSequence()
                .filter { exit ->
                    WakeWordProcessIdentity.isWakeWordRelated(packageName, exit.processName) &&
                        exit.timestamp >= wakeWordServiceLaunchTimeMs
                }
                .maxByOrNull { it.timestamp }
        }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun describeProcessExit(
        exit: ApplicationExitInfo,
        wakeWordServiceStillRunning: Boolean
    ): String {
        val processLabel = when (
            WakeWordProcessIdentity.classify(packageName, exit.processName)
        ) {
            WakeWordProcessRole.MAIN_APP -> "proceso principal de JARVIS"
            WakeWordProcessRole.WAKE_WORD_SERVICE -> "proceso aislado de activación"
            WakeWordProcessRole.OTHER -> "otro proceso de JARVIS"
        }
        val isMainProcess = exit.processName == packageName
        val reason = when (exit.reason) {
            ApplicationExitInfo.REASON_CRASH_NATIVE ->
                "Android registró un cierre fatal de código nativo"
            ApplicationExitInfo.REASON_CRASH ->
                "Android registró una excepción no controlada"
            ApplicationExitInfo.REASON_ANR ->
                "Android terminó el proceso por falta de respuesta"
            ApplicationExitInfo.REASON_LOW_MEMORY ->
                "Android terminó el proceso por falta de memoria"
            ApplicationExitInfo.REASON_SIGNALED ->
                "Android terminó el proceso mediante una señal"
            ApplicationExitInfo.REASON_EXIT_SELF ->
                "el proceso salió por decisión de la aplicación"
            ApplicationExitInfo.REASON_USER_REQUESTED ->
                "el sistema registró un cierre solicitado por el usuario"
            ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE ->
                "el sistema cerró el proceso por un cambio de estado de la aplicación"
            ApplicationExitInfo.REASON_DEPENDENCY_DIED ->
                "el proceso terminó porque murió una dependencia"
            ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE ->
                "Android terminó el proceso por uso excesivo de recursos"
            ApplicationExitInfo.REASON_FREEZER ->
                "Android terminó el proceso por una condición del congelador de aplicaciones"
            ApplicationExitInfo.REASON_INITIALIZATION_FAILURE ->
                "Android terminó el proceso durante su inicialización"
            ApplicationExitInfo.REASON_PERMISSION_CHANGE ->
                "Android terminó el proceso después de un cambio de permisos"
            ApplicationExitInfo.REASON_PACKAGE_UPDATED ->
                "Android terminó el proceso tras actualizar la aplicación"
            else ->
                "Android registró el fin del proceso (código ${exit.reason})"
        }

        val memory = if (exit.pss > 0L || exit.rss > 0L) {
            " Memoria al salir: PSS ${exit.pss / 1024L} MiB, RSS ${exit.rss / 1024L} MiB."
        } else {
            ""
        }
        val traceAvailable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { exit.traceInputStream?.use { true } ?: false }.getOrDefault(false)
        } else {
            false
        }
        val trace = if (traceAvailable) {
            " Android conserva una traza del proceso para análisis."
        } else {
            ""
        }
        val exitStatus = if (exit.reason == ApplicationExitInfo.REASON_SIGNALED) {
            " Señal del sistema: ${exit.status}."
        } else {
            ""
        }
        val detail = exit.description?.takeIf { it.isNotBlank() }?.take(150)
            ?.let { " Detalle: $it" }.orEmpty()
        val serviceState = if (isMainProcess && wakeWordServiceStillRunning) {
            " El servicio de voz sigue activo."
        } else if (isMainProcess) {
            " El servicio de voz también está detenido."
        } else {
            ""
        }
        val diagnosticStage = wakeWordDiagnosticsPrefs
            .getString("failed_stage", null)
            ?.takeIf(String::isNotBlank)
            ?: wakeWordDiagnosticsPrefs.getString("active_stage", null)
        val stageDetail = diagnosticStage?.let { " Última etapa registrada: $it." }.orEmpty()
        return "Salida del $processLabel: $reason.$exitStatus$memory$trace$detail$stageDetail$serviceState"
    }

    override fun onDestroy() {
        localResponseJob?.cancel()
        conversationResetJob?.cancel()
        if (::speechInput.isInitialized) speechInput.release()
        if (::speechOutput.isInitialized) speechOutput.release()
        if (::localAiEngine.isInitialized) {
            CoroutineScope(Dispatchers.IO).launch { localAiEngine.unload() }
        }
        if (shizukuBindRequested || isShizukuServiceConnected) {
            runCatching {
                Shizuku.unbindUserService(shizukuUserServiceArgs, shizukuUserServiceConnection, true)
            }
        }
        remoteShizukuService = null
        isShizukuServiceConnected = false
        pendingShizukuCommands.clear()
        runCatching { unregisterReceiver(wakeWordStatusReceiver) }
        runCatching { unregisterReceiver(wakeWordConversationRequestReceiver) }
        Shizuku.removeBinderReceivedListener(shizukuBinderReceivedListener)
        Shizuku.removeBinderDeadListener(shizukuBinderDeadListener)
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionListener)
        activityScope.cancel()
        super.onDestroy()
    }

    private fun refreshPermissionState() {
        hasNotificationAccess = mediaSessionGateway.hasNotificationAccess()
        shizukuState = ShizukuGateway.state()
        hasAssistantRole = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_ASSISTANT)
        } else {
            false
        }

        // Shizuku may already be authorized before JARVIS returns to the foreground.
        if (shizukuState == ShizukuState.READY &&
            !isShizukuServiceConnected &&
            !shizukuBindRequested
        ) {
            bindShizukuUserService()
        }
    }

    private fun requestShizuku() {
        refreshPermissionState()
        when (shizukuState) {
            ShizukuState.READY -> bindShizukuUserService()
            ShizukuState.PERMISSION_REQUIRED -> feedback = ShizukuGateway.requestPermission()
            ShizukuState.NOT_RUNNING -> {
                feedback = ShizukuGateway.requestPermission()
                val launchIntent = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                if (launchIntent != null) startActivity(launchIntent)
                else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shizuku.rikka.app/download/")))
            }
            ShizukuState.UNSUPPORTED -> feedback = ShizukuGateway.requestPermission()
            ShizukuState.ERROR -> feedback = ShizukuGateway.requestPermission()
        }
    }

    private fun bindShizukuUserService() {
        if (isShizukuServiceConnected || shizukuBindRequested) return
        if (ShizukuGateway.state() != ShizukuState.READY) {
            feedback = "Shizuku debe estar iniciado y autorizado antes de enlazar su servicio."
            refreshPermissionState()
            return
        }

        shizukuBindRequested = true
        shizukuDiagnostics = "Solicitando el UserService de JARVIS…"
        try {
            Shizuku.bindUserService(shizukuUserServiceArgs, shizukuUserServiceConnection)
            feedback = "Conectando el servicio privilegiado de JARVIS."
        } catch (exception: RuntimeException) {
            shizukuBindRequested = false
            shizukuDiagnostics = "No pude enlazar el UserService: ${exception.message ?: "error desconocido"}."
            discardPendingShizukuCommands("No se pudo enlazar el UserService")
            feedback = shizukuDiagnostics
        }
    }

    private fun requestAssistantRole() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            feedback = "Android no ofrece el rol de asistente del sistema en esta versión."
            return
        }
        val manager = getSystemService(RoleManager::class.java)
        if (!manager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
            feedback = "Este dispositivo no expone el rol de asistente mediante RoleManager."
            return
        }
        assistantRoleLauncher.launch(manager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT))
    }

    private fun requestVoiceInput() {
        refreshWakeWordStateFromSystem()
        if (!isSpeechRecognitionReady) {
            voiceStatus = "Primero necesito preparar el modelo español de reconocimiento offline."
            prepareSpanishSpeechRecognition()
            return
        }
        if (isWakeWordEnabled) {
            voiceStatus = "La escucha continua ya está usando el micrófono. Detén «Jarvis» antes de iniciar otra escucha."
            feedback = voiceStatus
            return
        }
        if (!speechInput.isAvailable()) {
            voiceStatus = "No hay un servicio de reconocimiento de voz disponible."
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        startVoiceInput()
    }

    private fun refreshSpeechRecognitionSupport() {
        speechInput.checkSpanishModelSupport { status ->
            if (isDestroyed) return@checkSpanishModelSupport
            isSpeechRecognitionReady = status.installedLanguage != null
            speechRecognitionStatus = status.message
        }
    }

    private fun prepareSpanishSpeechRecognition() {
        if (isPreparingSpeechRecognition) return
        if (!speechInput.isAvailable()) {
            speechRecognitionStatus =
                "Este teléfono no ofrece un reconocedor offline compatible. JARVIS no usará uno en la nube."
            feedback = speechRecognitionStatus
            return
        }

        isPreparingSpeechRecognition = true
        speechRecognitionStatus = "Comprobando los idiomas disponibles…"
        speechInput.prepareSpanishOfflineModel(
            onStatus = { message ->
                runOnUiThread {
                    if (!isDestroyed) speechRecognitionStatus = message
                }
            },
            onFinished = { ready, message ->
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    isPreparingSpeechRecognition = false
                    isSpeechRecognitionReady = ready
                    speechRecognitionStatus = message
                    feedback = message
                    // A successful ModelDownloadListener callback confirms the package is ready.
                }
            }
        )
    }

    private fun startVoiceInput() {
        val requestId = ++voiceRequestId
        isListening = true
        voiceStatus = "Preparando reconocimiento…"
        val started = speechInput.start(
            onReady = {
                runOnUiThread {
                    if (!isDestroyed && requestId == voiceRequestId) {
                        voiceStatus = "Escuchando. Habla ahora."
                    }
                }
            },
            onResult = { recognized ->
                runOnUiThread {
                    if (!isDestroyed && requestId == voiceRequestId) {
                        voiceStatus = "Te entendí: «$recognized»"
                        voiceRecognitionEventId += 1L
                        runCommand(recognized, speakResponse = true)
                    }
                }
            },
            onFailure = { error ->
                runOnUiThread {
                    if (!isDestroyed && requestId == voiceRequestId) {
                        voiceStatus = error
                        if (error.contains("Falta descargar el modelo de reconocimiento español")) {
                            isSpeechRecognitionReady = false
                            speechRecognitionStatus = error
                        }
                        feedback = error
                    }
                }
            },
            onFinished = {
                runOnUiThread {
                    if (!isDestroyed && requestId == voiceRequestId) isListening = false
                }
            }
        )
        if (!started && requestId == voiceRequestId) isListening = false
    }

    private fun cancelVoiceInput() {
        voiceRequestId += 1L
        if (::speechInput.isInitialized) speechInput.cancel()
        isListening = false
        voiceStatus = "Reconocimiento cancelado."
    }

    private fun prepareWakeWordModel() {
        if (isPreparingWakeWordModel || isWakeWordModelDownloaded) return

        activityScope.launch {
            isPreparingWakeWordModel = true
            try {
                wakeWordModelStatus = "Descargando detector español de activación…"
                wakeWordModelProgress = 0
                wakeWordRepository.download { progress ->
                    runOnUiThread {
                        wakeWordModelProgress =
                            (progress.completedFiles * 100) / progress.totalFiles
                        wakeWordModelStatus =
                            "Descargando ${progress.fileName} (${progress.completedFiles}/${progress.totalFiles})…"
                    }
                }
                isWakeWordModelDownloaded = wakeWordRepository.isDownloaded()
                wakeWordModelStatus = "Detector español descargado. Ya puedes activar «Jarvis»."
                feedback = wakeWordModelStatus
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                wakeWordModelStatus =
                    "No pude descargar el detector: ${exception.message ?: "error desconocido"}."
                feedback = wakeWordModelStatus
            } finally {
                isPreparingWakeWordModel = false
            }
        }
    }

    private fun toggleWakeWord() {
        if (isWakeWordEnabled) {
            stopService(Intent(this, JarvisWakeWordService::class.java))
            isWakeWordEnabled = false
            wakeWordStatus = "Deteniendo escucha…"
            feedback = "JARVIS dejará de escuchar la palabra de activación."
            return
        }

        if (!isSpeechRecognitionReady) {
            feedback = "Antes de activar «Jarvis», prepara el modelo español de reconocimiento offline."
            prepareSpanishSpeechRecognition()
            return
        }

        if (!wakeWordRepository.isDownloaded()) {
            feedback = "Primero descarga el detector español de activación."
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            wakeWordNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }

        requestWakeWordMicrophonePermission()
    }

    private fun requestWakeWordMicrophonePermission() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            wakeWordMicPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        startWakeWordService()
    }

    private fun startWakeWordService() {
        if (isListening) cancelVoiceInput()
        if (!wakeWordRepository.isDownloaded()) {
            feedback = "El detector de activación no está descargado."
            return
        }

        val serviceIntent = Intent(this, JarvisWakeWordService::class.java)
            .setAction(JarvisWakeWordService.ACTION_START)

        try {
            isWakeWordEnabled = false
            wakeWordCrashReported = false
            wakeWordAttemptPending = true
            wakeWordServiceLaunchTimeMs = System.currentTimeMillis()
            wakeWordLastReportedExitTimestamp = 0L
            wakeWordStatus = "Android está iniciando el servicio y preparando Sherpa-ONNX…"
            val attemptStateSaved = wakeWordDiagnosticsPrefs.edit()
                .putLong("attempt_started_ms", wakeWordServiceLaunchTimeMs)
                .putLong("reported_exit_timestamp", 0L)
                .putBoolean("attempt_pending", true)
                .putBoolean("exit_reported", false)
                .putString("last_status", wakeWordStatus)
                .commit()
            if (!attemptStateSaved) {
                wakeWordStatus = "No pude guardar el registro de diagnóstico antes de iniciar el servicio."
            }
            ContextCompat.startForegroundService(this, serviceIntent)
            feedback = if (attemptStateSaved) {
                "JARVIS está preparando la detección de «Jarvis»."
            } else {
                wakeWordStatus
            }
        } catch (exception: RuntimeException) {
            isWakeWordEnabled = false
            wakeWordAttemptPending = false
            wakeWordStatus = "Android no permitió iniciar el micrófono: ${exception.message ?: "error del sistema"}."
            wakeWordDiagnosticsPrefs.edit()
                .putBoolean("attempt_pending", false)
                .putString("last_status", wakeWordStatus)
                .apply()
            feedback = wakeWordStatus
        }
    }

    private fun selectLocalModel(variant: LocalModelVariant) {
        if (variant == selectedModel || isPreparingModel) return

        localResponseJob?.cancel()
        conversationResetJob?.cancel()
        activityScope.launch {
            isPreparingModel = true
            modelStatus = "Liberando el modelo actual antes de cambiar…"
            try {
                if (::localAiEngine.isInitialized) {
                    localAiEngine.unload()
                }
                isModelLoaded = false
                selectedModel = variant
                modelSettingsPrefs.edit().putString("selected_model", variant.id).apply()
                modelRepository = LocalModelRepository(this@MainActivity, variant)
                localAiEngine = LocalAiEngine(this@MainActivity, modelRepository)
                localAiEngine.restoreConversation(currentChatHistory)
                isModelDownloaded = modelRepository.isDownloaded()
                modelProgress = 0
                modelStatus = if (isModelDownloaded) {
                    "${variant.displayName} ya está descargado. Puedes cargarlo."
                } else {
                    "${variant.displayName} requiere una descarga de ${variant.approximateSize}."
                }
                feedback = "Modelo seleccionado: ${variant.displayName}."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                modelStatus = "No pude cambiar de modelo: ${exception.message ?: "error desconocido"}."
                feedback = modelStatus
            } finally {
                isPreparingModel = false
            }
        }
    }

    private fun prepareLocalModel() {
        if (isPreparingModel || isModelLoaded) return

        activityScope.launch {
            isPreparingModel = true
            try {
                if (!modelRepository.isDownloaded()) {
                    modelStatus = "Descargando ${selectedModel.displayName} (${selectedModel.approximateSize})…"
                    modelProgress = 0
                    modelRepository.download { progress ->
                        activityScope.launch {
                            modelProgress = progress.percent ?: 0
                            modelStatus = if (progress.percent != null) {
                                "Descargando ${selectedModel.displayName}: ${progress.percent}%"
                            } else {
                                "Descargados ${progress.downloadedMiB} MiB de ${progress.totalMiB} MiB…"
                            }
                        }
                    }
                    isModelDownloaded = modelRepository.isDownloaded()
                }

                modelStatus = "Preparando ${selectedModel.displayName}. La primera carga puede tardar…"
                localAiEngine.load()
                isModelLoaded = true
                modelStatus = "${selectedModel.displayName} está listo para conversar."
                feedback = "${selectedModel.displayName} listo."
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                modelStatus = "No pude preparar ${selectedModel.displayName}: ${exception.message ?: "error desconocido"}."
                feedback = modelStatus
            } finally {
                isPreparingModel = false
            }
        }
    }

    private fun runCommand(rawCommand: String, speakResponse: Boolean) {
        feedback = "Procesando orden…"
        when (val command = CommandRouter.route(rawCommand)) {
            AssistantCommand.PlayMedia -> showSkillResult(mediaPlaybackSkill.execute(MediaAction.PLAY), speakResponse)
            AssistantCommand.PauseMedia -> showSkillResult(mediaPlaybackSkill.execute(MediaAction.PAUSE), speakResponse)
            AssistantCommand.NextTrack -> showSkillResult(mediaPlaybackSkill.execute(MediaAction.NEXT), speakResponse)
            AssistantCommand.PreviousTrack -> showSkillResult(mediaPlaybackSkill.execute(MediaAction.PREVIOUS), speakResponse)
            AssistantCommand.VolumeUp -> showSkillResult(volumeSkill.raise(), speakResponse)
            AssistantCommand.VolumeDown -> showSkillResult(volumeSkill.lower(), speakResponse)
            AssistantCommand.EnableWifi -> executeWifiCommand(true, speakResponse)
            AssistantCommand.DisableWifi -> executeWifiCommand(false, speakResponse)
            is AssistantCommand.SetScreenBrightness -> executeShizukuCommand("Ajustando el brillo", speakResponse) {
                it.setScreenBrightness(command.percent)
            }
            is AssistantCommand.AdjustScreenBrightness -> executeShizukuCommand("Ajustando el brillo", speakResponse) {
                it.adjustScreenBrightness(command.deltaPercent)
            }
            is AssistantCommand.SetBatterySaverEnabled -> executeShizukuCommand("Cambiando el ahorro de batería", speakResponse) {
                it.setBatterySaverEnabled(command.enabled)
            }
            is AssistantCommand.SetAutoRotateEnabled -> executeShizukuCommand("Cambiando la rotación automática", speakResponse) {
                it.setAutoRotateEnabled(command.enabled)
            }
            is AssistantCommand.SetAutoBrightnessEnabled -> executeShizukuCommand("Cambiando el brillo automático", speakResponse) {
                it.setAutoBrightnessEnabled(command.enabled)
            }
            AssistantCommand.GetBatteryStatus -> showSkillResult(BatteryStatusSkill(this).read(), speakResponse)
            is AssistantCommand.OpenApp -> showSkillResult(appLaunchSkill.execute(command.appName), speakResponse)
            is AssistantCommand.Unknown -> askLocalModel(rawCommand, speakResponse)
        }
    }

    private fun executeWifiCommand(enabled: Boolean, speakResponse: Boolean) {
        executeShizukuCommand(
            if (enabled) "Activando Wi-Fi" else "Desactivando Wi-Fi",
            speakResponse
        ) {
            it.setWifiEnabled(enabled)
        }
    }

    private fun executeShizukuCommand(
        actionLabel: String,
        speakResponse: Boolean,
        operation: (IJarvisUserService) -> String
    ) {
        val state = ShizukuGateway.state()
        if (state != ShizukuState.READY) {
            feedback = when (state) {
                ShizukuState.NOT_RUNNING ->
                    "Shizuku no está iniciado. Ábrelo e inicia su servicio mediante depuración inalámbrica."
                ShizukuState.PERMISSION_REQUIRED ->
                    "JARVIS todavía no tiene autorización de Shizuku. Autoriza el acceso y vuelve a intentarlo."
                ShizukuState.UNSUPPORTED -> "La versión de Shizuku no es compatible. Actualízala."
                ShizukuState.ERROR -> "No pude consultar el estado de Shizuku."
                ShizukuState.READY -> "Shizuku está listo."
            }
            if (state == ShizukuState.PERMISSION_REQUIRED) requestShizuku()
            if (speakResponse) speechOutput.speak(feedback)
            return
        }

        val command = PendingShizukuCommand(actionLabel, speakResponse, operation)
        if (!pendingShizukuCommands.enqueue(command)) {
            feedback = "La cola de Shizuku está llena. Espera a que termine una operación antes de enviar otra."
            if (speakResponse) speechOutput.speak(feedback)
            return
        }

        val remote = remoteShizukuService
        if (isShizukuServiceConnected && remote != null) {
            drainPendingShizukuCommands(remote)
        } else {
            feedback = "Orden guardada. Solicitando a Shizuku la conexión segura para $actionLabel…"
            bindShizukuUserService()
        }
    }

    private fun drainPendingShizukuCommands(remote: IJarvisUserService) {
        if (shizukuCommandDrainJob?.isActive == true ||
            pendingShizukuCommands.isEmpty
        ) return

        shizukuCommandDrainJob = activityScope.launch {
            while (!isDestroyed && !pendingShizukuCommands.isEmpty) {
                val serviceStillValid = isShizukuServiceConnected &&
                    remoteShizukuService === remote &&
                    runCatching { remote.asBinder().isBinderAlive }.getOrDefault(false)
                if (!serviceStillValid) {
                    discardPendingShizukuCommands("La conexión de Shizuku cambió durante la cola")
                    break
                }

                val command = pendingShizukuCommands.removeNext() ?: continue
                feedback = "Procesando orden…"
                val result = kotlinx.coroutines.withContext(Dispatchers.IO) {
                    runCatching { command.operation(remote) }
                        .getOrElse {
                            "La operación falló: ${it.message ?: "Shizuku se desconectó"}."
                        }
                }

                if (isDestroyed) break
                feedback = result
                if (command.speakResponse) speechOutput.speak(result)
            }
        }
    }

    private fun discardPendingShizukuCommands(reason: String) {
        val discarded = pendingShizukuCommands.clear()
        if (discarded > 0 && !isDestroyed) {
            feedback = "$reason. Se descartaron $discarded órdenes pendientes por seguridad."
        }
    }

    private fun showSkillResult(result: SkillResult, speakResponse: Boolean) {
        feedback = result.message
        if (speakResponse) speechOutput.speak(result.message)
    }

    private fun copyResponse(text: String) {
        val clipboard = getSystemService(ClipboardManager::class.java)
        if (clipboard == null) {
            Toast.makeText(this, "No pude copiar la respuesta.", Toast.LENGTH_SHORT).show()
            return
        }
        clipboard.setPrimaryClip(ClipData.newPlainText("Respuesta de JARVIS", text))
        Toast.makeText(this, "Contenido copiado", Toast.LENGTH_SHORT).show()
    }

    private fun speakResponse(text: String) {
        if (!::speechOutput.isInitialized || !speechOutput.speak(text)) {
            Toast.makeText(this, "No hay una voz española disponible.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun selectSpeechVoice(voiceId: String) {
        if (!speechOutput.selectVoice(voiceId)) {
            feedback = "No pude cambiar la voz de JARVIS."
        }
    }

    private fun previewSpeechVoice() {
        speakResponse("Hola. Soy JARVIS. ¿En qué puedo ayudarte?")
    }

    private fun openSpeechVoiceInstaller() {
        try {
            startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA))
        } catch (exception: RuntimeException) {
            feedback = "No pude abrir el administrador de voces del teléfono: ${exception.message ?: "opción no disponible"}."
        }
    }

    private fun startNewConversation() {
        currentChatHistory = emptyList()
        localResponseJob?.cancel()
        val hadLoadedModel = localAiEngine.isLoaded
        conversationResetJob = activityScope.launch {
            try {
                localAiEngine.resetConversation()
                feedback = if (hadLoadedModel) {
                    "Conversación nueva. El contexto anterior del modelo local se reinició."
                } else {
                    "Conversación nueva."
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                feedback = "No pude reiniciar la conversación: ${exception.message ?: "error desconocido"}."
            }
        }
    }

    private fun restoreConversation(messages: List<JarvisChatMessage>) {
        currentChatHistory = messages.toList()
        localResponseJob?.cancel()
        conversationResetJob?.cancel()
        conversationResetJob = activityScope.launch {
            try {
                localAiEngine.restoreConversation(currentChatHistory)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                modelStatus =
                    "No pude recuperar el contexto de este chat: ${exception.message ?: "error desconocido"}."
            }
        }
    }

    private fun askLocalModel(
        prompt: String,
        speakResponse: Boolean,
        onCompleted: ((String) -> Unit)? = null
    ) {
        LocalConversationFallback.answerIfKnown(prompt)?.let { answer ->
            feedback = answer
            if (speakResponse) speechOutput.speak(answer)
            onCompleted?.invoke(answer)
            captureKnowledgeFromPrompt(prompt)
            return
        }

        if (!localAiEngine.isLoaded) {
            feedback = if (isModelDownloaded) {
                "El modelo está descargado, pero falta prepararlo desde Herramientas."
            } else {
                "No reconozco esa orden. Prepara un modelo de conversación desde Herramientas."
            }
            if (speakResponse) speechOutput.speak(feedback)
            onCompleted?.invoke(feedback)
            captureKnowledgeFromPrompt(prompt)
            return
        }

        localResponseJob?.cancel()
        localResponseJob = activityScope.launch {
            try {
                conversationResetJob?.join()
                feedback = "Pensando…"
                val answer = localAiEngine.respond(prompt, KnowledgeMemoryContextFormatter.format(knowledgeSnapshot, query = prompt))
                feedback = answer
                if (speakResponse) speechOutput.speak(answer)
                onCompleted?.invoke(answer)
                captureKnowledgeFromPrompt(prompt)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (exception: Exception) {
                feedback = "El modelo tuvo un problema: ${exception.message ?: "error desconocido"}."
                if (speakResponse) speechOutput.speak(feedback)
                onCompleted?.invoke(feedback)
                captureKnowledgeFromPrompt(prompt)
            }
        }
    }

    private fun captureKnowledgeFromPrompt(prompt: String) {
        if (!::knowledgeRepository.isInitialized || !knowledgeSnapshot.memoryEnabled) return

        activityScope.launch {
            val directCandidates = KnowledgeCandidateExtractor.fromExplicitText(prompt)
            if (directCandidates.isEmpty() &&
                !KnowledgeCandidateExtractor.mayContainExplicitMemorySignal(prompt)
            ) return@launch

            val candidates = if (directCandidates.isNotEmpty()) {
                directCandidates
            } else {
                try {
                    localAiEngine.extractKnowledge(prompt)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    KnowledgeCandidateExtractor.fromExplicitText(prompt)
                }
            }
            if (candidates.isEmpty() || !knowledgeSnapshot.memoryEnabled) return@launch

            runCatching { knowledgeRepository.merge(candidates) }
                .onSuccess { knowledgeSnapshot = it }
                .onFailure {
                    feedback = "No pude guardar una rama del mapa: ${it.message ?: "error local"}."
                }
        }
    }

    private fun setKnowledgeMemoryEnabled(enabled: Boolean) {
        if (!::knowledgeRepository.isInitialized) return
        activityScope.launch {
            runCatching { knowledgeRepository.setMemoryEnabled(enabled) }
                .onSuccess { knowledgeSnapshot = it }
                .onFailure { feedback = "No pude cambiar la memoria automática." }
        }
    }

    private fun deleteKnowledgeNode(nodeId: String) {
        if (!::knowledgeRepository.isInitialized) return
        activityScope.launch {
            runCatching { knowledgeRepository.deleteNode(nodeId) }
                .onSuccess { knowledgeSnapshot = it }
                .onFailure { feedback = "No pude eliminar esa rama." }
        }
    }

    private fun clearKnowledgeMap() {
        if (!::knowledgeRepository.isInitialized) return
        activityScope.launch {
            runCatching { knowledgeRepository.clear() }
                .onSuccess { knowledgeSnapshot = it }
                .onFailure { feedback = "No pude borrar el mapa local." }
        }
    }
}

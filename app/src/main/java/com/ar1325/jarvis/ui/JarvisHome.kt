package com.ar1325.jarvis.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ar1325.jarvis.platform.ai.LocalModelVariant
import com.ar1325.jarvis.platform.shizuku.ShizukuState
import com.ar1325.jarvis.platform.voice.SpeechVoiceOption
import kotlinx.coroutines.launch

private val Background = Color(0xFF070D14)
private val Accent = Color(0xFF66D9FF)
private val Muted = Color(0xFF9BB0C0)
private val Glass = Color(0xFF132231)

private data class ChatMessage(val text: String, val fromUser: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JarvisHome(
    hasNotificationAccess: Boolean,
    shizukuState: ShizukuState,
    hasAssistantRole: Boolean,
    isShizukuServiceConnected: Boolean,
    shizukuDiagnostics: String,
    selectedModel: LocalModelVariant,
    isModelDownloaded: Boolean,
    isModelLoaded: Boolean,
    isPreparingModel: Boolean,
    modelProgress: Int,
    modelStatus: String,
    feedback: String,
    voiceStatus: String,
    speechStatus: String,
    speechVoiceOptions: List<SpeechVoiceOption>,
    selectedSpeechVoiceId: String,
    speechRecognitionStatus: String,
    isSpeechRecognitionReady: Boolean,
    isPreparingSpeechRecognition: Boolean,
    isListening: Boolean,
    isPreparingWakeWordModel: Boolean,
    isWakeWordModelDownloaded: Boolean,
    wakeWordModelProgress: Int,
    wakeWordModelStatus: String,
    isWakeWordEnabled: Boolean,
    wakeWordStatus: String,
    onOpenNotificationSettings: () -> Unit,
    onRequestShizuku: () -> Unit,
    onRequestAssistantRole: () -> Unit,
    onStartVoiceInput: () -> Unit,
    onCancelVoiceInput: () -> Unit,
    onPrepareSpeechRecognition: () -> Unit,
    onSelectSpeechVoice: (String) -> Unit,
    onPreviewSpeechVoice: () -> Unit,
    onInstallSpeechVoiceData: () -> Unit,
    onPrepareLocalModel: () -> Unit,
    onSelectModel: (LocalModelVariant) -> Unit,
    onPrepareWakeWordModel: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onResetConversation: () -> Unit,
    onCopyResponse: (String) -> Unit,
    onSpeakResponse: (String) -> Unit,
    onRunCommand: (String) -> Unit
) {
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val messages = remember { mutableStateListOf<ChatMessage>() }
    var command by remember { mutableStateOf("") }
    var awaitingReply by remember { mutableStateOf(false) }

    fun submit(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return
        messages.add(ChatMessage(text, true))
        command = ""
        awaitingReply = true
        keyboard?.hide()
        onRunCommand(text)
    }

    LaunchedEffect(feedback, awaitingReply) {
        if (awaitingReply && feedback.isNotBlank() &&
            feedback != "Procesando orden…" &&
            feedback != "Pensando…" &&
            !feedback.startsWith("Solicitando a Shizuku ")
        ) {
            messages.add(ChatMessage(feedback, false))
            awaitingReply = false
        }
    }

    LaunchedEffect(voiceStatus) {
        val prefix = "Te entendí: «"
        if (voiceStatus.startsWith(prefix)) {
            val text = voiceStatus.removePrefix(prefix).substringBeforeLast("»").trim()
            if (text.isNotEmpty()) {
                messages.add(ChatMessage(text, true))
                awaitingReply = true
            }
        }
    }

    LaunchedEffect(messages.size, awaitingReply) {
        val count = messages.size + if (awaitingReply) 1 else 0
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFF0B1520),
                drawerContentColor = Color.White
            ) {
                ToolDrawer(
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
                    voiceStatus = voiceStatus,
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
                    onClose = { scope.launch { drawerState.close() } },
                    onNewChat = {
                        messages.clear()
                        awaitingReply = false
                        command = ""
                        onResetConversation()
                        scope.launch { drawerState.close() }
                    },
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onRequestShizuku = onRequestShizuku,
                    onRequestAssistantRole = onRequestAssistantRole,
                    onStartVoiceInput = onStartVoiceInput,
                    onCancelVoiceInput = onCancelVoiceInput,
                    onPrepareSpeechRecognition = onPrepareSpeechRecognition,
                    onSelectSpeechVoice = onSelectSpeechVoice,
                    onPreviewSpeechVoice = onPreviewSpeechVoice,
                    onInstallSpeechVoiceData = onInstallSpeechVoiceData,
                    onPrepareLocalModel = onPrepareLocalModel,
                    onSelectModel = onSelectModel,
                    onPrepareWakeWordModel = onPrepareWakeWordModel,
                    onToggleWakeWord = onToggleWakeWord
                )
            }
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF09131E), Background, Color(0xFF0B1723))
                    )
                )
        ) {
            Box(
                Modifier
                    .size(240.dp)
                    .offset(x = 170.dp, y = 100.dp)
                    .blur(72.dp)
                    .background(Color(0xFF168BBF).copy(alpha = 0.10f), CircleShape)
            )
            Box(
                Modifier
                    .size(190.dp)
                    .offset(x = (-90).dp, y = 420.dp)
                    .blur(70.dp)
                    .background(Color(0xFF267CB0).copy(alpha = 0.08f), CircleShape)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                TopBar(
                    isModelLoaded = isModelLoaded,
                    isWakeWordEnabled = isWakeWordEnabled,
                    onOpenDrawer = { scope.launch { drawerState.open() } }
                )

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = listState,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 18.dp, end = 18.dp, top = 22.dp, bottom = 22.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            WelcomeContent(
                                isModelLoaded = isModelLoaded,
                                isModelDownloaded = isModelDownloaded,
                                onPrompt = ::submit
                            )
                        }
                    } else {
                        itemsIndexed(messages) { _, message ->
                            MessageBubble(message, onCopyResponse, onSpeakResponse)
                        }
                    }
                    if (awaitingReply) item { TypingIndicator() }
                }

                Composer(
                    value = command,
                    onValueChange = { command = it },
                    isListening = isListening,
                    onMic = {
                        when {
                            isListening -> onCancelVoiceInput()
                            !isSpeechRecognitionReady -> {
                                scope.launch { drawerState.open() }
                                onPrepareSpeechRecognition()
                            }
                            else -> onStartVoiceInput()
                        }
                    },
                    onSend = { submit(command) }
                )

            }
        }
    }
}

@Composable
private fun TopBar(isModelLoaded: Boolean, isWakeWordEnabled: Boolean, onOpenDrawer: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        GlassIconButton("☰", "Abrir herramientas", onClick = onOpenDrawer)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("JARVIS", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.2.sp)
            Text("ASISTENTE PERSONAL", color = Muted, fontSize = 10.sp, letterSpacing = 1.0.sp)
        }
        StatusChip(if (isModelLoaded) "IA LISTA" else "LISTO", isModelLoaded)
        if (isWakeWordEnabled) StatusChip("MIC", true)
    }
}

@Composable
private fun WelcomeContent(isModelLoaded: Boolean, isModelDownloaded: Boolean, onPrompt: (String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(19.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Accent.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, Accent.copy(alpha = 0.16f))
        ) {
            Text("J", Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = Accent, fontSize = 29.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("¿Qué hacemos\nhoy?", color = Color.White, fontSize = 34.sp, lineHeight = 39.sp, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    isModelLoaded -> "Estoy listo. Pregunta, conversa o dame una orden."
                    isModelDownloaded -> "El modelo está descargado. Puedes cargarlo desde Herramientas."
                    else -> "Puedo ayudarte con el teléfono, organizar tareas y conversar contigo."
                },
                color = Muted, fontSize = 14.sp, lineHeight = 21.sp
            )
        }
        Text("ACCESOS RÁPIDOS", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold)
        PromptTile("Ajusta la pantalla", "Cambia el brillo a tu gusto", "☼") { onPrompt("Pon el brillo al 65%") }
        PromptTile("Controla el teléfono", "Ahorro de batería y rotación automática", "⌘") { onPrompt("Activa el ahorro de batería") }
        PromptTile("Consulta el dispositivo", "Revisa cuánta batería te queda", "▰") { onPrompt("¿Cuánta batería tengo?") }
        PromptTile("Conversemos", "Pregunta lo que tengas en mente", "✳") { onPrompt("Preséntate y dime qué puedes hacer") }
    }
}

@Composable
private fun PromptTile(title: String, detail: String, glyph: String, onClick: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = Glass.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(glyph, color = Accent, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(detail, color = Muted, fontSize = 11.sp, lineHeight = 15.sp)
            }
            Text("›", color = Muted, fontSize = 24.sp)
        }
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    onCopyResponse: (String) -> Unit,
    onSpeakResponse: (String) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start
    ) {
        if (message.fromUser) {
            Surface(
                Modifier.fillMaxWidth(0.86f),
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 7.dp, bottomEnd = 22.dp, bottomStart = 22.dp),
                color = Color(0xFF123B55),
                border = BorderStroke(1.dp, Accent.copy(alpha = 0.18f))
            ) {
                Text(message.text, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), color = Color(0xFFF2FAFF), fontSize = 14.sp, lineHeight = 21.sp)
            }
        } else {
            Row(
                Modifier.fillMaxWidth(0.94f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(shape = CircleShape, color = Accent.copy(alpha = 0.12f), border = BorderStroke(1.dp, Accent.copy(alpha = 0.18f))) {
                    Text("J", Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("JARVIS", color = Accent, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
                    Text(message.text, color = Color(0xFFE8F0EA), fontSize = 14.sp, lineHeight = 22.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { onSpeakResponse(message.text) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text("▶ Escuchar", color = Muted, fontSize = 10.sp)
                        }
                        TextButton(
                            onClick = { onCopyResponse(message.text) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text("⧉ Copiar", color = Muted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypingIndicator() {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = Accent.copy(alpha = 0.12f)) {
            Text("J", Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = Accent)
        }
        Text("JARVIS está procesando…", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun Composer(value: String, onValueChange: (String) -> Unit, isListening: Boolean, onMic: () -> Unit, onSend: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp),
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF101F2C).copy(alpha = 0.97f),
        border = BorderStroke(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.19f), Accent.copy(alpha = 0.14f), Color.White.copy(alpha = 0.05f)))),
        shadowElevation = 12.dp
    ) {
        Row(
            Modifier.padding(start = 7.dp, end = 7.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            GlassIconButton(if (isListening) "■" else "⌁", if (isListening) "Detener micrófono" else "Hablar con JARVIS", active = isListening, onClick = onMic)
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("Escríbele a JARVIS…", color = Muted.copy(alpha = 0.8f)) },
                maxLines = 4,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    cursorColor = Accent
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() })
            )
            Surface(
                Modifier.size(44.dp)
                    .semantics {
                        contentDescription = "Enviar mensaje"
                        role = Role.Button
                    }
                    .clickable(enabled = value.isNotBlank(), onClick = onSend),
                shape = CircleShape,
                color = if (value.isNotBlank()) Accent else Accent.copy(alpha = 0.25f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("↑", color = Color(0xFF07130C), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun GlassIconButton(label: String, description: String, active: Boolean = false, onClick: () -> Unit) {
    Surface(
        Modifier.size(42.dp)
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .clickable(onClick = onClick),
        shape = CircleShape,
        color = if (active) Accent.copy(alpha = 0.17f) else Color.White.copy(alpha = 0.045f),
        border = BorderStroke(1.dp, if (active) Accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, color = if (active) Accent else Color(0xFFE4EEE7), fontSize = if (label == "☰") 21.sp else 19.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun StatusChip(label: String, active: Boolean) {
    Surface(
        shape = CircleShape,
        color = if (active) Accent.copy(alpha = 0.13f) else Color.White.copy(alpha = 0.055f),
        border = BorderStroke(1.dp, if (active) Accent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.07f))
    ) {
        Text(label, Modifier.padding(horizontal = 9.dp, vertical = 6.dp), color = if (active) Accent else Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
    }
}

@Composable
private fun ToolDrawer(
    hasNotificationAccess: Boolean,
    shizukuState: ShizukuState,
    hasAssistantRole: Boolean,
    isShizukuServiceConnected: Boolean,
    shizukuDiagnostics: String,
    selectedModel: LocalModelVariant,
    isModelDownloaded: Boolean,
    isModelLoaded: Boolean,
    isPreparingModel: Boolean,
    modelProgress: Int,
    modelStatus: String,
    voiceStatus: String,
    speechStatus: String,
    speechVoiceOptions: List<SpeechVoiceOption>,
    selectedSpeechVoiceId: String,
    speechRecognitionStatus: String,
    isSpeechRecognitionReady: Boolean,
    isPreparingSpeechRecognition: Boolean,
    isListening: Boolean,
    isPreparingWakeWordModel: Boolean,
    isWakeWordModelDownloaded: Boolean,
    wakeWordModelProgress: Int,
    wakeWordModelStatus: String,
    isWakeWordEnabled: Boolean,
    wakeWordStatus: String,
    onClose: () -> Unit,
    onNewChat: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onRequestShizuku: () -> Unit,
    onRequestAssistantRole: () -> Unit,
    onStartVoiceInput: () -> Unit,
    onCancelVoiceInput: () -> Unit,
    onPrepareSpeechRecognition: () -> Unit,
    onSelectSpeechVoice: (String) -> Unit,
    onPreviewSpeechVoice: () -> Unit,
    onInstallSpeechVoiceData: () -> Unit,
    onPrepareLocalModel: () -> Unit,
    onSelectModel: (LocalModelVariant) -> Unit,
    onPrepareWakeWordModel: () -> Unit,
    onToggleWakeWord: () -> Unit
) {
    Column(
        Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 18.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("JARVIS", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("HERRAMIENTAS Y ESTADO", color = Muted, fontSize = 9.sp, letterSpacing = 1.1.sp)
            }
            GlassIconButton("×", "Cerrar menú", onClick = onClose)
        }
        Button(
            onClick = onNewChat,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF17425B),
                contentColor = Accent
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("＋  Nueva conversación", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        DrawerSectionTitle("INTELIGENCIA")
        Text("MODELO DE CONVERSACIÓN", color = Muted, fontSize = 10.sp, letterSpacing = 1.0.sp)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = if (selectedModel == LocalModelVariant.GEMMA_4_E2B) {
                    "Gemma 4 ofrece respuestas más completas para conversaciones y análisis."
                } else {
                    "Qwen es una alternativa ligera para consultas rápidas y tareas sencillas."
                },
                color = Muted,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
            FilterChip(
                selected = selectedModel == LocalModelVariant.GEMMA_4_E2B,
                onClick = { onSelectModel(LocalModelVariant.GEMMA_4_E2B) },
                enabled = !isPreparingModel,
                label = { Text("Gemma 4 E2B · principal", fontSize = 11.sp) }
            )
            FilterChip(
                selected = selectedModel == LocalModelVariant.QWEN3_06B,
                onClick = { onSelectModel(LocalModelVariant.QWEN3_06B) },
                enabled = !isPreparingModel,
                label = { Text("Qwen3 0.6B · ligero", fontSize = 11.sp) }
            )
        }
        ToolPanel(
            selectedModel.displayName, modelStatus,
            when { isModelLoaded -> "CARGADO"; isModelDownloaded -> "DESCARGADO"; isPreparingModel -> "DESCARGANDO"; else -> "NO INSTALADO" },
            when { isPreparingModel -> "PREPARANDO…"; isModelLoaded -> "MODELO LISTO"; isModelDownloaded -> "CARGAR MODELO"; else -> "DESCARGAR Y CARGAR" },
            enabled = !isPreparingModel && !isModelLoaded,
            progress = if (isPreparingModel) modelProgress else null,
            onAction = { onPrepareLocalModel(); onClose() }
        )
        DrawerSectionTitle("VOZ Y ACTIVACIÓN")
        ToolPanel(
            "Voz",
            "Entrada: $speechRecognitionStatus. Salida: $speechStatus. $voiceStatus",
            when {
                isListening -> "ESCUCHANDO"
                isPreparingSpeechRecognition -> "PREPARANDO IDIOMA"
                isSpeechRecognitionReady -> "RECONOCIMIENTO LISTO"
                else -> "IDIOMA PENDIENTE"
            },
            when {
                isListening -> "DETENER MICRÓFONO"
                isPreparingSpeechRecognition -> "PREPARANDO…"
                isSpeechRecognitionReady -> "HABLAR CON JARVIS"
                else -> "PREPARAR VOZ OFFLINE"
            },
            enabled = !isPreparingSpeechRecognition,
            onAction = {
                when {
                    isListening -> {
                        onCancelVoiceInput()
                        onClose()
                    }
                    isSpeechRecognitionReady -> {
                        onStartVoiceInput()
                        onClose()
                    }
                    else -> onPrepareSpeechRecognition()
                }
            }
        )
        SpeechVoicePanel(
            voices = speechVoiceOptions,
            selectedVoiceId = selectedSpeechVoiceId,
            status = speechStatus,
            onSelectVoice = onSelectSpeechVoice,
            onPreviewVoice = onPreviewSpeechVoice,
            onInstallVoiceData = onInstallSpeechVoiceData
        )
        ToolPanel(
            "Palabra de activación", "$wakeWordModelStatus $wakeWordStatus",
            when {
                isPreparingSpeechRecognition -> "PREPARANDO VOZ"
                !isSpeechRecognitionReady -> "VOZ PENDIENTE"
                isWakeWordEnabled -> "ACTIVA"
                isWakeWordModelDownloaded -> "DETECTOR LISTO"
                isPreparingWakeWordModel -> "DESCARGANDO"
                else -> "NO INSTALADO"
            },
            when {
                isPreparingSpeechRecognition -> "PREPARANDO VOZ…"
                !isSpeechRecognitionReady -> "PREPARAR VOZ OFFLINE"
                isPreparingWakeWordModel -> "DESCARGANDO…"
                !isWakeWordModelDownloaded -> "DESCARGAR DETECTOR"
                isWakeWordEnabled -> "DETENER ESCUCHA"
                else -> "ACTIVAR «JARVIS»"
            },
            enabled = !isPreparingWakeWordModel && !isPreparingSpeechRecognition,
            progress = if (isPreparingWakeWordModel) wakeWordModelProgress else null,
            onAction = {
                when {
                    isPreparingSpeechRecognition -> Unit
                    !isSpeechRecognitionReady -> onPrepareSpeechRecognition()
                    isWakeWordModelDownloaded -> {
                        onToggleWakeWord()
                        onClose()
                    }
                    else -> {
                        onPrepareWakeWordModel()
                        onClose()
                    }
                }
            }
        )
        DrawerSectionTitle("CONTROL DEL TELÉFONO")
        ToolPanel(
            "Multimedia", "Acceso a las sesiones multimedia y controles de reproducción.",
            if (hasNotificationAccess) "CONECTADO" else "PENDIENTE",
            if (hasNotificationAccess) "REVISAR ACCESO" else "HABILITAR ACCESO",
            onAction = { onOpenNotificationSettings(); onClose() }
        )
        ToolPanel(
            "Shizuku",
            if (isShizukuServiceConnected) shizukuDiagnostics else "Conecta el servicio para habilitar las acciones privilegiadas permitidas.",
            when (shizukuState) {
                ShizukuState.NOT_RUNNING -> "NO INICIADO"
                ShizukuState.PERMISSION_REQUIRED -> "PERMISO PENDIENTE"
                ShizukuState.READY -> if (isShizukuServiceConnected) "CONECTADO" else "AUTORIZADO"
                ShizukuState.UNSUPPORTED -> "VERSIÓN ANTIGUA"
                ShizukuState.ERROR -> "ERROR"
            },
            if (isShizukuServiceConnected) "REVISAR CONEXIÓN" else "CONECTAR SHIZUKU",
            onAction = { onRequestShizuku(); onClose() }
        )
        ToolPanel(
            "Asistente del sistema",
            "Permite abrir JARVIS desde el gesto de asistente de Android. No activa la palabra de activación.",
            if (hasAssistantRole) "SELECCIONADO" else "NO SELECCIONADO",
            if (hasAssistantRole) "REVISAR" else "SELECCIONAR JARVIS",
            onAction = { onRequestAssistantRole(); onClose() }
        )
        Text(
            "Las órdenes permitidas pasan por habilidades Android. Shizuku no concede root ni permite comandos de shell arbitrarios.",
            color = Muted.copy(alpha = 0.75f), fontSize = 11.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
    }
}

@Composable
private fun SpeechVoicePanel(
    voices: List<SpeechVoiceOption>,
    selectedVoiceId: String,
    status: String,
    onSelectVoice: (String) -> Unit,
    onPreviewVoice: () -> Unit,
    onInstallVoiceData: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedVoice = voices.firstOrNull { it.id == selectedVoiceId }

    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Glass.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.075f))
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("VOZ DE RESPUESTA", color = Muted, fontSize = 10.sp, letterSpacing = 1.0.sp)
            Text(
                selectedVoice?.label ?: "No hay una voz española offline seleccionada",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                if (voices.isEmpty()) {
                    "Instala más voces españolas desde el motor de voz de Android."
                } else {
                    "$status · ${voices.size} voces disponibles"
                },
                color = Muted,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
            Box {
                Button(
                    onClick = { expanded = true },
                    enabled = voices.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF17465F),
                        contentColor = Accent,
                        disabledContainerColor = Color(0xFF142330),
                        disabledContentColor = Muted
                    ),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text(
                        if (selectedVoice == null) "SELECCIONAR VOZ" else "CAMBIAR VOZ  ▾",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    voices.forEach { voice ->
                        DropdownMenuItem(
                            text = { Text(voice.label) },
                            onClick = {
                                expanded = false
                                onSelectVoice(voice.id)
                            }
                        )
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onPreviewVoice,
                    enabled = selectedVoice != null
                ) {
                    Text("▶ Probar voz", color = Accent, fontSize = 11.sp)
                }
                TextButton(onClick = onInstallVoiceData) {
                    Text("Administrar voces", color = Muted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionTitle(title: String) {
    Text(title, color = Accent.copy(alpha = 0.85f), fontSize = 9.sp, letterSpacing = 1.45.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp, bottom = 1.dp))
}

@Composable
private fun ToolPanel(
    title: String,
    detail: String,
    status: String,
    action: String,
    enabled: Boolean = true,
    progress: Int? = null,
    onAction: () -> Unit
) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = Glass.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.075f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                StatusChip(status, status.contains("ACTIVA") || status.contains("CARGADO") || status.contains("CONECTADO"))
            }
            Text(detail, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            if (progress != null) Text("Descarga: $progress%", color = Accent, fontSize = 10.sp)
            Button(
                onClick = onAction,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF17465F),
                    contentColor = Accent,
                    disabledContainerColor = Color(0xFF142330),
                    disabledContentColor = Muted
                ),
                shape = RoundedCornerShape(13.dp)
            ) {
                Text(action, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.45.sp)
            }
        }
    }
}

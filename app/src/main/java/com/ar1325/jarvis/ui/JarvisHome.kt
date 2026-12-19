package com.ar1325.jarvis.ui

import androidx.compose.foundation.BorderStroke
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import com.ar1325.jarvis.core.chat.ChatRepository
import com.ar1325.jarvis.core.chat.ChatSnapshot
import com.ar1325.jarvis.core.chat.JarvisChatMessage
import com.ar1325.jarvis.core.chat.JarvisChatThread
import com.ar1325.jarvis.core.memory.KnowledgeGraphSnapshot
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val Background = Color(0xFF070D14)
private val Accent = Color(0xFF66D9FF)
private val Muted = Color(0xFF9BB0C0)
private val Glass = Color(0xFF132231)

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
    voiceRecognitionEventId: Long,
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
    knowledgeSnapshot: KnowledgeGraphSnapshot,
    onSetKnowledgeMemoryEnabled: (Boolean) -> Unit,
    onDeleteKnowledgeNode: (String) -> Unit,
    onClearKnowledgeMap: () -> Unit,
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
    onRestoreConversation: (List<JarvisChatMessage>) -> Unit,
    onChatHistoryChanged: (List<JarvisChatMessage>) -> Unit,
    onCopyResponse: (String) -> Unit,
    onSpeakResponse: (String) -> Unit,
    onExportChat: (String) -> Unit,
    onRunCommand: (String) -> Unit
) {
    val context = LocalContext.current
    val repository = remember(context) { ChatRepository(context) }
    val initialChat = remember(repository) { repository.createChat() }
    val chats = remember(repository) { mutableStateListOf(initialChat) }
    var currentChatId by rememberSaveable { mutableStateOf(initialChat.id) }
    var isHistoryLoaded by remember { mutableStateOf(false) }
    var historySaveFailed by remember { mutableStateOf(false) }
    var command by remember { mutableStateOf("") }
    var awaitingReply by remember { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showKnowledgeMap by rememberSaveable { mutableStateOf(false) }
    var deleteChatId by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = showKnowledgeMap) { showKnowledgeMap = false }

    val activeChat = chats.firstOrNull { it.id == currentChatId } ?: chats.first()
    val messages = activeChat.messages

    if (showKnowledgeMap) {
        KnowledgeMapScreen(
            snapshot = knowledgeSnapshot,
            onBack = { showKnowledgeMap = false },
            onSetMemoryEnabled = onSetKnowledgeMemoryEnabled,
            onDeleteNode = onDeleteKnowledgeNode,
            onClearAll = onClearKnowledgeMap
        )
        return
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()

    fun updateChat(
        chatId: String,
        updatedMessages: List<JarvisChatMessage>,
        newTitle: String? = null
    ) {
        val index = chats.indexOfFirst { it.id == chatId }
        if (index < 0) return
        val old = chats.removeAt(index)
        chats.add(
            0,
            old.copy(
                title = newTitle ?: old.title,
                updatedAt = System.currentTimeMillis(),
                messages = updatedMessages
            )
        )
        if (chatId == currentChatId) onChatHistoryChanged(updatedMessages)
    }

    fun updateActiveChat(updatedMessages: List<JarvisChatMessage>, newTitle: String? = null) {
        updateChat(currentChatId, updatedMessages, newTitle)
    }

    fun createNewChat() {
        if (!isHistoryLoaded) return
        val chat = repository.createChat()
        chats.add(0, chat)
        currentChatId = chat.id
        awaitingReply = false
        command = ""
        onResetConversation()
        scope.launch { drawerState.close() }
    }

    fun selectChat(chatId: String) {
        if (!isHistoryLoaded) return
        if (chatId == currentChatId) {
            scope.launch { drawerState.close() }
            return
        }
        if (chats.none { it.id == chatId }) return
        currentChatId = chatId
        awaitingReply = false
        command = ""
        val selected = chats.firstOrNull { it.id == chatId }
        onRestoreConversation(selected?.messages.orEmpty())
        scope.launch { drawerState.close() }
    }

    fun submit(raw: String) {
        if (!isHistoryLoaded) return
        val text = raw.trim()
        if (text.isEmpty()) return
        val firstMessage = activeChat.messages.none { it.fromUser }
        val title = if (firstMessage) text.replace('\n', ' ').take(42) else null
        updateActiveChat(
            activeChat.messages + JarvisChatMessage(text, fromUser = true),
            title
        )
        command = ""
        awaitingReply = true
        keyboard?.hide()
        onRunCommand(text)
    }

    LaunchedEffect(repository) {
        val restored = try {
            repository.load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (exception: Exception) {
            historySaveFailed = true
            return@LaunchedEffect
        }
        chats.clear()
        chats.addAll(restored.chats)
        if (chats.isEmpty()) chats.add(repository.createChat())
        currentChatId = restored.currentChatId
            ?.takeIf { id -> chats.any { it.id == id } }
            ?: chats.first().id
        onRestoreConversation(
            chats.firstOrNull { it.id == currentChatId }?.messages.orEmpty()
        )
        isHistoryLoaded = true
    }

    LaunchedEffect(chats.toList(), currentChatId, isHistoryLoaded) {
        if (isHistoryLoaded) {
            historySaveFailed = !repository.save(ChatSnapshot(chats.toList(), currentChatId))
        }
    }

    LaunchedEffect(feedback, awaitingReply, currentChatId) {
        if (awaitingReply && feedback.isNotBlank() &&
            feedback != "Procesando orden…" &&
            feedback != "Pensando…" &&
            !feedback.startsWith("Solicitando a Shizuku ")
        ) {
            updateActiveChat(
                activeChat.messages + JarvisChatMessage(feedback, fromUser = false)
            )
            awaitingReply = false
        }
    }

    LaunchedEffect(voiceRecognitionEventId) {
        val prefix = "Te entendí: «"
        if (voiceStatus.startsWith(prefix)) {
            val text = voiceStatus.removePrefix(prefix).substringBeforeLast("»").trim()
            if (text.isNotEmpty()) {
                updateActiveChat(
                    activeChat.messages + JarvisChatMessage(text, fromUser = true),
                    if (activeChat.messages.none { it.fromUser }) text.take(42) else null
                )
                awaitingReply = true
            }
        }
    }

    LaunchedEffect(currentChatId, messages) {
        onChatHistoryChanged(messages)
    }

    LaunchedEffect(messages.size, awaitingReply, currentChatId) {
        val count = messages.size + if (awaitingReply) 1 else 0
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    Box(Modifier.fillMaxSize()) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            scrimColor = Color.Black.copy(alpha = 0.62f),
            drawerContent = {
                ChatHistoryDrawer(
                    chats = chats,
                    selectedChatId = currentChatId,
                    onNewChat = ::createNewChat,
                    onSelectChat = ::selectChat,
                    onExportChat = { chat -> onExportChat(repository.export(chat)) },
                    onDeleteChat = { chat -> deleteChatId = chat.id },
                    onOpenSettings = {
                        scope.launch {
                            drawerState.close()
                            showSettings = true
                        }
                    },
                    onCloseDrawer = { scope.launch { drawerState.close() } },
                    formatTimestamp = repository::formatTimestamp
                )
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
                        isHistoryLoaded = isHistoryLoaded,
                        historySaveFailed = historySaveFailed,
                        onOpenHistory = { scope.launch { drawerState.open() } },
                        onOpenKnowledgeMap = { showKnowledgeMap = true }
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
                            itemsIndexed(messages, key = { index, message -> activeChat.id + "-" + index + "-" + message.timestamp }) { _, message ->
                                MessageBubble(
                                    message = message,
                                    onCopyResponse = onCopyResponse,
                                    onSpeakResponse = onSpeakResponse,
                                    formatTimestamp = repository::formatTimestamp
                                )
                            }
                        }
                        if (awaitingReply) item { TypingIndicator() }
                    }

                    Composer(
                        value = command,
                        onValueChange = { command = it },
                        isListening = isListening,
                        enabled = isHistoryLoaded,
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

        if (showSettings) {
            ModalBottomSheet(
                onDismissRequest = { showSettings = false },
                containerColor = Color(0xFF0B1520),
                contentColor = Color.White,
                dragHandle = null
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
                    onClose = { showSettings = false },
                    onNewChat = {},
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

        deleteChatId?.let { targetId ->
            val target = chats.firstOrNull { it.id == targetId }
            if (target != null) {
                AlertDialog(
                    onDismissRequest = { deleteChatId = null },
                    containerColor = Color(0xFF142332),
                    title = { Text("Eliminar conversación", color = Color.White) },
                    text = {
                        Text(
                            "Se eliminará «" + target.title + "» y su historial local. Esta acción no se puede deshacer.",
                            color = Muted
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val deletingCurrent = targetId == currentChatId
                            chats.removeAll { it.id == targetId }
                            if (chats.isEmpty()) chats.add(repository.createChat())
                            if (deletingCurrent) {
                                currentChatId = chats.first().id
                                awaitingReply = false
                                command = ""
                                onRestoreConversation(chats.first().messages)
                            }
                            deleteChatId = null
                        }) {
                            Text("Eliminar", color = Color(0xFFFF8C8C))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { deleteChatId = null }) {
                            Text("Cancelar", color = Muted)
                        }
                    }
                )
            } else {
                deleteChatId = null
            }
        }
    }
}

@Composable
private fun ChatHistoryDrawer(
    chats: List<JarvisChatThread>,
    selectedChatId: String,
    onNewChat: () -> Unit,
    onSelectChat: (String) -> Unit,
    onExportChat: (JarvisChatThread) -> Unit,
    onDeleteChat: (JarvisChatThread) -> Unit,
    onOpenSettings: () -> Unit,
    onCloseDrawer: () -> Unit,
    formatTimestamp: (Long) -> String
) {
    androidx.compose.material3.ModalDrawerSheet(
        drawerContainerColor = Color(0xFF0B1520),
        drawerContentColor = Color.White
    ) {
        Column(
            Modifier.fillMaxHeight().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                JarvisGlyph("spark", Accent, Modifier.size(30.dp))
                Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("JARVIS", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                    Text("INTELIGENCIA LOCAL", color = Muted, fontSize = 9.sp, letterSpacing = 1.1.sp)
                }
                GlassIconButton("close", "Cerrar historial", onClick = onCloseDrawer)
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
                JarvisGlyph("plus", Accent, Modifier.size(18.dp))
                Text("  Nuevo chat", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }

            DrawerSectionTitle("TUS CONVERSACIONES")
            if (chats.isEmpty()) {
                Text("Todavía no hay chats guardados.", color = Muted, fontSize = 12.sp)
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(chats, key = { _, chat -> chat.id }) { _, chat ->
                        ChatHistoryRow(
                            chat = chat,
                            selected = chat.id == selectedChatId,
                            onSelect = { onSelectChat(chat.id) },
                            onExport = { onExportChat(chat) },
                            onDelete = { onDeleteChat(chat) },
                            formatTimestamp = formatTimestamp
                        )
                    }
                }
            }

            Surface(
                Modifier.fillMaxWidth().clickable(onClick = onOpenSettings),
                shape = RoundedCornerShape(17.dp),
                color = Glass.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
            ) {
                Row(
                    Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = CircleShape, color = Accent.copy(alpha = 0.13f)) {
                        JarvisGlyph("user", Accent, Modifier.padding(8.dp).size(22.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Perfil", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Configuración y servicios", color = Muted, fontSize = 10.sp)
                    }
                    JarvisGlyph("settings", Muted, Modifier.size(19.dp))
                }
            }
        }
    }
}

@Composable
private fun ChatHistoryRow(
    chat: JarvisChatThread,
    selected: Boolean,
    onSelect: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
    formatTimestamp: (Long) -> String
) {
    var menuExpanded by remember(chat.id) { mutableStateOf(false) }
    Surface(
        Modifier.fillMaxWidth().clickable(onClick = onSelect),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Color(0xFF173346) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, Accent.copy(alpha = 0.17f)) else null
    ) {
        Row(
            Modifier.padding(start = 11.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            JarvisGlyph("chat", if (selected) Accent else Muted, Modifier.size(19.dp))
            Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(chat.title, color = Color.White, fontSize = 12.sp, maxLines = 1)
                Text(
                    formatTimestamp(chat.updatedAt) + " · " + chat.messages.size + " mensajes",
                    color = Muted,
                    fontSize = 9.sp
                )
            }
            Box {
                GlassIconButton("more", "Opciones del chat", onClick = { menuExpanded = true })
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Copiar conversación completa") },
                        leadingIcon = { JarvisGlyph("copy", Accent, Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onExport()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Eliminar conversación") },
                        leadingIcon = { JarvisGlyph("trash", Color(0xFFE58A8A), Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBar(
    isModelLoaded: Boolean,
    isWakeWordEnabled: Boolean,
    isHistoryLoaded: Boolean,
    historySaveFailed: Boolean,
    onOpenHistory: () -> Unit,
    onOpenKnowledgeMap: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassIconButton("menu", "Abrir historial de chats", enabled = isHistoryLoaded, onClick = onOpenHistory)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("Inteligencia", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text("JARVIS · ASISTENTE LOCAL", color = Muted, fontSize = 9.sp, letterSpacing = 0.9.sp)
        }
        StatusChip(
            when {
                historySaveFailed -> "ERROR HISTORIAL"
                !isHistoryLoaded -> "CARGANDO"
                isModelLoaded -> "IA LISTA"
                else -> "LOCAL"
            },
            isModelLoaded && !historySaveFailed
        )
        if (isWakeWordEnabled) StatusChip("MIC", true)
        GlassIconButton("network", "Abrir mapa de conocimiento", enabled = isHistoryLoaded, onClick = onOpenKnowledgeMap)
    }
}

@Composable
private fun WelcomeContent(
    isModelLoaded: Boolean,
    isModelDownloaded: Boolean,
    onPrompt: (String) -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(19.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Accent.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, Accent.copy(alpha = 0.16f))
        ) {
            JarvisGlyph("spark", Accent, Modifier.padding(15.dp).size(32.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("¿Qué hacemos\nhoy?", color = Color.White, fontSize = 34.sp, lineHeight = 39.sp, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    isModelLoaded -> "Estoy listo. Pregunta, conversa o dame una orden."
                    isModelDownloaded -> "El modelo está descargado. Puedes cargarlo desde Configuración."
                    else -> "Puedo ayudarte con el teléfono, organizar tareas y conversar contigo."
                },
                color = Muted, fontSize = 14.sp, lineHeight = 21.sp
            )
        }
        Text("ACCESOS RÁPIDOS", color = Muted, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.SemiBold)
        PromptTile("Ajusta la pantalla", "Cambia el brillo a tu gusto", "sun") { onPrompt("Pon el brillo al 65%") }
        PromptTile("Controla el teléfono", "Ahorro de batería y rotación automática", "phone") { onPrompt("Activa el ahorro de batería") }
        PromptTile("Consulta el dispositivo", "Revisa cuánta batería te queda", "battery") { onPrompt("¿Cuánta batería tengo?") }
        PromptTile("Conversemos", "Pregunta lo que tengas en mente", "spark") { onPrompt("Preséntate y dime qué puedes hacer") }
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
            Surface(shape = RoundedCornerShape(13.dp), color = Accent.copy(alpha = 0.11f)) {
                JarvisGlyph(glyph, Accent, Modifier.padding(10.dp).size(23.dp))
            }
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
    message: JarvisChatMessage,
    onCopyResponse: (String) -> Unit,
    onSpeakResponse: (String) -> Unit,
    formatTimestamp: (Long) -> String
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
                Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(message.text, color = Color(0xFFF2FAFF), fontSize = 14.sp, lineHeight = 21.sp)
                    Text(formatTimestamp(message.timestamp), color = Muted.copy(alpha = 0.8f), fontSize = 9.sp)
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth(0.94f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Surface(shape = CircleShape, color = Accent.copy(alpha = 0.12f), border = BorderStroke(1.dp, Accent.copy(alpha = 0.18f))) {
                    JarvisGlyph("spark", Accent, Modifier.padding(8.dp).size(17.dp))
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("JARVIS", color = Accent, fontSize = 10.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold)
                    Text(message.text, color = Color(0xFFE8F0EA), fontSize = 14.sp, lineHeight = 22.sp)
                    Text(formatTimestamp(message.timestamp), color = Muted.copy(alpha = 0.75f), fontSize = 9.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { onSpeakResponse(message.text) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            JarvisGlyph("speaker", Muted, Modifier.size(14.dp))
                            Text("  Escuchar", color = Muted, fontSize = 10.sp)
                        }
                        TextButton(
                            onClick = { onCopyResponse(message.text) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            JarvisGlyph("copy", Muted, Modifier.size(14.dp))
                            Text("  Copiar", color = Muted, fontSize = 10.sp)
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
private fun Composer(
    value: String,
    onValueChange: (String) -> Unit,
    isListening: Boolean,
    enabled: Boolean = true,
    onMic: () -> Unit,
    onSend: () -> Unit
) {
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
            GlassIconButton(if (isListening) "stop" else "mic", if (isListening) "Detener micrófono" else "Hablar con JARVIS", active = isListening, enabled = enabled, onClick = onMic)
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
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
                    .clickable(enabled = enabled && value.isNotBlank(), onClick = onSend),
                shape = CircleShape,
                color = if (value.isNotBlank()) Accent else Accent.copy(alpha = 0.25f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    JarvisGlyph("send", Color(0xFF07130C), Modifier.size(21.dp))
                }
            }
        }
    }
}

@Composable
private fun GlassIconButton(
    label: String,
    description: String,
    active: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        Modifier.size(42.dp)
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .clickable(enabled = enabled, onClick = onClick),
        shape = CircleShape,
        color = if (active) Accent.copy(alpha = 0.17f) else Color.White.copy(alpha = 0.045f),
        border = BorderStroke(1.dp, if (active) Accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            JarvisGlyph(label, if (active) Accent else Color(0xFFE4EEE7), Modifier.size(19.dp))
        }
    }
}

@Composable
private fun JarvisGlyph(name: String, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val stroke = size.minDimension * 0.085f
        val line: (Offset, Offset) -> Unit = { a, b ->
            drawLine(tint, a, b, strokeWidth = stroke, cap = StrokeCap.Round)
        }

        when (name) {
            "network" -> {
                line(Offset(w * 0.30f, h * 0.34f), Offset(w * 0.69f, h * 0.27f))
                line(Offset(w * 0.30f, h * 0.34f), Offset(w * 0.50f, h * 0.72f))
                line(Offset(w * 0.69f, h * 0.27f), Offset(w * 0.50f, h * 0.72f))
                drawCircle(tint, stroke * 1.7f, Offset(w * 0.30f, h * 0.34f))
                drawCircle(tint, stroke * 1.7f, Offset(w * 0.69f, h * 0.27f))
                drawCircle(tint, stroke * 1.7f, Offset(w * 0.50f, h * 0.72f))
            }
            "menu" -> {
                for (i in 0..2) {
                    val y = h * (0.28f + i * 0.22f)
                    line(Offset(w * 0.18f, y), Offset(w * 0.82f, y))
                }
            }
            "close" -> {
                line(Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.75f))
                line(Offset(w * 0.75f, h * 0.25f), Offset(w * 0.25f, h * 0.75f))
            }
            "plus" -> {
                line(Offset(cx, h * 0.18f), Offset(cx, h * 0.82f))
                line(Offset(w * 0.18f, cy), Offset(w * 0.82f, cy))
            }
            "sun" -> {
                drawCircle(tint, radius = w * 0.19f, center = Offset(cx, cy), style = Stroke(stroke))
                for (i in 0 until 8) {
                    val angle = Math.toRadians(i * 45.0)
                    val inner = w * 0.31f
                    val outer = w * 0.44f
                    line(
                        Offset(cx + kotlin.math.cos(angle).toFloat() * inner, cy + kotlin.math.sin(angle).toFloat() * inner),
                        Offset(cx + kotlin.math.cos(angle).toFloat() * outer, cy + kotlin.math.sin(angle).toFloat() * outer)
                    )
                }
            }
            "phone" -> {
                drawRoundRect(tint, Offset(w * 0.27f, h * 0.10f), Size(w * 0.46f, h * 0.80f), CornerRadius(w * 0.09f), style = Stroke(stroke))
                line(Offset(w * 0.40f, h * 0.22f), Offset(w * 0.60f, h * 0.22f))
                drawCircle(tint, stroke * 0.6f, Offset(cx, h * 0.79f))
            }
            "battery" -> {
                drawRoundRect(tint, Offset(w * 0.13f, h * 0.24f), Size(w * 0.70f, h * 0.52f), CornerRadius(h * 0.09f), style = Stroke(stroke))
                drawRoundRect(tint, Offset(w * 0.84f, h * 0.40f), Size(w * 0.07f, h * 0.20f), CornerRadius(stroke))
                drawRoundRect(tint.copy(alpha = 0.75f), Offset(w * 0.22f, h * 0.33f), Size(w * 0.30f, h * 0.34f), CornerRadius(h * 0.04f))
            }
            "chat" -> {
                drawRoundRect(tint, Offset(w * 0.12f, h * 0.14f), Size(w * 0.76f, h * 0.62f), CornerRadius(w * 0.16f), style = Stroke(stroke))
                line(Offset(w * 0.30f, h * 0.39f), Offset(w * 0.70f, h * 0.39f))
                line(Offset(w * 0.30f, h * 0.54f), Offset(w * 0.58f, h * 0.54f))
                line(Offset(w * 0.30f, h * 0.76f), Offset(w * 0.20f, h * 0.90f))
            }
            "settings" -> {
                drawCircle(tint, w * 0.17f, Offset(cx, cy), style = Stroke(stroke))
                drawCircle(tint, w * 0.035f, Offset(cx, cy))
                for (i in 0 until 8) {
                    val angle = Math.toRadians(i * 45.0)
                    val inner = w * 0.27f
                    val outer = w * 0.43f
                    line(
                        Offset(cx + kotlin.math.cos(angle).toFloat() * inner, cy + kotlin.math.sin(angle).toFloat() * inner),
                        Offset(cx + kotlin.math.cos(angle).toFloat() * outer, cy + kotlin.math.sin(angle).toFloat() * outer)
                    )
                }
            }
            "user" -> {
                drawCircle(tint, w * 0.17f, Offset(cx, h * 0.31f), style = Stroke(stroke))
                drawArc(tint, 200f, 140f, false, Offset(w * 0.19f, h * 0.48f), Size(w * 0.62f, h * 0.43f), style = Stroke(stroke))
            }
            "more" -> {
                for (i in 0..2) drawCircle(tint, stroke * 1.1f, Offset(cx, h * (0.25f + i * 0.25f)))
            }
            "mic" -> {
                drawRoundRect(tint, Offset(w * 0.36f, h * 0.10f), Size(w * 0.28f, h * 0.50f), CornerRadius(w * 0.14f), style = Stroke(stroke))
                drawArc(tint, 0f, 180f, false, Offset(w * 0.21f, h * 0.26f), Size(w * 0.58f, h * 0.55f), style = Stroke(stroke))
                line(Offset(cx, h * 0.81f), Offset(cx, h * 0.93f))
                line(Offset(w * 0.38f, h * 0.93f), Offset(w * 0.62f, h * 0.93f))
            }
            "stop" -> drawRoundRect(tint, Offset(w * 0.25f, h * 0.25f), Size(w * 0.50f, h * 0.50f), CornerRadius(w * 0.08f))
            "speaker" -> {
                val path = Path().apply {
                    moveTo(w * 0.15f, h * 0.40f)
                    lineTo(w * 0.34f, h * 0.40f)
                    lineTo(w * 0.62f, h * 0.19f)
                    lineTo(w * 0.62f, h * 0.81f)
                    lineTo(w * 0.34f, h * 0.60f)
                    lineTo(w * 0.15f, h * 0.60f)
                    close()
                }
                drawPath(path, tint)
                drawArc(tint, -55f, 110f, false, Offset(w * 0.48f, h * 0.26f), Size(w * 0.43f, h * 0.48f), style = Stroke(stroke))
            }
            "copy" -> {
                drawRoundRect(tint, Offset(w * 0.31f, h * 0.15f), Size(w * 0.53f, h * 0.62f), CornerRadius(w * 0.07f), style = Stroke(stroke))
                drawRoundRect(tint, Offset(w * 0.16f, h * 0.32f), Size(w * 0.53f, h * 0.62f), CornerRadius(w * 0.07f), style = Stroke(stroke))
            }
            "trash" -> {
                drawRoundRect(tint, Offset(w * 0.25f, h * 0.30f), Size(w * 0.50f, h * 0.56f), CornerRadius(w * 0.06f), style = Stroke(stroke))
                line(Offset(w * 0.17f, h * 0.23f), Offset(w * 0.83f, h * 0.23f))
                line(Offset(w * 0.38f, h * 0.13f), Offset(w * 0.62f, h * 0.13f))
                line(Offset(w * 0.42f, h * 0.42f), Offset(w * 0.42f, h * 0.72f))
                line(Offset(w * 0.58f, h * 0.42f), Offset(w * 0.58f, h * 0.72f))
            }
            "send" -> {
                val path = Path().apply {
                    moveTo(w * 0.13f, h * 0.48f)
                    lineTo(w * 0.86f, h * 0.13f)
                    lineTo(w * 0.62f, h * 0.88f)
                    lineTo(w * 0.48f, h * 0.57f)
                    close()
                }
                drawPath(path, tint)
                line(Offset(w * 0.48f, h * 0.57f), Offset(w * 0.86f, h * 0.13f))
            }
            "spark" -> {
                line(Offset(cx, h * 0.08f), Offset(cx, h * 0.92f))
                line(Offset(w * 0.08f, cy), Offset(w * 0.92f, cy))
                line(Offset(w * 0.22f, h * 0.22f), Offset(w * 0.78f, h * 0.78f))
                line(Offset(w * 0.78f, h * 0.22f), Offset(w * 0.22f, h * 0.78f))
                drawCircle(tint.copy(alpha = 0.65f), stroke * 0.7f, Offset(cx, cy))
            }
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
                Text("CONFIGURACIÓN", color = Muted, fontSize = 9.sp, letterSpacing = 1.1.sp)
            }
            GlassIconButton("close", "Cerrar menú", onClick = onClose)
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
            onAction = { onPrepareLocalModel() }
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

                    }
                    isSpeechRecognitionReady -> {
                        onStartVoiceInput()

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

                    }
                    else -> {
                        onPrepareWakeWordModel()

                    }
                }
            }
        )
        DrawerSectionTitle("CONTROL DEL TELÉFONO")
        ToolPanel(
            "Multimedia", "Acceso a las sesiones multimedia y controles de reproducción.",
            if (hasNotificationAccess) "CONECTADO" else "PENDIENTE",
            if (hasNotificationAccess) "REVISAR ACCESO" else "HABILITAR ACCESO",
            onAction = { onOpenNotificationSettings() }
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
            onAction = { onRequestShizuku() }
        )
        ToolPanel(
            "Asistente del sistema",
            "Permite abrir JARVIS desde el gesto de asistente de Android. No activa la palabra de activación.",
            if (hasAssistantRole) "SELECCIONADO" else "NO SELECCIONADO",
            if (hasAssistantRole) "REVISAR" else "SELECCIONAR JARVIS",
            onAction = { onRequestAssistantRole() }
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

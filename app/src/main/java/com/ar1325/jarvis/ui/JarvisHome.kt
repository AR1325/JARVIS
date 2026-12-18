package com.ar1325.jarvis.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ar1325.jarvis.platform.shizuku.ShizukuState

private val Background = Color(0xFF070B09)
private val Panel = Color(0xFF101713)
private val Accent = Color(0xFF63E6A5)
private val Muted = Color(0xFF93A39A)

@Composable
fun JarvisHome(
    hasNotificationAccess: Boolean,
    shizukuState: ShizukuState,
    hasAssistantRole: Boolean,
    isShizukuServiceConnected: Boolean,
    shizukuDiagnostics: String,
    isModelDownloaded: Boolean,
    isModelLoaded: Boolean,
    isPreparingModel: Boolean,
    modelProgress: Int,
    modelStatus: String,
    feedback: String,
    voiceStatus: String,
    speechStatus: String,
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
    onPrepareLocalModel: () -> Unit,
    onPrepareWakeWordModel: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onRunCommand: (String) -> Unit
) {
    var command by remember { mutableStateOf("Menea la chapa") }

    Surface(modifier = Modifier.fillMaxSize(), color = Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Accent.copy(alpha = 0.12f)
                ) {
                    Text(
                        "J",
                        modifier = Modifier.padding(horizontal = 19.dp, vertical = 8.dp),
                        color = Accent,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column {
                    Text(
                        "JARVIS",
                        color = Color.White,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp
                    )
                    Text(
                        "PERSONAL INTELLIGENCE",
                        color = Muted,
                        fontSize = 10.sp,
                        letterSpacing = 1.8.sp
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                StatusPill("LOCAL", Accent)
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "Un asistente que\nhace cosas.",
                    color = Color.White,
                    fontSize = 32.sp,
                    lineHeight = 37.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Control por voz local, habilidades nativas y un cerebro que vive en tu teléfono.",
                    color = Muted,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            }

            JarvisCard(title = "IA LOCAL") {
                Text(
                    "Qwen3 0.6B · INT4 · CPU · aprox. 328 MiB",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(modelStatus, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                if (isPreparingModel && modelProgress > 0) {
                    Text(
                        "Descarga: $modelProgress%",
                        color = Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Button(
                    onClick = onPrepareLocalModel,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isPreparingModel && !isModelLoaded,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isModelLoaded) Color(0xFF1B3025) else Accent,
                        contentColor = if (isModelLoaded) Accent else Color(0xFF06120B)
                    )
                ) {
                    Text(
                        when {
                            isPreparingModel -> "PREPARANDO MODELO…"
                            isModelLoaded -> "MODELO CARGADO"
                            isModelDownloaded -> "CARGAR MODELO LOCAL"
                            else -> "DESCARGAR MODELO (328 MiB)"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "La descarga requiere internet una sola vez. Después, la conversación puede funcionar sin conexión.",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            JarvisCard(title = "VOZ LOCAL") {
                Text(voiceStatus, color = Color.White, fontSize = 13.sp, lineHeight = 19.sp)
                Button(
                    onClick = if (isListening) onCancelVoiceInput else onStartVoiceInput,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isListening) Color(0xFF50302B) else Color(0xFF1B3025),
                        contentColor = if (isListening) Color(0xFFFFD4CA) else Accent
                    )
                ) {
                    Text(
                        if (isListening) "DETENER ESCUCHA" else "HABLAR CON JARVIS",
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(speechStatus, color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                Text(
                    "También puedes activar la detección local «Jarvis» en la tarjeta siguiente. El micrófono continuo requiere una notificación visible.",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            JarvisCard(title = "PALABRA DE ACTIVACIÓN") {
                Text(
                    "Sherpa-ONNX · español · 16 kHz · modelo pequeño",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(wakeWordModelStatus, color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                if (isPreparingWakeWordModel) {
                    Text(
                        "Descarga: $wakeWordModelProgress%",
                        color = Accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Button(
                    onClick = onPrepareWakeWordModel,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isPreparingWakeWordModel && !isWakeWordModelDownloaded,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1B3025),
                        contentColor = Accent
                    )
                ) {
                    Text(
                        when {
                            isPreparingWakeWordModel -> "DESCARGANDO DETECTOR…"
                            isWakeWordModelDownloaded -> "DETECTOR DESCARGADO"
                            else -> "DESCARGAR DETECTOR DE ACTIVACIÓN"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
                StatusPill(
                    if (isWakeWordEnabled) "ESCUCHA ACTIVA" else "ESCUCHA APAGADA",
                    if (isWakeWordEnabled) Accent else Muted
                )
                Text(wakeWordStatus, color = Color.White, fontSize = 12.sp, lineHeight = 18.sp)
                Button(
                    onClick = onToggleWakeWord,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = isWakeWordModelDownloaded && !isPreparingWakeWordModel,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isWakeWordEnabled) Color(0xFF50302B) else Accent,
                        contentColor = if (isWakeWordEnabled) Color(0xFFFFD4CA) else Color(0xFF06120B)
                    )
                ) {
                    Text(
                        if (isWakeWordEnabled) "DETENER ESCUCHA CONTINUA" else "ACTIVAR «JARVIS»",
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "La escucha continua usa un servicio de micrófono visible. Se inicia por tu acción y puede verse afectada por ahorro de batería, Doze o reinicios.",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            JarvisCard(title = "CONTROL MULTIMEDIA") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        if (hasNotificationAccess) "ACTIVO" else "PENDIENTE",
                        if (hasNotificationAccess) Accent else Color(0xFFFFC46B)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text("MediaSession", color = Muted, fontSize = 11.sp)
                }
                Text(
                    "Permite controlar música en reproductores que publiquen una sesión multimedia.",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Button(
                    onClick = onOpenNotificationSettings,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1B3025),
                        contentColor = Accent
                    )
                ) {
                    Text(
                        if (hasNotificationAccess) "REVISAR ACCESO" else "HABILITAR ACCESO MULTIMEDIA",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            JarvisCard(title = "SHIZUKU") {
                val shizukuLabel = when (shizukuState) {
                    ShizukuState.NOT_RUNNING -> "No iniciado"
                    ShizukuState.PERMISSION_REQUIRED -> "Permiso pendiente"
                    ShizukuState.READY -> "Conectado y autorizado"
                    ShizukuState.UNSUPPORTED -> "Versión antigua"
                    ShizukuState.ERROR -> "Error de conexión"
                }
                StatusPill(
                    shizukuLabel.uppercase(),
                    if (shizukuState == ShizukuState.READY) Accent else Color(0xFFFFC46B)
                )
                StatusPill(
                    if (isShizukuServiceConnected) "USER SERVICE ACTIVO" else "USER SERVICE INACTIVO",
                    if (isShizukuServiceConnected) Accent else Muted
                )
                Text(shizukuDiagnostics, color = Color.White, fontSize = 11.sp, lineHeight = 16.sp)
                Text(
                    "Con el UserService conectado, prueba «activa el Wi-Fi» o «desactiva el Wi-Fi» desde este campo o pulsar-para-hablar. Solo se aceptan esas dos operaciones; la escucha continua aún no las ejecuta y no se admite texto de shell libre.",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Text(
                    "Shizuku es opcional. Las habilidades Android normales siguen funcionando sin él.",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Button(
                    onClick = onRequestShizuku,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1B3025),
                        contentColor = Accent
                    )
                ) {
                    Text(
                        when (shizukuState) {
                            ShizukuState.READY -> if (isShizukuServiceConnected) "SERVICIO CONECTADO" else "CONECTAR USER SERVICE"
                            ShizukuState.PERMISSION_REQUIRED -> "SOLICITAR PERMISO"
                            ShizukuState.NOT_RUNNING -> "INICIAR / ABRIR SHIZUKU"
                            ShizukuState.UNSUPPORTED -> "ACTUALIZAR SHIZUKU"
                            ShizukuState.ERROR -> "REINTENTAR"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            JarvisCard(title = "ASISTENTE DEL SISTEMA") {
                StatusPill(
                    if (hasAssistantRole) "SELECCIONADO" else "NO SELECCIONADO",
                    if (hasAssistantRole) Accent else Muted
                )
                Text(
                    "Puedes registrar JARVIS como asistente predeterminado para abrir su sesión desde el gesto del sistema. Esto no activa la palabra «Jarvis».",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                TextButton(onClick = onRequestAssistantRole) {
                    Text(
                        if (hasAssistantRole) "REVISAR ASISTENTE PREDETERMINADO"
                        else "SELECCIONAR JARVIS COMO ASISTENTE",
                        color = Accent
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(
                    "PRUEBA UNA ORDEN",
                    color = Muted,
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    label = { Text("Dile algo a JARVIS") }
                )
                Button(
                    onClick = { onRunCommand(command) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = command.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Accent,
                        contentColor = Color(0xFF06120B)
                    )
                ) {
                    Text("EJECUTAR ORDEN", fontWeight = FontWeight.Bold)
                }
                Text(
                    "Ejemplos: menea la chapa · pausa la música · siguiente · súbele · abre WhatsApp",
                    color = Muted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }

            JarvisCard(title = "RESPUESTA DEL SISTEMA") {
                Text(feedback, color = Color.White, fontSize = 14.sp, lineHeight = 21.sp)
            }

            Text(
                "ALPHA 03 · WAKE WORD LOCAL EXPERIMENTAL",
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                color = Muted.copy(alpha = 0.65f),
                fontSize = 9.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun JarvisCard(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(
            modifier = Modifier.padding(17.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = {
                Text(
                    title,
                    color = Muted,
                    fontSize = 11.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.SemiBold
                )
                content()
            }
        )
    }
}

@Composable
private fun StatusPill(label: String, color: Color) {
    Surface(shape = CircleShape, color = color.copy(alpha = 0.13f)) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

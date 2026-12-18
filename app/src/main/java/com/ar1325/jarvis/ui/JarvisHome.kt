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

private val Background = Color(0xFF070B09)
private val Panel = Color(0xFF101713)
private val Accent = Color(0xFF63E6A5)
private val Muted = Color(0xFF93A39A)

@Composable
fun JarvisHome(
    hasNotificationAccess: Boolean,
    feedback: String,
    onOpenNotificationSettings: () -> Unit,
    onRunCommand: (String) -> Unit
) {
    var command by remember { mutableStateOf("Menea la chapa") }

    Surface(modifier = Modifier.fillMaxSize(), color = Background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(shape = RoundedCornerShape(18.dp), color = Accent.copy(alpha = 0.12f)) {
                    Text(
                        "J",
                        modifier = Modifier.padding(horizontal = 19.dp, vertical = 8.dp),
                        color = Accent,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column {
                    Text("JARVIS", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                    Text("PERSONAL INTELLIGENCE", color = Muted, fontSize = 10.sp, letterSpacing = 1.8.sp)
                }
                Spacer(modifier = Modifier.weight(1f))
                Surface(shape = CircleShape, color = Accent.copy(alpha = 0.13f)) {
                    Text("LOCAL", modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Un asistente que\nhace cosas.", color = Color.White, fontSize = 32.sp, lineHeight = 37.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Base Android iniciada. Las habilidades se conectan al núcleo sin depender de un único modelo.",
                    color = Muted,
                    fontSize = 14.sp,
                    lineHeight = 21.sp
                )
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Panel)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("ACCESO MULTIMEDIA", color = Muted, fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = if (hasNotificationAccess) Accent.copy(alpha = 0.15f) else Color(0xFF6B4A20).copy(alpha = 0.35f)
                        ) {
                            Text(
                                if (hasNotificationAccess) "ACTIVO" else "PENDIENTE",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                color = if (hasNotificationAccess) Accent else Color(0xFFFFC46B),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            if (hasNotificationAccess) "Listo para consultar sesiones" else "Requiere autorización",
                            color = Muted,
                            fontSize = 11.sp
                        )
                    }
                    Text(
                        "Este permiso permite descubrir sesiones multimedia activas para enviar órdenes como reproducir o pausar. JARVIS no guarda el contenido de tus notificaciones.",
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Button(
                        onClick = onOpenNotificationSettings,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color(0xFF06120B))
                    ) {
                        Text(if (hasNotificationAccess) "REVISAR PERMISO" else "HABILITAR ACCESO MULTIMEDIA", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("PRUEBA UNA ORDEN", color = Muted, fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold)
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
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B3025), contentColor = Accent)
                ) {
                    Text("EJECUTAR ORDEN", fontWeight = FontWeight.Bold)
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Panel)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("RESPUESTA DEL SISTEMA", color = Muted, fontSize = 10.sp, letterSpacing = 1.3.sp, fontWeight = FontWeight.SemiBold)
                    Text(feedback, color = Color.White, fontSize = 14.sp, lineHeight = 21.sp)
                }
            }

            TextButton(onClick = { onRunCommand("menea la chapa") }) {
                Text("Probar comando de ejemplo", color = Accent)
            }

            Text(
                "ALPHA 01  ·  VOZ Y MODELO LOCAL AÚN NO INTEGRADOS",
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                color = Muted.copy(alpha = 0.65f),
                fontSize = 9.sp,
                letterSpacing = 1.sp
            )
        }
    }
}

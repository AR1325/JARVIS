package com.ar1325.jarvis.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ar1325.jarvis.core.memory.KnowledgeGraphSnapshot
import com.ar1325.jarvis.core.memory.KnowledgeKind
import com.ar1325.jarvis.core.memory.KnowledgeNode

private val MapBackground = Color(0xFF071018)
private val MapMuted = Color(0xFF91A4B3)
private val MapAccent = Color(0xFF7BE0B0)
private val KindAccent = Color(0xFF9BD9FF)

@Composable
fun KnowledgeMapScreen(
    snapshot: KnowledgeGraphSnapshot,
    onBack: () -> Unit,
    onSetMemoryEnabled: (Boolean) -> Unit,
    onDeleteNode: (String) -> Unit,
    onClearAll: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }
    val memories = snapshot.nodes.filter { it.id != KnowledgeGraphSnapshot.ROOT_ID }
    val orderedKinds = listOf(
        KnowledgeKind.PROJECT,
        KnowledgeKind.GOAL,
        KnowledgeKind.INTEREST,
        KnowledgeKind.PREFERENCE,
        KnowledgeKind.FACT,
        KnowledgeKind.TOPIC
    )

    Surface(modifier = Modifier.fillMaxSize(), color = MapBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0B1C25), MapBackground, Color(0xFF101A22))
                    )
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) {
                    Text("← VOLVER", color = MapAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Text("JARVIS · MEMORIA LOCAL", color = MapMuted, fontSize = 9.sp, letterSpacing = 1.sp)
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    "MAPA DE CONOCIMIENTO",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.7.sp
                )
                Text(
                    "Un mapa que conecta proyectos, ideas e intereses que aparecen en tus conversaciones.",
                    color = MapMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MapMetric("NODOS", memories.size.toString(), Modifier.weight(1f))
                MapMetric("RELACIONES", snapshot.edges.size.toString(), Modifier.weight(1f))
                MapMetric("FUENTES", memories.sumOf { it.evidence.size }.toString(), Modifier.weight(1f))
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = Color(0xFF123329),
                border = BorderStroke(1.dp, MapAccent.copy(alpha = 0.30f))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("A", color = MapAccent, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Text("ABRAHAM", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Text("NODO CENTRAL · CREADOR", color = MapMuted, fontSize = 9.sp, letterSpacing = 1.sp)
                    Text(
                        "Cada rama nace de algo que expresaste. Las conexiones se construyen a partir de evidencias guardadas localmente.",
                        color = Color(0xFFC0D0CC),
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth().height(22.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.width(1.dp).height(22.dp)
                        .background(MapAccent.copy(alpha = 0.55f))
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF101E29),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("MEMORIA AUTOMÁTICA", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(
                                if (snapshot.memoryEnabled) "JARVIS puede aprender de nuevas conversaciones."
                                else "La extracción está pausada. Tus recuerdos existentes se conservan.",
                                color = MapMuted,
                                fontSize = 10.sp,
                                lineHeight = 15.sp
                            )
                        }
                        Switch(
                            checked = snapshot.memoryEnabled,
                            onCheckedChange = onSetMemoryEnabled
                        )
                    }
                    Text(
                        "Solo se guardan afirmaciones explícitas y no sensibles. Puedes borrar cualquier rama o todo el mapa.",
                        color = MapMuted,
                        fontSize = 10.sp,
                        lineHeight = 15.sp
                    )
                }
            }

            if (memories.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF101E29),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.07f))
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Text("Todavía no hay ramas", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Conversa con JARVIS y comparte de forma natural tus proyectos, intereses, objetivos o preferencias. El mapa se irá formando cuando encuentre información suficientemente clara.",
                            color = MapMuted,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            } else {
                Text(
                    "RAMAS QUE SE ESTÁN FORMANDO",
                    color = MapAccent,
                    fontSize = 10.sp,
                    letterSpacing = 1.3.sp,
                    fontWeight = FontWeight.Bold
                )
                orderedKinds.forEach { kind ->
                    val group = memories.filter { it.kind == kind }.sortedByDescending { it.updatedAt }
                    if (group.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    modifier = Modifier.size(9.dp),
                                    shape = CircleShape,
                                    color = KindAccent
                                ) {}
                                Box(
                                    modifier = Modifier.width(1.dp)
                                        .height((group.size * 92).dp)
                                        .background(KindAccent.copy(alpha = 0.26f))
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(kind.label(), color = KindAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    Text(group.size.toString(), color = MapMuted, fontSize = 10.sp)
                                }
                                group.forEach { node ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.width(12.dp).height(1.dp)
                                                .background(KindAccent.copy(alpha = 0.42f))
                                        )
                                        KnowledgeNodeCard(
                                            node = node,
                                            modifier = Modifier.weight(1f),
                                            onDelete = { onDeleteNode(node.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { confirmClear = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF39232A),
                    contentColor = Color(0xFFFFB7B7)
                ),
                shape = RoundedCornerShape(13.dp)
            ) {
                Text("BORRAR TODO EL MAPA", fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                "Los datos se almacenan en el espacio privado de JARVIS. No se sincronizan con una nube.",
                modifier = Modifier.fillMaxWidth(),
                color = MapMuted,
                fontSize = 9.sp,
                lineHeight = 14.sp
            )
            Spacer(Modifier.height(12.dp))
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Borrar el mapa completo") },
            text = { Text("Se eliminarán todas las ramas y evidencias guardadas. Esta acción no se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearAll()
                }) {
                    Text("Borrar", color = Color(0xFFFF8B8B))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun MapMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(13.dp),
        color = Color(0xFF101E29),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(label, color = MapMuted, fontSize = 8.sp, letterSpacing = 0.8.sp)
        }
    }
}

@Composable
private fun KnowledgeNodeCard(node: KnowledgeNode, modifier: Modifier = Modifier, onDelete: () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF101E29),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.065f))
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    node.label,
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = onDelete) {
                    Text("ELIMINAR", color = Color(0xFFE69A9A), fontSize = 9.sp)
                }
            }
            val latestEvidence = node.evidence.lastOrNull()
            val hasSeparateDescription = node.description.isNotBlank() &&
                (latestEvidence == null ||
                    com.ar1325.jarvis.core.memory.KnowledgeGraphMerger.normalize(node.description) !=
                    com.ar1325.jarvis.core.memory.KnowledgeGraphMerger.normalize(latestEvidence.excerpt))
            if (hasSeparateDescription) {
                Text(node.description, color = MapMuted, fontSize = 11.sp, lineHeight = 16.sp)
            }
            latestEvidence?.let { evidence ->
                Text(
                    "EVIDENCIA · ${evidence.excerpt}",
                    color = Color(0xFFB4C5C0),
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("CONFIANZA ${(node.confidence * 100).toInt()}%", color = MapAccent, fontSize = 8.sp)
                Spacer(Modifier.weight(1f))
                Text("${node.occurrenceCount} menciones", color = MapMuted, fontSize = 8.sp)
            }
        }
    }
}

private fun KnowledgeKind.label(): String = when (this) {
    KnowledgeKind.PERSON -> "PERSONA"
    KnowledgeKind.PROJECT -> "PROYECTOS"
    KnowledgeKind.INTEREST -> "INTERESES"
    KnowledgeKind.GOAL -> "OBJETIVOS"
    KnowledgeKind.PREFERENCE -> "PREFERENCIAS"
    KnowledgeKind.FACT -> "DATOS DECLARADOS"
    KnowledgeKind.TOPIC -> "TEMAS RELACIONADOS"
}

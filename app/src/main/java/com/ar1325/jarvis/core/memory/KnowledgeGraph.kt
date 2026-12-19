package com.ar1325.jarvis.core.memory

import java.text.Normalizer
import java.util.Locale
import java.util.UUID

enum class KnowledgeKind {
    PERSON,
    PROJECT,
    INTEREST,
    GOAL,
    PREFERENCE,
    FACT,
    TOPIC
}

data class KnowledgeEvidence(
    val excerpt: String,
    val timestamp: Long
)

data class KnowledgeNode(
    val id: String,
    val label: String,
    val kind: KnowledgeKind,
    val description: String,
    val confidence: Double,
    val createdAt: Long,
    val updatedAt: Long,
    val occurrenceCount: Int = 1,
    val evidence: List<KnowledgeEvidence> = emptyList()
)

data class KnowledgeEdge(
    val id: String,
    val sourceId: String,
    val targetId: String,
    val relation: String,
    val confidence: Double,
    val createdAt: Long
)

data class KnowledgeCandidate(
    val label: String,
    val kind: KnowledgeKind,
    val description: String,
    val evidence: String,
    val confidence: Double,
    val tags: List<String> = emptyList()
)

data class KnowledgeGraphSnapshot(
    val nodes: List<KnowledgeNode>,
    val edges: List<KnowledgeEdge>,
    val memoryEnabled: Boolean = true
) {
    companion object {
        const val ROOT_ID = "abraham-root"

        fun empty(now: Long = System.currentTimeMillis()): KnowledgeGraphSnapshot =
            KnowledgeGraphSnapshot(
                nodes = listOf(
                    KnowledgeNode(
                        id = ROOT_ID,
                        label = "Abraham",
                        kind = KnowledgeKind.PERSON,
                        description = "Centro personal del mapa de conocimiento.",
                        confidence = 1.0,
                        createdAt = now,
                        updatedAt = now,
                        occurrenceCount = 1
                    )
                ),
                edges = emptyList()
            )
    }
}

object KnowledgeGraphMerger {
    private const val MIN_CONFIDENCE = 0.60
    private const val MAX_EVIDENCE_PER_NODE = 6

    fun merge(
        snapshot: KnowledgeGraphSnapshot,
        candidates: List<KnowledgeCandidate>,
        now: Long = System.currentTimeMillis()
    ): KnowledgeGraphSnapshot {
        if (!snapshot.memoryEnabled || candidates.isEmpty()) return snapshot

        val nodes = snapshot.nodes.toMutableList()
        val edges = snapshot.edges.toMutableList()
        if (nodes.none { it.id == KnowledgeGraphSnapshot.ROOT_ID }) {
            nodes.add(KnowledgeGraphSnapshot.empty(now).nodes.single())
        }

        candidates.forEach { candidate ->
            val label = candidate.label.trim().take(72)
            val excerpt = candidate.evidence.trim().take(320)
            if (label.isBlank() || excerpt.isBlank() ||
                candidate.kind == KnowledgeKind.PERSON ||
                candidate.confidence < MIN_CONFIDENCE
            ) return@forEach

            val normalized = normalize(label)
            if (normalized.isBlank()) return@forEach

            val existingIndex = nodes.indexOfFirst {
                it.kind == candidate.kind && normalize(it.label) == normalized
            }
            val nodeId: String
            if (existingIndex >= 0) {
                val old = nodes[existingIndex]
                nodeId = old.id
                val evidence = (old.evidence + KnowledgeEvidence(excerpt, now))
                    .distinctBy { normalize(it.excerpt) }
                    .takeLast(MAX_EVIDENCE_PER_NODE)
                nodes[existingIndex] = old.copy(
                    description = candidate.description.trim().take(240).ifBlank { old.description },
                    confidence = maxOf(old.confidence, candidate.confidence.coerceIn(0.0, 1.0)),
                    updatedAt = now,
                    occurrenceCount = old.occurrenceCount + 1,
                    evidence = evidence
                )
            } else {
                nodeId = UUID.randomUUID().toString()
                nodes.add(
                    KnowledgeNode(
                        id = nodeId,
                        label = label,
                        kind = candidate.kind,
                        description = candidate.description.trim().take(240),
                        confidence = candidate.confidence.coerceIn(0.0, 1.0),
                        createdAt = now,
                        updatedAt = now,
                        evidence = listOf(KnowledgeEvidence(excerpt, now))
                    )
                )
            }

            val relation = relationFor(candidate.kind)
            addEdge(
                edges,
                KnowledgeEdge(
                    id = "${KnowledgeGraphSnapshot.ROOT_ID}|$nodeId|$relation",
                    sourceId = KnowledgeGraphSnapshot.ROOT_ID,
                    targetId = nodeId,
                    relation = relation,
                    confidence = candidate.confidence.coerceIn(0.0, 1.0),
                    createdAt = now
                )
            )

            candidate.tags.asSequence()
                .map { it.trim().take(48) }
                .filter { it.isNotBlank() }
                .distinctBy(::normalize)
                .take(4)
                .forEach { tag ->
                    val topicIndex = nodes.indexOfFirst {
                        it.kind == KnowledgeKind.TOPIC && normalize(it.label) == normalize(tag)
                    }
                    val topicId = if (topicIndex >= 0) {
                        val existing = nodes[topicIndex]
                        nodes[topicIndex] = existing.copy(updatedAt = now, occurrenceCount = existing.occurrenceCount + 1)
                        existing.id
                    } else {
                        val id = UUID.randomUUID().toString()
                        nodes.add(
                            KnowledgeNode(
                                id = id,
                                label = tag,
                                kind = KnowledgeKind.TOPIC,
                                description = "Tema relacionado con las conversaciones.",
                                confidence = candidate.confidence.coerceIn(0.0, 1.0),
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                        id
                    }
                    addEdge(
                        edges,
                        KnowledgeEdge(
                            id = "$nodeId|$topicId|RELATED_TO",
                            sourceId = nodeId,
                            targetId = topicId,
                            relation = "RELATED_TO",
                            confidence = candidate.confidence.coerceIn(0.0, 1.0),
                            createdAt = now
                        )
                    )
                }
        }

        return snapshot.copy(
            nodes = nodes,
            edges = edges
        )
    }

    fun deleteNode(snapshot: KnowledgeGraphSnapshot, nodeId: String): KnowledgeGraphSnapshot {
        if (nodeId == KnowledgeGraphSnapshot.ROOT_ID) return snapshot
        val remainingEdges = snapshot.edges.filterNot {
            it.sourceId == nodeId || it.targetId == nodeId
        }
        val connectedIds = remainingEdges
            .flatMap { listOf(it.sourceId, it.targetId) }
            .toSet() + KnowledgeGraphSnapshot.ROOT_ID

        return snapshot.copy(
            nodes = snapshot.nodes.filter { node ->
                node.id != nodeId &&
                    (node.kind != KnowledgeKind.TOPIC || node.id in connectedIds)
            },
            edges = remainingEdges
        )
    }

    fun normalize(value: String): String =
        Normalizer.normalize(value.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()

    private fun relationFor(kind: KnowledgeKind): String = when (kind) {
        KnowledgeKind.PROJECT -> "DEVELOPS"
        KnowledgeKind.INTEREST -> "INTERESTED_IN"
        KnowledgeKind.GOAL -> "AIMS_FOR"
        KnowledgeKind.PREFERENCE -> "PREFERS"
        KnowledgeKind.FACT -> "KNOWS"
        KnowledgeKind.TOPIC -> "RELATED_TO"
        KnowledgeKind.PERSON -> "ABOUT"
    }

    private fun addEdge(edges: MutableList<KnowledgeEdge>, edge: KnowledgeEdge) {
        val index = edges.indexOfFirst { it.id == edge.id }
        if (index >= 0) {
            edges[index] = edges[index].copy(confidence = maxOf(edges[index].confidence, edge.confidence))
        } else {
            edges.add(edge)
        }
    }
}

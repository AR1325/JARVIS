package com.ar1325.jarvis.core.memory

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

class KnowledgeGraphRepository(context: Context) {
    private val mutex = Mutex()
    private val file = AtomicFile(
        File(context.applicationContext.filesDir, "knowledge-graph.json")
    )

    suspend fun load(): KnowledgeGraphSnapshot = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!file.baseFile.exists() && !File(file.baseFile.absolutePath + ".bak").exists()) {
                return@withContext KnowledgeGraphSnapshot.empty()
            }
            val raw = file.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
            decode(raw) ?: throw IOException(
                "El mapa de conocimiento existe, pero no se pudo leer. No lo reemplazaré automáticamente."
            )
        }
    }

    suspend fun merge(candidates: List<KnowledgeCandidate>): KnowledgeGraphSnapshot = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = readOrEmpty()
            val updated = KnowledgeGraphMerger.merge(current, candidates)
            if (updated != current) write(updated)
            updated
        }
    }

    suspend fun setMemoryEnabled(enabled: Boolean): KnowledgeGraphSnapshot = mutex.withLock {
        withContext(Dispatchers.IO) {
            val updated = readOrEmpty().copy(memoryEnabled = enabled)
            write(updated)
            updated
        }
    }

    suspend fun deleteNode(nodeId: String): KnowledgeGraphSnapshot = mutex.withLock {
        withContext(Dispatchers.IO) {
            val updated = KnowledgeGraphMerger.deleteNode(readOrEmpty(), nodeId)
            write(updated)
            updated
        }
    }

    suspend fun clear(): KnowledgeGraphSnapshot = mutex.withLock {
        withContext(Dispatchers.IO) {
            val enabled = readOrEmpty().memoryEnabled
            val empty = KnowledgeGraphSnapshot.empty().copy(memoryEnabled = enabled)
            write(empty)
            empty
        }
    }

    suspend fun save(snapshot: KnowledgeGraphSnapshot): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                write(snapshot)
                true
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun readOrEmpty(): KnowledgeGraphSnapshot {
        if (!file.baseFile.exists() && !File(file.baseFile.absolutePath + ".bak").exists()) {
            return KnowledgeGraphSnapshot.empty()
        }
        val raw = file.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
        return decode(raw) ?: throw IOException("El archivo del mapa local está dañado.")
    }

    private fun write(snapshot: KnowledgeGraphSnapshot) {
        val nodes = JSONArray()
        snapshot.nodes.forEach { node ->
            val evidence = JSONArray()
            node.evidence.forEach { item ->
                evidence.put(
                    JSONObject()
                        .put("excerpt", item.excerpt)
                        .put("timestamp", item.timestamp)
                )
            }
            nodes.put(
                JSONObject()
                    .put("id", node.id)
                    .put("label", node.label)
                    .put("kind", node.kind.name)
                    .put("description", node.description)
                    .put("confidence", node.confidence)
                    .put("createdAt", node.createdAt)
                    .put("updatedAt", node.updatedAt)
                    .put("occurrenceCount", node.occurrenceCount)
                    .put("evidence", evidence)
            )
        }

        val edges = JSONArray()
        snapshot.edges.forEach { edge ->
            edges.put(
                JSONObject()
                    .put("id", edge.id)
                    .put("sourceId", edge.sourceId)
                    .put("targetId", edge.targetId)
                    .put("relation", edge.relation)
                    .put("confidence", edge.confidence)
                    .put("createdAt", edge.createdAt)
            )
        }

        val root = JSONObject()
            .put("schema", SCHEMA_VERSION)
            .put("memoryEnabled", snapshot.memoryEnabled)
            .put("nodes", nodes)
            .put("edges", edges)

        val output = file.startWrite()
        try {
            output.write(root.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(output)
        } catch (exception: Exception) {
            file.failWrite(output)
            throw exception
        }
    }

    private fun decode(raw: String): KnowledgeGraphSnapshot? = runCatching {
        val root = JSONObject(raw)
        if (root.optInt("schema", -1) != SCHEMA_VERSION) return@runCatching null

        val nodesJson = root.optJSONArray("nodes") ?: JSONArray()
        val nodes = buildList {
            for (index in 0 until nodesJson.length()) {
                val item = nodesJson.optJSONObject(index) ?: continue
                val kind = runCatching {
                    KnowledgeKind.valueOf(item.optString("kind"))
                }.getOrNull() ?: continue
                val id = item.optString("id").takeIf(String::isNotBlank) ?: continue
                val label = item.optString("label").takeIf(String::isNotBlank) ?: continue
                val evidenceJson = item.optJSONArray("evidence") ?: JSONArray()
                val evidence = buildList {
                    for (evidenceIndex in 0 until evidenceJson.length()) {
                        val entry = evidenceJson.optJSONObject(evidenceIndex) ?: continue
                        val excerpt = entry.optString("excerpt").takeIf(String::isNotBlank) ?: continue
                        add(KnowledgeEvidence(excerpt, entry.optLong("timestamp", 0L)))
                    }
                }
                add(
                    KnowledgeNode(
                        id = id,
                        label = label,
                        kind = kind,
                        description = item.optString("description"),
                        confidence = item.optDouble("confidence", 0.0).coerceIn(0.0, 1.0),
                        createdAt = item.optLong("createdAt", 0L),
                        updatedAt = item.optLong("updatedAt", 0L),
                        occurrenceCount = item.optInt("occurrenceCount", 1).coerceAtLeast(1),
                        evidence = evidence
                    )
                )
            }
        }

        val edgesJson = root.optJSONArray("edges") ?: JSONArray()
        val edges = buildList {
            for (index in 0 until edgesJson.length()) {
                val item = edgesJson.optJSONObject(index) ?: continue
                val id = item.optString("id").takeIf(String::isNotBlank) ?: continue
                val source = item.optString("sourceId").takeIf(String::isNotBlank) ?: continue
                val target = item.optString("targetId").takeIf(String::isNotBlank) ?: continue
                add(
                    KnowledgeEdge(
                        id = id,
                        sourceId = source,
                        targetId = target,
                        relation = item.optString("relation"),
                        confidence = item.optDouble("confidence", 0.0).coerceIn(0.0, 1.0),
                        createdAt = item.optLong("createdAt", 0L)
                    )
                )
            }
        }

        val nodesWithRoot = if (nodes.any { it.id == KnowledgeGraphSnapshot.ROOT_ID }) {
            nodes
        } else {
            KnowledgeGraphSnapshot.empty().nodes + nodes
        }
        val validIds = nodesWithRoot.mapTo(mutableSetOf()) { it.id }
        KnowledgeGraphSnapshot(
            nodes = nodesWithRoot,
            edges = edges.filter { it.sourceId in validIds && it.targetId in validIds },
            memoryEnabled = root.optBoolean("memoryEnabled", true)
        )
    }.getOrNull()

    private companion object {
        const val SCHEMA_VERSION = 1
    }
}

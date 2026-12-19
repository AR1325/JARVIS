package com.ar1325.jarvis.core.chat

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class JarvisChatMessage(
    val text: String,
    val fromUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class JarvisChatThread(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val messages: List<JarvisChatMessage>
)

data class ChatSnapshot(
    val chats: List<JarvisChatThread>,
    val currentChatId: String?
)

/**
 * Local-only chat history.
 *
 * The history is stored in an app-private AtomicFile instead of one large
 * SharedPreferences value. Reads and writes run on Dispatchers.IO, and the
 * previous alpha13 preference format is migrated on first launch.
 */
class ChatRepository(context: Context) {
    companion object {
        private const val PREFS = "jarvis_chat_history"
        private const val KEY_CHATS = "chats_json"
        private const val KEY_CURRENT_CHAT = "current_chat_id"
        private const val SCHEMA_VERSION = 1
    }

    private val ioMutex = Mutex()
    private val historyFile = AtomicFile(
        File(context.applicationContext.filesDir, "chat-history.json")
    )
    private val legacyPreferences = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun createChat(now: Long = System.currentTimeMillis()): JarvisChatThread =
        JarvisChatThread(
            id = UUID.randomUUID().toString(),
            title = "Nueva conversación",
            createdAt = now,
            updatedAt = now,
            messages = emptyList()
        )

    suspend fun load(): ChatSnapshot = ioMutex.withLock {
        withContext(Dispatchers.IO) {
            val baseFile = historyFile.baseFile
            val backupFile = File(baseFile.absolutePath + ".bak")
            if (baseFile.exists() || backupFile.exists()) {
                // openRead() also restores AtomicFile's .bak after an interrupted write.
                val stored = historyFile.openRead().bufferedReader(Charsets.UTF_8).use {
                    it.readText()
                }
                return@withContext decodeSnapshot(stored)
                    ?: throw IOException(
                        "El historial local existe, pero su contenido no es válido. " +
                            "No lo reemplazaré automáticamente."
                    )
            }

            // One-time migration from alpha13's SharedPreferences-backed history.
            val legacyJson = legacyPreferences.getString(KEY_CHATS, null)
            val legacySnapshot = legacyJson?.let(::decodeSnapshot)
            if (legacySnapshot != null) {
                if (runCatching { writeSnapshot(legacySnapshot) }.isSuccess) {
                    legacyPreferences.edit()
                        .remove(KEY_CHATS)
                        .remove(KEY_CURRENT_CHAT)
                        .commit()
                }
                return@withContext legacySnapshot
            }

            ChatSnapshot(emptyList(), null)
        }
    }

    suspend fun save(snapshot: ChatSnapshot): Boolean = ioMutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                writeSnapshot(snapshot)
                true
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun writeSnapshot(snapshot: ChatSnapshot) {
        val chatsJson = JSONArray()
        snapshot.chats.forEach { chat ->
            val messagesJson = JSONArray()
            chat.messages.forEach { message ->
                messagesJson.put(
                    JSONObject()
                        .put("text", message.text)
                        .put("fromUser", message.fromUser)
                        .put("timestamp", message.timestamp)
                )
            }
            chatsJson.put(
                JSONObject()
                    .put("id", chat.id)
                    .put("title", chat.title)
                    .put("createdAt", chat.createdAt)
                    .put("updatedAt", chat.updatedAt)
                    .put("messages", messagesJson)
            )
        }

        val root = JSONObject()
            .put("schema", SCHEMA_VERSION)
            .put("chats", chatsJson)
            .put(KEY_CURRENT_CHAT, snapshot.currentChatId)

        val output = historyFile.startWrite()
        try {
            output.write(root.toString().toByteArray(Charsets.UTF_8))
            historyFile.finishWrite(output)
        } catch (exception: Exception) {
            historyFile.failWrite(output)
            throw exception
        }
    }

    private fun decodeSnapshot(raw: String): ChatSnapshot? = runCatching {
        val root = JSONObject(raw)
        if (root.optInt("schema", SCHEMA_VERSION) != SCHEMA_VERSION) {
            return@runCatching null
        }

        val chatsJson = root.optJSONArray("chats") ?: JSONArray()
        val chats = buildList {
            for (index in 0 until chatsJson.length()) {
                val item = chatsJson.optJSONObject(index) ?: continue
                val messagesJson = item.optJSONArray("messages") ?: JSONArray()
                val messages = buildList {
                    for (messageIndex in 0 until messagesJson.length()) {
                        val message = messagesJson.optJSONObject(messageIndex) ?: continue
                        val text = message.optString("text").takeIf(String::isNotBlank) ?: continue
                        add(
                            JarvisChatMessage(
                                text = text,
                                fromUser = message.optBoolean("fromUser"),
                                timestamp = message.optLong("timestamp", 0L)
                                    .takeIf { it > 0L } ?: System.currentTimeMillis()
                            )
                        )
                    }
                }
                val id = item.optString("id").takeIf(String::isNotBlank) ?: continue
                val createdAt = item.optLong("createdAt", System.currentTimeMillis())
                add(
                    JarvisChatThread(
                        id = id,
                        title = item.optString("title").ifBlank { "Conversación" },
                        createdAt = createdAt,
                        updatedAt = item.optLong("updatedAt", createdAt),
                        messages = messages
                    )
                )
            }
        }.sortedByDescending { it.updatedAt }

        ChatSnapshot(
            chats = chats,
            currentChatId = root.optString(KEY_CURRENT_CHAT).takeIf(String::isNotBlank)
        )
    }.getOrNull()

    fun export(chat: JarvisChatThread): String = ChatTranscriptFormatter.format(chat)

    fun formatTimestamp(timestamp: Long): String =
        SimpleDateFormat("dd MMM · HH:mm", Locale("es", "PA")).format(Date(timestamp))
}

object ChatTranscriptFormatter {
    fun format(
        chat: JarvisChatThread,
        locale: Locale = Locale("es", "PA"),
        timeZone: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): String {
        val formatter = SimpleDateFormat("dd MMM yyyy · HH:mm", locale).apply {
            this.timeZone = timeZone
        }
        return buildString {
            appendLine("JARVIS · " + chat.title)
            appendLine("Creado: " + formatter.format(Date(chat.createdAt)))
            appendLine("Mensajes: " + chat.messages.size)
            appendLine()
            chat.messages.forEach { message ->
                val speaker = if (message.fromUser) "Tú" else "JARVIS"
                appendLine(formatter.format(Date(message.timestamp)) + " · " + speaker)
                appendLine(message.text)
                appendLine()
            }
        }.trimEnd()
    }
}

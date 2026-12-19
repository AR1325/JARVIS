package com.ar1325.jarvis.core.chat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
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
 * Local-only chat history. Conversations are stored in private app preferences;
 * no message content is sent to a remote service by this repository.
 */
class ChatRepository(context: Context) {
    companion object {
        private const val PREFS = "jarvis_chat_history"
        private const val KEY_CHATS = "chats_json"
        private const val KEY_CURRENT_CHAT = "current_chat_id"
        private const val SCHEMA_VERSION = 1
    }

    private val preferences = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun createChat(now: Long = System.currentTimeMillis()): JarvisChatThread =
        JarvisChatThread(
            id = UUID.randomUUID().toString(),
            title = "Nueva conversación",
            createdAt = now,
            updatedAt = now,
            messages = emptyList()
        )

    fun load(): ChatSnapshot {
        val raw = preferences.getString(KEY_CHATS, null)
            ?: return ChatSnapshot(emptyList(), null)

        return runCatching {
            val root = JSONObject(raw)
            if (root.optInt("schema", SCHEMA_VERSION) != SCHEMA_VERSION) {
                return@runCatching ChatSnapshot(emptyList(), null)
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
        }.getOrElse {
            ChatSnapshot(emptyList(), null)
        }
    }

    fun save(snapshot: ChatSnapshot) {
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

        preferences.edit()
            .putString(KEY_CHATS, root.toString())
            .putString(KEY_CURRENT_CHAT, snapshot.currentChatId)
            .apply()
    }

    fun export(chat: JarvisChatThread): String {
        val formatter = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale("es", "PA"))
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

    fun formatTimestamp(timestamp: Long): String =
        SimpleDateFormat("dd MMM · HH:mm", Locale("es", "PA")).format(Date(timestamp))
}

package com.ar1325.jarvis.platform.ai

import android.content.Context
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Owns one CPU-only LiteRT-LM engine and one conversation.
 * All native initialization, inference and teardown are serialized away from the UI thread.
 *
 * This first engine provides local conversation only. It cannot execute actions by itself;
 * Android actions continue to pass through the typed skill registry.
 */
class LocalAiEngine(
    context: Context,
    private val modelRepository: LocalModelRepository
) {
    private val cacheDirectory = context.applicationContext.cacheDir.absolutePath
    private val mutex = Mutex()

    @Volatile private var engine: Engine? = null
    @Volatile private var conversation: Conversation? = null

    val isLoaded: Boolean
        get() = engine != null && conversation != null

    suspend fun load() = mutex.withLock {
        if (isLoaded) return@withLock

        val modelFile = modelRepository.modelFile()
        require(modelRepository.isDownloaded()) {
            "Primero descarga el modelo local de JARVIS."
        }

        withContext(Dispatchers.IO) {
            val newEngine = Engine(
                EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = Backend.CPU(),
                    cacheDir = cacheDirectory
                )
            )

            try {
                newEngine.initialize()

                val newConversation = newEngine.createConversation(conversationConfig())

                engine = newEngine
                conversation = newConversation
            } catch (exception: Exception) {
                runCatching { newEngine.close() }
                throw exception
            }
        }
    }

    suspend fun resetConversation() = mutex.withLock {
        val activeEngine = engine ?: return@withLock
        withContext(Dispatchers.IO) {
            val replacement = activeEngine.createConversation(conversationConfig())
            val previous = conversation
            conversation = replacement
            runCatching { previous?.close() }
            Unit
        }
    }

    private fun conversationConfig(): ConversationConfig =
        ConversationConfig(
            systemInstruction = Contents.of(
                """
                Eres JARVIS, un asistente personal que funciona localmente en Android.
                Responde en español natural, de forma breve y útil.
                No muestres razonamientos internos; entrega solo la respuesta final.
                Puedes conversar y explicar capacidades, pero no afirmes que ejecutaste
                una acción del teléfono si la aplicación no te ha confirmado ese resultado.
                Las acciones reales solo se ejecutan mediante herramientas Android autorizadas.
                No inventes datos personales ni supongas que tienes acceso a internet.
                """.trimIndent()
            ),
            samplerConfig = SamplerConfig(
                topK = 20,
                topP = 0.9,
                temperature = 0.4
            ),
            thinkingConfig = ThinkingConfig(
                enableThinking = false,
                thinkingTokenBudget = 0
            ),
            maxOutputToken = 256
        )

    suspend fun respond(prompt: String): String = mutex.withLock {
        require(prompt.isNotBlank()) { "El mensaje está vacío." }
        val activeConversation = conversation
            ?: throw IllegalStateException("El modelo local todavía no está cargado.")

        withContext(Dispatchers.IO) {
            val response = StringBuilder()
            activeConversation.sendMessageAsync(prompt).collect { message ->
                response.append(message.toString())
            }

            response.toString().trim().ifBlank {
                "No recibí una respuesta del modelo local."
            }
        }
    }

    suspend fun unload() = mutex.withLock {
        withContext(Dispatchers.IO) {
            runCatching { conversation?.close() }
            conversation = null
            runCatching { engine?.close() }
            engine = null
        }
    }
}

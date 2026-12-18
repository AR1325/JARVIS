package com.ar1325.jarvis.platform.voice

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

data class WakeWordDownloadProgress(
    val fileName: String,
    val completedFiles: Int,
    val totalFiles: Int
)

/**
 * Downloads the Spanish Zipformer keyword-spotting model into app-private storage.
 *
 * FP32 weights are used for the first prototype because the model card reports
 * evaluation for the FP32 export but says the INT8 variant still needs evaluation.
 */
class WakeWordModelRepository(context: Context) {
    companion object {
        const val MODEL_NAME = "Spanish Zipformer KWS · 3.3M"
        private const val MODEL_REVISION = "d4fa6bd"
        private const val BASE_URL =
            "https://huggingface.co/jguerrisi/sherpa-onnx-kws-zipformer-es-3M-2026-08-08/resolve/$MODEL_REVISION/"

        const val ENCODER = "encoder-epoch-20-avg-2-chunk-16-left-64.onnx"
        const val DECODER = "decoder-epoch-20-avg-2-chunk-16-left-64.onnx"
        const val JOINER = "joiner-epoch-20-avg-2-chunk-16-left-64.onnx"
        const val TOKENS = "tokens.txt"
        const val KEYWORDS = "keywords.txt"

        private data class ModelFile(val name: String, val minimumBytes: Long)

        private val modelFiles = listOf(
            ModelFile(ENCODER, 100_000L),
            ModelFile(DECODER, 10_000L),
            ModelFile(JOINER, 100_000L),
            ModelFile(TOKENS, 100L)
        )
    }

    private val appContext = context.applicationContext
    private val modelDirectory = File(appContext.filesDir, "models/jarvis-wake").apply {
        mkdirs()
    }

    fun isDownloaded(): Boolean =
        modelFiles.all { file ->
            val target = File(modelDirectory, file.name)
            target.isFile && target.length() >= file.minimumBytes
        } && File(modelDirectory, KEYWORDS).isFile &&
            File(modelDirectory, KEYWORDS).length() > 8L

    fun modelDirectory(): File = modelDirectory

    suspend fun download(
        onProgress: (WakeWordDownloadProgress) -> Unit
    ): File = withContext(Dispatchers.IO) {
        copyPackagedKeywords()

        var completed = 0
        for (modelFile in modelFiles) {
            coroutineContext.ensureActive()
            val target = File(modelDirectory, modelFile.name)
            if (!target.isFile || target.length() < modelFile.minimumBytes) {
                downloadFile(modelFile.name, modelFile.minimumBytes, target)
            }
            completed += 1
            onProgress(
                WakeWordDownloadProgress(
                    fileName = modelFile.name,
                    completedFiles = completed,
                    totalFiles = modelFiles.size
                )
            )
        }

        check(isDownloaded()) {
            "El detector de activación quedó incompleto."
        }
        modelDirectory
    }

    private fun copyPackagedKeywords() {
        val target = File(modelDirectory, KEYWORDS)
        if (target.isFile && target.length() > 8L) return

        val temporary = File(modelDirectory, "$KEYWORDS.download")
        appContext.assets.open("jarvis_wake/$KEYWORDS").use { input ->
            temporary.outputStream().use { output -> input.copyTo(output) }
        }

        if (temporary.length() <= 8L) {
            temporary.delete()
            throw IOException("El archivo de palabras clave está vacío.")
        }

        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }
    }

    private suspend fun downloadFile(
        name: String,
        minimumBytes: Long,
        target: File
    ) {
        val temporary = File(modelDirectory, "$name.download")
        temporary.delete()

        val connection = (URL(BASE_URL + name).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "JARVIS-Android/0.3")
            setRequestProperty("Accept", "application/octet-stream")
        }

        try {
            connection.connect()
            if (connection.responseCode !in 200..299) {
                throw IOException("No pude descargar $name (HTTP ${connection.responseCode}).")
            }

            val announcedSize = connection.contentLengthLong
            if (announcedSize > 0L && announcedSize < minimumBytes) {
                throw IOException("El servidor entregó un archivo demasiado pequeño: $name.")
            }

            var written = 0L
            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(temporary).buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 8)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        written += count
                    }
                    output.flush()
                }
            }

            if (written < minimumBytes ||
                (announcedSize > 0L && announcedSize != written)
            ) {
                throw IOException("La descarga de $name está incompleta.")
            }

            if (target.exists() && !target.delete()) {
                throw IOException("No pude reemplazar $name.")
            }
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                if (target.length() != written) {
                    target.delete()
                    throw IOException("No pude verificar $name después de copiarlo.")
                }
                temporary.delete()
            }
        } catch (exception: Exception) {
            temporary.delete()
            throw exception
        } finally {
            connection.disconnect()
        }
    }
}

package com.ar1325.jarvis.platform.ai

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

data class ModelDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long
) {
    val percent: Int?
        get() = if (totalBytes > 0L) {
            ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100)
        } else {
            null
        }

    val downloadedMiB: Int
        get() = (downloadedBytes / (1024L * 1024L)).toInt()
}

/**
 * Downloads a pinned, CPU-compatible Qwen3 INT4 export.
 * The model is never bundled in the APK.
 */
class LocalModelRepository(context: Context) {
    companion object {
        const val MODEL_FILE_NAME = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm"
        const val MODEL_DISPLAY_NAME = "Qwen3 0.6B · INT4 · CPU"
        const val APPROXIMATE_SIZE = "328 MiB"

        private const val MINIMUM_FILE_SIZE = 300L * 1024L * 1024L
        private const val MODEL_URL =
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/e6bb3e4a1eb3f663153f0c1c12b735d64be657a7/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm"

        private const val CONNECT_TIMEOUT_MS = 30_000
        private const val READ_TIMEOUT_MS = 60_000
    }

    private val modelDirectory = File(context.applicationContext.filesDir, "models/jarvis")
        .apply { mkdirs() }

    private val finalFile = File(modelDirectory, MODEL_FILE_NAME)
    private val partialFile = File(modelDirectory, "$MODEL_FILE_NAME.download")

    fun modelFile(): File = finalFile

    fun isDownloaded(): Boolean =
        finalFile.isFile && finalFile.length() >= MINIMUM_FILE_SIZE

    suspend fun download(
        onProgress: (ModelDownloadProgress) -> Unit
    ): File = withContext(Dispatchers.IO) {
        if (isDownloaded()) return@withContext finalFile

        partialFile.delete()
        val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "JARVIS-Android/0.2")
            setRequestProperty("Accept", "application/octet-stream")
        }

        try {
            connection.connect()
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IOException("El servidor respondió HTTP $responseCode.")
            }

            val totalBytes = connection.contentLengthLong
            if (totalBytes > 0L && totalBytes < MINIMUM_FILE_SIZE) {
                throw IOException("El archivo remoto es demasiado pequeño para ser el modelo esperado.")
            }

            var downloaded = 0L
            var lastReportedMiB = -1
            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(partialFile).buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 8)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        downloaded += count

                        val currentMiB = (downloaded / (1024L * 1024L)).toInt()
                        if (currentMiB != lastReportedMiB) {
                            lastReportedMiB = currentMiB
                            onProgress(ModelDownloadProgress(downloaded, totalBytes))
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded < MINIMUM_FILE_SIZE) {
                throw IOException("La descarga quedó incompleta ($downloaded bytes).")
            }
            if (totalBytes > 0L && downloaded != totalBytes) {
                throw IOException("La descarga no coincide con el tamaño anunciado por el servidor.")
            }

            if (finalFile.exists() && !finalFile.delete()) {
                throw IOException("No pude reemplazar un archivo de modelo anterior.")
            }

            // The temporary and final files live in the same private directory.
            if (!partialFile.renameTo(finalFile)) {
                partialFile.copyTo(finalFile, overwrite = true)
                if (finalFile.length() != downloaded) {
                    finalFile.delete()
                    throw IOException("No pude verificar el archivo final después de copiarlo.")
                }
                partialFile.delete()
            }

            onProgress(ModelDownloadProgress(downloaded, totalBytes))
            finalFile
        } catch (exception: Exception) {
            partialFile.delete()
            throw exception
        } finally {
            connection.disconnect()
        }
    }

    fun deleteModel(): Boolean {
        partialFile.delete()
        return !finalFile.exists() || finalFile.delete()
    }
}

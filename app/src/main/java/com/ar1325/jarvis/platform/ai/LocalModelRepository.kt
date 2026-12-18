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
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

enum class LocalModelVariant(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val fileName: String,
    val downloadUrl: String,
    val approximateSize: String,
    val minimumFileSize: Long,
    val expectedSha256: String?
) {
    GEMMA_4_E2B(
        id = "gemma-4-e2b-it",
        displayName = "Gemma 4 E2B-it",
        shortLabel = "Gemma 4 E2B · principal",
        fileName = "gemma-4-E2B-it.litertlm",
        downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/ee5aff3ceb300961612fa38b314dd4ff8dfabea0/gemma-4-E2B-it.litertlm",
        approximateSize = "2.48 GB",
        minimumFileSize = 2_400_000_000L,
        expectedSha256 = "3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415"
    ),
    QWEN3_06B(
        id = "qwen3-0.6b",
        displayName = "Qwen3 0.6B · INT4",
        shortLabel = "Qwen3 · ligero",
        fileName = "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/e6bb3e4a1eb3f663153f0c1c12b735d64be657a7/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        approximateSize = "328 MiB",
        minimumFileSize = 300L * 1024L * 1024L,
        expectedSha256 = null
    );

    companion object {
        fun fromId(id: String?): LocalModelVariant? =
            entries.firstOrNull { it.id == id }
    }
}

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

    val totalMiB: Long
        get() = totalBytes / (1024L * 1024L)
}

/**
 * Downloads a LiteRT-LM model into app-private storage.
 * Gemma 4 is verified against the SHA-256 published by Hugging Face.
 * Qwen retains its pre-alpha07 file path so existing downloads are reused.
 */
class LocalModelRepository(
    context: Context,
    val variant: LocalModelVariant = LocalModelVariant.GEMMA_4_E2B
) {
    companion object {
        private const val CONNECT_TIMEOUT_MS = 30_000
        private const val READ_TIMEOUT_MS = 90_000
    }

    private val modelDirectory = File(context.applicationContext.filesDir, "models/jarvis")
        .apply { mkdirs() }

    private val finalFile = File(modelDirectory, variant.fileName)
    private val partialFile = File(modelDirectory, variant.fileName + ".download")

    fun modelFile(): File = finalFile

    fun isDownloaded(): Boolean =
        finalFile.isFile && finalFile.length() >= variant.minimumFileSize

    suspend fun download(
        onProgress: (ModelDownloadProgress) -> Unit
    ): File = withContext(Dispatchers.IO) {
        if (isDownloaded()) return@withContext finalFile

        if (!modelDirectory.exists() && !modelDirectory.mkdirs()) {
            throw IOException("No pude crear el almacenamiento privado del modelo.")
        }
        partialFile.delete()

        val connection = (URL(variant.downloadUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("User-Agent", "JARVIS-Android/0.4")
            setRequestProperty("Accept", "application/octet-stream")
        }

        try {
            connection.connect()
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IOException("El servidor respondió HTTP " + responseCode + ".")
            }

            val totalBytes = connection.contentLengthLong
            if (totalBytes > 0L && totalBytes < variant.minimumFileSize) {
                throw IOException("El archivo remoto es demasiado pequeño para " + variant.displayName + ".")
            }

            var downloaded = 0L
            var lastReportedMiB = -1
            val digest = variant.expectedSha256?.let { MessageDigest.getInstance("SHA-256") }

            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(partialFile).buffered().use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 8)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        digest?.update(buffer, 0, count)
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

            if (downloaded < variant.minimumFileSize) {
                throw IOException("La descarga quedó incompleta (" + downloaded + " bytes).")
            }
            if (totalBytes > 0L && downloaded != totalBytes) {
                throw IOException("La descarga no coincide con el tamaño anunciado por el servidor.")
            }

            val actualSha256 = digest?.digest()?.joinToString("") { byte ->
                "%02x".format(byte)
            }
            if (variant.expectedSha256 != null &&
                !actualSha256.equals(variant.expectedSha256, ignoreCase = true)
            ) {
                throw IOException(
                    "La verificación SHA-256 de " + variant.displayName + " falló. " +
                        "El archivo temporal se descartó para evitar cargar un modelo alterado."
                )
            }

            if (finalFile.exists() && !finalFile.delete()) {
                throw IOException("No pude reemplazar un archivo de modelo anterior.")
            }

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

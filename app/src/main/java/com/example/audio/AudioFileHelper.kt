package com.example.audio

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.net.toUri
import com.example.data.model.TranscriptionRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

const val MAX_INLINE_AUDIO_BYTES = 20L * 1024L * 1024L

data class PreparedAudioFile(
    val file: File,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
)

object AudioFileHelper {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun copyUriToCache(context: Context, uri: Uri): Result<PreparedAudioFile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                var displayName = "audio_importado"
                var reportedSize = -1L

                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            displayName = cursor.getString(nameIdx).orEmpty().ifBlank { displayName }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            reportedSize = cursor.getLong(sizeIdx)
                        }
                    }
                }

                if (reportedSize > MAX_INLINE_AUDIO_BYTES) {
                    throw IllegalArgumentException("O arquivo excede o limite de 20 MB (${formatFileSize(reportedSize)}). Escolha um áudio menor.")
                }

                val detectedMime = resolver.getType(uri)
                    ?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
                    ?: guessMimeTypeFromName(displayName)

                val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
                    .takeIf { it.isNotBlank() && it.length <= 5 }
                    ?: mimeToExtension(detectedMime)

                val targetFile = File(context.cacheDir, "upload_${System.currentTimeMillis()}.$ext")
                var totalBytes = 0L

                resolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            totalBytes += read
                            if (totalBytes > MAX_INLINE_AUDIO_BYTES) {
                                targetFile.delete()
                                throw IllegalArgumentException("O arquivo excede o limite de 20 MB para transcrição por IA.")
                            }
                            output.write(buffer, 0, read)
                        }
                    }
                } ?: throw IllegalStateException("Não foi possível ler o arquivo selecionado.")

                if (totalBytes == 0L) {
                    targetFile.delete()
                    throw IllegalStateException("O arquivo selecionado está vazio.")
                }

                PreparedAudioFile(
                    file = targetFile,
                    displayName = displayName,
                    mimeType = detectedMime,
                    sizeBytes = totalBytes,
                    durationMs = readDurationMs(targetFile),
                )
            }
        }

    suspend fun downloadDirectAudioUrl(context: Context, rawUrl: String): Result<PreparedAudioFile> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = rawUrl.trim()
                if (!url.startsWith("https://") && !url.startsWith("http://")) {
                    throw IllegalArgumentException("Informe um link válido começando com https:// ou http://")
                }

                val lower = url.lowercase(Locale.ROOT)
                if ("youtube.com" in lower || "youtu.be" in lower || "drive.google.com" in lower || "dropbox.com" in lower) {
                    throw IllegalArgumentException("Links de páginas como YouTube, Drive ou Dropbox não permitem leitura direta no app. Baixe o arquivo e use a opção Enviar arquivo.")
                }

                val request = Request.Builder().url(url).get().build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Não foi possível baixar o áudio (HTTP ${response.code}).")
                    }
                    val body = response.body ?: throw IllegalStateException("Resposta vazia do servidor.")
                    val contentLength = body.contentLength()
                    if (contentLength > MAX_INLINE_AUDIO_BYTES) {
                        throw IllegalArgumentException("O áudio no link excede 20 MB (${formatFileSize(contentLength)}).")
                    }

                    val contentType = response.header("Content-Type")
                        ?.substringBefore(';')
                        ?.trim()
                        ?.lowercase(Locale.ROOT)
                        .orEmpty()

                    if (contentType.startsWith("text/") || contentType.contains("html")) {
                        throw IllegalArgumentException("O link aponta para uma página web, não para um arquivo de áudio direto.")
                    }

                    val urlFileName = url.toUri().lastPathSegment.orEmpty().ifBlank { "audio_link" }
                    val finalMime = when {
                        contentType.startsWith("audio/") || contentType.startsWith("video/") -> contentType
                        else -> guessMimeTypeFromName(urlFileName)
                    }
                    val ext = mimeToExtension(finalMime)
                    val targetFile = File(context.cacheDir, "url_${System.currentTimeMillis()}.$ext")
                    var totalBytes = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                totalBytes += read
                                if (totalBytes > MAX_INLINE_AUDIO_BYTES) {
                                    targetFile.delete()
                                    throw IllegalArgumentException("O áudio baixado excedeu o limite de 20 MB.")
                                }
                                output.write(buffer, 0, read)
                            }
                        }
                    }

                    if (totalBytes == 0L) {
                        targetFile.delete()
                        throw IllegalStateException("O arquivo do link está vazio.")
                    }

                    PreparedAudioFile(
                        file = targetFile,
                        displayName = urlFileName,
                        mimeType = finalMime,
                        sizeBytes = totalBytes,
                        durationMs = readDurationMs(targetFile),
                    )
                }
            }
        }

    fun readDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    fun guessMimeTypeFromName(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
            "mp3" -> "audio/mp3"
            "wav" -> "audio/wav"
            "m4a", "aac" -> "audio/mp4"
            "ogg", "opus" -> "audio/ogg"
            "flac" -> "audio/flac"
            "mp4" -> "video/mp4"
            "webm" -> "audio/webm"
            else -> "audio/mp4"
        }
    }

    private fun mimeToExtension(mime: String): String {
        return when (mime.lowercase(Locale.ROOT)) {
            "audio/mp3", "audio/mpeg" -> "mp3"
            "audio/wav", "audio/x-wav" -> "wav"
            "audio/ogg", "audio/opus" -> "ogg"
            "audio/flac" -> "flac"
            "audio/webm", "video/webm" -> "webm"
            "video/mp4" -> "mp4"
            else -> "m4a"
        }
    }

    fun formatDuration(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb)
        val mb = kb / 1024.0
        return String.format(Locale.US, "%.1f MB", mb)
    }

    fun buildExportText(record: TranscriptionRecord): String = buildString {
        appendLine(record.title)
        appendLine("Origem: ${record.sourceType.displayLabel} • Idioma: ${record.detectedLanguage}")
        if (record.durationMs > 0L) {
            appendLine("Duração: ${formatDuration(record.durationMs)}")
        }
        appendLine()
        if (record.summary.isNotBlank()) {
            appendLine("RESUMO")
            appendLine(record.summary)
            if (record.keyPoints.isNotEmpty()) {
                appendLine()
                appendLine("PONTOS PRINCIPAIS")
                record.keyPoints.forEach { appendLine("• $it") }
            }
            appendLine()
        }
        appendLine("TRANSCRIÇÃO COMPLETA")
        if (record.segments.size > 1) {
            record.segments.forEach { seg ->
                appendLine("[${seg.timestamp}] ${seg.speaker}: ${seg.text}")
            }
        } else {
            appendLine(record.fullText)
        }
    }
}

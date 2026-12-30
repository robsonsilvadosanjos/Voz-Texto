package com.example.data.ai

import android.util.Log
import com.example.data.model.AiSummaryResult
import com.example.data.model.AiTranscriptionResult
import com.example.data.model.LanguageOption
import com.example.data.model.SpeakerSegment
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiAudioService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

fun formatAiErrorMessage(error: Throwable, fallback: String): String {
    val rawMessage = error.localizedMessage.orEmpty()
    val lower = rawMessage.lowercase()
    return when {
        "default firebaseapp is not initialized" in lower ->
            "O Firebase não foi configurado neste APK (arquivo google-services.json ausente no build). Configure o secret GOOGLE_SERVICES_JSON no GitHub Actions ou gere o APK com o arquivo presente."
        "app check" in lower ->
            "Token do Firebase App Check inválido (Firebase App Check token is invalid). Em APKs de debug abertos fora do AI Studio não há token autorizado. Instale o APK de release (VozTexto-release.apk) ou baixe o APK pelo AI Studio."
        else -> rawMessage.ifBlank { fallback }
    }
}

class GeminiAudioService {

    private val transcriptionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short descriptive title in Portuguese (3 to 7 words)"),
            "detectedLanguage" to Schema.string(description = "Detected spoken language name in Portuguese, e.g. Português (BR)"),
            "summary" to Schema.string(description = "Concise executive summary of the audio content (empty string if summary disabled)"),
            "keyPoints" to Schema.array(
                items = Schema.string(),
                description = "Key bullet takeaways extracted from the audio (empty array if summary disabled)"
            ),
            "fullText" to Schema.string(description = "Complete accurate verbatim transcription with punctuation"),
            "segments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "speaker" to Schema.string(description = "Speaker label such as Locutor 1, Locutor 2"),
                        "timestamp" to Schema.string(description = "Approximate timestamp in MM:SS format"),
                        "text" to Schema.string(description = "Spoken text for this segment"),
                    )
                ),
                description = "Ordered list of speaker-divided transcript segments"
            )
        )
    )

    private val summarySchema = Schema.obj(
        properties = mapOf(
            "summary" to Schema.string(description = "Concise summary in Portuguese"),
            "keyPoints" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 clear key bullet takeaways in Portuguese"
            )
        )
    )

    private fun buildTranscriptionConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = transcriptionSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildSummaryConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = summarySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildTextConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTranscriptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildTranscriptionConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackTranscriptionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildTranscriptionConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primarySummaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildSummaryConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackSummaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildSummaryConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primaryNarrationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildTextConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val fallbackNarrationModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildTextConfig(ThinkingLevel.LOW),
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun parseJsonObject(raw: String): JSONObject {
        val trimmed = raw.trim()
        val cleaned = if (trimmed.startsWith("```")) {
            trimmed
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
        } else {
            trimmed
        }
        return JSONObject(cleaned)
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun transcribeAudio(
        audioBytes: ByteArray,
        mimeType: String,
        language: LanguageOption,
        detectSpeakers: Boolean,
        generateSummary: Boolean,
        isMeetingMode: Boolean,
    ): AiTranscriptionResult {
        val languageInstruction = if (language == LanguageOption.AUTO) {
            "Auto-detect the spoken language and transcribe in that exact original language."
        } else {
            "The spoken audio is primarily in ${language.label} (${language.bcp47}). Transcribe accurately in that language."
        }

        val speakerInstruction = if (detectSpeakers || isMeetingMode) {
            "Carefully distinguish between different speakers (e.g. 'Locutor 1', 'Locutor 2', etc.) and break segments at each speaker change with approximate MM:SS timestamps."
        } else {
            "Group the transcript into clean natural paragraph segments under 'Locutor 1' with approximate MM:SS timestamps."
        }

        val summaryInstruction = if (generateSummary) {
            "Generate a concise executive summary in Portuguese and 3 to 5 clear keyPoints in Portuguese."
        } else {
            "Set summary to an empty string \"\" and keyPoints to an empty array []."
        }

        val promptText = buildString {
            appendLine("You are an expert professional AI audio transcriber.")
            appendLine("Listen carefully to the attached audio, handling accents, background noise, technical terms, and overlapping speech.")
            appendLine(languageInstruction)
            appendLine(speakerInstruction)
            appendLine(summaryInstruction)
            appendLine("Create a concise, helpful title in Portuguese (3 to 7 words).")
            appendLine("Provide the complete, well-punctuated verbatim text in fullText.")
            appendLine("If there is no discernible speech in the audio, set fullText to an empty string and explain briefly in summary.")
        }

        val requestContent = content {
            inlineData(audioBytes, mimeType)
            text(promptText)
        }

        val jsonString = runWithFallback(
            primary = primaryTranscriptionModel,
            fallback = fallbackTranscriptionModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("O modelo retornou uma resposta vazia. Tente novamente.")
        }

        val json = parseJsonObject(jsonString)
        val title = json.optString("title", "Transcrição de áudio").ifBlank { "Transcrição de áudio" }
        val detectedLanguage = json.optString("detectedLanguage", language.label)
            .ifBlank { language.label }
        val summary = json.optString("summary", "")
        val fullText = json.optString("fullText", "")

        val keyPoints = mutableListOf<String>()
        json.optJSONArray("keyPoints")?.let { arr ->
            for (i in 0 until arr.length()) {
                val point = arr.optString(i).trim()
                if (point.isNotEmpty()) keyPoints.add(point)
            }
        }

        val segments = mutableListOf<SpeakerSegment>()
        json.optJSONArray("segments")?.let { arr ->
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val segText = obj.optString("text", "").trim()
                if (segText.isNotEmpty()) {
                    segments.add(
                        SpeakerSegment(
                            speaker = obj.optString("speaker", "Locutor 1").ifBlank { "Locutor 1" },
                            timestamp = obj.optString("timestamp", "00:00").ifBlank { "00:00" },
                            text = segText,
                        )
                    )
                }
            }
        }

        if (segments.isEmpty() && fullText.isNotBlank()) {
            segments.add(SpeakerSegment("Locutor 1", "00:00", fullText))
        }

        return AiTranscriptionResult(
            title = title,
            detectedLanguage = detectedLanguage,
            summary = summary,
            keyPoints = keyPoints,
            fullText = fullText.ifBlank { segments.joinToString("\n\n") { it.text } },
            segments = segments,
        )
    }

    suspend fun summarizeText(text: String): AiSummaryResult {
        val prompt = """
            Analise a transcrição abaixo e retorne um resumo claro e objetivo em português, além de 3 a 5 pontos principais.

            Transcrição:
            $text
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primarySummaryModel,
            fallback = fallbackSummaryModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Não foi possível gerar o resumo agora.")
        }

        val json = parseJsonObject(jsonString)
        val summary = json.optString("summary", "").trim()
        val keyPoints = mutableListOf<String>()
        json.optJSONArray("keyPoints")?.let { arr ->
            for (i in 0 until arr.length()) {
                val point = arr.optString(i).trim()
                if (point.isNotEmpty()) keyPoints.add(point)
            }
        }

        return AiSummaryResult(summary = summary, keyPoints = keyPoints)
    }

    suspend fun polishForNarration(rawText: String, targetLanguage: LanguageOption): String {
        val langHint = if (targetLanguage == LanguageOption.AUTO) {
            "in the same language as the original text"
        } else {
            "in ${targetLanguage.label}"
        }
        val prompt = """
            Rewrite the following text so it sounds smooth, clear, natural, and pleasant when read aloud by a voice synthesizer ($langHint).
            Preserve all facts and meaning. Fix awkward abbreviations, symbols, and punctuation for natural pauses.
            Return ONLY the polished narration script without explanations or quotation marks.

            Text:
            $rawText
        """.trimIndent()

        val output = runWithFallback(
            primary = primaryNarrationModel,
            fallback = fallbackNarrationModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().trim()
        }

        if (output.isBlank()) {
            throw IllegalStateException("O modelo retornou um roteiro vazio.")
        }
        return output
    }
}

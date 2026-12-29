package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

enum class SourceType(val displayLabel: String, val isTts: Boolean = false) {
    GRAVACAO("Gravação"),
    REUNIAO("Reunião"),
    TEMPO_REAL("Tempo real"),
    ARQUIVO("Arquivo"),
    URL("Link direto"),
    TTS("Texto → Áudio", isTts = true);

    companion object {
        fun fromName(name: String): SourceType =
            entries.firstOrNull { it.name == name } ?: ARQUIVO
    }
}

enum class LanguageOption(val code: String, val label: String, val bcp47: String) {
    AUTO("auto", "Auto-detectar", "pt-BR"),
    PT_BR("pt-BR", "Português (BR)", "pt-BR"),
    EN("en", "Inglês", "en-US"),
    ES("es", "Espanhol", "es-ES"),
    FR("fr", "Francês", "fr-FR"),
    DE("de", "Alemão", "de-DE"),
    IT("it", "Italiano", "it-IT"),
    JA("ja", "Japonês", "ja-JP"),
}

data class SpeakerSegment(
    val speaker: String,
    val timestamp: String,
    val text: String,
)

data class TranscriptionRecord(
    val id: Long = 0L,
    val title: String,
    val sourceType: SourceType,
    val sourceLabel: String,
    val detectedLanguage: String,
    val durationMs: Long,
    val summary: String,
    val keyPoints: List<String>,
    val fullText: String,
    val segments: List<SpeakerSegment>,
    val createdAt: Long = System.currentTimeMillis(),
)

data class AiTranscriptionResult(
    val title: String,
    val detectedLanguage: String,
    val summary: String,
    val keyPoints: List<String>,
    val fullText: String,
    val segments: List<SpeakerSegment>,
)

data class AiSummaryResult(
    val summary: String,
    val keyPoints: List<String>,
)

sealed interface ConversionUiState {
    data object Idle : ConversionUiState
    data class Loading(val stageMessage: String) : ConversionUiState
    data class Success(val recordId: Long) : ConversionUiState
    data class Error(val message: String) : ConversionUiState
}

sealed interface NarrationUiState {
    data object Idle : NarrationUiState
    data object Loading : NarrationUiState
    data class Ready(val polishedText: String) : NarrationUiState
    data class Error(val message: String) : NarrationUiState
}

object JsonCodec {
    fun encodeSegments(segments: List<SpeakerSegment>): String {
        val array = JSONArray()
        segments.forEach { seg ->
            array.put(
                JSONObject().apply {
                    put("speaker", seg.speaker)
                    put("timestamp", seg.timestamp)
                    put("text", seg.text)
                }
            )
        }
        return array.toString()
    }

    fun decodeSegments(raw: String): List<SpeakerSegment> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val obj = array.optJSONObject(i) ?: return@mapNotNull null
                SpeakerSegment(
                    speaker = obj.optString("speaker", "Locutor 1"),
                    timestamp = obj.optString("timestamp", "00:00"),
                    text = obj.optString("text", ""),
                ).takeIf { it.text.isNotBlank() }
            }
        }.getOrDefault(emptyList())
    }

    fun encodeStringList(items: List<String>): String {
        val array = JSONArray()
        items.forEach { array.put(it) }
        return array.toString()
    }

    fun decodeStringList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                array.optString(i).takeIf { it.isNotBlank() }
            }
        }.getOrDefault(emptyList())
    }
}

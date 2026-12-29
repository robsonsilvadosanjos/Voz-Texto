package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.TextToSpeechManager
import com.example.audio.TtsState
import com.example.audio.VoiceOption
import com.example.data.ai.GeminiAudioService
import com.example.data.model.LanguageOption
import com.example.data.model.NarrationUiState
import com.example.data.model.SourceType
import com.example.data.model.SpeakerSegment
import com.example.data.model.TranscriptionRecord
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.DEFAULT_MP3_BITRATE
import com.example.data.repository.TranscriptionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "SpeakViewModel"

data class SpeakFormState(
    val text: String = "",
    val selectedVoice: VoiceOption? = null,
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.0f,
    val mp3BitrateKbps: Int = DEFAULT_MP3_BITRATE,
    val isEncodingMp3: Boolean = false,
    val narrationState: NarrationUiState = NarrationUiState.Idle,
    val statusNotice: String? = null,
)

class SpeakViewModel(
    application: Application,
    private val ttsManager: TextToSpeechManager,
    private val aiService: GeminiAudioService,
    private val repository: TranscriptionRepository,
    private val preferences: AppPreferences,
) : AndroidViewModel(application) {

    private val initialSettings = preferences.settings.value
    private val _form = MutableStateFlow(
        SpeakFormState(
            speechRate = initialSettings.defaultSpeechRate,
            pitch = initialSettings.defaultPitch,
            mp3BitrateKbps = initialSettings.mp3BitrateKbps,
        )
    )
    val form: StateFlow<SpeakFormState> = _form.asStateFlow()

    val ttsState: StateFlow<TtsState> = ttsManager.state
    private var lastSavedTtsText: String? = null

    init {
        viewModelScope.launch {
            ttsManager.state.collect { state ->
                if (state.voices.isNotEmpty() && _form.value.selectedVoice == null) {
                    _form.update { it.copy(selectedVoice = state.voices.first()) }
                }
            }
        }
        viewModelScope.launch {
            var prev = initialSettings
            preferences.settings.collect { next ->
                _form.update { state ->
                    state.copy(
                        speechRate = if (next.defaultSpeechRate != prev.defaultSpeechRate) next.defaultSpeechRate else state.speechRate,
                        pitch = if (next.defaultPitch != prev.defaultPitch) next.defaultPitch else state.pitch,
                        mp3BitrateKbps = next.mp3BitrateKbps,
                    )
                }
                prev = next
            }
        }
    }

    fun updateText(value: String) {
        _form.update { it.copy(text = value, statusNotice = null) }
    }

    fun preloadText(value: String) {
        if (value.isNotBlank()) {
            _form.update { it.copy(text = value, statusNotice = "Transcrição carregada para leitura") }
        }
    }

    fun selectVoice(voice: VoiceOption) {
        _form.update { it.copy(selectedVoice = voice) }
    }

    fun updateSpeechRate(rate: Float) {
        _form.update { it.copy(speechRate = rate) }
    }

    fun updatePitch(pitch: Float) {
        _form.update { it.copy(pitch = pitch) }
    }

    fun loadLatestTranscript() {
        viewModelScope.launch {
            val latest = repository.getLatestSttRecord()
            if (latest != null && latest.fullText.isNotBlank()) {
                _form.update {
                    it.copy(
                        text = latest.fullText,
                        statusNotice = "Carregado: ${latest.title}",
                    )
                }
            } else {
                _form.update { it.copy(statusNotice = "Nenhuma transcrição salva ainda.") }
            }
        }
    }

    fun toggleSpeak() {
        val current = _form.value
        if (ttsState.value.isSpeaking) {
            ttsManager.stop()
            return
        }
        val cleanText = current.text.trim()
        if (cleanText.isEmpty()) {
            _form.update { it.copy(statusNotice = "Digite ou cole um texto para reproduzir.") }
            return
        }
        ttsManager.speak(
            text = cleanText,
            voiceOption = current.selectedVoice,
            speechRate = current.speechRate,
            pitch = current.pitch,
        )
        saveToHistoryIfNew(cleanText, current.selectedVoice)
    }

    fun stopSpeaking() {
        ttsManager.stop()
    }

    fun exportMp3ToUri(targetUri: Uri) {
        val current = _form.value
        val cleanText = current.text.trim()
        if (cleanText.isEmpty()) {
            _form.update { it.copy(statusNotice = "Digite um texto antes de exportar.") }
            return
        }
        viewModelScope.launch {
            val cacheDir = getApplication<Application>().cacheDir
            val stamp = System.currentTimeMillis()
            val tempWav = File(cacheDir, "voztexto_tts_$stamp.wav")
            val tempMp3 = File(cacheDir, "voztexto_tts_$stamp.mp3")
            _form.update { it.copy(isEncodingMp3 = true, statusNotice = null) }
            try {
                val synthResult = ttsManager.synthesizeToWav(
                    text = cleanText,
                    voiceOption = current.selectedVoice,
                    speechRate = current.speechRate,
                    pitch = current.pitch,
                    outputFile = tempWav,
                )
                val wavFile = synthResult.getOrElse { err ->
                    _form.update {
                        it.copy(
                            isEncodingMp3 = false,
                            statusNotice = err.localizedMessage ?: "Erro ao gerar áudio para conversão MP3.",
                        )
                    }
                    return@launch
                }

                val mp3Result = com.example.audio.WavToMp3Encoder.convert(
                    wavFile = wavFile,
                    mp3File = tempMp3,
                    bitrateKbps = current.mp3BitrateKbps,
                )
                val mp3File = mp3Result.getOrElse { err ->
                    _form.update {
                        it.copy(
                            isEncodingMp3 = false,
                            statusNotice = err.localizedMessage ?: "Erro ao converter o áudio para MP3.",
                        )
                    }
                    return@launch
                }

                val copyResult = withContext(Dispatchers.IO) {
                    runCatching {
                        getApplication<Application>().contentResolver.openOutputStream(targetUri)?.use { out ->
                            mp3File.inputStream().use { input -> input.copyTo(out) }
                        } ?: throw IllegalStateException("Não foi possível gravar o arquivo MP3.")
                    }
                }
                copyResult.fold(
                    onSuccess = {
                        _form.update {
                            it.copy(
                                isEncodingMp3 = false,
                                statusNotice = "Áudio .MP3 salvo com sucesso!",
                            )
                        }
                        saveToHistoryIfNew(cleanText, current.selectedVoice)
                    },
                    onFailure = { err ->
                        _form.update {
                            it.copy(
                                isEncodingMp3 = false,
                                statusNotice = err.localizedMessage ?: "Erro ao salvar arquivo MP3.",
                            )
                        }
                    },
                )
            } finally {
                runCatching { tempWav.delete() }
                runCatching { tempMp3.delete() }
            }
        }
    }

    fun polishForNarration() {
        val current = _form.value
        val cleanText = current.text.trim()
        if (cleanText.isEmpty()) {
            _form.update { it.copy(statusNotice = "Escreva um texto para melhorar com IA.") }
            return
        }
        val langOpt = when (current.selectedVoice?.locale?.language?.lowercase()) {
            "pt" -> LanguageOption.PT_BR
            "en" -> LanguageOption.EN
            "es" -> LanguageOption.ES
            "fr" -> LanguageOption.FR
            "de" -> LanguageOption.DE
            "it" -> LanguageOption.IT
            else -> LanguageOption.AUTO
        }
        viewModelScope.launch {
            _form.update { it.copy(narrationState = NarrationUiState.Loading, statusNotice = null) }
            try {
                val polished = aiService.polishForNarration(cleanText, langOpt)
                _form.update {
                    it.copy(
                        text = polished,
                        narrationState = NarrationUiState.Ready(polished),
                        statusNotice = "Texto adaptado para narração natural!",
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Narration polish timed out", e)
                _form.update {
                    it.copy(narrationState = NarrationUiState.Error("Tempo esgotado. Tente novamente."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Narration polish failed", e)
                val rawMessage = e.localizedMessage.orEmpty()
                val userMessage = if ("Default FirebaseApp is not initialized" in rawMessage) {
                    "O Firebase não foi configurado neste APK (arquivo google-services.json ausente no build). Configure o secret GOOGLE_SERVICES_JSON no GitHub Actions ou gere o APK com o arquivo presente."
                } else {
                    rawMessage.ifBlank { "Não foi possível melhorar o texto." }
                }
                _form.update {
                    it.copy(narrationState = NarrationUiState.Error(userMessage))
                }
            }
        }
    }

    fun clearStatusNotice() {
        _form.update { it.copy(statusNotice = null) }
    }

    fun clearNarrationError() {
        _form.update { it.copy(narrationState = NarrationUiState.Idle) }
    }

    fun clearTtsError() {
        ttsManager.clearError()
    }

    private fun saveToHistoryIfNew(text: String, voice: VoiceOption?) {
        val normalized = text.trim()
        if (normalized.isEmpty() || normalized == lastSavedTtsText) return
        lastSavedTtsText = normalized
        viewModelScope.launch {
            val words = normalized.split(Regex("\\s+")).take(5).joinToString(" ")
            val title = if (words.length > 36) "${words.take(33)}…" else words
            val estimatedMs = ((normalized.length / 15.0) * 1000L / _form.value.speechRate).toLong().coerceAtLeast(1000L)
            repository.save(
                TranscriptionRecord(
                    title = title.ifBlank { "Leitura em áudio" },
                    sourceType = SourceType.TTS,
                    sourceLabel = voice?.displayName ?: "Voz do sistema",
                    detectedLanguage = voice?.languageLabel ?: "Português (BR)",
                    durationMs = estimatedMs,
                    summary = "",
                    keyPoints = emptyList(),
                    fullText = normalized,
                    segments = listOf(SpeakerSegment("Narração", "00:00", normalized)),
                )
            )
        }
    }
}

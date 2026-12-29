package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioFileHelper
import com.example.audio.AudioPlayerManager
import com.example.audio.AudioRecorderManager
import com.example.audio.LiveSpeechManager
import com.example.audio.LiveSpeechState
import com.example.audio.PlayerState
import com.example.audio.PreparedAudioFile
import com.example.audio.RecordingState
import com.example.data.ai.GeminiAudioService
import com.example.data.model.ConversionUiState
import com.example.data.model.LanguageOption
import com.example.data.model.SourceType
import com.example.data.model.SpeakerSegment
import com.example.data.model.TranscriptionRecord
import com.example.data.preferences.AppPreferences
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

private const val TAG = "TranscribeViewModel"

enum class InputTab { RECORD, UPLOAD }
enum class RecordMode { MIC, MEETING, LIVE }

data class TranscribeFormState(
    val inputTab: InputTab = InputTab.RECORD,
    val recordMode: RecordMode = RecordMode.MIC,
    val selectedLanguage: LanguageOption = LanguageOption.AUTO,
    val detectSpeakers: Boolean = true,
    val generateSummary: Boolean = true,
    val urlInput: String = "",
    val selectedFile: PreparedAudioFile? = null,
    val isImportingFile: Boolean = false,
    val conversionState: ConversionUiState = ConversionUiState.Idle,
    val transientMessage: String? = null,
)

class TranscribeViewModel(
    application: Application,
    private val aiService: GeminiAudioService,
    private val repository: TranscriptionRepository,
    private val preferences: AppPreferences,
    private val recorderManager: AudioRecorderManager,
    private val playerManager: AudioPlayerManager,
    private val liveSpeechManager: LiveSpeechManager,
) : AndroidViewModel(application) {

    private val initialSettings = preferences.settings.value
    private val _form = MutableStateFlow(
        TranscribeFormState(
            selectedLanguage = initialSettings.defaultLanguage,
            detectSpeakers = initialSettings.defaultDetectSpeakers,
            generateSummary = initialSettings.defaultGenerateSummary,
        )
    )
    val form: StateFlow<TranscribeFormState> = _form.asStateFlow()

    val recordingState: StateFlow<RecordingState> = recorderManager.state
    val playerState: StateFlow<PlayerState> = playerManager.state
    val liveSpeechState: StateFlow<LiveSpeechState> = liveSpeechManager.state

    init {
        viewModelScope.launch {
            var prev = initialSettings
            preferences.settings.collect { next ->
                _form.update { state ->
                    state.copy(
                        selectedLanguage = if (next.defaultLanguage != prev.defaultLanguage) next.defaultLanguage else state.selectedLanguage,
                        detectSpeakers = if (next.defaultDetectSpeakers != prev.defaultDetectSpeakers) next.defaultDetectSpeakers else state.detectSpeakers,
                        generateSummary = if (next.defaultGenerateSummary != prev.defaultGenerateSummary) next.defaultGenerateSummary else state.generateSummary,
                    )
                }
                prev = next
            }
        }
    }

    fun selectInputTab(tab: InputTab) {
        if (tab == InputTab.UPLOAD && recordingState.value.isRecording) {
            stopRecording()
        }
        if (tab == InputTab.UPLOAD && liveSpeechState.value.isListening) {
            liveSpeechManager.stopListening()
        }
        _form.update { it.copy(inputTab = tab, transientMessage = null) }
    }

    fun selectRecordMode(mode: RecordMode) {
        if (recordingState.value.isRecording) stopRecording()
        if (liveSpeechState.value.isListening) liveSpeechManager.stopListening()
        _form.update {
            it.copy(
                recordMode = mode,
                detectSpeakers = if (mode == RecordMode.MEETING) true else it.detectSpeakers,
                transientMessage = null,
            )
        }
    }

    fun selectLanguage(language: LanguageOption) {
        _form.update { it.copy(selectedLanguage = language) }
    }

    fun toggleDetectSpeakers(enabled: Boolean) {
        _form.update { it.copy(detectSpeakers = enabled) }
    }

    fun toggleGenerateSummary(enabled: Boolean) {
        _form.update { it.copy(generateSummary = enabled) }
    }

    fun updateUrlInput(value: String) {
        _form.update { it.copy(urlInput = value, transientMessage = null) }
    }

    fun toggleRecording() {
        val currentMode = _form.value.recordMode
        if (currentMode == RecordMode.LIVE) {
            if (liveSpeechState.value.isListening) {
                liveSpeechManager.stopListening()
            } else {
                liveSpeechManager.startListening(_form.value.selectedLanguage.bcp47)
            }
            return
        }

        if (recordingState.value.isRecording) {
            stopRecording()
        } else {
            playerManager.clear()
            _form.update { it.copy(conversionState = ConversionUiState.Idle, transientMessage = null) }
            recorderManager.startRecording(viewModelScope)
        }
    }

    private fun stopRecording() {
        val file = recorderManager.stopRecording()
        if (file != null) {
            playerManager.loadFile(file)
        }
    }

    fun discardRecording() {
        recorderManager.discardRecording()
        playerManager.clear()
        liveSpeechManager.clearText()
        _form.update { it.copy(conversionState = ConversionUiState.Idle) }
    }

    fun togglePlayPause() {
        val fileToPlay = when (_form.value.inputTab) {
            InputTab.RECORD -> recordingState.value.outputFile
            InputTab.UPLOAD -> _form.value.selectedFile?.file
        }
        if (fileToPlay != null) {
            playerManager.loadFile(fileToPlay)
            playerManager.togglePlayPause(viewModelScope)
        }
    }

    fun seekTo(positionMs: Long) {
        playerManager.seekTo(positionMs)
    }

    fun toggleMute() {
        playerManager.toggleMute()
    }

    fun importFileFromUri(uri: Uri) {
        viewModelScope.launch {
            _form.update { it.copy(isImportingFile = true, conversionState = ConversionUiState.Idle, transientMessage = null) }
            val result = AudioFileHelper.copyUriToCache(getApplication(), uri)
            result.fold(
                onSuccess = { prepared ->
                    val prev = _form.value.selectedFile?.file
                    if (prev != null && prev.absolutePath != prepared.file.absolutePath) {
                        runCatching { prev.delete() }
                    }
                    playerManager.loadFile(prepared.file)
                    _form.update {
                        it.copy(
                            selectedFile = prepared,
                            isImportingFile = false,
                            inputTab = InputTab.UPLOAD,
                        )
                    }
                },
                onFailure = { error ->
                    _form.update {
                        it.copy(
                            isImportingFile = false,
                            conversionState = ConversionUiState.Error(
                                error.localizedMessage ?: "Não foi possível carregar o arquivo selecionado."
                            ),
                        )
                    }
                },
            )
        }
    }

    fun clearSelectedFile() {
        _form.value.selectedFile?.file?.let { runCatching { it.delete() } }
        playerManager.clear()
        _form.update { it.copy(selectedFile = null, conversionState = ConversionUiState.Idle) }
    }

    fun clearConversionState() {
        _form.update { it.copy(conversionState = ConversionUiState.Idle) }
    }

    fun clearTransientMessage() {
        _form.update { it.copy(transientMessage = null) }
    }

    fun clearRecorderError() {
        recorderManager.clearError()
    }

    fun clearLiveSpeechError() {
        liveSpeechManager.clearError()
    }

    fun startConversion() {
        val state = _form.value
        if (state.conversionState is ConversionUiState.Loading) return

        // Handle live dictation save & optional AI summary
        if (state.inputTab == InputTab.RECORD && state.recordMode == RecordMode.LIVE) {
            val dictated = listOf(
                liveSpeechState.value.confirmedText,
                liveSpeechState.value.partialText,
            ).filter { it.isNotBlank() }.joinToString(" ").trim()
            if (dictated.isBlank()) {
                _form.update { it.copy(transientMessage = "Dite algum texto antes de salvar.") }
                return
            }
            liveSpeechManager.stopListening()
            saveLiveDictationWithOptionalSummary(dictated, state)
            return
        }

        // Stop active recording before converting
        if (state.inputTab == InputTab.RECORD && recordingState.value.isRecording) {
            stopRecording()
        }

        viewModelScope.launch {
            var tempDownloadedFile: java.io.File? = null
            try {
                val (preparedFile, sourceType) = when {
                    state.inputTab == InputTab.RECORD -> {
                        val recFile = recordingState.value.outputFile
                        if (recFile == null || !recFile.exists() || recFile.length() == 0L) {
                            _form.update { it.copy(transientMessage = "Grave um áudio primeiro antes de converter.") }
                            return@launch
                        }
                        val sType = if (state.recordMode == RecordMode.MEETING) SourceType.REUNIAO else SourceType.GRAVACAO
                        PreparedAudioFile(
                            file = recFile,
                            displayName = if (state.recordMode == RecordMode.MEETING) "Reunião gravada" else "Gravação de voz",
                            mimeType = "audio/mp4",
                            sizeBytes = recFile.length(),
                            durationMs = AudioFileHelper.readDurationMs(recFile).ifZero(recordingState.value.elapsedMs),
                        ) to sType
                    }
                    state.selectedFile != null -> {
                        state.selectedFile to SourceType.ARQUIVO
                    }
                    state.urlInput.isNotBlank() -> {
                        _form.update { it.copy(conversionState = ConversionUiState.Loading("Baixando áudio do link...")) }
                        val downloadResult = AudioFileHelper.downloadDirectAudioUrl(getApplication(), state.urlInput)
                        val downloaded = downloadResult.getOrElse { error ->
                            _form.update {
                                it.copy(
                                    conversionState = ConversionUiState.Error(
                                        error.localizedMessage ?: "Não foi possível baixar o áudio do link."
                                    )
                                )
                            }
                            return@launch
                        }
                        tempDownloadedFile = downloaded.file
                        downloaded to SourceType.URL
                    }
                    else -> {
                        _form.update { it.copy(transientMessage = "Selecione um arquivo de áudio ou informe um link direto.") }
                        return@launch
                    }
                }

                _form.update {
                    it.copy(conversionState = ConversionUiState.Loading("Transcrevendo áudio com IA..."))
                }

                val audioBytes = withContext(Dispatchers.IO) {
                    preparedFile.file.readBytes()
                }

                val aiResult = aiService.transcribeAudio(
                    audioBytes = audioBytes,
                    mimeType = preparedFile.mimeType,
                    language = state.selectedLanguage,
                    detectSpeakers = state.detectSpeakers,
                    generateSummary = state.generateSummary,
                    isMeetingMode = state.recordMode == RecordMode.MEETING,
                )

                val record = TranscriptionRecord(
                    title = aiResult.title,
                    sourceType = sourceType,
                    sourceLabel = preparedFile.displayName,
                    detectedLanguage = aiResult.detectedLanguage,
                    durationMs = preparedFile.durationMs,
                    summary = aiResult.summary,
                    keyPoints = aiResult.keyPoints,
                    fullText = aiResult.fullText,
                    segments = aiResult.segments,
                )
                val insertedId = repository.save(record)
                _form.update { it.copy(conversionState = ConversionUiState.Success(insertedId)) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Transcription timed out", e)
                _form.update {
                    it.copy(
                        conversionState = ConversionUiState.Error(
                            "A transcrição demorou mais que o esperado. Tente um áudio mais curto ou tente novamente."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Transcription failed", e)
                val rawMessage = e.localizedMessage.orEmpty()
                val userMessage = if ("Default FirebaseApp is not initialized" in rawMessage) {
                    "O Firebase não foi configurado neste APK (arquivo google-services.json ausente no build). Configure o secret GOOGLE_SERVICES_JSON no GitHub Actions ou gere o APK com o arquivo presente."
                } else {
                    rawMessage.ifBlank { "Não foi possível transcrever o áudio." }
                }
                _form.update {
                    it.copy(conversionState = ConversionUiState.Error(userMessage))
                }
            } finally {
                runCatching { tempDownloadedFile?.delete() }
            }
        }
    }

    private fun saveLiveDictationWithOptionalSummary(dictated: String, state: TranscribeFormState) {
        viewModelScope.launch {
            _form.update { it.copy(conversionState = ConversionUiState.Loading("Organizando transcrição ao vivo...")) }
            try {
                var summary = ""
                var keyPoints = emptyList<String>()
                if (state.generateSummary && dictated.split(Regex("\\s+")).size >= 12) {
                    val summaryResult = aiService.summarizeText(dictated)
                    summary = summaryResult.summary
                    keyPoints = summaryResult.keyPoints
                }
                val firstWords = dictated.split(Regex("\\s+")).take(5).joinToString(" ")
                val record = TranscriptionRecord(
                    title = if (firstWords.length > 38) "${firstWords.take(35)}..." else firstWords.ifBlank { "Ditado ao vivo" },
                    sourceType = SourceType.TEMPO_REAL,
                    sourceLabel = "Ditado em tempo real",
                    detectedLanguage = state.selectedLanguage.label,
                    durationMs = 0L,
                    summary = summary,
                    keyPoints = keyPoints,
                    fullText = dictated,
                    segments = listOf(SpeakerSegment("Você", "00:00", dictated)),
                )
                val insertedId = repository.save(record)
                liveSpeechManager.clearText()
                _form.update { it.copy(conversionState = ConversionUiState.Success(insertedId)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Live dictation save failed", e)
                _form.update {
                    it.copy(
                        conversionState = ConversionUiState.Error(
                            e.localizedMessage ?: "Falha ao processar o ditado ao vivo."
                        )
                    )
                }
            }
        }
    }

    private fun Long.ifZero(fallback: Long): Long = if (this > 0L) this else fallback
}

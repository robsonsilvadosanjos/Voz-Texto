package com.example.audio

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

private const val TAG = "TextToSpeechManager"

data class VoiceOption(
    val id: String,
    val displayName: String,
    val languageLabel: String,
    val locale: Locale,
    val voice: Voice? = null,
)

data class TtsState(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val isExporting: Boolean = false,
    val voices: List<VoiceOption> = emptyList(),
    val error: String? = null,
)

class TextToSpeechManager(context: Context) : TextToSpeech.OnInitListener {

    private val synthLock = Any()
    private var tts: TextToSpeech? = null
    private var pendingUtteranceId: String? = null
    private var pendingSynthCallback: ((Result<File>) -> Unit)? = null
    private var pendingSynthFile: File? = null

    private val _state = MutableStateFlow(TtsState())
    val state: StateFlow<TtsState> = _state.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext, this)
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) {
            Log.e(TAG, "TextToSpeech initialization failed with status=$status")
            _state.value = TtsState(
                isReady = false,
                error = "Mecanismo de voz indisponível neste dispositivo.",
            )
            return
        }

        val engine = tts ?: return
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                if (utteranceId?.startsWith("play_") == true) {
                    _state.value = _state.value.copy(isSpeaking = true, error = null)
                }
            }

            override fun onDone(utteranceId: String?) {
                if (utteranceId?.startsWith("play_") == true) {
                    _state.value = _state.value.copy(isSpeaking = false)
                } else if (utteranceId?.startsWith("export_") == true) {
                    val (file, cb) = synchronized(synthLock) {
                        if (utteranceId != pendingUtteranceId) return
                        val f = pendingSynthFile
                        val c = pendingSynthCallback
                        pendingUtteranceId = null
                        pendingSynthCallback = null
                        pendingSynthFile = null
                        f to c
                    }
                    _state.value = _state.value.copy(isExporting = false)
                    if (file != null && file.exists() && file.length() > 0L) {
                        cb?.invoke(Result.success(file))
                    } else {
                        cb?.invoke(Result.failure(IllegalStateException("Falha ao gerar áudio para conversão MP3.")))
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleError(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleError(utteranceId)
            }

            private fun handleError(utteranceId: String?) {
                if (utteranceId?.startsWith("play_") == true) {
                    _state.value = _state.value.copy(
                        isSpeaking = false,
                        error = "Erro ao reproduzir áudio sintetizado.",
                    )
                } else if (utteranceId?.startsWith("export_") == true) {
                    val cb = synchronized(synthLock) {
                        if (utteranceId != pendingUtteranceId) return
                        val c = pendingSynthCallback
                        pendingUtteranceId = null
                        pendingSynthCallback = null
                        pendingSynthFile = null
                        c
                    }
                    _state.value = _state.value.copy(isExporting = false)
                    cb?.invoke(Result.failure(IllegalStateException("Não foi possível exportar o áudio.")))
                }
            }
        })

        val voicesList = loadPreferredVoices(engine)
        _state.value = TtsState(
            isReady = true,
            voices = voicesList,
        )
    }

    private fun loadPreferredVoices(engine: TextToSpeech): List<VoiceOption> {
        val preferredLocales = listOf(
            Locale("pt", "BR") to "Português (BR)",
            Locale("pt", "PT") to "Português (PT)",
            Locale.US to "Inglês (EUA)",
            Locale.UK to "Inglês (RU)",
            Locale("es", "ES") to "Espanhol",
            Locale.FRANCE to "Francês",
            Locale.GERMANY to "Alemão",
            Locale.ITALY to "Italiano",
        )

        val installedVoices = runCatching { engine.voices.orEmpty() }.getOrDefault(emptySet())
        val options = mutableListOf<VoiceOption>()

        preferredLocales.forEach { (locale, langLabel) ->
            val matching = installedVoices
                .filter { v ->
                    v.locale.language.equals(locale.language, ignoreCase = true) &&
                        (locale.country.isEmpty() || v.locale.country.equals(locale.country, ignoreCase = true)) &&
                        !v.isNetworkConnectionRequired
                }
                .sortedByDescending { it.quality }
                .take(2)

            if (matching.isNotEmpty()) {
                matching.forEachIndexed { idx, voice ->
                    options.add(
                        VoiceOption(
                            id = voice.name,
                            displayName = "$langLabel • Voz ${idx + 1}",
                            languageLabel = langLabel,
                            locale = voice.locale,
                            voice = voice,
                        )
                    )
                }
            } else {
                val availability = runCatching { engine.isLanguageAvailable(locale) }.getOrDefault(TextToSpeech.LANG_MISSING_DATA)
                if (availability >= TextToSpeech.LANG_AVAILABLE) {
                    options.add(
                        VoiceOption(
                            id = "locale_${locale.toLanguageTag()}",
                            displayName = "$langLabel • Padrão",
                            languageLabel = langLabel,
                            locale = locale,
                            voice = null,
                        )
                    )
                }
            }
        }

        if (options.isEmpty()) {
            val defaultLocale = Locale("pt", "BR")
            options.add(
                VoiceOption(
                    id = "default_system",
                    displayName = "Voz padrão do sistema",
                    languageLabel = "Sistema",
                    locale = defaultLocale,
                    voice = null,
                )
            )
        }
        return options
    }

    fun speak(
        text: String,
        voiceOption: VoiceOption?,
        speechRate: Float,
        pitch: Float,
    ) {
        val engine = tts ?: return
        if (!_state.value.isReady || text.isBlank()) return
        stop()

        applyVoiceSettings(engine, voiceOption, speechRate, pitch)
        val utteranceId = "play_${UUID.randomUUID()}"
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), utteranceId)
        if (result == TextToSpeech.SUCCESS) {
            _state.value = _state.value.copy(isSpeaking = true, error = null)
        } else {
            _state.value = _state.value.copy(
                isSpeaking = false,
                error = "Não foi possível iniciar a leitura em voz alta.",
            )
        }
    }

    fun stop() {
        tts?.stop()
        cancelPendingSynth("Exportação de áudio interrompida.")
        _state.value = _state.value.copy(isSpeaking = false)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    private fun cancelPendingSynth(reason: String) {
        val cb = synchronized(synthLock) {
            val c = pendingSynthCallback
            pendingUtteranceId = null
            pendingSynthCallback = null
            pendingSynthFile = null
            c
        }
        if (cb != null) {
            _state.value = _state.value.copy(isExporting = false)
            cb(Result.failure(IllegalStateException(reason)))
        }
    }

    suspend fun synthesizeToWav(
        text: String,
        voiceOption: VoiceOption?,
        speechRate: Float,
        pitch: Float,
        outputFile: File,
    ): Result<File> = suspendCancellableCoroutine { continuation ->
        val engine = tts
        if (engine == null || !_state.value.isReady) {
            continuation.resume(Result.failure(IllegalStateException("Mecanismo de voz ainda não está pronto.")))
            return@suspendCancellableCoroutine
        }
        if (text.isBlank()) {
            continuation.resume(Result.failure(IllegalArgumentException("Digite um texto para exportar o áudio.")))
            return@suspendCancellableCoroutine
        }

        cancelPendingSynth("Exportação substituída por uma nova solicitação.")
        applyVoiceSettings(engine, voiceOption, speechRate, pitch)
        val utteranceId = "export_${UUID.randomUUID()}"
        synchronized(synthLock) {
            pendingUtteranceId = utteranceId
            pendingSynthFile = outputFile
            pendingSynthCallback = { result ->
                if (continuation.isActive) {
                    continuation.resume(result)
                }
            }
        }
        _state.value = _state.value.copy(isExporting = true, error = null)

        val res = runCatching {
            engine.synthesizeToFile(text, Bundle(), outputFile, utteranceId)
        }.getOrDefault(TextToSpeech.ERROR)

        if (res != TextToSpeech.SUCCESS) {
            synchronized(synthLock) {
                if (pendingUtteranceId == utteranceId) {
                    pendingUtteranceId = null
                    pendingSynthCallback = null
                    pendingSynthFile = null
                }
            }
            _state.value = _state.value.copy(isExporting = false)
            if (continuation.isActive) {
                continuation.resume(Result.failure(IllegalStateException("Erro ao sintetizar arquivo de áudio.")))
            }
        }

        continuation.invokeOnCancellation {
            synchronized(synthLock) {
                if (pendingUtteranceId == utteranceId) {
                    pendingUtteranceId = null
                    pendingSynthCallback = null
                    pendingSynthFile = null
                }
            }
            _state.value = _state.value.copy(isExporting = false)
        }
    }

    private fun applyVoiceSettings(
        engine: TextToSpeech,
        voiceOption: VoiceOption?,
        speechRate: Float,
        pitch: Float,
    ) {
        engine.setSpeechRate(speechRate.coerceIn(0.5f, 2.0f))
        engine.setPitch(pitch.coerceIn(0.5f, 1.5f))
        if (voiceOption != null) {
            if (voiceOption.voice != null) {
                runCatching { engine.voice = voiceOption.voice }
            } else {
                runCatching { engine.language = voiceOption.locale }
            }
        }
    }

    fun release() {
        stop()
        tts?.shutdown()
        tts = null
    }
}

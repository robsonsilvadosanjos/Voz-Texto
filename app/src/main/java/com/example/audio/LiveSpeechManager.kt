package com.example.audio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class LiveSpeechState(
    val isAvailable: Boolean = false,
    val isListening: Boolean = false,
    val confirmedText: String = "",
    val partialText: String = "",
    val error: String? = null,
)

class LiveSpeechManager(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null
    private val _state = MutableStateFlow(
        LiveSpeechState(isAvailable = SpeechRecognizer.isRecognitionAvailable(context))
    )
    val state: StateFlow<LiveSpeechState> = _state.asStateFlow()

    fun startListening(bcp47Language: String) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(
                isAvailable = false,
                error = "Reconhecimento em tempo real indisponível neste dispositivo. Use o modo Microfone com IA.",
            )
            return
        }

        stopListening()
        val sr = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrElse {
            _state.value = _state.value.copy(
                isListening = false,
                error = "Não foi possível iniciar o reconhecimento de voz neste dispositivo.",
            )
            return
        }
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = _state.value.copy(isListening = true, error = null)
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _state.value = _state.value.copy(isListening = false)
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Erro ao capturar áudio."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Nenhuma fala reconhecida. Tente falar mais perto."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tempo de fala esgotado."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone necessária."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sem conexão para reconhecimento ao vivo."
                    else -> "Não foi possível continuar o ditado ao vivo."
                }
                _state.value = _state.value.copy(
                    isListening = false,
                    partialText = "",
                    error = msg,
                )
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val finalChunk = matches?.firstOrNull().orEmpty().trim()
                val updated = listOf(_state.value.confirmedText, finalChunk)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                _state.value = _state.value.copy(
                    isListening = false,
                    confirmedText = updated,
                    partialText = "",
                    error = null,
                )
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                _state.value = _state.value.copy(partialText = partial)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, bcp47Language)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        recognizer = sr
        runCatching { sr.startListening(intent) }.onSuccess {
            _state.value = _state.value.copy(isListening = true, error = null)
        }.onFailure {
            runCatching { sr.destroy() }
            recognizer = null
            _state.value = _state.value.copy(
                isListening = false,
                error = "Falha ao iniciar o ditado em tempo real.",
            )
        }
    }

    fun stopListening() {
        recognizer?.let { sr ->
            runCatching { sr.stopListening() }
            runCatching { sr.destroy() }
        }
        recognizer = null
        _state.value = _state.value.copy(isListening = false, partialText = "")
    }

    fun clearText() {
        _state.value = _state.value.copy(confirmedText = "", partialText = "", error = null)
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun release() {
        stopListening()
    }
}

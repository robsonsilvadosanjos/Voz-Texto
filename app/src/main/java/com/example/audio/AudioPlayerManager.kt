package com.example.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "AudioPlayerManager"

data class PlayerState(
    val isPlaying: Boolean = false,
    val isMuted: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val loadedPath: String? = null,
    val error: String? = null,
)

class AudioPlayerManager {

    private var mediaPlayer: MediaPlayer? = null
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    fun loadFile(file: File) {
        if (!file.exists() || file.length() == 0L) return
        if (_state.value.loadedPath == file.absolutePath && mediaPlayer != null) return
        release()
        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                setOnCompletionListener {
                    tickerJob?.cancel()
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        currentPositionMs = _state.value.durationMs,
                    )
                }
                setOnErrorListener { _, _, _ ->
                    tickerJob?.cancel()
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        error = "Erro ao reproduzir este arquivo de áudio.",
                    )
                    true
                }
            }
            mediaPlayer = mp
            _state.value = PlayerState(
                isPlaying = false,
                isMuted = false,
                currentPositionMs = 0L,
                durationMs = mp.duration.toLong().coerceAtLeast(0L),
                loadedPath = file.absolutePath,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to prepare MediaPlayer", e)
            _state.value = PlayerState(error = "Não foi possível reproduzir este arquivo.")
        }
    }

    fun togglePlayPause(scope: CoroutineScope) {
        val mp = mediaPlayer ?: return
        val currentlyPlaying = runCatching { mp.isPlaying }.getOrDefault(false)
        if (currentlyPlaying) {
            runCatching { mp.pause() }
            tickerJob?.cancel()
            val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(_state.value.currentPositionMs)
            _state.value = _state.value.copy(
                isPlaying = false,
                currentPositionMs = pos.coerceAtLeast(0L),
            )
        } else {
            val pos = runCatching { mp.currentPosition }.getOrDefault(0)
            val dur = runCatching { mp.duration }.getOrDefault(0)
            if (dur > 0 && pos >= dur - 150) {
                runCatching { mp.seekTo(0) }
            }
            val started = runCatching { mp.start() }.isSuccess
            if (started) {
                _state.value = _state.value.copy(isPlaying = true, error = null)
                startTicker(scope)
            } else {
                _state.value = _state.value.copy(
                    isPlaying = false,
                    error = "Não foi possível iniciar a reprodução.",
                )
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs)
        runCatching { mp.seekTo(clamped.toInt()) }
        _state.value = _state.value.copy(currentPositionMs = clamped)
    }

    fun toggleMute() {
        val mp = mediaPlayer ?: return
        val nextMuted = !_state.value.isMuted
        val vol = if (nextMuted) 0f else 1f
        runCatching { mp.setVolume(vol, vol) }
        _state.value = _state.value.copy(isMuted = nextMuted)
    }

    private fun startTicker(scope: CoroutineScope) {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main) {
            while (isActive && _state.value.isPlaying) {
                val mp = mediaPlayer ?: break
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                _state.value = _state.value.copy(currentPositionMs = pos.coerceAtLeast(0L))
                delay(120L)
            }
        }
    }

    fun clear() {
        release()
        _state.value = PlayerState()
    }

    fun release() {
        tickerJob?.cancel()
        tickerJob = null
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
        mediaPlayer = null
    }
}

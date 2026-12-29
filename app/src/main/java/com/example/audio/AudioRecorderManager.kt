package com.example.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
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
import kotlin.math.min

private const val TAG = "AudioRecorderManager"

data class RecordingState(
    val isRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Float> = List(28) { 0.12f },
    val outputFile: File? = null,
    val error: String? = null,
)

class AudioRecorderManager(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var monitorJob: Job? = null
    private var startTimeMs: Long = 0L

    private val _state = MutableStateFlow(RecordingState())
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    fun startRecording(scope: CoroutineScope): Boolean {
        stopInternal()
        val outputFile = File(context.cacheDir, "rec_${System.currentTimeMillis()}.m4a")
        return try {
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(64000)
                setAudioChannels(1)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }

            recorder = mediaRecorder
            startTimeMs = System.currentTimeMillis()
            _state.value = RecordingState(
                isRecording = true,
                elapsedMs = 0L,
                amplitudes = List(28) { 0.12f },
                outputFile = outputFile,
                error = null,
            )

            monitorJob = scope.launch(Dispatchers.Main) {
                val history = ArrayDeque(List(28) { 0.12f })
                while (isActive && _state.value.isRecording) {
                    val rawAmp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val normalized = min(1f, (rawAmp / 18000f).coerceAtLeast(0.08f))
                    if (history.size >= 28) history.removeFirst()
                    history.addLast(normalized)
                    _state.value = _state.value.copy(
                        elapsedMs = System.currentTimeMillis() - startTimeMs,
                        amplitudes = history.toList(),
                    )
                    delay(85L)
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            runCatching { outputFile.delete() }
            _state.value = RecordingState(
                isRecording = false,
                error = "Não foi possível iniciar a gravação: ${e.localizedMessage ?: "erro no microfone"}",
            )
            false
        }
    }

    fun stopRecording(): File? {
        val currentFile = _state.value.outputFile
        val elapsed = if (startTimeMs > 0L) System.currentTimeMillis() - startTimeMs else 0L
        stopInternal()
        val validFile = currentFile?.takeIf { it.exists() && it.length() > 0L }
        _state.value = _state.value.copy(
            isRecording = false,
            elapsedMs = elapsed,
            outputFile = validFile,
        )
        return validFile
    }

    fun discardRecording() {
        val file = _state.value.outputFile
        stopInternal()
        runCatching { file?.delete() }
        _state.value = RecordingState()
    }

    private fun stopInternal() {
        monitorJob?.cancel()
        monitorJob = null
        recorder?.let { mr ->
            runCatching { mr.stop() }
            runCatching { mr.reset() }
            runCatching { mr.release() }
        }
        recorder = null
    }

    fun clearError() {
        _state.value = _state.value.copy(error = null)
    }

    fun release() {
        stopInternal()
    }
}

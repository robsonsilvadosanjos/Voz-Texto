package com.example.core

import android.content.Context
import com.example.audio.AudioPlayerManager
import com.example.audio.AudioRecorderManager
import com.example.audio.LiveSpeechManager
import com.example.audio.TextToSpeechManager
import com.example.data.ai.GeminiAudioService
import com.example.data.local.VozTextoDatabase
import com.example.data.preferences.AppPreferences
import com.example.data.repository.TranscriptionRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferences: AppPreferences by lazy { AppPreferences(appContext) }
    val database: VozTextoDatabase by lazy { VozTextoDatabase.getInstance(appContext) }
    val repository: TranscriptionRepository by lazy { TranscriptionRepository(database.transcriptionDao()) }
    val aiService: GeminiAudioService by lazy { GeminiAudioService() }
    val recorderManager: AudioRecorderManager by lazy { AudioRecorderManager(appContext) }
    val playerManager: AudioPlayerManager by lazy { AudioPlayerManager() }
    val ttsManager: TextToSpeechManager by lazy { TextToSpeechManager(appContext) }
    val liveSpeechManager: LiveSpeechManager by lazy { LiveSpeechManager(appContext) }

    fun release() {
        recorderManager.release()
        playerManager.release()
        ttsManager.release()
        liveSpeechManager.release()
    }
}

package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.core.AppContainer

class VozTextoViewModelFactory(
    private val application: Application,
    private val container: AppContainer,
    private val detailRecordId: Long = -1L,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(TranscribeViewModel::class.java) -> {
                TranscribeViewModel(
                    application = application,
                    aiService = container.aiService,
                    repository = container.repository,
                    preferences = container.preferences,
                    recorderManager = container.recorderManager,
                    playerManager = container.playerManager,
                    liveSpeechManager = container.liveSpeechManager,
                ) as T
            }
            modelClass.isAssignableFrom(SpeakViewModel::class.java) -> {
                SpeakViewModel(
                    application = application,
                    ttsManager = container.ttsManager,
                    aiService = container.aiService,
                    repository = container.repository,
                    preferences = container.preferences,
                ) as T
            }
            modelClass.isAssignableFrom(HistoryViewModel::class.java) -> {
                HistoryViewModel(repository = container.repository) as T
            }
            modelClass.isAssignableFrom(SettingsViewModel::class.java) -> {
                SettingsViewModel(
                    application = application,
                    preferences = container.preferences,
                    repository = container.repository,
                ) as T
            }
            modelClass.isAssignableFrom(DetailViewModel::class.java) -> {
                DetailViewModel(
                    recordId = detailRecordId,
                    repository = container.repository,
                    aiService = container.aiService,
                ) as T
            }
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

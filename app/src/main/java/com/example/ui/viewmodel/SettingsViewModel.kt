package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioFileHelper
import com.example.data.model.LanguageOption
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserSettings
import com.example.data.repository.TranscriptionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val recordCount: Int = 0,
    val cacheSizeBytes: Long = 0L,
    val isClearingCache: Boolean = false,
    val notice: String? = null,
)

class SettingsViewModel(
    application: Application,
    private val preferences: AppPreferences,
    private val repository: TranscriptionRepository,
) : AndroidViewModel(application) {

    private val _cacheSizeBytes = MutableStateFlow(0L)
    private val _isClearingCache = MutableStateFlow(false)
    private val _notice = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferences.settings,
        repository.allRecords,
        _cacheSizeBytes,
        _isClearingCache,
        _notice,
    ) { settings, records, cacheBytes, clearing, notice ->
        SettingsUiState(
            settings = settings,
            recordCount = records.size,
            cacheSizeBytes = cacheBytes,
            isClearingCache = clearing,
            notice = notice,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SettingsUiState(settings = preferences.settings.value),
    )

    init {
        refreshCacheSize()
    }

    fun setThemeMode(mode: ThemeMode) {
        preferences.setThemeMode(mode)
    }

    fun setDefaultLanguage(language: LanguageOption) {
        preferences.setDefaultLanguage(language)
    }

    fun setDefaultDetectSpeakers(enabled: Boolean) {
        preferences.setDefaultDetectSpeakers(enabled)
    }

    fun setDefaultGenerateSummary(enabled: Boolean) {
        preferences.setDefaultGenerateSummary(enabled)
    }

    fun setMp3BitrateKbps(bitrateKbps: Int) {
        preferences.setMp3BitrateKbps(bitrateKbps)
    }

    fun setDefaultSpeechRate(rate: Float) {
        preferences.setDefaultSpeechRate(rate)
    }

    fun setDefaultPitch(pitch: Float) {
        preferences.setDefaultPitch(pitch)
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val size = withContext(Dispatchers.IO) {
                audioCacheFiles().sumOf { it.length() }
            }
            _cacheSizeBytes.value = size
        }
    }

    fun clearAudioCache() {
        viewModelScope.launch {
            _isClearingCache.value = true
            val freed = withContext(Dispatchers.IO) {
                var total = 0L
                audioCacheFiles().forEach { file ->
                    val len = file.length()
                    if (runCatching { file.delete() }.getOrDefault(false)) {
                        total += len
                    }
                }
                total
            }
            val remaining = withContext(Dispatchers.IO) {
                audioCacheFiles().sumOf { it.length() }
            }
            _cacheSizeBytes.value = remaining
            _isClearingCache.value = false
            _notice.value = if (freed > 0L) {
                "Cache limpo (${AudioFileHelper.formatFileSize(freed)} liberados)"
            } else {
                "O cache de áudio já está limpo"
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.deleteAll()
            _notice.value = "Histórico local removido com sucesso"
        }
    }

    fun clearNotice() {
        _notice.value = null
    }

    private fun audioCacheFiles(): List<File> {
        val dir = getApplication<Application>().cacheDir ?: return emptyList()
        return dir.listFiles { file ->
            file.isFile && (
                file.name.startsWith("rec_") ||
                    file.name.startsWith("upload_") ||
                    file.name.startsWith("url_") ||
                    file.name.startsWith("voztexto_tts_")
                )
        }?.toList().orEmpty()
    }
}

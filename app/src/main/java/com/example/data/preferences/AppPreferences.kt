package com.example.data.preferences

import android.content.Context
import androidx.core.content.edit
import com.example.data.model.LanguageOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Escuro");

    companion object {
        fun fromName(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

val SUPPORTED_MP3_BITRATES = listOf(128, 192, 320)
const val DEFAULT_MP3_BITRATE = 320

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultLanguage: LanguageOption = LanguageOption.AUTO,
    val defaultDetectSpeakers: Boolean = true,
    val defaultGenerateSummary: Boolean = true,
    val mp3BitrateKbps: Int = DEFAULT_MP3_BITRATE,
    val defaultSpeechRate: Float = 1.0f,
    val defaultPitch: Float = 1.0f,
)

class AppPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<UserSettings> = _settings.asStateFlow()

    private fun loadSettings(): UserSettings {
        val theme = ThemeMode.fromName(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name))
        val langName = prefs.getString(KEY_DEFAULT_LANGUAGE, LanguageOption.AUTO.name)
        val lang = LanguageOption.entries.firstOrNull { it.name == langName } ?: LanguageOption.AUTO
        val detectSpeakers = prefs.getBoolean(KEY_DETECT_SPEAKERS, true)
        val generateSummary = prefs.getBoolean(KEY_GENERATE_SUMMARY, true)
        val rawBitrate = prefs.getInt(KEY_MP3_BITRATE, DEFAULT_MP3_BITRATE)
        val bitrate = if (rawBitrate in SUPPORTED_MP3_BITRATES) rawBitrate else DEFAULT_MP3_BITRATE
        val speechRate = prefs.getFloat(KEY_SPEECH_RATE, 1.0f).coerceIn(0.5f, 2.0f)
        val pitch = prefs.getFloat(KEY_PITCH, 1.0f).coerceIn(0.5f, 1.5f)
        return UserSettings(
            themeMode = theme,
            defaultLanguage = lang,
            defaultDetectSpeakers = detectSpeakers,
            defaultGenerateSummary = generateSummary,
            mp3BitrateKbps = bitrate,
            defaultSpeechRate = speechRate,
            defaultPitch = pitch,
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        _settings.update { it.copy(themeMode = mode) }
    }

    fun setDefaultLanguage(language: LanguageOption) {
        prefs.edit { putString(KEY_DEFAULT_LANGUAGE, language.name) }
        _settings.update { it.copy(defaultLanguage = language) }
    }

    fun setDefaultDetectSpeakers(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DETECT_SPEAKERS, enabled) }
        _settings.update { it.copy(defaultDetectSpeakers = enabled) }
    }

    fun setDefaultGenerateSummary(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_GENERATE_SUMMARY, enabled) }
        _settings.update { it.copy(defaultGenerateSummary = enabled) }
    }

    fun setMp3BitrateKbps(bitrateKbps: Int) {
        val safe = if (bitrateKbps in SUPPORTED_MP3_BITRATES) bitrateKbps else DEFAULT_MP3_BITRATE
        prefs.edit { putInt(KEY_MP3_BITRATE, safe) }
        _settings.update { it.copy(mp3BitrateKbps = safe) }
    }

    fun setDefaultSpeechRate(rate: Float) {
        val safe = rate.coerceIn(0.5f, 2.0f)
        prefs.edit { putFloat(KEY_SPEECH_RATE, safe) }
        _settings.update { it.copy(defaultSpeechRate = safe) }
    }

    fun setDefaultPitch(pitch: Float) {
        val safe = pitch.coerceIn(0.5f, 1.5f)
        prefs.edit { putFloat(KEY_PITCH, safe) }
        _settings.update { it.copy(defaultPitch = safe) }
    }

    private companion object {
        const val PREFS_NAME = "voztexto_user_preferences"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_DEFAULT_LANGUAGE = "default_language"
        const val KEY_DETECT_SPEAKERS = "detect_speakers"
        const val KEY_GENERATE_SUMMARY = "generate_summary"
        const val KEY_MP3_BITRATE = "mp3_bitrate_kbps"
        const val KEY_SPEECH_RATE = "default_speech_rate"
        const val KEY_PITCH = "default_pitch"
    }
}

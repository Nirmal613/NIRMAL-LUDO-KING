
package com.example.ludo.audio

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.audioDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "nirmal_ludo_audio_prefs")

data class AudioSettings(
    val masterVolume: Float = 0.85f,
    val musicVolume: Float = 0.45f,
    val sfxVolume: Float = 0.90f,
    val voiceVolume: Float = 0.85f,

    val masterEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val sfxEnabled: Boolean = true,
    val voiceEnabled: Boolean = true,
    val timerSoundsEnabled: Boolean = true,
    val isMutedAll: Boolean = false,
    val vibrationEnabled: Boolean = true,

    // Hindi is the default voice language.
    val voiceLanguage: String = "hi-IN"
) {
    val effectiveMusicVolume: Float
        get() = if (isMutedAll || !masterEnabled || !musicEnabled) {
            0f
        } else {
            (masterVolume * musicVolume).coerceIn(0f, 1f)
        }

    val effectiveSfxVolume: Float
        get() = if (isMutedAll || !masterEnabled || !sfxEnabled) {
            0f
        } else {
            (masterVolume * sfxVolume).coerceIn(0f, 1f)
        }

    val effectiveTimerVolume: Float
        get() = if (
            isMutedAll || !masterEnabled ||
            !sfxEnabled || !timerSoundsEnabled
        ) {
            0f
        } else {
            (masterVolume * sfxVolume).coerceIn(0f, 1f)
        }

    val effectiveVoiceVolume: Float
        get() = if (isMutedAll || !masterEnabled || !voiceEnabled) {
            0f
        } else {
            (masterVolume * voiceVolume).coerceIn(0f, 1f)
        }
}

class AudioSettingsRepository(private val context: Context) {

    private object Keys {
        val MASTER_VOL = floatPreferencesKey("master_volume")
        val MUSIC_VOL = floatPreferencesKey("music_volume")
        val SFX_VOL = floatPreferencesKey("sfx_volume")
        val VOICE_VOL = floatPreferencesKey("voice_volume")

        val MASTER_ON = booleanPreferencesKey("master_enabled")
        val MUSIC_ON = booleanPreferencesKey("music_enabled")
        val SFX_ON = booleanPreferencesKey("sfx_enabled")
        val VOICE_ON = booleanPreferencesKey("voice_enabled")
        val TIMER_ON = booleanPreferencesKey("timer_sounds_enabled")
        val MUTE_ALL = booleanPreferencesKey("is_muted_all")
        val VIBRATION_ON = booleanPreferencesKey("vibration_enabled")

        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
    }

    val settingsFlow: Flow<AudioSettings> =
        context.audioDataStore.data.map { prefs ->

            AudioSettings(
                masterVolume = prefs[Keys.MASTER_VOL] ?: 0.85f,
                musicVolume = prefs[Keys.MUSIC_VOL] ?: 0.45f,
                sfxVolume = prefs[Keys.SFX_VOL] ?: 0.90f,
                voiceVolume = prefs[Keys.VOICE_VOL] ?: 0.85f,

                masterEnabled = prefs[Keys.MASTER_ON] ?: true,
                musicEnabled = prefs[Keys.MUSIC_ON] ?: true,
                sfxEnabled = prefs[Keys.SFX_ON] ?: true,
                voiceEnabled = prefs[Keys.VOICE_ON] ?: true,
                timerSoundsEnabled = prefs[Keys.TIMER_ON] ?: true,
                isMutedAll = prefs[Keys.MUTE_ALL] ?: false,
                vibrationEnabled = prefs[Keys.VIBRATION_ON] ?: true,

                voiceLanguage = prefs[Keys.VOICE_LANGUAGE] ?: "hi-IN"
            )
        }

    suspend fun updateSettings(
        transform: (AudioSettings) -> AudioSettings
    ) {
        context.audioDataStore.edit { prefs ->

            val current = AudioSettings(
                masterVolume = prefs[Keys.MASTER_VOL] ?: 0.85f,
                musicVolume = prefs[Keys.MUSIC_VOL] ?: 0.45f,
                sfxVolume = prefs[Keys.SFX_VOL] ?: 0.90f,
                voiceVolume = prefs[Keys.VOICE_VOL] ?: 0.85f,

                masterEnabled = prefs[Keys.MASTER_ON] ?: true,
                musicEnabled = prefs[Keys.MUSIC_ON] ?: true,
                sfxEnabled = prefs[Keys.SFX_ON] ?: true,
                voiceEnabled = prefs[Keys.VOICE_ON] ?: true,
                timerSoundsEnabled = prefs[Keys.TIMER_ON] ?: true,
                isMutedAll = prefs[Keys.MUTE_ALL] ?: false,
                vibrationEnabled = prefs[Keys.VIBRATION_ON] ?: true,

                voiceLanguage = prefs[Keys.VOICE_LANGUAGE] ?: "hi-IN"
            )

            val next = transform(current)

            prefs[Keys.MASTER_VOL] =
                next.masterVolume.coerceIn(0f, 1f)

            prefs[Keys.MUSIC_VOL] =
                next.musicVolume.coerceIn(0f, 1f)

            prefs[Keys.SFX_VOL] =
                next.sfxVolume.coerceIn(0f, 1f)

            prefs[Keys.VOICE_VOL] =
                next.voiceVolume.coerceIn(0f, 1f)

            prefs[Keys.MASTER_ON] = next.masterEnabled
            prefs[Keys.MUSIC_ON] = next.musicEnabled
            prefs[Keys.SFX_ON] = next.sfxEnabled
            prefs[Keys.VOICE_ON] = next.voiceEnabled
            prefs[Keys.TIMER_ON] = next.timerSoundsEnabled
            prefs[Keys.MUTE_ALL] = next.isMutedAll
            prefs[Keys.VIBRATION_ON] = next.vibrationEnabled

            prefs[Keys.VOICE_LANGUAGE] =
                if (next.voiceLanguage == "en-IN") "en-IN" else "hi-IN"
        }
    }
}

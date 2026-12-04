package com.leleu.player.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

import androidx.datastore.preferences.core.stringPreferencesKey
import com.leleu.player.domain.audio.VolumeBoostMath

private val Context.playerSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "leleu_player_settings"
)

data class PlayerFeatureSettings(
    val crossfadeSeconds: Int = 0,
    val visualizerEnabled: Boolean = false,
    val listeningHistoryEnabled: Boolean = true,
    val autoEqEnabled: Boolean = false,
    val manualEqPreset: String = "Flat",
    val manualEqBands: String = "",
    val volumeBoostPercent: Int = VolumeBoostMath.DEFAULT_PERCENT,
    val smartAutoplayEnabled: Boolean = false
)

class PlayerSettingsPreferences private constructor(private val context: Context) {

    val settings: Flow<PlayerFeatureSettings> = context.playerSettingsDataStore.data.map { prefs ->
        val crossfade = normalizeCrossfadeSeconds(prefs[KEY_CROSSFADE_SECONDS] ?: 0)
        val visualizer = prefs[KEY_VISUALIZER_ENABLED] ?: false
        val history = prefs[KEY_LISTENING_HISTORY_ENABLED] ?: true
        val autoEq = prefs[KEY_AUTO_EQ_ENABLED] ?: false
        val manualPreset = prefs[KEY_MANUAL_EQ_PRESET] ?: "Flat"
        val manualBands = prefs[KEY_MANUAL_EQ_BANDS] ?: ""
        val volumeBoost = VolumeBoostMath.clampPercent(
            prefs[KEY_VOLUME_BOOST_PERCENT] ?: VolumeBoostMath.DEFAULT_PERCENT
        )
        val smartAutoplay = prefs[KEY_SMART_AUTOPLAY_ENABLED] ?: false
        PlayerFeatureSettings(
            crossfadeSeconds = crossfade,
            visualizerEnabled = visualizer,
            listeningHistoryEnabled = history,
            autoEqEnabled = autoEq,
            manualEqPreset = manualPreset,
            manualEqBands = manualBands,
            volumeBoostPercent = volumeBoost,
            smartAutoplayEnabled = smartAutoplay
        )
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        val normalized = normalizeCrossfadeSeconds(seconds)
        context.playerSettingsDataStore.edit { prefs ->
            prefs[KEY_CROSSFADE_SECONDS] = normalized
        }
    }

    suspend fun setVisualizerEnabled(enabled: Boolean) {
        context.playerSettingsDataStore.edit { prefs ->
            prefs[KEY_VISUALIZER_ENABLED] = enabled
        }
    }

    suspend fun setListeningHistoryEnabled(enabled: Boolean) {
        context.playerSettingsDataStore.edit { prefs ->
            prefs[KEY_LISTENING_HISTORY_ENABLED] = enabled
        }
    }

    suspend fun setAutoEqEnabled(enabled: Boolean) {
        context.playerSettingsDataStore.edit { prefs ->
            prefs[KEY_AUTO_EQ_ENABLED] = enabled
        }
    }

    suspend fun setManualEqPreset(preset: String) {
        context.playerSettingsDataStore.edit { prefs ->
            prefs[KEY_MANUAL_EQ_PRESET] = preset
        }
    }

    suspend fun setManualEqBands(bands: String) {
        context.playerSettingsDataStore.edit { prefs ->
            prefs[KEY_MANUAL_EQ_BANDS] = bands
        }
    }

    suspend fun setVolumeBoostPercent(percent: Int) {
        val clamped = VolumeBoostMath.clampPercent(percent)
        context.playerSettingsDataStore.edit { prefs ->
            prefs[KEY_VOLUME_BOOST_PERCENT] = clamped
        }
    }

    suspend fun setSmartAutoplayEnabled(enabled: Boolean) {
        context.playerSettingsDataStore.edit { prefs ->
            prefs[KEY_SMART_AUTOPLAY_ENABLED] = enabled
        }
    }

    companion object {
        val CROSSFADE_OPTIONS = listOf(0, 2, 4, 6, 8)
        private val KEY_CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        private val KEY_VISUALIZER_ENABLED = booleanPreferencesKey("visualizer_enabled")
        private val KEY_LISTENING_HISTORY_ENABLED = booleanPreferencesKey("listening_history_enabled")
        private val KEY_AUTO_EQ_ENABLED = booleanPreferencesKey("auto_eq_enabled")
        private val KEY_MANUAL_EQ_PRESET = stringPreferencesKey("manual_eq_preset")
        private val KEY_MANUAL_EQ_BANDS = stringPreferencesKey("manual_eq_bands")
        private val KEY_VOLUME_BOOST_PERCENT = intPreferencesKey("volume_boost_percent")
        private val KEY_SMART_AUTOPLAY_ENABLED = booleanPreferencesKey("smart_autoplay_enabled")

        @Volatile
        private var instance: PlayerSettingsPreferences? = null

        fun get(context: Context): PlayerSettingsPreferences {
            return instance ?: synchronized(this) {
                instance ?: PlayerSettingsPreferences(context.applicationContext).also { instance = it }
            }
        }

        fun normalizeCrossfadeSeconds(seconds: Int): Int =
            if (seconds in CROSSFADE_OPTIONS) seconds else 0
    }
}

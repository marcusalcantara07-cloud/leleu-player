package com.leleu.player.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "leleu_theme_preferences"
)

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

enum class ThemePalette {
    LELEU_CYAN,
    MUSIC_LISTEN,
    GOLD,
    BLUE,
    GREEN,
    ORANGE,
    PINK,
    PURPLE,
    BORUTO,
    GOJO,
    CHEVALIER,
    DYNAMIC
}

data class ThemeSettings(
    val mode: ThemeMode = ThemeMode.DARK,
    val palette: ThemePalette = ThemePalette.MUSIC_LISTEN
)

class ThemePreferences private constructor(private val context: Context) {

    val settings: Flow<ThemeSettings> = context.themeDataStore.data.map { prefs ->
        val mode = prefs[KEY_THEME_MODE]
            ?.let { raw -> ThemeMode.entries.firstOrNull { it.name == raw } }
            ?: ThemeMode.DARK
        val palette = prefs[KEY_THEME_PALETTE]
            ?.let { raw ->
                if (raw == "CLASSIC_GOLD_BLUE") ThemePalette.GOLD
                else ThemePalette.entries.firstOrNull { it.name == raw }
            }
            ?: ThemePalette.MUSIC_LISTEN
        ThemeSettings(mode = mode, palette = palette)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.themeDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setThemePalette(palette: ThemePalette) {
        context.themeDataStore.edit { prefs ->
            prefs[KEY_THEME_PALETTE] = palette.name
        }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_THEME_PALETTE = stringPreferencesKey("theme_palette")

        @Volatile
        private var instance: ThemePreferences? = null

        fun get(context: Context): ThemePreferences {
            return instance ?: synchronized(this) {
                instance ?: ThemePreferences(context.applicationContext).also { instance = it }
            }
        }
    }
}

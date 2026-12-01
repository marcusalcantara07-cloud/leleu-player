package com.leleu.player.core.locale

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.leleu.player.R
import com.leleu.player.widget.LeleuWidgetProvider
import java.util.Locale

enum class AppLanguage(
    val tag: String,
    @StringRes val labelRes: Int
) {
    PORTUGUESE_BR("pt-BR", R.string.language_portuguese_br),
    SPANISH("es", R.string.language_spanish),
    ENGLISH("en", R.string.language_english);

    fun toLocale(): Locale = Locale.forLanguageTag(tag)

    companion object {
        val DEFAULT: AppLanguage = PORTUGUESE_BR

        fun fromTag(tag: String?): AppLanguage {
            val normalized = tag.orEmpty().lowercase(Locale.ROOT)
            return when {
                normalized.startsWith("es") -> SPANISH
                normalized.startsWith("en") -> ENGLISH
                normalized.startsWith("pt") -> PORTUGUESE_BR
                else -> DEFAULT
            }
        }
    }
}

/**
 * Gerencia o idioma por aplicativo (Per-App Language) via [AppCompatDelegate],
 * mantendo pt-BR como padrão na primeira abertura e garantindo que Services e
 * Widgets (inclusive em API 26–32) sigam o idioma selecionado.
 */
object LocaleHelper {

    private const val PREFS_NAME = "leleu_locale_prefs"
    private const val KEY_INITIALIZED = "default_locale_initialized"

    fun ensureDefaultLocaleInitialized(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_INITIALIZED, false)) return

        val current = AppCompatDelegate.getApplicationLocales()
        prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
        if (current.isEmpty) {
            AppCompatDelegate.setApplicationLocales(
                LocaleListCompat.forLanguageTags(AppLanguage.DEFAULT.tag)
            )
        }
    }

    fun currentLanguage(): AppLanguage {
        val locales = AppCompatDelegate.getApplicationLocales()
        if (locales.isEmpty) return AppLanguage.DEFAULT
        return AppLanguage.fromTag(locales[0]?.toLanguageTag())
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INITIALIZED, true)
            .apply()
        AppCompatDelegate.setApplicationLocales(
            LocaleListCompat.forLanguageTags(language.tag)
        )
        LeleuWidgetProvider.refreshAll(context.applicationContext)
    }

    fun localizedContext(context: Context): Context {
        val locale = currentLanguage().toLocale()
        val currentLocale = context.resources.configuration.locales[0]
        if (currentLocale == locale) return context
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}

package com.leleu.player.core.locale

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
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
 * Gerencia o idioma por aplicativo (Per-App Language) via [LocaleManager] no API 33+
 * e fallback em SharedPreferences + [Configuration.setLocale] no API 26–32, sem
 * depender de AppCompatActivity no caminho de inicialização.
 */
object LocaleHelper {

    private const val PREFS_NAME = "leleu_locale_prefs"
    private const val KEY_INITIALIZED = "default_locale_initialized"
    private const val KEY_LANGUAGE_TAG = "selected_language_tag"

    fun ensureDefaultLocaleInitialized(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_INITIALIZED, false)) return

        prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            if (localeManager != null && localeManager.applicationLocales.isEmpty) {
                localeManager.applicationLocales = LocaleList.forLanguageTags(AppLanguage.DEFAULT.tag)
            }
        } else if (!prefs.contains(KEY_LANGUAGE_TAG)) {
            prefs.edit().putString(KEY_LANGUAGE_TAG, AppLanguage.DEFAULT.tag).apply()
        }
    }

    fun currentLanguage(context: Context): AppLanguage {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            val locales = localeManager?.applicationLocales
            if (locales != null && !locales.isEmpty) {
                return AppLanguage.fromTag(locales[0]?.toLanguageTag())
            }
            return AppLanguage.DEFAULT
        }
        val tag = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LANGUAGE_TAG, AppLanguage.DEFAULT.tag)
        return AppLanguage.fromTag(tag)
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_INITIALIZED, true)
            .putString(KEY_LANGUAGE_TAG, language.tag)
            .apply()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            localeManager?.applicationLocales = LocaleList.forLanguageTags(language.tag)
            LeleuWidgetProvider.refreshAll(context.applicationContext)
        } else {
            LeleuWidgetProvider.refreshAll(context.applicationContext)
            context.findActivity()?.recreate()
        }
    }

    fun wrapBaseContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        return localizedContext(base)
    }

    fun localizedContext(context: Context): Context {
        val locale = currentLanguage(context).toLocale()
        Locale.setDefault(locale)
        val currentLocale = context.resources.configuration.locales[0]
        if (currentLocale == locale) return context
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}

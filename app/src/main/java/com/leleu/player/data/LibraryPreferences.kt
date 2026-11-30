package com.leleu.player.data

import android.content.Context
import androidx.core.content.edit
import com.leleu.player.feature.library.SortOption

class LibraryPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getSortOption(): SortOption {
        val saved = prefs.getString(KEY_SORT_OPTION, null) ?: return SortOption.Recent
        return SortOption.entries.firstOrNull { it.name == saved } ?: SortOption.Recent
    }

    fun setSortOption(option: SortOption) {
        prefs.edit { putString(KEY_SORT_OPTION, option.name) }
    }

    private companion object {
        const val PREFS_NAME = "leleu_library_prefs"
        const val KEY_SORT_OPTION = "sort_option"
    }
}

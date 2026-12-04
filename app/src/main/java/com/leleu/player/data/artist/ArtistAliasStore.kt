package com.leleu.player.data.artist

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.leleu.player.domain.artist.ArtistAlias
import com.leleu.player.domain.artist.ArtistAliasResolver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.artistAliasDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "leleu_artist_aliases"
)

/**
 * Persistência local do dicionário de aliases de artistas (JSON no Preferences DataStore).
 *
 * Mantém consistência com as demais stores do app (sem adicionar Room/SQLite),
 * oferecendo leitura reativa via Flow para atualização imediata da biblioteca, fila e recap.
 */
class ArtistAliasStore private constructor(private val context: Context) {

    val aliases: Flow<List<ArtistAlias>> = context.artistAliasDataStore.data.map { prefs ->
        decodeAliases(prefs[KEY_ALIASES_JSON])
    }

    val aliasMap: Flow<Map<String, String>> = aliases.map { list ->
        ArtistAliasResolver.buildNormalizedMap(list)
    }

    suspend fun addOrUpdateAlias(
        alias: String,
        officialName: String,
        previousAlias: String? = null
    ): Boolean {
        val cleanedAlias = ArtistAliasResolver.cleanName(alias)
        val cleanedOfficial = ArtistAliasResolver.cleanName(officialName)
        var saved = false
        context.artistAliasDataStore.edit { prefs ->
            val current = decodeAliases(prefs[KEY_ALIASES_JSON]).toMutableList()
            val error = ArtistAliasResolver.validate(
                alias = cleanedAlias,
                officialName = cleanedOfficial,
                existingAliases = current,
                previousAlias = previousAlias
            )
            if (error != null) return@edit

            val targetKey = ArtistAliasResolver.normalizeKey(cleanedAlias)
            val prevKey = previousAlias?.let { ArtistAliasResolver.normalizeKey(it) }
            val existingIdx = current.indexOfFirst {
                val key = ArtistAliasResolver.normalizeKey(it.alias)
                key == targetKey || (prevKey != null && key == prevKey)
            }
            val newEntry = ArtistAlias(alias = cleanedAlias, officialName = cleanedOfficial)
            if (existingIdx >= 0) {
                current[existingIdx] = newEntry
            } else {
                current.add(newEntry)
            }
            prefs[KEY_ALIASES_JSON] = encodeAliases(current)
            saved = true
        }
        return saved
    }

    suspend fun removeAlias(alias: String) {
        val targetKey = ArtistAliasResolver.normalizeKey(alias)
        if (targetKey.isEmpty()) return
        context.artistAliasDataStore.edit { prefs ->
            val current = decodeAliases(prefs[KEY_ALIASES_JSON])
            val filtered = current.filterNot {
                ArtistAliasResolver.normalizeKey(it.alias) == targetKey
            }
            prefs[KEY_ALIASES_JSON] = encodeAliases(filtered)
        }
    }

    private fun decodeAliases(raw: String?): List<ArtistAlias> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val alias = ArtistAliasResolver.cleanName(obj.optString(JSON_ALIAS, ""))
                    val official = ArtistAliasResolver.cleanName(obj.optString(JSON_OFFICIAL, ""))
                    if (alias.isNotEmpty() && official.isNotEmpty()) {
                        add(ArtistAlias(alias = alias, officialName = official))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeAliases(list: List<ArtistAlias>): String {
        val array = JSONArray()
        for (item in list) {
            val obj = JSONObject()
                .put(JSON_ALIAS, item.alias)
                .put(JSON_OFFICIAL, item.officialName)
            array.put(obj)
        }
        return array.toString()
    }

    companion object {
        private val KEY_ALIASES_JSON = stringPreferencesKey("aliases_json")
        private const val JSON_ALIAS = "alias"
        private const val JSON_OFFICIAL = "official"

        @Volatile
        private var instance: ArtistAliasStore? = null

        fun get(context: Context): ArtistAliasStore {
            return instance ?: synchronized(this) {
                instance ?: ArtistAliasStore(context.applicationContext).also { instance = it }
            }
        }
    }
}

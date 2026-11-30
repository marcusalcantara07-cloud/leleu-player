package com.leleu.player.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Contagem de reproduções persistida no aparelho.
 *
 * A gravação usa SharedPreferences com `apply()`: a contagem fica disponível
 * imediatamente na memória ([counts]) e é descarregada para o disco em segundo
 * plano, sobrevivendo ao fechamento do aplicativo. Não há banco de dados nem
 * qualquer envio para fora do dispositivo.
 */
class PlayCountStore private constructor(context: Context) : PlayCountProvider {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _counts = MutableStateFlow(readCounts())
    override val counts: StateFlow<Map<Long, Long>> = _counts.asStateFlow()

    @Synchronized
    fun increment(songId: Long) {
        val current = _counts.value
        val next = (current[songId] ?: 0L) + 1L
        prefs.edit { putLong(KEY_PREFIX + songId, next) }
        _counts.value = current + (songId to next)
    }

    fun countFor(songId: Long): Long = _counts.value[songId] ?: 0L

    private fun readCounts(): Map<Long, Long> {
        val result = HashMap<Long, Long>()
        for ((key, value) in prefs.all) {
            if (!key.startsWith(KEY_PREFIX) || value !is Long) continue
            val songId = key.removePrefix(KEY_PREFIX).toLongOrNull() ?: continue
            if (value > 0L) result[songId] = value
        }
        return result
    }

    companion object {
        private const val PREFS_NAME = "leleu_play_counts"
        private const val KEY_PREFIX = "plays_"

        @Volatile
        private var instance: PlayCountStore? = null

        fun get(context: Context): PlayCountStore =
            instance ?: synchronized(this) {
                instance ?: PlayCountStore(context).also { instance = it }
            }
    }
}

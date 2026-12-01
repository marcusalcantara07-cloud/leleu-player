package com.leleu.player.domain.recap

import com.leleu.player.BuildConfig
import java.time.LocalDate

/**
 * Gate temporal para o recurso Memórias 2026:
 * liberado em produção a partir de 01/01/2027, ou em builds de debug via flag.
 */
object MemoriesGate {
    val RELEASE_DATE_2026: LocalDate = LocalDate.of(2027, 1, 1)

    fun isMemoriesUnlocked(
        currentDate: LocalDate = LocalDate.now(),
        forceUnlocked: Boolean = BuildConfig.FORCE_MEMORIES_UNLOCKED
    ): Boolean {
        return forceUnlocked || !currentDate.isBefore(RELEASE_DATE_2026)
    }
}

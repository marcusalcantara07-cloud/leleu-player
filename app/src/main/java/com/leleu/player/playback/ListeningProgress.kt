package com.leleu.player.playback

/**
 * Acumula somente o tempo realmente reproduzido.
 *
 * Regras aplicadas:
 * - pausas e buffering não somam (o chamador avisa com [onInactive]);
 * - saltos na barra de progresso não somam (o salto é descartado);
 * - voltar a faixa não subtrai o que já foi ouvido;
 * - a contagem é liberada ao atingir metade da duração.
 *
 * A classe é pura (sem Android) para poder ser testada na JVM.
 */
class ListeningProgress(initialDurationMs: Long) {

    var durationMs: Long = initialDurationMs.coerceAtLeast(0L)
        private set

    var listenedMs: Long = 0L
        private set

    var reachedHalf: Boolean = false
        private set

    private var lastPositionMs: Long? = null

    fun updateDuration(valueMs: Long) {
        if (valueMs <= 0L || valueMs == durationMs) return
        durationMs = valueMs
        if (!reachedHalf && halfReached()) reachedHalf = true
    }

    /**
     * @param wallDeltaMs tempo de parede desde a leitura anterior.
     * @param speed velocidade atual, usada para tolerar o avanço em 2x.
     */
    fun onTick(positionMs: Long, wallDeltaMs: Long, speed: Float) {
        val previous = lastPositionMs
        lastPositionMs = positionMs
        if (previous == null) return

        val advanced = positionMs - previous
        if (advanced <= 0L) return

        val maxExpected = (wallDeltaMs.coerceAtLeast(0L) * speed.coerceAtLeast(0.1f)).toLong() +
            SEEK_SLACK_MS
        if (advanced > maxExpected) return

        listenedMs += advanced
        if (!reachedHalf && halfReached()) reachedHalf = true
    }

    /** Pausa ou buffering: o próximo avanço começa a contar do zero. */
    fun onInactive(positionMs: Long) {
        lastPositionMs = positionMs
    }

    /** Salto manual: a posição nova vira base, sem somar o trecho pulado. */
    fun onSeek(positionMs: Long) {
        lastPositionMs = positionMs
    }

    private fun halfReached(): Boolean =
        durationMs > 0L && listenedMs * 2L >= durationMs

    private companion object {
        /**
         * Margem para atrasos de agendamento e para o arredondamento do
         * ExoPlayer. Um salto de seek é muito maior do que isso.
         */
        const val SEEK_SLACK_MS = 900L
    }
}

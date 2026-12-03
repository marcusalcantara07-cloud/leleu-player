package com.leleu.player.domain.audio

import kotlin.math.roundToInt

/**
 * Estado do volume "integrado" do player: volume do sistema (STREAM_MUSIC) + boost (100%–300%).
 *
 * [systemVolume] é o índice do [android.media.AudioManager] e [systemMaxVolume] o máximo
 * reportado pelo aparelho. Quando o índice chega ao máximo, as teclas de volume passam a
 * controlar o boost; ao descer, o boost volta a 100% antes de o sistema começar a baixar.
 */
data class VolumeKeyState(
    val systemVolume: Int,
    val systemMaxVolume: Int,
    val boostPercent: Int
) {
    /** Fração do volume do sistema, de 0 a 1 (1 = teoricamente 100% do aparelho). */
    val systemFraction: Float
        get() = if (systemMaxVolume <= 0) {
            0f
        } else {
            (systemVolume.toFloat() / systemMaxVolume.toFloat()).coerceIn(0f, 1f)
        }

    /** Volume do sistema em percentual inteiro (0–100). */
    val systemPercent: Int
        get() = (systemFraction * 100f).roundToInt().coerceIn(0, 100)

    val boost: Int
        get() = VolumeBoostMath.clampPercent(boostPercent)

    /** `true` quando o sistema já está no talo e o próximo passo sobe o boost. */
    val isSystemAtMax: Boolean
        get() = systemMaxVolume > 0 && systemVolume >= systemMaxVolume

    val isBoostAtMin: Boolean
        get() = boost <= VolumeBoostMath.MIN_PERCENT

    val isBoostAtMax: Boolean
        get() = boost >= VolumeBoostMath.MAX_PERCENT

    /** Só há espaço para subir se o sistema ou o boost ainda não chegaram no limite. */
    val canIncrease: Boolean
        get() = !isSystemAtMax || !isBoostAtMax

    /** Só há espaço para descer se o sistema ou o boost estiverem acima do mínimo. */
    val canDecrease: Boolean
        get() = systemVolume > 0 || !isBoostAtMin

    /**
     * Posição do preenchimento da barra compacta, de 0 a 1:
     * 0–0,5 = volume do sistema, 0,5–1 = boost.
     */
    val fillFraction: Float
        get() {
            val boostFraction = (boost - VolumeBoostMath.MIN_PERCENT).toFloat() /
                (VolumeBoostMath.MAX_PERCENT - VolumeBoostMath.MIN_PERCENT).toFloat()
            return (systemFraction * 0.5f + boostFraction.coerceIn(0f, 1f) * 0.5f).coerceIn(0f, 1f)
        }

    /** Percentual exibido no overlay: "Volume 85%" (sistema) e "Boost 150%" (boost). */
    val systemLabelPercent: Int
        get() = systemPercent
}

/**
 * Resultado de uma tecla de volume: o próximo estado e o alvo a aplicar.
 *
 * [systemVolume] `null` significa "não mexer no volume do sistema".
 */
data class VolumeKeyTransition(
    val state: VolumeKeyState,
    val systemVolume: Int?,
    val boostPercent: Int
)

/**
 * Regras puras (sem Android) das teclas físicas de volume do player, estilo Lark Player:
 *
 * - **Subir**: eleva primeiro o volume do sistema; quando o sistema está em 100%, o passo
 *   vai para o boost até o máximo configurado (300%).
 * - **Descer**: reduz primeiro o boost; quando o boost chega a 100% (0 mB), passa a reduzir
 *   o volume do sistema.
 *
 * O resultado é sempre apresentado como um estado concreto + um alvo a aplicar em cada
 * controlador ([android.media.AudioManager] e [VolumeBoostController]).
 */
object VolumeKeyController {

    /** Índices de volume do sistema que cada pressão percorre. */
    const val SYSTEM_STEP = 1

    fun increase(state: VolumeKeyState): VolumeKeyTransition {
        val max = state.systemMaxVolume.coerceAtLeast(0)
        val currentVolume = state.systemVolume.coerceIn(0, max)
        val currentBoost = state.boost

        if (max == 0) {
            // Sem faixa de volume do sistema: o boost é a única saída.
            val nextBoost = VolumeBoostMath.clampPercent(currentBoost + VolumeBoostMath.STEP_PERCENT)
            return VolumeKeyTransition(
                state = state.copy(systemVolume = 0, systemMaxVolume = 0, boostPercent = nextBoost),
                systemVolume = null,
                boostPercent = nextBoost
            )
        }

        return if (currentVolume < max) {
            val nextVolume = (currentVolume + SYSTEM_STEP).coerceAtMost(max)
            VolumeKeyTransition(
                state = state.copy(systemVolume = nextVolume, systemMaxVolume = max, boostPercent = currentBoost),
                systemVolume = nextVolume,
                boostPercent = currentBoost
            )
        } else {
            val nextBoost = VolumeBoostMath.clampPercent(currentBoost + VolumeBoostMath.STEP_PERCENT)
            VolumeKeyTransition(
                state = state.copy(systemVolume = max, systemMaxVolume = max, boostPercent = nextBoost),
                systemVolume = null,
                boostPercent = nextBoost
            )
        }
    }

    fun decrease(state: VolumeKeyState): VolumeKeyTransition {
        val max = state.systemMaxVolume.coerceAtLeast(0)
        val currentVolume = state.systemVolume.coerceIn(0, max)

        if (currentVolume <= 0) {
            val nextVolume = 0
            return VolumeKeyTransition(
                state = state.copy(systemVolume = nextVolume, systemMaxVolume = max, boostPercent = state.boost),
                systemVolume = nextVolume,
                boostPercent = state.boost
            )
        }

        if (!state.isBoostAtMin) {
            val nextBoost = VolumeBoostMath.clampPercent(state.boost - VolumeBoostMath.STEP_PERCENT)
            return VolumeKeyTransition(
                state = state.copy(systemVolume = currentVolume, systemMaxVolume = max, boostPercent = nextBoost),
                systemVolume = null,
                boostPercent = nextBoost
            )
        }

        val nextVolume = (currentVolume - SYSTEM_STEP).coerceAtLeast(0)
        return VolumeKeyTransition(
            state = state.copy(systemVolume = nextVolume, systemMaxVolume = max, boostPercent = state.boost),
            systemVolume = nextVolume,
            boostPercent = state.boost
        )
    }

    /**
     * Ajusta o boost para um percentual arbitrário (usado pela barra/overlay tocável),
     * mantendo o volume do sistema intacto.
     */
    fun withBoost(state: VolumeKeyState, percent: Int): VolumeKeyTransition {
        val nextBoost = VolumeBoostMath.clampPercent(percent)
        return VolumeKeyTransition(
            state = state.copy(boostPercent = nextBoost),
            systemVolume = null,
            boostPercent = nextBoost
        )
    }
}

/** Texto do overlay compacto: "Volume 85% • Boost 150%". */
object VolumeStatusFormat {
    fun label(systemPercent: Int, boostPercent: Int): String {
        val volume = systemPercent.coerceIn(0, 100)
        val boost = VolumeBoostMath.clampPercent(boostPercent)
        return "Volume $volume% • Boost $boost%"
    }
}

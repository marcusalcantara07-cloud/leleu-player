package com.leleu.player.core.design.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Curva customizada com pico de velocidade em ~75% da timeline:
 * acelera gradualmente e desacelera de forma seca nos últimos 25%.
 */
val LeleuEasing = CubicBezierEasing(0.82f, 0.0f, 0.18f, 1.0f)

object LeleuMotionDurations {
    const val Short = 280
    const val Medium = 360
    const val Long = 440
}

fun <T> leleuTween(
    durationMillis: Int = LeleuMotionDurations.Medium
): TweenSpec<T> = tween(
    durationMillis = durationMillis,
    easing = LeleuEasing
)

fun <T> leleuSpring(
    dampingRatio: Float = 0.85f,
    stiffness: Float = Spring.StiffnessMediumLow
) = spring<T>(
    dampingRatio = dampingRatio,
    stiffness = stiffness
)

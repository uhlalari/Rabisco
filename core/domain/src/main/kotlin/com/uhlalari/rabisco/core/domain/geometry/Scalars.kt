package com.uhlalari.rabisco.core.domain.geometry

import kotlin.math.PI

const val PI_F: Float = PI.toFloat()
const val HALF_PI_F: Float = PI_F / 2f
const val TWO_PI_F: Float = PI_F * 2f

fun lerp(start: Float, end: Float, fraction: Float): Float = start + (end - start) * fraction

/** Transição suave (Hermite) entre [edge0] e [edge1]. */
fun smoothstep(edge0: Float, edge1: Float, value: Float): Float {
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Normaliza um ângulo em radianos para o intervalo `[-π, π]`. */
fun wrapAngle(radians: Float): Float {
    var angle = radians % TWO_PI_F
    if (angle > PI_F) angle -= TWO_PI_F
    if (angle < -PI_F) angle += TWO_PI_F
    return angle
}

fun Float.toDegrees(): Float = this * 180f / PI_F

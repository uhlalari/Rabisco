package com.uhlalari.rabisco.core.domain.geometry

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Vetor 2D imutável. O domínio não conhece `Offset` do Compose: assim a matemática dos
 * pincéis, do estabilizador e do reconhecimento de formas roda e é testada na JVM pura.
 */
data class Vec2(val x: Float, val y: Float) {

    operator fun plus(other: Vec2): Vec2 = Vec2(x + other.x, y + other.y)

    operator fun minus(other: Vec2): Vec2 = Vec2(x - other.x, y - other.y)

    operator fun times(factor: Float): Vec2 = Vec2(x * factor, y * factor)

    operator fun div(factor: Float): Vec2 = Vec2(x / factor, y / factor)

    fun length(): Float = hypot(x, y)

    fun distanceTo(other: Vec2): Float = hypot(x - other.x, y - other.y)

    fun angle(): Float = atan2(y, x)

    fun rotated(radians: Float): Vec2 {
        val c = cos(radians)
        val s = sin(radians)
        return Vec2(x * c - y * s, x * s + y * c)
    }

    val isFinite: Boolean get() = x.isFinite() && y.isFinite()

    companion object {
        val Zero = Vec2(0f, 0f)
    }
}

fun lerp(start: Vec2, end: Vec2, fraction: Float): Vec2 =
    Vec2(lerp(start.x, end.x, fraction), lerp(start.y, end.y, fraction))

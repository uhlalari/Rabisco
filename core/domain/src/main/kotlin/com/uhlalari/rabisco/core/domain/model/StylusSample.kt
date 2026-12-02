package com.uhlalari.rabisco.core.domain.model

import com.uhlalari.rabisco.core.domain.geometry.HALF_PI_F
import com.uhlalari.rabisco.core.domain.geometry.PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2

/**
 * Pressão normalizada da ponta. Valores vindos do driver passam por [of], que descarta
 * `NaN`/infinito e limita a faixa: nenhum estado inválido do hardware chega ao motor.
 */
@JvmInline
value class Pressure private constructor(val value: Float) {
    companion object {
        const val MIN = 0.02f
        val Default = Pressure(0.5f)

        fun of(raw: Float): Pressure = if (raw.isFinite()) Pressure(raw.coerceIn(MIN, 1f)) else Default
    }
}

/** Inclinação da caneta em radianos: 0 é a caneta em pé, π/2 é deitada na tela. */
@JvmInline
value class Tilt private constructor(val radians: Float) {

    /** Inclinação de 0 (em pé) a 1 (deitada). */
    val normalized: Float get() = radians / HALF_PI_F

    companion object {
        val Upright = Tilt(0f)

        fun of(raw: Float): Tilt = if (raw.isFinite()) Tilt(raw.coerceIn(0f, HALF_PI_F)) else Upright
    }
}

/** Direção para onde a caneta aponta, em radianos no intervalo `[-π, π]`. */
@JvmInline
value class Orientation private constructor(val radians: Float) {
    companion object {
        val Up = Orientation(0f)

        fun of(raw: Float): Orientation = if (raw.isFinite()) Orientation(raw.coerceIn(-PI_F, PI_F)) else Up
    }
}

data class StylusSample(
    val position: Vec2,
    val pressure: Pressure = Pressure.Default,
    val tilt: Tilt = Tilt.Upright,
    val orientation: Orientation = Orientation.Up,
    val timeMillis: Long = 0L,
)

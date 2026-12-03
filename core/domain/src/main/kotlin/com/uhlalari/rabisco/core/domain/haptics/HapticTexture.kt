package com.uhlalari.rabisco.core.domain.haptics

import com.uhlalari.rabisco.core.domain.geometry.wrapAngle
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.StylusSample
import kotlin.math.abs

/** Primitivas do `VibrationEffect.Composition`, sem depender do Android. */
enum class HapticPrimitive { TICK, LOW_TICK, CLICK }

data class HapticPulse(val primitive: HapticPrimitive, val scale: Float)

/**
 * Assinatura tátil de cada pincel enquanto a S Pen anda no papel.
 *
 * - Lápis: micro-pulsos a cada poucos pixels; a frequência cresce com a velocidade e a
 *   força também, como o grafite arranhando papel rugoso.
 * - Carvão: pulsos mais espaçados e fortes, áspero.
 * - Pena caligráfica: lisa; só dá um clique seco quando a direção muda de repente.
 * - Régua: uma "raspagem" regular enquanto a caneta desliza encostada na borda.
 *
 * Não guarda referência ao Android: decide quando e quanto vibrar e devolve a intenção.
 */
class HapticTexture(private val brush: BrushKind, private val alongRuler: Boolean = false) {

    private var previous: StylusSample? = null
    private var travelled = 0f
    private var lastPulseAt = Long.MIN_VALUE / 2
    private var lastDirection: Float? = null

    fun onSample(sample: StylusSample): HapticPulse? {
        val before = previous
        previous = sample
        if (before == null) return null
        val delta = sample.position - before.position
        val distance = delta.length()
        val elapsed = (sample.timeMillis - before.timeMillis).coerceAtLeast(1L)
        val speed = distance / elapsed
        travelled += distance
        if (sample.timeMillis - lastPulseAt < MIN_INTERVAL_MS) return null

        val pulse = when {
            alongRuler -> grain(spacing = 14f, HapticPrimitive.TICK, scale = 0.12f + speed * 0.05f)
            brush == BrushKind.PENCIL -> grain(spacing = 5f, HapticPrimitive.TICK, scale = 0.08f + speed * 0.12f)
            brush == BrushKind.CHARCOAL -> grain(spacing = 9f, HapticPrimitive.LOW_TICK, scale = 0.25f + speed * 0.15f)
            brush == BrushKind.TECHNICAL_PEN -> grain(spacing = 22f, HapticPrimitive.TICK, scale = 0.05f + speed * 0.04f)
            brush == BrushKind.ERASER -> grain(spacing = 12f, HapticPrimitive.LOW_TICK, scale = 0.15f + speed * 0.08f)
            brush == BrushKind.CALLIGRAPHY -> directionSnap(delta.angle(), distance, elapsed)
            else -> null
        }
        if (pulse != null) lastPulseAt = sample.timeMillis
        return pulse
    }

    private fun grain(spacing: Float, primitive: HapticPrimitive, scale: Float): HapticPulse? {
        if (travelled < spacing) return null
        travelled %= spacing
        return HapticPulse(primitive, scale.coerceIn(0.03f, 1f))
    }

    private fun directionSnap(direction: Float, distance: Float, elapsed: Long): HapticPulse? {
        if (distance < MIN_DIRECTION_TRAVEL) return null
        val last = lastDirection
        lastDirection = direction
        if (last == null) return null
        val turnRate = abs(wrapAngle(direction - last)) / elapsed
        return if (turnRate > SHARP_TURN_RAD_PER_MS) HapticPulse(HapticPrimitive.CLICK, 0.6f) else null
    }

    private companion object {
        const val MIN_INTERVAL_MS = 12L
        const val MIN_DIRECTION_TRAVEL = 1.5f
        const val SHARP_TURN_RAD_PER_MS = 0.12f
    }
}

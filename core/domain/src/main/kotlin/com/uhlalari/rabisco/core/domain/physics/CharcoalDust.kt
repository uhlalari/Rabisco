package com.uhlalari.rabisco.core.domain.physics

import com.uhlalari.rabisco.core.domain.geometry.HALF_PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Stroke
import com.uhlalari.rabisco.core.domain.model.Tilt
import kotlin.random.Random

/**
 * Pó solto do carvão. Cada partícula é uma amostra de um traço [BrushKind.DUST]: a pressão
 * guarda a opacidade e a inclinação guarda o quanto ela já foi espalhada.
 *
 * Todo sorteio usa semente fixa, então o mesmo traço gera sempre o mesmo pó (replay e
 * testes reproduzíveis).
 */
object CharcoalDust {

    /** Gera o pó ao redor de um traço de carvão. Deitar a caneta e apertar soltam mais pó. */
    fun generate(charcoal: Stroke): Stroke? {
        val samples = charcoal.samples
        if (charcoal.brush != BrushKind.CHARCOAL || samples.size < 2) return null
        val random = Random(seedOf(samples))
        val spread = charcoal.size.value * 1.6f
        val particles = ArrayList<StylusSample>()
        for (i in 1 until samples.size) {
            val from = samples[i - 1]
            val to = samples[i]
            val length = from.position.distanceTo(to.position)
            val looseness = 0.25f + to.pressure.value * 0.35f + to.tilt.normalized * 0.6f
            val count = (length / charcoal.size.value * PARTICLES_PER_WIDTH * looseness).toInt() +
                if (random.nextFloat() < looseness * 0.3f) 1 else 0
            val direction = (to.position - from.position).let { if (length > 0f) it / length else Vec2(1f, 0f) }
            val normal = Vec2(-direction.y, direction.x)
            repeat(count) {
                val along = from.position + (to.position - from.position) * random.nextFloat()
                val offset = (random.nextFloat() * 2f - 1f) * spread * (0.5f + random.nextFloat())
                particles += StylusSample(
                    position = along + normal * offset,
                    pressure = Pressure.of(0.25f + random.nextFloat() * 0.4f),
                    tilt = Tilt.Upright,
                    timeMillis = to.timeMillis,
                )
            }
        }
        if (particles.isEmpty()) return null
        return Stroke(particles, BrushKind.DUST, charcoal.color, BrushSize.of(charcoal.size.value * DUST_SIZE_FACTOR))
    }

    /**
     * Espalha o pó: cada partícula anda na [direction] com um pouco de desvio, fica maior e mais
     * clara (sombreado). As que ficam quase transparentes caem da folha.
     *
     * @param strength de 0 (sopro leve) a 1 (chacoalhão).
     */
    fun scatter(dust: List<Stroke>, direction: Vec2, strength: Float, seed: Int): List<Stroke> {
        val force = if (strength.isFinite()) strength.coerceIn(0f, 1f) else 0f
        val unit = direction.length().takeIf { it > 0f && direction.isFinite }?.let { direction / it } ?: Vec2(0f, -1f)
        val random = Random(seed)
        var budget = MAX_PARTICLES - dust.sumOf { it.samples.size }
        return dust.mapNotNull { stroke ->
            if (stroke.brush != BrushKind.DUST) return@mapNotNull stroke
            val moved = ArrayList<StylusSample>(stroke.samples.size)
            for (particle in stroke.samples) {
                val opacity = particle.pressure.value * (1f - force * FADE_PER_SCATTER) - force * random.nextFloat() * 0.05f
                if (opacity < MIN_OPACITY) continue
                val jitter = (random.nextFloat() - 0.5f) * SCATTER_JITTER
                val distance = stroke.size.value * MAX_TRAVEL_FACTOR * force * (0.4f + random.nextFloat())
                val target = particle.position + unit.rotated(jitter) * distance
                val tilt = Tilt.of((particle.tilt.radians + force * SMEAR_PER_SCATTER).coerceAtMost(HALF_PI_F))
                // Um rastro mais claro no meio do caminho: o pó arrastado deixa marca, como esfumar com o dedo.
                if (force >= STREAK_MIN_FORCE && budget > 0 && opacity * STREAK_OPACITY >= MIN_OPACITY) {
                    budget--
                    moved += particle.copy(
                        position = (particle.position + target) / 2f,
                        pressure = Pressure.of(opacity * STREAK_OPACITY),
                        tilt = tilt,
                    )
                }
                moved += particle.copy(position = target, pressure = Pressure.of(opacity), tilt = tilt)
            }
            moved.takeIf { it.isNotEmpty() }?.let { Stroke(it, BrushKind.DUST, stroke.color, stroke.size) }
        }
    }

    private fun seedOf(samples: List<StylusSample>): Int {
        val first = samples.first().position
        val last = samples.last().position
        return (first.x * 31f + first.y * 17f + last.x * 13f + last.y * 7f).toInt() xor samples.size
    }

    private const val PARTICLES_PER_WIDTH = 3.5f
    private const val DUST_SIZE_FACTOR = 0.55f
    private const val FADE_PER_SCATTER = 0.35f
    private const val MIN_OPACITY = 0.04f
    private const val SCATTER_JITTER = 0.9f
    private const val MAX_TRAVEL_FACTOR = 9f
    private const val SMEAR_PER_SCATTER = 0.6f
    private const val STREAK_MIN_FORCE = 0.3f
    private const val STREAK_OPACITY = 0.45f
    private const val MAX_PARTICLES = 6_000
}

/**
 * Detecta uma sacudida no acelerômetro linear (sem gravidade): pico acima do limiar, com
 * intervalo mínimo entre sacudidas para um chacoalhão não virar dez.
 */
class ShakeDetector(
    private val threshold: Float = 7f,
    private val cooldownMillis: Long = 450L,
) {
    private var lastShakeAt = Long.MIN_VALUE / 2

    /** Recebe a aceleração no plano da tela e devolve a sacudida, se houve. */
    fun onAcceleration(acceleration: Vec2, z: Float, timeMillis: Long): Shake? {
        if (!acceleration.isFinite || !z.isFinite()) return null
        val magnitude = kotlin.math.sqrt(acceleration.x * acceleration.x + acceleration.y * acceleration.y + z * z)
        if (magnitude < threshold || timeMillis - lastShakeAt < cooldownMillis) return null
        lastShakeAt = timeMillis
        val strength = ((magnitude - threshold) / threshold).coerceIn(0.2f, 1f)
        return Shake(direction = acceleration, strength = strength)
    }
}

data class Shake(val direction: Vec2, val strength: Float)

/**
 * Detecta um sopro no microfone a partir só do nível (RMS em dBFS) de cada bloco de áudio:
 * nada é gravado. Sopro é ruído forte e contínuo; uma palma ou estalo é curto e é ignorado.
 */
class BlowDetector(
    private val thresholdDb: Float = -18f,
    private val minDurationMillis: Long = 180L,
    private val cooldownMillis: Long = 500L,
) {
    private var loudSince: Long? = null
    private var peakDb = -120f
    private var lastBlowAt = Long.MIN_VALUE / 2

    fun onLevel(rmsDb: Float, timeMillis: Long): Float? {
        if (!rmsDb.isFinite() || rmsDb < thresholdDb) {
            loudSince = null
            peakDb = -120f
            return null
        }
        val since = loudSince ?: timeMillis.also { loudSince = it }
        peakDb = maxOf(peakDb, rmsDb)
        if (timeMillis - since < minDurationMillis || timeMillis - lastBlowAt < cooldownMillis) return null
        lastBlowAt = timeMillis
        loudSince = null
        return ((peakDb - thresholdDb) / -thresholdDb).coerceIn(0.15f, 1f)
    }
}

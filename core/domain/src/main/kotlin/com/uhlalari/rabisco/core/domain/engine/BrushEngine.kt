package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.geometry.Noise
import com.uhlalari.rabisco.core.domain.geometry.lerp
import com.uhlalari.rabisco.core.domain.geometry.smoothstep
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.StylusSample
import kotlin.math.abs
import kotlin.math.sin

data class SegmentStyle(val width: Float, val alpha: Float)

/** Pegada da ponta, usada no cursor flutuante (hover) antes de a caneta encostar. */
data class Footprint(val width: Float, val elongation: Float, val angle: Float)

enum class BrushBlend { NORMAL, MULTIPLY, ERASE }

/** Como o traço vira pixel: segmentos ligados, partículas soltas, polígono cheio ou região do balde. */
enum class BrushGeometry { SEGMENTS, PARTICLES, POLYGON, REGION }

/**
 * Física de um pincel: como pressão, inclinação, orientação e direção do movimento viram
 * largura e opacidade de cada segmento. Cada pincel é uma estratégia isolada.
 */
interface BrushDynamics {
    val blend: BrushBlend
    val opaque: Boolean
    val geometry: BrushGeometry get() = BrushGeometry.SEGMENTS

    fun style(from: StylusSample, to: StylusSample, size: BrushSize): SegmentStyle

    fun elongation(sample: StylusSample): Float = 1f
}

internal object TechnicalPenDynamics : BrushDynamics {
    override val blend = BrushBlend.NORMAL
    override val opaque = true

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize) =
        SegmentStyle(width = size.value * (0.85f + to.pressure.value * 0.3f), alpha = 1f)
}

/**
 * Grafite: com a caneta em pé o traço é fino e responde à pressão; ao deitar a S Pen o
 * traço alarga e clareia, como a lateral do grafite sombreando o papel.
 */
internal object PencilDynamics : BrushDynamics {
    override val blend = BrushBlend.NORMAL
    override val opaque = false

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize): SegmentStyle {
        val pressure = to.pressure.value
        val shading = shading(to)
        val width = size.value * (0.35f + pressure * 0.65f) * (1f + shading * 4f)
        val alpha = lerp(0.25f + pressure * 0.75f, 0.12f + pressure * 0.25f, shading)
        return SegmentStyle(width.coerceAtLeast(MIN_WIDTH), alpha.coerceIn(0.05f, 1f))
    }

    override fun elongation(sample: StylusSample): Float = 1f + shading(sample) * 2f

    private fun shading(sample: StylusSample) = smoothstep(0.35f, 0.85f, sample.tilt.normalized)
}

/**
 * Pena chanfrada: a largura depende do ângulo entre a direção do movimento e a aresta da
 * ponta, que acompanha a orientação da caneta. Girar a S Pen muda o traço.
 */
internal object CalligraphyDynamics : BrushDynamics {
    override val blend = BrushBlend.NORMAL
    override val opaque = true

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize): SegmentStyle {
        val delta = to.position - from.position
        val nibFactor = if (delta.length() < 0.01f) {
            0.5f
        } else {
            abs(sin(delta.angle() - to.orientation.radians))
        }
        val width = size.value * 1.6f * (0.12f + nibFactor * 0.88f) * (0.6f + to.pressure.value * 0.6f)
        return SegmentStyle(width.coerceAtLeast(MIN_WIDTH), 1f)
    }

    override fun elongation(sample: StylusSample): Float = 3f
}

internal object HighlighterDynamics : BrushDynamics {
    override val blend = BrushBlend.MULTIPLY
    override val opaque = false

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize) =
        SegmentStyle(width = size.value * 3f, alpha = 0.4f)
}

/**
 * Aquarela: traço largo e translúcido, misturado em `Multiply` como pigmento diluído.
 * Onde a pressão é maior a tinta fica mais carregada; o acúmulo vira gota na simulação.
 */
internal object WatercolorDynamics : BrushDynamics {
    override val blend = BrushBlend.MULTIPLY
    override val opaque = false

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize): SegmentStyle {
        val pressure = to.pressure.value
        val width = size.value * (1.4f + pressure * 1.6f)
        return SegmentStyle(width, (0.18f + pressure * 0.42f).coerceIn(0.05f, 0.75f))
    }

    override fun elongation(sample: StylusSample): Float = 1.2f
}

/**
 * Carvão: grão de papel por ruído determinístico. Deitado, o bastão alarga e falha mais,
 * como a lateral do carvão arranhando a textura.
 */
internal object CharcoalDynamics : BrushDynamics {
    override val blend = BrushBlend.NORMAL
    override val opaque = false

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize): SegmentStyle {
        val pressure = to.pressure.value
        val tilt = to.tilt.normalized
        val grain = Noise.value(to.position, cell = 3f)
        val width = size.value * (0.9f + pressure * 0.8f) * (1f + tilt * 2.2f)
        val alpha = (0.3f + pressure * 0.55f) * lerp(0.45f, 1f, grain) * (1f - tilt * 0.35f)
        return SegmentStyle(width, alpha.coerceIn(0.05f, 0.95f))
    }

    override fun elongation(sample: StylusSample): Float = 1f + sample.tilt.normalized * 2f
}

/**
 * Esfuminho: quanto mais deitada a caneta, mais largo e mais forte o borrão. A cor de cada
 * trecho vem do papel (ver `Smudger`); aqui só se decide a pegada.
 */
internal object SmudgeDynamics : BrushDynamics {
    override val blend = BrushBlend.NORMAL
    override val opaque = false

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize): SegmentStyle {
        val tilt = to.tilt.normalized
        return SegmentStyle(
            width = size.value * (1.5f + tilt * 3f),
            alpha = (0.25f + tilt * 0.35f) * (0.6f + to.pressure.value * 0.4f),
        )
    }

    override fun elongation(sample: StylusSample): Float = 1f + sample.tilt.normalized * 2f
}

/**
 * Partícula de pó: a pressão guarda a opacidade e a inclinação guarda o quanto ela já foi
 * espalhada (pó espalhado fica maior e mais claro, virando sombreado).
 */
internal object DustDynamics : BrushDynamics {
    override val blend = BrushBlend.NORMAL
    override val opaque = false
    override val geometry = BrushGeometry.PARTICLES

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize) =
        SegmentStyle(width = size.value * (0.9f + to.tilt.normalized * 2.5f), alpha = to.pressure.value)
}

internal object StampDynamics : BrushDynamics {
    override val blend = BrushBlend.NORMAL
    override val opaque = true
    override val geometry = BrushGeometry.POLYGON

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize) =
        SegmentStyle(width = size.value * STAMP_RADIUS_FACTOR * 2f, alpha = 1f)
}

internal object FillDynamics : BrushDynamics {
    override val blend = BrushBlend.NORMAL
    override val opaque = true
    override val geometry = BrushGeometry.REGION

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize) = SegmentStyle(MIN_WIDTH * 8f, 1f)
}

internal object EraserDynamics : BrushDynamics {
    override val blend = BrushBlend.ERASE
    override val opaque = true

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize) =
        SegmentStyle(width = size.value * (1.5f + to.pressure.value * 1.5f), alpha = 1f)
}

private const val MIN_WIDTH = 0.75f

/** Raio do carimbo em relação ao tamanho do pincel. */
const val STAMP_RADIUS_FACTOR = 4f

class BrushEngine {

    fun dynamicsOf(kind: BrushKind): BrushDynamics = when (kind) {
        BrushKind.TECHNICAL_PEN -> TechnicalPenDynamics
        BrushKind.PENCIL -> PencilDynamics
        BrushKind.CALLIGRAPHY -> CalligraphyDynamics
        BrushKind.HIGHLIGHTER -> HighlighterDynamics
        BrushKind.WATERCOLOR -> WatercolorDynamics
        BrushKind.CHARCOAL -> CharcoalDynamics
        BrushKind.STAMP -> StampDynamics
        BrushKind.BUCKET, BrushKind.FILL -> FillDynamics
        BrushKind.ERASER -> EraserDynamics
        BrushKind.SMUDGE -> SmudgeDynamics
        BrushKind.DUST -> DustDynamics
    }

    fun style(kind: BrushKind, from: StylusSample, to: StylusSample, size: BrushSize): SegmentStyle =
        dynamicsOf(kind).style(from, to, size)

    fun footprint(kind: BrushKind, sample: StylusSample, size: BrushSize): Footprint {
        val dynamics = dynamicsOf(kind)
        return Footprint(
            width = dynamics.style(sample, sample, size).width,
            elongation = dynamics.elongation(sample),
            angle = sample.orientation.radians,
        )
    }
}

package com.uhlalari.rabisco.core.domain.engine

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

/**
 * Física de um pincel: como pressão, inclinação, orientação e direção do movimento viram
 * largura e opacidade de cada segmento. Cada pincel é uma estratégia isolada.
 */
interface BrushDynamics {
    val blend: BrushBlend
    val opaque: Boolean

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

internal object EraserDynamics : BrushDynamics {
    override val blend = BrushBlend.ERASE
    override val opaque = true

    override fun style(from: StylusSample, to: StylusSample, size: BrushSize) =
        SegmentStyle(width = size.value * (1.5f + to.pressure.value * 1.5f), alpha = 1f)
}

private const val MIN_WIDTH = 0.75f

class BrushEngine {

    fun dynamicsOf(kind: BrushKind): BrushDynamics = when (kind) {
        BrushKind.TECHNICAL_PEN -> TechnicalPenDynamics
        BrushKind.PENCIL -> PencilDynamics
        BrushKind.CALLIGRAPHY -> CalligraphyDynamics
        BrushKind.HIGHLIGHTER -> HighlighterDynamics
        BrushKind.ERASER -> EraserDynamics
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

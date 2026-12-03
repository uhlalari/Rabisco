package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.geometry.HALF_PI_F
import com.uhlalari.rabisco.core.domain.geometry.PI_F
import com.uhlalari.rabisco.core.domain.geometry.TWO_PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.wrapAngle
import com.uhlalari.rabisco.core.domain.model.Orientation
import com.uhlalari.rabisco.core.domain.model.StylusSample
import kotlin.math.pow

enum class SymmetryMode {
    OFF,
    MIRROR,
    QUAD,
    KALEIDOSCOPE,

    /** Simetria harmônica: cada cópia gira e encolhe conforme a pressão, formando uma espiral. */
    SPIRAL,
}

/** Uma cópia do traço e o quanto o pincel dela deve encolher. */
data class SymmetryCopy(val samples: List<StylusSample>, val sizeScale: Float = 1f)

/** Gera as cópias espelhadas/rotacionadas de um traço em torno do centro do documento. */
object SymmetryProjector {

    const val SPIRAL_COPIES = 7

    fun project(samples: List<StylusSample>, mode: SymmetryMode, center: Vec2): List<List<StylusSample>> =
        copies(samples, mode, center).map(SymmetryCopy::samples)

    fun copies(samples: List<StylusSample>, mode: SymmetryMode, center: Vec2): List<SymmetryCopy> =
        when (mode) {
            SymmetryMode.OFF -> listOf(samples).asCopies()
            SymmetryMode.MIRROR -> listOf(samples, samples.mirroredX(center)).asCopies()
            SymmetryMode.QUAD -> listOf(
                samples,
                samples.mirroredX(center),
                samples.mirroredY(center),
                samples.mirroredX(center).mirroredY(center),
            ).asCopies()
            SymmetryMode.KALEIDOSCOPE -> (0 until 4).flatMap { quarter ->
                val rotated = samples.rotated(center, quarter * HALF_PI_F)
                listOf(rotated, rotated.mirroredX(center))
            }.asCopies()
            SymmetryMode.SPIRAL -> spiral(samples, center)
        }

    /**
     * Cópia `k` gira `k · 2π/N` mais uma torção proporcional à pressão de cada amostra, e
     * encolhe em progressão geométrica: apertar a caneta fecha a espiral mais rápido.
     */
    private fun spiral(samples: List<StylusSample>, center: Vec2): List<SymmetryCopy> {
        val averagePressure = if (samples.isEmpty()) 0.5f else samples.map { it.pressure.value }.average().toFloat()
        return (0 until SPIRAL_COPIES).map { k ->
            if (k == 0) return@map SymmetryCopy(samples)
            val copy = samples.map { sample ->
                val pressure = sample.pressure.value
                val angle = k * (TWO_PI_F / SPIRAL_COPIES + SPIRAL_TWIST * pressure)
                val scale = shrink(pressure).pow(k)
                sample.copy(
                    position = ((sample.position - center) * scale).rotated(angle) + center,
                    orientation = Orientation.of(wrapAngle(sample.orientation.radians + angle)),
                )
            }
            SymmetryCopy(copy, sizeScale = shrink(averagePressure).pow(k))
        }
    }

    private fun shrink(pressure: Float) = 1f - (0.06f + 0.14f * pressure)

    private fun List<List<StylusSample>>.asCopies() = map { SymmetryCopy(it) }

    private fun List<StylusSample>.mirroredX(center: Vec2) = map {
        it.copy(
            position = Vec2(2f * center.x - it.position.x, it.position.y),
            orientation = Orientation.of(-it.orientation.radians),
        )
    }

    private fun List<StylusSample>.mirroredY(center: Vec2) = map {
        it.copy(
            position = Vec2(it.position.x, 2f * center.y - it.position.y),
            orientation = Orientation.of(wrapAngle(PI_F - it.orientation.radians)),
        )
    }

    private fun List<StylusSample>.rotated(center: Vec2, radians: Float) =
        if (radians == 0f) {
            this
        } else {
            map {
                it.copy(
                    position = (it.position - center).rotated(radians) + center,
                    orientation = Orientation.of(wrapAngle(it.orientation.radians + radians)),
                )
            }
        }

    private const val SPIRAL_TWIST = 0.35f
}

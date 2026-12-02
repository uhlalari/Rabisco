package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.geometry.HALF_PI_F
import com.uhlalari.rabisco.core.domain.geometry.PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.wrapAngle
import com.uhlalari.rabisco.core.domain.model.Orientation
import com.uhlalari.rabisco.core.domain.model.StylusSample

enum class SymmetryMode {
    OFF,
    MIRROR,
    QUAD,
    KALEIDOSCOPE,
}

/** Gera as cópias espelhadas/rotacionadas de um traço em torno do centro do documento. */
object SymmetryProjector {

    fun project(samples: List<StylusSample>, mode: SymmetryMode, center: Vec2): List<List<StylusSample>> =
        when (mode) {
            SymmetryMode.OFF -> listOf(samples)
            SymmetryMode.MIRROR -> listOf(samples, samples.mirroredX(center))
            SymmetryMode.QUAD -> listOf(
                samples,
                samples.mirroredX(center),
                samples.mirroredY(center),
                samples.mirroredX(center).mirroredY(center),
            )
            SymmetryMode.KALEIDOSCOPE -> (0 until 4).flatMap { quarter ->
                val rotated = samples.rotated(center, quarter * HALF_PI_F)
                listOf(rotated, rotated.mirroredX(center))
            }
        }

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
}

package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.geometry.PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.lerp
import com.uhlalari.rabisco.core.domain.model.Orientation
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Tilt
import kotlin.math.abs
import kotlin.math.min

/**
 * Preenche lacunas entre amostras distantes com uma spline Catmull-Rom, para que curvas
 * rápidas não virem polígonos. Pressão, inclinação e tempo são interpolados linearmente.
 */
object StrokeSmoother {

    private const val MAX_STEPS_PER_SEGMENT = 32

    fun densify(samples: List<StylusSample>, maxSpacing: Float = 3f): List<StylusSample> {
        require(maxSpacing > 0f) { "maxSpacing deve ser positivo" }
        if (samples.size < 2) return samples

        val result = ArrayList<StylusSample>(samples.size * 2)
        val last = samples.lastIndex
        for (i in 0 until last) {
            val p0 = samples[maxOf(i - 1, 0)]
            val p1 = samples[i]
            val p2 = samples[i + 1]
            val p3 = samples[min(i + 2, last)]
            result += p1
            val steps = min((p1.position.distanceTo(p2.position) / maxSpacing).toInt(), MAX_STEPS_PER_SEGMENT)
            for (step in 1 until steps) {
                val t = step.toFloat() / steps
                val position = catmullRom(p0.position, p1.position, p2.position, p3.position, t)
                result += interpolate(p1, p2, position, t)
            }
        }
        result += samples[last]
        return result
    }

    private fun catmullRom(p0: Vec2, p1: Vec2, p2: Vec2, p3: Vec2, t: Float): Vec2 {
        val t2 = t * t
        val t3 = t2 * t
        fun axis(a: Float, b: Float, c: Float, d: Float) =
            0.5f * (2f * b + (-a + c) * t + (2f * a - 5f * b + 4f * c - d) * t2 + (-a + 3f * b - 3f * c + d) * t3)
        return Vec2(
            axis(p0.x, p1.x, p2.x, p3.x),
            axis(p0.y, p1.y, p2.y, p3.y),
        )
    }

    private fun interpolate(a: StylusSample, b: StylusSample, position: Vec2, t: Float): StylusSample {
        val orientationDelta = b.orientation.radians - a.orientation.radians
        val orientation = if (abs(orientationDelta) > PI_F) {
            a.orientation
        } else {
            Orientation.of(lerp(a.orientation.radians, b.orientation.radians, t))
        }
        return StylusSample(
            position = position,
            pressure = Pressure.of(lerp(a.pressure.value, b.pressure.value, t)),
            tilt = Tilt.of(lerp(a.tilt.radians, b.tilt.radians, t)),
            orientation = orientation,
            timeMillis = a.timeMillis + ((b.timeMillis - a.timeMillis) * t).toLong(),
        )
    }
}

package com.uhlalari.rabisco.core.domain.recognition

import com.uhlalari.rabisco.core.domain.geometry.HALF_PI_F
import com.uhlalari.rabisco.core.domain.geometry.PI_F
import com.uhlalari.rabisco.core.domain.geometry.TWO_PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.lerp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

sealed interface RecognizedShape {

    /** Contorno da forma perfeita, com pontos a cada [spacing] pixels no máximo. */
    fun outline(spacing: Float): List<Vec2>

    data class Line(val start: Vec2, val end: Vec2) : RecognizedShape {
        override fun outline(spacing: Float): List<Vec2> = segment(start, end, spacing) + end
    }

    data class Ellipse(val center: Vec2, val radiusX: Float, val radiusY: Float, val rotation: Float) : RecognizedShape {
        override fun outline(spacing: Float): List<Vec2> {
            val circumscribedPerimeter = TWO_PI_F * max(radiusX, radiusY)
            val steps = max(ceil(circumscribedPerimeter / spacing).toInt(), MIN_ELLIPSE_STEPS)
            return (0..steps).map { step ->
                val t = TWO_PI_F * step / steps
                Vec2(radiusX * cos(t), radiusY * sin(t)).rotated(rotation) + center
            }
        }
    }

    data class Rectangle(val center: Vec2, val halfWidth: Float, val halfHeight: Float, val rotation: Float) :
        RecognizedShape {
        override fun outline(spacing: Float): List<Vec2> {
            val corners = listOf(
                Vec2(-halfWidth, -halfHeight),
                Vec2(halfWidth, -halfHeight),
                Vec2(halfWidth, halfHeight),
                Vec2(-halfWidth, halfHeight),
            ).map { it.rotated(rotation) + center }
            return corners.indices.flatMap { segment(corners[it], corners[(it + 1) % corners.size], spacing) } +
                corners.first()
        }
    }

    private companion object {
        const val MIN_ELLIPSE_STEPS = 24

        fun segment(from: Vec2, to: Vec2, spacing: Float): List<Vec2> {
            val steps = max(ceil(from.distanceTo(to) / spacing).toInt(), 1)
            return (0 until steps).map { lerp(from, to, it.toFloat() / steps) }
        }
    }
}

/**
 * Reconhece retas, elipses e retângulos (inclusive rotacionados) em um rabisco, para o
 * recurso "segure para encaixar". Roda inteiro na CPU, sem rede e sem modelo de ML.
 *
 * Para formas fechadas testa a rotação do quadro em passos de [ANGLE_STEP_DEGREES] graus e
 * mede, em cada uma, o erro médio normalizado contra a elipse e contra o retângulo
 * inscritos na caixa envolvente. Vence a forma com menor erro abaixo do limite.
 */
class ShapeRecognizer {

    fun recognize(points: List<Vec2>): RecognizedShape? {
        val valid = points.filter { it.isFinite }
        if (valid.size < MIN_POINTS) return null
        val pathLength = valid.zipWithNext { a, b -> a.distanceTo(b) }.sum()
        if (pathLength < MIN_PATH_LENGTH) return null

        val first = valid.first()
        val last = valid.last()
        val chord = first.distanceTo(last)
        if (chord / pathLength >= LINE_STRAIGHTNESS) return RecognizedShape.Line(first, last)
        if (chord > boundingDiagonal(valid) * CLOSED_GAP_RATIO) return null

        val centroid = valid.reduce(Vec2::plus) / valid.size.toFloat()
        val ellipse = bestFit(valid, centroid, ::ellipseError)
        val rectangle = bestFit(valid, centroid, ::rectangleError)

        return when {
            ellipse.error <= rectangle.error && ellipse.error < ELLIPSE_TOLERANCE &&
                tracesPerimeter(pathLength, ellipsePerimeter(ellipse)) -> ellipse.toEllipse(centroid)

            rectangle.error < RECTANGLE_TOLERANCE &&
                tracesPerimeter(pathLength, 4f * (rectangle.halfWidth + rectangle.halfHeight)) ->
                rectangle.toRectangle(centroid)

            else -> null
        }
    }

    /** Um zigue-zague fechado pode cair dentro da caixa; exigir comprimento parecido com o perímetro o descarta. */
    private fun tracesPerimeter(pathLength: Float, perimeter: Float): Boolean =
        perimeter > 0f && pathLength / perimeter in MIN_PERIMETER_RATIO..MAX_PERIMETER_RATIO

    private fun ellipsePerimeter(fit: Fit): Float {
        val a = fit.halfWidth
        val b = fit.halfHeight
        return PI_F * (3f * (a + b) - sqrt((3f * a + b) * (a + 3f * b)))
    }

    private fun boundingDiagonal(points: List<Vec2>): Float {
        val width = points.maxOf { it.x } - points.minOf { it.x }
        val height = points.maxOf { it.y } - points.minOf { it.y }
        return hypot(width, height)
    }

    private class Fit(val rotation: Float, val boxCenter: Vec2, val halfWidth: Float, val halfHeight: Float, val error: Float) {
        fun worldCenter(centroid: Vec2) = boxCenter.rotated(rotation) + centroid

        fun toEllipse(centroid: Vec2) = RecognizedShape.Ellipse(worldCenter(centroid), halfWidth, halfHeight, rotation)

        fun toRectangle(centroid: Vec2) = RecognizedShape.Rectangle(worldCenter(centroid), halfWidth, halfHeight, rotation)
    }

    private fun bestFit(points: List<Vec2>, centroid: Vec2, error: (List<Vec2>, Vec2, Float, Float) -> Float): Fit {
        var best = Fit(0f, Vec2.Zero, 0f, 0f, Float.MAX_VALUE)
        val steps = (90 / ANGLE_STEP_DEGREES)
        for (step in 0 until steps) {
            val rotation = HALF_PI_F * step / steps
            val local = points.map { (it - centroid).rotated(-rotation) }
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            for (p in local) {
                minX = min(minX, p.x)
                minY = min(minY, p.y)
                maxX = max(maxX, p.x)
                maxY = max(maxY, p.y)
            }
            val halfWidth = (maxX - minX) / 2f
            val halfHeight = (maxY - minY) / 2f
            if (halfWidth < MIN_HALF_EXTENT || halfHeight < MIN_HALF_EXTENT) continue
            val boxCenter = Vec2((minX + maxX) / 2f, (minY + maxY) / 2f)
            val fitError = error(local, boxCenter, halfWidth, halfHeight)
            if (fitError < best.error) best = Fit(rotation, boxCenter, halfWidth, halfHeight, fitError)
        }
        return best
    }

    private fun ellipseError(local: List<Vec2>, center: Vec2, halfWidth: Float, halfHeight: Float): Float =
        local.map { p ->
            val dx = (p.x - center.x) / halfWidth
            val dy = (p.y - center.y) / halfHeight
            abs(sqrt(dx * dx + dy * dy) - 1f)
        }.average().toFloat()

    private fun rectangleError(local: List<Vec2>, center: Vec2, halfWidth: Float, halfHeight: Float): Float {
        val reference = min(halfWidth, halfHeight)
        return local.map { p ->
            val dx = abs(p.x - center.x) - halfWidth
            val dy = abs(p.y - center.y) - halfHeight
            val distance = if (dx > 0f || dy > 0f) hypot(max(dx, 0f), max(dy, 0f)) else min(-dx, -dy)
            distance / reference
        }.average().toFloat()
    }

    private companion object {
        const val MIN_POINTS = 8
        const val MIN_PATH_LENGTH = 40f
        const val MIN_HALF_EXTENT = 8f
        const val LINE_STRAIGHTNESS = 0.94f
        const val CLOSED_GAP_RATIO = 0.25f
        const val MIN_PERIMETER_RATIO = 0.75f
        const val MAX_PERIMETER_RATIO = 1.6f
        const val ELLIPSE_TOLERANCE = 0.12f
        const val RECTANGLE_TOLERANCE = 0.07f
        const val ANGLE_STEP_DEGREES = 3
    }
}

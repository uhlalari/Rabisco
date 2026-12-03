package com.uhlalari.rabisco.core.domain.guide

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.wrapAngle
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

/** Lado da régua em que a caneta encostou: `-1` ou `+1` em relação à linha entre os dedos. */
@JvmInline
value class RulerEdge private constructor(val side: Int) {
    companion object {
        val Left = RulerEdge(-1)
        val Right = RulerEdge(1)
    }
}

/**
 * Régua física apoiada por dois dedos: a linha central passa pelos dedos [a] e [b], e as
 * bordas ficam a meia [width] de cada lado. Coordenadas no espaço do documento.
 */
data class Ruler(val a: Vec2, val b: Vec2, val width: Float) {

    val direction: Vec2 get() = (b - a) / a.distanceTo(b)

    val normal: Vec2 get() = direction.let { Vec2(-it.y, it.x) }

    val angle: Float get() = (b - a).angle()

    val center: Vec2 get() = (a + b) / 2f

    /** Distância com sinal da linha central até [point]. */
    fun offsetOf(point: Vec2): Float = dot(point - a, normal)

    /** Borda magnética mais próxima, se a caneta estiver a até [snapDistance] dela. */
    fun edgeNear(point: Vec2, snapDistance: Float): RulerEdge? {
        val offset = offsetOf(point)
        val edge = if (offset < 0f) RulerEdge.Left else RulerEdge.Right
        return edge.takeIf { abs(abs(offset) - width / 2f) <= snapDistance }
    }

    /** Projeta [point] sobre a borda: o traço desliza encostado na régua. */
    fun project(point: Vec2, edge: RulerEdge): Vec2 =
        a + direction * dot(point - a, direction) + normal * (edge.side * width / 2f)

    companion object {
        /** Régua entre dois dedos; `null` se os dedos estão perto demais para definir uma direção. */
        fun between(a: Vec2, b: Vec2, width: Float, minSpan: Float = 1f): Ruler? =
            if (a.isFinite && b.isFinite && a.distanceTo(b) >= minSpan && width > 0f) Ruler(a, b, width) else null
    }
}

/**
 * Compasso: um alfinete no papel. Ao encostar a caneta o raio trava, e o traço só anda em
 * volta do alfinete. Girar o aparelho com a caneta parada também traça o arco, como girar a
 * folha na mesa.
 */
data class Compass(val pin: Vec2) {

    fun begin(point: Vec2, minRadius: Float = MIN_RADIUS): CompassStroke? {
        val radius = point.distanceTo(pin)
        return if (radius >= minRadius && point.isFinite) CompassStroke(pin, radius) else null
    }

    companion object {
        const val MIN_RADIUS = 4f
    }
}

data class CompassStroke(val pin: Vec2, val radius: Float) {
    fun constrain(point: Vec2): Vec2 {
        val offset = point - pin
        val length = offset.length()
        if (length < 1e-3f) return pin + Vec2(radius, 0f)
        return pin + offset * (radius / length)
    }
}

/**
 * Ângulo de giro do aparelho em torno da normal da tela, a partir da matriz de rotação do
 * `TYPE_ROTATION_VECTOR` (aparelho → mundo, 3x3 por linhas).
 *
 * A referência é escolhida uma vez, ao travar o horizonte: com o aparelho em pé usa a
 * vertical do mundo; deitado na mesa, usa o norte. Assim a trava não pula quando o
 * aparelho passa de um jeito para o outro durante o desenho.
 */
class HorizonLock private constructor(private val reference: Reference, private val startAngle: Float) {

    private enum class Reference { VERTICAL, NORTH }

    /** Quanto a folha deve girar na tela, em radianos, para ficar parada no mundo. */
    fun paperRotation(rotationMatrix: FloatArray): Float? {
        val angle = screenAngle(rotationMatrix, reference) ?: return null
        return wrapAngle(angle - startAngle)
    }

    companion object {

        fun start(rotationMatrix: FloatArray): HorizonLock? {
            if (rotationMatrix.size < 9 || rotationMatrix.any { !it.isFinite() }) return null
            val upright = hypot(rotationMatrix[6], rotationMatrix[7]) > UPRIGHT_THRESHOLD
            val reference = if (upright) Reference.VERTICAL else Reference.NORTH
            val angle = screenAngle(rotationMatrix, reference) ?: return null
            return HorizonLock(reference, angle)
        }

        /** Linha `i` da matriz é o eixo `i` do mundo visto pelo aparelho; a tela tem y para baixo. */
        private fun screenAngle(matrix: FloatArray, reference: Reference): Float? {
            if (matrix.size < 9 || matrix.any { !it.isFinite() }) return null
            val row = if (reference == Reference.VERTICAL) 2 else 1
            val x = matrix[row * 3]
            val y = matrix[row * 3 + 1]
            if (hypot(x, y) < DEGENERATE) return null
            return atan2(-y, x)
        }

        private const val UPRIGHT_THRESHOLD = 0.5f
        private const val DEGENERATE = 0.05f
    }
}

private fun dot(u: Vec2, v: Vec2): Float = u.x * v.x + u.y * v.y

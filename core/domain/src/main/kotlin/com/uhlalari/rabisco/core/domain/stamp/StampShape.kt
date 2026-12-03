package com.uhlalari.rabisco.core.domain.stamp

import com.uhlalari.rabisco.core.domain.geometry.PI_F
import com.uhlalari.rabisco.core.domain.geometry.TWO_PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Carimbos do paint de criança: estrela, coração, flor, sol, casinha e nuvem. Cada um é um
 * polígono de raio 1 centrado na origem, girado pela orientação da S Pen antes de encostar.
 */
enum class StampShape {
    STAR,
    HEART,
    FLOWER,
    SUN,
    HOUSE,
    CLOUD,
    ;

    /** Contorno no espaço do documento: escala por [radius], gira por [rotation] e move para [center]. */
    fun outline(center: Vec2, radius: Float, rotation: Float): List<Vec2> =
        unitOutline().map { (it * radius).rotated(rotation) + center }

    fun unitOutline(): List<Vec2> = when (this) {
        STAR -> radial(points = 10) { i -> if (i % 2 == 0) 1f else 0.42f }
        FLOWER -> polar(steps = 120) { t -> 0.55f + 0.45f * cos(6f * t).pow(2) }
        SUN -> radial(points = 24) { i -> if (i % 2 == 0) 1f else 0.7f }
        HEART -> heart()
        HOUSE -> listOf(
            Vec2(0f, -1f), Vec2(0.95f, -0.15f), Vec2(0.7f, -0.15f), Vec2(0.7f, 0.9f),
            Vec2(-0.7f, 0.9f), Vec2(-0.7f, -0.15f), Vec2(-0.95f, -0.15f),
        )
        CLOUD -> cloud()
    }

    private fun radial(points: Int, radius: (Int) -> Float): List<Vec2> = (0 until points).map { i ->
        val angle = -PI_F / 2f + TWO_PI_F * i / points
        Vec2(cos(angle), sin(angle)) * radius(i)
    }

    private fun polar(steps: Int, radius: (Float) -> Float): List<Vec2> = (0 until steps).map { i ->
        val t = TWO_PI_F * i / steps
        Vec2(cos(t), sin(t)) * radius(t)
    }

    private fun heart(): List<Vec2> = (0 until 96).map { i ->
        val t = TWO_PI_F * i / 96
        val x = 16f * sin(t).pow(3)
        val y = 13f * cos(t) - 5f * cos(2f * t) - 2f * cos(3f * t) - cos(4f * t)
        Vec2(x / 17f, -y / 17f + 0.1f)
    }

    private fun cloud(): List<Vec2> {
        val bumps = listOf(
            Vec2(-0.55f, 0.1f) to 0.4f,
            Vec2(-0.1f, -0.2f) to 0.5f,
            Vec2(0.45f, 0f) to 0.45f,
            Vec2(0f, 0.15f) to 0.42f,
        )
        return (0 until 120).map { i ->
            val t = TWO_PI_F * i / 120
            val direction = Vec2(cos(t), sin(t))
            direction * bumps.maxOf { (center, radius) -> rayToCircle(direction, center, radius) }
        }
    }

    /** Distância da origem, na [direction], até a borda mais distante do círculo. */
    private fun rayToCircle(direction: Vec2, center: Vec2, radius: Float): Float {
        val b = direction.x * center.x + direction.y * center.y
        val c = center.x * center.x + center.y * center.y - radius * radius
        val discriminant = b * b - c
        return if (discriminant < 0f) 0f else b + kotlin.math.sqrt(discriminant)
    }
}

package com.uhlalari.rabisco.core.domain.recognition

import com.uhlalari.rabisco.core.domain.geometry.TWO_PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class ShapeRecognizerTest {

    private val recognizer = ShapeRecognizer()
    private val random = Random(42)

    private fun Vec2.jitter(amount: Float) =
        Vec2(x + random.nextFloat() * amount * 2 - amount, y + random.nextFloat() * amount * 2 - amount)

    private fun ellipse(center: Vec2, rx: Float, ry: Float, rotation: Float = 0f) = (0..80).map {
        val t = TWO_PI_F * it / 80
        (Vec2(rx * cos(t), ry * sin(t)).rotated(rotation) + center).jitter(2f)
    }

    private fun rectangle(center: Vec2, hw: Float, hh: Float, rotation: Float = 0f): List<Vec2> {
        val corners = listOf(Vec2(-hw, -hh), Vec2(hw, -hh), Vec2(hw, hh), Vec2(-hw, hh), Vec2(-hw, -hh))
        return corners.zipWithNext { a, b -> (0 until 20).map { (a + (b - a) * (it / 20f)).rotated(rotation) + center } }
            .flatten()
            .map { it.jitter(2f) }
    }

    @Test
    fun `almost straight stroke becomes line`() {
        val points = (0..30).map { Vec2(it * 10f, 100f).jitter(1.5f) }
        val shape = recognizer.recognize(points)
        assertTrue(shape is RecognizedShape.Line)
    }

    @Test
    fun `wobbly circle becomes ellipse`() {
        val shape = recognizer.recognize(ellipse(Vec2(300f, 300f), 120f, 120f))
        assertTrue("got $shape", shape is RecognizedShape.Ellipse)
        shape as RecognizedShape.Ellipse
        assertEquals(300f, shape.center.x, 8f)
        assertEquals(120f, shape.radiusX, 10f)
    }

    @Test
    fun `rotated ellipse keeps proportions`() {
        val shape = recognizer.recognize(ellipse(Vec2(300f, 300f), 160f, 70f, rotation = 0.5f))
        assertTrue("got $shape", shape is RecognizedShape.Ellipse)
        shape as RecognizedShape.Ellipse
        val axes = listOf(shape.radiusX, shape.radiusY).sorted()
        assertEquals(70f, axes[0], 12f)
        assertEquals(160f, axes[1], 12f)
    }

    @Test
    fun `square becomes rectangle`() {
        val shape = recognizer.recognize(rectangle(Vec2(400f, 400f), 100f, 100f))
        assertTrue("got $shape", shape is RecognizedShape.Rectangle)
    }

    @Test
    fun `tilted rectangle becomes rectangle`() {
        val shape = recognizer.recognize(rectangle(Vec2(400f, 400f), 150f, 60f, rotation = 0.6f))
        assertTrue("got $shape", shape is RecognizedShape.Rectangle)
    }

    @Test
    fun `open scribble is not a shape`() {
        val points = (0..60).map { Vec2(it * 6f, sin(it / 3f) * 80f) }
        assertNull(recognizer.recognize(points))
    }

    @Test
    fun `tiny or invalid input is ignored`() {
        assertNull(recognizer.recognize(listOf(Vec2.Zero, Vec2(1f, 1f))))
        assertNull(recognizer.recognize(List(20) { Vec2(Float.NaN, 0f) }))
    }

    @Test
    fun `outlines respect spacing and close`() {
        val outline = RecognizedShape.Ellipse(Vec2.Zero, 50f, 30f, 0f).outline(spacing = 4f)
        assertEquals(outline.first().x, outline.last().x, 0.01f)
        outline.zipWithNext { a, b -> assertTrue(a.distanceTo(b) <= 4.5f) }

        val rect = RecognizedShape.Rectangle(Vec2.Zero, 20f, 10f, 0f).outline(spacing = 5f)
        assertEquals(rect.first(), rect.last())

        val line = RecognizedShape.Line(Vec2.Zero, Vec2(10f, 0f)).outline(spacing = 5f)
        assertEquals(Vec2(10f, 0f), line.last())
    }
}

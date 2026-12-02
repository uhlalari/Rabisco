package com.uhlalari.rabisco.core.domain.model

import com.uhlalari.rabisco.core.domain.geometry.HALF_PI_F
import com.uhlalari.rabisco.core.domain.geometry.PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test

class StylusValuesTest {

    @Test
    fun `pressure clamps and sanitizes`() {
        assertEquals(Pressure.MIN, Pressure.of(-3f).value)
        assertEquals(1f, Pressure.of(7f).value)
        assertEquals(0.4f, Pressure.of(0.4f).value)
        assertEquals(Pressure.Default, Pressure.of(Float.NaN))
        assertEquals(Pressure.Default, Pressure.of(Float.POSITIVE_INFINITY))
    }

    @Test
    fun `tilt clamps to quarter turn`() {
        assertEquals(0f, Tilt.of(-1f).radians)
        assertEquals(HALF_PI_F, Tilt.of(5f).radians)
        assertEquals(1f, Tilt.of(HALF_PI_F).normalized)
        assertEquals(Tilt.Upright, Tilt.of(Float.NaN))
    }

    @Test
    fun `orientation clamps to half turn`() {
        assertEquals(PI_F, Orientation.of(10f).radians)
        assertEquals(-PI_F, Orientation.of(-10f).radians)
        assertEquals(Orientation.Up, Orientation.of(Float.NEGATIVE_INFINITY))
    }

    @Test
    fun `brush size clamps`() {
        assertEquals(BrushSize.MIN, BrushSize.of(0f).value)
        assertEquals(BrushSize.MAX, BrushSize.of(1000f).value)
        assertEquals(BrushSize.Default, BrushSize.of(Float.NaN))
    }

    @Test
    fun `ink color exposes channels`() {
        val color = InkColor(0x80FF4020.toInt())
        assertEquals(0x80, color.alpha)
        assertEquals(0xFF, color.red)
        assertEquals(0x40, color.green)
        assertEquals(0x20, color.blue)
    }

    @Test
    fun `stroke caps sample count`() {
        val samples = List(Stroke.MAX_SAMPLES + 50) { StylusSample(Vec2(it.toFloat(), 0f)) }
        val stroke = Stroke(samples, BrushKind.PENCIL, InkColor.Black, BrushSize.Default)
        assertEquals(Stroke.MAX_SAMPLES, stroke.samples.size)
    }
}

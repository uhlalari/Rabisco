package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.geometry.HALF_PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.Orientation
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Tilt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrushEngineTest {

    private val engine = BrushEngine()
    private val size = BrushSize.of(10f)

    private fun sample(
        x: Float = 0f,
        y: Float = 0f,
        pressure: Float = 0.5f,
        tilt: Float = 0f,
        orientation: Float = 0f,
    ) = StylusSample(Vec2(x, y), Pressure.of(pressure), Tilt.of(tilt), Orientation.of(orientation))

    @Test
    fun `more pressure gives thicker pen`() {
        val light = engine.style(BrushKind.TECHNICAL_PEN, sample(), sample(x = 5f, pressure = 0.1f), size)
        val heavy = engine.style(BrushKind.TECHNICAL_PEN, sample(), sample(x = 5f, pressure = 1f), size)
        assertTrue(heavy.width > light.width)
        assertEquals(1f, heavy.alpha)
    }

    @Test
    fun `tilted pencil shades wider and lighter`() {
        val upright = engine.style(BrushKind.PENCIL, sample(), sample(x = 5f, tilt = 0f), size)
        val lying = engine.style(BrushKind.PENCIL, sample(), sample(x = 5f, tilt = HALF_PI_F * 0.95f), size)
        assertTrue(lying.width > upright.width * 3f)
        assertTrue(lying.alpha < upright.alpha)
    }

    @Test
    fun `calligraphy width follows nib angle`() {
        val alongNib = engine.style(BrushKind.CALLIGRAPHY, sample(), sample(x = 10f, orientation = 0f), size)
        val acrossNib = engine.style(BrushKind.CALLIGRAPHY, sample(), sample(y = 10f, orientation = 0f), size)
        assertTrue(acrossNib.width > alongNib.width * 3f)
    }

    @Test
    fun `calligraphy dot uses middle width`() {
        val dot = engine.style(BrushKind.CALLIGRAPHY, sample(), sample(), size)
        assertTrue(dot.width > 0f)
    }

    @Test
    fun `highlighter is wide translucent multiply`() {
        val style = engine.style(BrushKind.HIGHLIGHTER, sample(), sample(x = 5f), size)
        assertEquals(30f, style.width)
        assertTrue(style.alpha < 1f)
        assertEquals(BrushBlend.MULTIPLY, engine.dynamicsOf(BrushKind.HIGHLIGHTER).blend)
        assertFalse(engine.dynamicsOf(BrushKind.HIGHLIGHTER).opaque)
    }

    @Test
    fun `eraser clears`() {
        assertEquals(BrushBlend.ERASE, engine.dynamicsOf(BrushKind.ERASER).blend)
        val style = engine.style(BrushKind.ERASER, sample(), sample(x = 5f, pressure = 1f), size)
        assertEquals(30f, style.width)
    }

    @Test
    fun `footprint stretches with tilt for pencil`() {
        val upright = engine.footprint(BrushKind.PENCIL, sample(tilt = 0f), size)
        val lying = engine.footprint(BrushKind.PENCIL, sample(tilt = HALF_PI_F, orientation = 1f), size)
        assertEquals(1f, upright.elongation)
        assertEquals(3f, lying.elongation)
        assertEquals(1f, lying.angle)
    }

    @Test
    fun `every brush yields positive width`() {
        BrushKind.entries.forEach { brush ->
            val style = engine.style(brush, sample(), sample(x = 3f, pressure = 0f), BrushSize.of(1f))
            assertTrue("$brush", style.width > 0f)
            assertTrue("$brush", style.alpha in 0f..1f)
        }
    }
}

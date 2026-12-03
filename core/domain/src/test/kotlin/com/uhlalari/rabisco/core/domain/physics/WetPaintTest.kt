package com.uhlalari.rabisco.core.domain.physics

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WetPaintTest {

    private val red = InkColor(0xFFD93025.toInt())
    private val blue = InkColor(0xFF1A73E8.toInt())
    private val size = BrushSize.of(10f)

    private fun press(x: Float, y: Float, pressure: Float) = StylusSample(Vec2(x, y), Pressure.of(pressure))

    @Test
    fun `light pressure leaves no droplet`() {
        val paint = WetPaint().deposit(listOf(press(0f, 0f, 0.2f), press(50f, 0f, 0.3f)), red, size)
        assertFalse(paint.isWet)
    }

    @Test
    fun `heavy pressure pools more paint`() {
        val light = WetPaint().deposit(listOf(press(0f, 0f, 0.7f)), red, size).droplets.single()
        val heavy = WetPaint().deposit(listOf(press(0f, 0f, 1f)), red, size).droplets.single()
        assertTrue(heavy.volume > light.volume)
    }

    @Test
    fun `tilted device makes paint run along gravity`() {
        var paint = WetPaint().deposit(listOf(press(100f, 100f, 1f)), red, size)
        repeat(10) { paint = paint.step(Vec2(0f, 9.8f), 33, nowMillis = 33L * (it + 1)).paint }
        val drop = paint.droplets.single()
        assertTrue(drop.position.y > 110f)
        assertEquals(100f, drop.position.x, 15f)
        assertTrue(drop.moved)
        assertTrue(drop.trail.size > 2)
    }

    @Test
    fun `flat device keeps paint still`() {
        var paint = WetPaint().deposit(listOf(press(100f, 100f, 1f)), red, size)
        repeat(10) { paint = paint.step(Vec2(0.3f, 0.2f), 33, nowMillis = 33L * (it + 1)).paint }
        assertEquals(Vec2(100f, 100f), paint.droplets.single().position)
    }

    @Test
    fun `touching droplets merge and mix colors`() {
        val paint = WetPaint()
            .deposit(listOf(press(0f, 0f, 1f)), red, size)
            .deposit(listOf(press(2f, 0f, 1f)), blue, size)
        val drop = paint.droplets.single()
        assertTrue(drop.color != red && drop.color != blue)
    }

    @Test
    fun `running drop picks up color it crosses`() {
        var paint = WetPaint().deposit(listOf(press(100f, 100f, 1f)), red, size)
        repeat(5) { paint = paint.step(Vec2(0f, 9.8f), 33, 33L * (it + 1)) { blue }.paint }
        assertTrue(paint.droplets.single().color.blue > red.blue)
    }

    @Test
    fun `drops dry into pools and trails`() {
        var paint = WetPaint().deposit(listOf(press(100f, 100f, 1f)), red, size)
        paint = paint.step(Vec2(0f, 9.8f), 33, 33).paint
        val step = paint.step(Vec2.Zero, 33, nowMillis = 60_000)
        assertFalse(step.paint.isWet)
        assertTrue(step.dried.all { it.brush == BrushKind.WATERCOLOR })
        assertEquals(2, step.dried.size)
    }

    @Test
    fun `still drops dry into the stroke without extra marks`() {
        assertTrue(WetPaint().step(Vec2(0f, 9.8f), 33, 0).dried.isEmpty())
        val dried = WetPaint().deposit(listOf(press(0f, 0f, 1f)), red, size).dryAll()
        assertFalse(dried.paint.isWet)
        assertTrue(dried.dried.isEmpty())
    }

    @Test
    fun `drops are spaced along the stroke`() {
        val samples = (0..20).map { press(it * 6f, 0f, 1f) }
        val paint = WetPaint().deposit(samples, red, size)
        assertTrue(paint.droplets.size in 2..4)
    }
}

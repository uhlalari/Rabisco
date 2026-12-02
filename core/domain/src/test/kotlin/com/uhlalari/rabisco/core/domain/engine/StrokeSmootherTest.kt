package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class StrokeSmootherTest {

    private fun at(x: Float, y: Float, pressure: Float = 0.5f, time: Long = 0L) =
        StylusSample(Vec2(x, y), Pressure.of(pressure), timeMillis = time)

    @Test
    fun `short input is untouched`() {
        val single = listOf(at(0f, 0f))
        assertSame(single, StrokeSmoother.densify(single))
    }

    @Test
    fun `gaps are filled within spacing`() {
        val input = listOf(at(0f, 0f), at(30f, 0f), at(60f, 30f))
        val output = StrokeSmoother.densify(input, maxSpacing = 3f)
        assertTrue(output.size > input.size * 5)
        output.zipWithNext { a, b -> assertTrue(a.position.distanceTo(b.position) <= 4.5f) }
        assertEquals(input.first(), output.first())
        assertEquals(input.last(), output.last())
    }

    @Test
    fun `pressure and time interpolate`() {
        val output = StrokeSmoother.densify(listOf(at(0f, 0f, 0.2f, 0L), at(20f, 0f, 0.8f, 100L)), maxSpacing = 10f)
        val middle = output[1]
        assertEquals(0.5f, middle.pressure.value, 0.01f)
        assertEquals(50L, middle.timeMillis)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `spacing must be positive`() {
        StrokeSmoother.densify(emptyList(), maxSpacing = 0f)
    }
}

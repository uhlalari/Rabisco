package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class StabilizerTest {

    private fun at(x: Float, y: Float = 0f, pressure: Float = 0.5f) = StylusSample(Vec2(x, y), Pressure.of(pressure))

    @Test
    fun `first sample passes through`() {
        val stabilizer = RopeStabilizer(10f)
        assertEquals(at(0f), stabilizer.process(at(0f)))
    }

    @Test
    fun `jitter inside rope is absorbed`() {
        val stabilizer = RopeStabilizer(10f)
        stabilizer.process(at(0f))
        assertNull(stabilizer.process(at(4f, 3f)))
        assertNull(stabilizer.process(at(-6f)))
    }

    @Test
    fun `brush trails by rope length`() {
        val stabilizer = RopeStabilizer(10f)
        stabilizer.process(at(0f))
        val result = stabilizer.process(at(30f, pressure = 0.9f))!!
        assertEquals(20f, result.position.x, 0.001f)
        assertEquals(0.9f, result.pressure.value)
    }

    @Test
    fun `off level is passthrough`() {
        val sample = at(3f)
        assertSame(sample, StabilizerLevel.OFF.create().process(sample))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rope must be positive`() {
        RopeStabilizer(0f)
    }

    @Test
    fun `levels grow`() {
        val lengths = StabilizerLevel.entries.map { it.ropeLength }
        assertEquals(lengths.sorted(), lengths)
    }
}

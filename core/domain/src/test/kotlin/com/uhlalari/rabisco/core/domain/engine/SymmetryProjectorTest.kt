package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.Orientation
import com.uhlalari.rabisco.core.domain.model.StylusSample
import org.junit.Assert.assertEquals
import org.junit.Test

class SymmetryProjectorTest {

    private val center = Vec2(100f, 100f)
    private val stroke = listOf(StylusSample(Vec2(120f, 90f), orientation = Orientation.of(0.5f)))

    @Test
    fun `off keeps only original`() {
        assertEquals(listOf(stroke), SymmetryProjector.project(stroke, SymmetryMode.OFF, center))
    }

    @Test
    fun `mirror reflects across vertical axis`() {
        val copies = SymmetryProjector.project(stroke, SymmetryMode.MIRROR, center)
        assertEquals(2, copies.size)
        assertEquals(Vec2(80f, 90f), copies[1].single().position)
        assertEquals(-0.5f, copies[1].single().orientation.radians)
    }

    @Test
    fun `quad covers four quadrants`() {
        val positions = SymmetryProjector.project(stroke, SymmetryMode.QUAD, center).map { it.single().position }
        assertEquals(setOf(Vec2(120f, 90f), Vec2(80f, 90f), Vec2(120f, 110f), Vec2(80f, 110f)), positions.toSet())
    }

    @Test
    fun `kaleidoscope makes eight copies around center`() {
        val copies = SymmetryProjector.project(stroke, SymmetryMode.KALEIDOSCOPE, center)
        assertEquals(8, copies.size)
        val radius = stroke.single().position.distanceTo(center)
        copies.forEach { assertEquals(radius, it.single().position.distanceTo(center), 0.001f) }
    }
}

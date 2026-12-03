package com.uhlalari.rabisco.core.domain.engine

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.StylusSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmudgerTest {

    private val red = InkColor(0xFFD93025.toInt())
    private val blue = InkColor(0xFF1A73E8.toInt())

    @Test
    fun `drags the color it finds into the next one`() {
        val smudger = Smudger(BrushSize.Default, colorAt = { if (it.x < 50f) red else blue })
        (0..100 step 5).forEach { smudger.add(StylusSample(Vec2(it.toFloat(), 0f))) }
        val strokes = smudger.strokes()
        assertTrue(strokes.size > 1)
        assertTrue(strokes.all { it.brush == BrushKind.SMUDGE })
        assertEquals(red, strokes.first().color)
        assertTrue(strokes.last().color.blue > red.blue)
        strokes.zipWithNext().forEach { (a, b) -> assertEquals(a.samples.last(), b.samples.first()) }
    }

    @Test
    fun `blank paper leaves nothing to smudge`() {
        val smudger = Smudger(BrushSize.Default, colorAt = { null })
        smudger.add(StylusSample(Vec2.Zero))
        assertTrue(smudger.strokes().isEmpty())
    }
}

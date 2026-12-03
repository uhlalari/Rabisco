package com.uhlalari.rabisco.core.domain.fill

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FloodFillTest {

    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()

    /** Folha 10x10 branca com uma linha preta vertical na coluna 5. */
    private fun splitPage() = PixelSnapshot(10, 10, IntArray(100) { if (it % 10 == 5) black else white })

    @Test
    fun `fill stops at the outline with a small bleed`() {
        val mask = FloodFill.fill(splitPage(), seedX = 1, seedY = 1)!!
        assertTrue(mask.contains(0, 0))
        assertTrue(mask.contains(4, 9))
        assertTrue(mask.contains(5, 3))
        assertFalse(mask.contains(6, 3))
        assertEquals(60, mask.area)
    }

    @Test
    fun `spans walk every row`() {
        val mask = FloodFill.fill(splitPage(), 8, 8)!!
        var rows = 0
        mask.forEachSpan { _, start, end ->
            rows++
            assertEquals(5, start)
            assertEquals(10, end)
        }
        assertEquals(10, rows)
        assertFalse(mask.isEmpty)
    }

    @Test
    fun `outside the page fills nothing`() {
        assertNull(FloodFill.fill(splitPage(), -1, 0))
        assertNull(FloodFill.fill(splitPage(), 0, 10))
        assertFalse(FloodFill.fill(splitPage(), 1, 1)!!.contains(0, -1))
    }

    @Test
    fun `snapshot reads colors inside bounds only`() {
        val page = splitPage()
        assertEquals(black, page.colorAt(5, 0)!!.argb)
        assertNull(page.colorAt(10, 0))
    }
}

package com.uhlalari.rabisco.core.domain.coloring

import com.uhlalari.rabisco.core.domain.model.InkColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LineArtTest {

    @Test
    fun `white disappears, black stays and gray is half`() {
        val lines = LineArt.extract(intArrayOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFF808080.toInt(), 0))
            .map { InkColor(it).alpha }
        assertEquals(0, lines[0])
        assertEquals(255, lines[1])
        assertTrue(lines[2] in 1..254)
        assertEquals(0, lines[3])
    }
}

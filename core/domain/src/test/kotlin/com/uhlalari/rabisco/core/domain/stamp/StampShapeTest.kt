package com.uhlalari.rabisco.core.domain.stamp

import com.uhlalari.rabisco.core.domain.geometry.HALF_PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StampShapeTest {

    @Test
    fun `every stamp is a closed outline inside its radius`() {
        StampShape.entries.forEach { shape ->
            val outline = shape.unitOutline()
            assertTrue("$shape", outline.size >= 3)
            assertTrue("$shape", outline.all { it.length() <= 1.2f })
        }
    }

    @Test
    fun `outline scales, rotates and moves`() {
        val center = Vec2(100f, 50f)
        val unit = StampShape.STAR.unitOutline().first()
        val placed = StampShape.STAR.outline(center, radius = 20f, rotation = HALF_PI_F).first()
        val expected = (unit * 20f).rotated(HALF_PI_F) + center
        assertEquals(expected.x, placed.x, 0.001f)
        assertEquals(expected.y, placed.y, 0.001f)
    }
}

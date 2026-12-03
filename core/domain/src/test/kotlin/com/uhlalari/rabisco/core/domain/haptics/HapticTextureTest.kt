package com.uhlalari.rabisco.core.domain.haptics

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.StylusSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticTextureTest {

    private fun walk(texture: HapticTexture, points: List<Pair<Vec2, Long>>) =
        points.map { (position, time) -> texture.onSample(StylusSample(position, timeMillis = time)) }

    private fun straight(step: Float, count: Int, interval: Long = 16L) =
        (0 until count).map { Vec2(it * step, 0f) to it * interval }

    @Test
    fun `pencil grains often and charcoal is rougher`() {
        val pencil = walk(HapticTexture(BrushKind.PENCIL), straight(6f, 20)).filterNotNull()
        val charcoal = walk(HapticTexture(BrushKind.CHARCOAL), straight(6f, 20)).filterNotNull()
        assertTrue(pencil.size > charcoal.size)
        assertTrue(pencil.all { it.primitive == HapticPrimitive.TICK })
        assertTrue(charcoal.all { it.primitive == HapticPrimitive.LOW_TICK })
        assertTrue(charcoal.first().scale > pencil.first().scale)
    }

    @Test
    fun `pulses respect a minimum interval`() {
        val pulses = walk(HapticTexture(BrushKind.PENCIL), straight(20f, 10, interval = 2L))
        assertTrue(pulses.count { it != null } < 4)
    }

    @Test
    fun `ruler scrape replaces the brush texture`() {
        val pulses = walk(HapticTexture(BrushKind.HIGHLIGHTER, alongRuler = true), straight(8f, 20)).filterNotNull()
        assertTrue(pulses.isNotEmpty())
        assertTrue(walk(HapticTexture(BrushKind.HIGHLIGHTER), straight(8f, 20)).all { it == null })
    }

    @Test
    fun `calligraphy clicks only on sharp turns`() {
        val texture = HapticTexture(BrushKind.CALLIGRAPHY)
        val smooth = walk(texture, straight(5f, 6))
        assertTrue(smooth.all { it == null })
        val turn = texture.onSample(StylusSample(Vec2(25f, 5f), timeMillis = 81L))
        assertNotNull(turn)
        assertEquals(HapticPrimitive.CLICK, turn!!.primitive)
        assertNull(HapticTexture(BrushKind.CALLIGRAPHY).onSample(StylusSample(Vec2.Zero)))
    }
}

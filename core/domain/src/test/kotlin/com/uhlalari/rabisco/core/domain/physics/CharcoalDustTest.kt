package com.uhlalari.rabisco.core.domain.physics

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Stroke
import com.uhlalari.rabisco.core.domain.model.Tilt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharcoalDustTest {

    private fun charcoal(tilt: Float = 0f) = Stroke(
        samples = (0..20).map { StylusSample(Vec2(it * 10f, 100f), Pressure.of(0.8f), Tilt.of(tilt)) },
        brush = BrushKind.CHARCOAL,
        color = InkColor.Black,
        size = BrushSize.of(8f),
    )

    @Test
    fun `charcoal leaves loose dust around the stroke`() {
        val dust = requireNotNull(CharcoalDust.generate(charcoal()))
        assertEquals(BrushKind.DUST, dust.brush)
        assertTrue(dust.samples.isNotEmpty())
        assertTrue(dust.samples.all { kotlin.math.abs(it.position.y - 100f) < 30f })
        assertTrue(dust.samples.all { it.pressure.value >= 0.25f })
    }

    @Test
    fun `dust is deterministic and grows with tilt`() {
        val upright = CharcoalDust.generate(charcoal())!!
        val again = CharcoalDust.generate(charcoal())!!
        val lying = CharcoalDust.generate(charcoal(tilt = 1.4f))!!
        assertEquals(upright.samples, again.samples)
        assertTrue(lying.samples.size > upright.samples.size)
    }

    @Test
    fun `other brushes leave no dust`() {
        val pen = Stroke(charcoal().samples, BrushKind.PENCIL, InkColor.Black, BrushSize.Default)
        assertNull(CharcoalDust.generate(pen))
    }

    @Test
    fun `scatter moves dust, smears it and clears faint grains`() {
        val dust = CharcoalDust.generate(charcoal())!!
        val once = CharcoalDust.scatter(listOf(dust), Vec2(0f, -1f), strength = 0.5f, seed = 1).single()
        assertTrue(once.samples.size > dust.samples.size)
        assertTrue(once.samples.map { it.position.y }.average() < dust.samples.map { it.position.y }.average())
        assertTrue(once.samples.first().tilt.radians > 0f)

        var strokes = listOf(dust)
        repeat(12) { strokes = CharcoalDust.scatter(strokes, Vec2(1f, 0f), 1f, seed = it) }
        assertTrue(strokes.isEmpty())
    }

    @Test
    fun `light shake is enough with the default threshold`() {
        assertNotNull(ShakeDetector().onAcceleration(Vec2(6f, 4f), 0f, 0))
    }

    @Test
    fun `strong shake leaves a lighter streak and weak breath does not`() {
        val dust = CharcoalDust.generate(charcoal())!!
        val strong = CharcoalDust.scatter(listOf(dust), Vec2(1f, 0f), 1f, seed = 3).single()
        val weak = CharcoalDust.scatter(listOf(dust), Vec2(1f, 0f), 0.2f, seed = 3).single()
        assertTrue(strong.samples.size > weak.samples.size)
        assertTrue(weak.samples.size <= dust.samples.size)
    }

    @Test
    fun `shake needs a strong peak and cools down`() {
        val detector = ShakeDetector(threshold = 9f, cooldownMillis = 500)
        assertNull(detector.onAcceleration(Vec2(2f, 2f), 1f, 0))
        assertNotNull(detector.onAcceleration(Vec2(15f, 0f), 0f, 100))
        assertNull(detector.onAcceleration(Vec2(15f, 0f), 0f, 300))
        assertNotNull(detector.onAcceleration(Vec2(15f, 0f), 0f, 700))
    }

    @Test
    fun `blow must be loud and sustained`() {
        val detector = BlowDetector(thresholdDb = -20f, minDurationMillis = 150, cooldownMillis = 400)
        assertNull(detector.onLevel(-5f, 0))
        assertNull(detector.onLevel(-40f, 50))
        assertNull(detector.onLevel(-8f, 100))
        assertNull(detector.onLevel(-8f, 200))
        val strength = detector.onLevel(-6f, 260)
        assertNotNull(strength)
        assertTrue(strength!! in 0.15f..1f)
        assertNull(detector.onLevel(Float.NaN, 300))
    }
}

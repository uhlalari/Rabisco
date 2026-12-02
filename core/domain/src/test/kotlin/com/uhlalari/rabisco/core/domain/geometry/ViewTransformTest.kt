package com.uhlalari.rabisco.core.domain.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewTransformTest {

    private fun assertNear(expected: Vec2, actual: Vec2) {
        assertEquals(expected.x, actual.x, 0.01f)
        assertEquals(expected.y, actual.y, 0.01f)
    }

    @Test
    fun `identity maps to itself`() {
        assertTrue(ViewTransform.Identity.isIdentity)
        assertEquals(Vec2(3f, 4f), ViewTransform.Identity.toDocument(Vec2(3f, 4f)))
    }

    @Test
    fun `round trip after zoom and rotation`() {
        val transform = ViewTransform().transformedBy(Vec2(15f, -8f), 2.5f, 0.7f, Vec2(200f, 300f))
        val point = Vec2(42f, 77f)
        assertNear(point, transform.toDocument(transform.toScreen(point)))
    }

    @Test
    fun `pivot stays under fingers`() {
        val pivot = Vec2(200f, 300f)
        val before = ViewTransform.Identity.toDocument(pivot)
        val transform = ViewTransform.Identity.transformedBy(Vec2.Zero, 3f, 1.2f, pivot)
        assertNear(pivot, transform.toScreen(before))
    }

    @Test
    fun `scale is clamped`() {
        assertEquals(ViewTransform.MAX_SCALE, ViewTransform().transformedBy(Vec2.Zero, 100f, 0f, Vec2.Zero).scale)
        assertEquals(ViewTransform.MIN_SCALE, ViewTransform().transformedBy(Vec2.Zero, 0.001f, 0f, Vec2.Zero).scale)
    }

    @Test
    fun `invalid gesture values are ignored`() {
        val transform = ViewTransform().transformedBy(Vec2(Float.NaN, 1f), Float.NaN, Float.POSITIVE_INFINITY, Vec2.Zero)
        assertEquals(ViewTransform.Identity, transform)
    }

    @Test
    fun `wrap angle stays within half turn`() {
        assertEquals(0f, wrapAngle(TWO_PI_F), 0.0001f)
        assertTrue(wrapAngle(3 * PI_F + 0.1f) in -PI_F..PI_F)
    }
}

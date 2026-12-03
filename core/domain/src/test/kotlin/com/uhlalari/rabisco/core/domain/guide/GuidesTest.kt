package com.uhlalari.rabisco.core.domain.guide

import com.uhlalari.rabisco.core.domain.geometry.HALF_PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class GuidesTest {

    private val ruler = Ruler(Vec2(0f, 100f), Vec2(200f, 100f), width = 40f)

    @Test
    fun `pen near an edge snaps to that side`() {
        assertEquals(RulerEdge.Right, ruler.edgeNear(Vec2(50f, 125f), snapDistance = 10f))
        assertEquals(RulerEdge.Left, ruler.edgeNear(Vec2(50f, 78f), snapDistance = 10f))
        assertNull(ruler.edgeNear(Vec2(50f, 200f), snapDistance = 10f))
    }

    @Test
    fun `projection slides along the edge`() {
        assertEquals(Vec2(73f, 120f), ruler.project(Vec2(73f, 131f), RulerEdge.Right))
        assertEquals(Vec2(-30f, 80f), ruler.project(Vec2(-30f, 70f), RulerEdge.Left))
    }

    @Test
    fun `ruler needs two separate fingers`() {
        assertNull(Ruler.between(Vec2.Zero, Vec2(0.5f, 0f), 40f))
        assertNull(Ruler.between(Vec2.Zero, Vec2(Float.NaN, 0f), 40f))
        assertNotNull(Ruler.between(Vec2.Zero, Vec2(10f, 10f), 40f))
    }

    @Test
    fun `compass locks the radius`() {
        val stroke = requireNotNull(Compass(Vec2(100f, 100f)).begin(Vec2(150f, 100f)))
        val point = stroke.constrain(Vec2(100f, 300f))
        assertEquals(Vec2(100f, 150f), point)
        assertEquals(50f, stroke.constrain(Vec2(100f, 100f)).distanceTo(Vec2(100f, 100f)), 0.01f)
        assertNull(Compass(Vec2.Zero).begin(Vec2(1f, 1f)))
    }

    /** Matriz de rotação de um aparelho em pé, girado [angle] em torno da normal da tela. */
    private fun uprightRotated(angle: Float): FloatArray {
        val c = cos(angle)
        val s = sin(angle)
        // Linhas: x do mundo, norte e vertical vistos pelo aparelho.
        return floatArrayOf(
            c, -s, 0f,
            0f, 0f, -1f,
            s, c, 0f,
        )
    }

    @Test
    fun `horizon follows device roll`() {
        val lock = requireNotNull(HorizonLock.start(uprightRotated(0f)))
        assertEquals(0f, lock.paperRotation(uprightRotated(0f))!!, 0.001f)
        assertEquals(0.3f, kotlin.math.abs(lock.paperRotation(uprightRotated(0.3f))!!), 0.001f)
    }

    @Test
    fun `flat device uses north and invalid input is ignored`() {
        val flat = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f)
        val lock = requireNotNull(HorizonLock.start(flat))
        val turned = floatArrayOf(cos(HALF_PI_F), -sin(HALF_PI_F), 0f, sin(HALF_PI_F), cos(HALF_PI_F), 0f, 0f, 0f, 1f)
        assertEquals(HALF_PI_F, kotlin.math.abs(lock.paperRotation(turned)!!), 0.001f)
        assertNull(HorizonLock.start(floatArrayOf(1f, 2f)))
        assertNull(lock.paperRotation(FloatArray(9) { Float.NaN }))
    }
}

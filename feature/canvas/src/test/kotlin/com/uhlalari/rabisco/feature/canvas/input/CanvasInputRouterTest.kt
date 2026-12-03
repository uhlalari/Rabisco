package com.uhlalari.rabisco.feature.canvas.input

import android.view.InputDevice
import android.view.MotionEvent
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CanvasInputRouterTest {

    private val emitted = mutableListOf<CanvasInput>()
    private val router = CanvasInputRouter(predictor = null, touchSlop = 8f) { emitted += it }

    private data class Pointer(
        val id: Int,
        val x: Float,
        val y: Float,
        val tool: Int = MotionEvent.TOOL_TYPE_STYLUS,
        val pressure: Float = 0.5f,
        val tilt: Float = 0f,
    )

    private fun event(action: Int, vararg pointers: Pointer, time: Long = 0L, buttons: Int = 0): MotionEvent {
        val properties = pointers.map {
            MotionEvent.PointerProperties().apply {
                id = it.id
                toolType = it.tool
            }
        }.toTypedArray()
        val coords = pointers.map {
            MotionEvent.PointerCoords().apply {
                x = it.x
                y = it.y
                pressure = it.pressure
                setAxisValue(MotionEvent.AXIS_TILT, it.tilt)
            }
        }.toTypedArray()
        return MotionEvent.obtain(
            0L, time, action, pointers.size, properties, coords,
            0, buttons, 1f, 1f, 0, 0, InputDevice.SOURCE_STYLUS, 0,
        )
    }

    private fun pointerAction(action: Int, index: Int) = action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)

    private val pen = Pointer(id = 0, x = 10f, y = 20f, pressure = 0.8f, tilt = 0.6f)
    private val finger = Pointer(id = 1, x = 100f, y = 100f, tool = MotionEvent.TOOL_TYPE_FINGER)
    private val finger2 = Pointer(id = 2, x = 200f, y = 100f, tool = MotionEvent.TOOL_TYPE_FINGER)

    @Test
    fun `pen stroke reads pressure and tilt`() {
        router.onTouchEvent(event(MotionEvent.ACTION_DOWN, pen))
        router.onTouchEvent(event(MotionEvent.ACTION_MOVE, pen.copy(x = 30f), time = 8))
        router.onTouchEvent(event(MotionEvent.ACTION_UP, pen.copy(x = 30f), time = 16))

        val down = emitted[0] as CanvasInput.StylusDown
        assertEquals(0.8f, down.samples.single().pressure.value, 0.001f)
        assertEquals(0.6f, down.samples.single().tilt.radians, 0.001f)
        assertEquals(30f, (emitted[1] as CanvasInput.StylusMove).samples.last().position.x)
        assertEquals(CanvasInput.StylusUp, emitted[2])
    }

    @Test
    fun `system cancel discards stroke`() {
        router.onTouchEvent(event(MotionEvent.ACTION_DOWN, pen))
        router.onTouchEvent(event(MotionEvent.ACTION_CANCEL, pen))
        assertEquals(CanvasInput.StylusCancel, emitted.last())
    }

    @Test
    fun `palm is ignored while pen hovers`() {
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_ENTER, pen))
        emitted.clear()
        router.onTouchEvent(event(MotionEvent.ACTION_DOWN, finger))
        router.onTouchEvent(event(MotionEvent.ACTION_UP, finger, time = 50))
        assertTrue(emitted.isEmpty())
    }

    @Test
    fun `fingers ignored while pen draws`() {
        router.onTouchEvent(event(MotionEvent.ACTION_DOWN, pen))
        router.onTouchEvent(event(pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1), pen, finger))
        assertEquals(1, emitted.size)
    }

    @Test
    fun `finger draws when stylus only is off`() {
        router.stylusOnly = false
        router.onTouchEvent(event(MotionEvent.ACTION_DOWN, finger))
        assertTrue(emitted.single() is CanvasInput.StylusDown)
    }

    @Test
    fun `two finger tap undoes`() {
        router.onTouchEvent(event(MotionEvent.ACTION_DOWN, finger))
        router.onTouchEvent(event(pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1), finger, finger2, time = 10))
        router.onTouchEvent(event(pointerAction(MotionEvent.ACTION_POINTER_UP, 1), finger, finger2, time = 80))
        router.onTouchEvent(event(MotionEvent.ACTION_UP, finger, time = 100))
        assertEquals(listOf(CanvasInput.TwoFingerTap), emitted)
    }

    @Test
    fun `pinch emits transform`() {
        router.onTouchEvent(event(MotionEvent.ACTION_DOWN, finger))
        router.onTouchEvent(event(pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1), finger, finger2))
        router.onTouchEvent(event(MotionEvent.ACTION_MOVE, finger.copy(x = 50f), finger2.copy(x = 250f), time = 20))
        router.onTouchEvent(event(pointerAction(MotionEvent.ACTION_POINTER_UP, 1), finger, finger2, time = 400))
        router.onTouchEvent(event(MotionEvent.ACTION_UP, finger, time = 410))

        val transform = emitted.first() as CanvasInput.Transform
        assertEquals(2f, transform.zoom, 0.01f)
        assertEquals(CanvasInput.TransformEnd, emitted.last())
    }

    @Test
    fun `quick side button click in air`() {
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_MOVE, pen, time = 0, buttons = MotionEvent.BUTTON_STYLUS_PRIMARY))
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_MOVE, pen, time = 120))
        val click = emitted.filterIsInstance<CanvasInput.SideButtonClick>().single()
        assertEquals(10f, click.position.x)
    }

    @Test
    fun `long side button hold is not a click`() {
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_MOVE, pen, time = 0, buttons = MotionEvent.BUTTON_STYLUS_PRIMARY))
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_MOVE, pen, time = 2_000))
        assertTrue(emitted.none { it is CanvasInput.SideButtonClick })
    }

    @Test
    fun `erasing with side button does not open menu`() {
        router.onTouchEvent(event(MotionEvent.ACTION_DOWN, pen, buttons = MotionEvent.BUTTON_STYLUS_PRIMARY))
        router.onTouchEvent(event(MotionEvent.ACTION_UP, pen, time = 50, buttons = MotionEvent.BUTTON_STYLUS_PRIMARY))
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_MOVE, pen, time = 60, buttons = MotionEvent.BUTTON_STYLUS_PRIMARY))
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_MOVE, pen, time = 100))

        assertTrue((emitted.first() as CanvasInput.StylusDown).sideButtonPressed)
        assertTrue(emitted.none { it is CanvasInput.SideButtonClick })
    }

    @Test
    fun `hover exit is forwarded`() {
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_EXIT, pen))
        assertEquals(CanvasInput.HoverExit, emitted.single())
    }

    @Test
    fun `two fingers under a hovering pen place the ruler`() {
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_ENTER, pen))
        router.onTouchEvent(event(MotionEvent.ACTION_DOWN, finger))
        router.onTouchEvent(event(pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1), finger, finger2))
        assertEquals(CanvasInput.RulerPlace(Vec2(100f, 100f), Vec2(200f, 100f)), emitted.last())

        router.onTouchEvent(event(pointerAction(MotionEvent.ACTION_POINTER_UP, 1), finger, finger2))
        assertEquals(CanvasInput.RulerLift, emitted.last())
    }

    @Test
    fun `pen keeps drawing while fingers hold the ruler`() {
        router.onTouchEvent(event(MotionEvent.ACTION_DOWN, pen))
        router.onTouchEvent(event(pointerAction(MotionEvent.ACTION_POINTER_DOWN, 1), pen, finger))
        router.onTouchEvent(event(pointerAction(MotionEvent.ACTION_POINTER_DOWN, 2), pen, finger, finger2))
        assertTrue(emitted.first() is CanvasInput.StylusDown)
        assertEquals(CanvasInput.RulerPlace(Vec2(100f, 100f), Vec2(200f, 100f)), emitted.last())
    }

    @Test
    fun `holding the side button in the air reports time and releases long`() {
        val button = MotionEvent.BUTTON_STYLUS_PRIMARY
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_ENTER, pen, time = 0, buttons = button))
        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_MOVE, pen, time = 400, buttons = button))
        assertEquals(400L, (emitted.last() as CanvasInput.Hover).sideButtonHeldMillis)

        router.onHoverEvent(event(MotionEvent.ACTION_HOVER_MOVE, pen, time = 2_000))
        assertTrue(emitted.any { it is CanvasInput.SideButtonLongRelease })
        assertTrue(emitted.none { it is CanvasInput.SideButtonClick })
    }
}

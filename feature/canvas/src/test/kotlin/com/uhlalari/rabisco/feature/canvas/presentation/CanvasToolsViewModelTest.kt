package com.uhlalari.rabisco.feature.canvas.presentation

import app.cash.turbine.test
import com.uhlalari.rabisco.core.domain.engine.BrushEngine
import com.uhlalari.rabisco.core.domain.export.ExportResult
import com.uhlalari.rabisco.core.domain.fill.PixelSnapshot
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Tilt
import com.uhlalari.rabisco.core.domain.recognition.ShapeRecognizer
import com.uhlalari.rabisco.core.domain.stamp.StampShape
import com.uhlalari.rabisco.feature.canvas.input.CanvasInput
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CanvasToolsViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val red = InkColor(0xFFD93025.toInt())
    private val paper = FakePaper()
    private lateinit var viewModel: CanvasViewModel

    private val state get() = viewModel.state.value

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = CanvasViewModel(
            engine = BrushEngine(),
            shapeRecognizer = ShapeRecognizer(),
            exporter = { _, _, _ -> ExportResult.Failure },
            paper = paper,
            computeDispatcher = dispatcher,
        )
        viewModel.onIntent(CanvasIntent.DocumentMeasured(1000, 2000))
        viewModel.onIntent(CanvasIntent.ToggleHapticTexture)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun pen(point: Vec2) = StylusSample(point, Pressure.of(0.5f))

    private fun send(input: CanvasInput) = viewModel.onIntent(CanvasIntent.Pointer(input))

    private fun draw(points: List<Vec2>) {
        send(CanvasInput.StylusDown(listOf(pen(points.first())), sideButtonPressed = false, eraserTip = false))
        send(CanvasInput.StylusMove(points.drop(1).map(::pen), emptyList()))
        send(CanvasInput.StylusUp)
    }

    private fun line(y: Float = 300f) = (0..10).map { Vec2(100f + it * 20f, y + if (it % 2 == 0) 4f else -4f) }

    @Test
    fun `pen near the ruler slides along its edge`() {
        send(CanvasInput.RulerPlace(Vec2(0f, 500f), Vec2(1000f, 500f)))
        assertNotNull(state.ruler)
        draw(line(y = 560f))
        assertTrue(state.strokes.single().samples.all { kotlin.math.abs(it.position.y - 548f) < 0.01f })

        send(CanvasInput.RulerLift)
        assertNull(state.ruler)
    }

    @Test
    fun `pen far from the ruler draws freely`() {
        send(CanvasInput.RulerPlace(Vec2(0f, 500f), Vec2(1000f, 500f)))
        draw(line(y = 900f))
        assertTrue(state.strokes.single().samples.any { it.position.y > 902f })
    }

    @Test
    fun `holding the side button in the air picks a color`() = runTest(dispatcher) {
        paper.color = red
        viewModel.events.test {
            send(CanvasInput.Hover(pen(Vec2(10f, 10f)), sideButtonPressed = true, eraserTip = false, sideButtonHeldMillis = 300))
            assertEquals(red, state.eyedropper?.color)
            assertNull(state.hover)

            send(CanvasInput.SideButtonLongRelease(Vec2(10f, 10f)))
            assertEquals(CanvasEvent.ColorPicked, awaitItem())
            assertEquals(red, state.tool.color)
            assertNull(state.eyedropper)
        }
    }

    @Test
    fun `short side button hold is still the eraser cursor`() {
        send(CanvasInput.Hover(pen(Vec2(10f, 10f)), sideButtonPressed = true, eraserTip = false, sideButtonHeldMillis = 100))
        assertNull(state.eyedropper)
        assertEquals(BrushKind.ERASER, state.hover?.brush)
    }

    @Test
    fun `tilted pen with side button smudges`() {
        paper.color = red
        val tilted = StylusSample(Vec2(100f, 100f), Pressure.of(0.5f), Tilt.of(1f))
        send(CanvasInput.StylusDown(listOf(tilted), sideButtonPressed = true, eraserTip = false))
        assertEquals(BrushKind.SMUDGE, state.activeStroke?.brush)
        send(CanvasInput.StylusMove(listOf(tilted.copy(position = Vec2(140f, 100f))), emptyList()))
        send(CanvasInput.StylusUp)
        assertTrue(state.strokes.isNotEmpty())
        assertTrue(state.strokes.all { it.brush == BrushKind.SMUDGE })
    }

    @Test
    fun `stamp is placed on touch and follows the pen orientation`() = runTest(dispatcher) {
        viewModel.onIntent(CanvasIntent.ChangeStamp(StampShape.HEART))
        assertEquals(BrushKind.STAMP, state.tool.brush)
        viewModel.events.test {
            draw(listOf(Vec2(400f, 400f), Vec2(450f, 400f)))
            assertTrue(awaitItem() is CanvasEvent.Haptic)
        }
        val stamp = state.strokes.single()
        assertEquals(BrushKind.STAMP, stamp.brush)
        assertTrue(stamp.samples.size > 3)
    }

    @Test
    fun `stamp hover shows its outline`() {
        viewModel.onIntent(CanvasIntent.ChangeStamp(StampShape.STAR))
        send(CanvasInput.Hover(pen(Vec2(200f, 200f)), sideButtonPressed = false, eraserTip = false))
        assertNotNull(state.hover?.stamp)
    }

    @Test
    fun `bucket fills the closed area`() = runTest(dispatcher) {
        paper.snapshot = PixelSnapshot(100, 100, IntArray(100 * 100) { InkColor.White.argb })
        viewModel.onIntent(CanvasIntent.SelectBrush(BrushKind.BUCKET))
        draw(listOf(Vec2(10f, 10f)))
        advanceUntilIdle()
        val fill = state.strokes.single()
        assertEquals(BrushKind.FILL, fill.brush)
        assertEquals(100 * 100, fill.region?.area)
    }

    @Test
    fun `bucket on unreadable paper does nothing`() = runTest(dispatcher) {
        viewModel.onIntent(CanvasIntent.SelectBrush(BrushKind.BUCKET))
        draw(listOf(Vec2(10f, 10f)))
        advanceUntilIdle()
        assertTrue(state.strokes.isEmpty())
    }

    @Test
    fun `charcoal dust scatters when blown and can be undone`() = runTest(dispatcher) {
        viewModel.onIntent(CanvasIntent.SelectBrush(BrushKind.CHARCOAL))
        draw(line())
        val before = state.strokes
        assertTrue(before.any { it.brush == BrushKind.DUST })
        assertTrue(state.hasDust)

        viewModel.events.test {
            assertEquals(CanvasEvent.BrushHint(BrushKind.CHARCOAL), awaitItem())
            viewModel.onIntent(CanvasIntent.Blow(1f))
            assertEquals(CanvasEvent.DustScattered, awaitItem())
        }
        assertTrue(state.strokes != before)

        viewModel.onIntent(CanvasIntent.Undo)
        assertEquals(before, state.strokes)
    }

    @Test
    fun `replay plays and the pen stops it`() = runTest(dispatcher) {
        draw(line())
        viewModel.onIntent(CanvasIntent.StartReplay)
        runCurrent()
        assertNotNull(state.replay)
        advanceTimeBy(100)
        assertTrue(state.replay!!.progress > 0f)

        send(CanvasInput.StylusDown(listOf(pen(Vec2.Zero)), sideButtonPressed = false, eraserTip = false))
        assertNull(state.replay)
        assertNull(state.activeStroke)
    }

    @Test
    fun `replay of an empty page warns`() = runTest(dispatcher) {
        viewModel.events.test {
            viewModel.onIntent(CanvasIntent.StartReplay)
            assertEquals(CanvasEvent.NothingToExport, awaitItem())
        }
        assertNull(state.replay)
    }

    @Test
    fun `compass keeps the stroke at a fixed radius`() {
        viewModel.onIntent(CanvasIntent.ChangePaperMode(PaperMode.COMPASS))
        val pin = requireNotNull(state.compassPin)
        draw(listOf(pin + Vec2(100f, 0f), pin + Vec2(0f, 300f), pin + Vec2(-50f, 0f)))
        state.strokes.single().samples.forEach { assertEquals(100f, it.position.distanceTo(pin), 0.1f) }

        viewModel.onIntent(CanvasIntent.ChangePaperMode(PaperMode.FREE))
        assertNull(state.compassPin)
    }

    @Test
    fun `tricky brushes explain themselves only once`() = runTest(dispatcher) {
        viewModel.events.test {
            viewModel.onIntent(CanvasIntent.SelectBrush(BrushKind.WATERCOLOR))
            assertEquals(CanvasEvent.BrushHint(BrushKind.WATERCOLOR), awaitItem())
            viewModel.onIntent(CanvasIntent.SelectBrush(BrushKind.PENCIL))
            viewModel.onIntent(CanvasIntent.SelectBrush(BrushKind.WATERCOLOR))
            expectNoEvents()
        }
    }

    private class FakePaper : PaperReader {
        var color: InkColor? = null
        var snapshot: PixelSnapshot? = null
        override fun colorAt(point: Vec2): InkColor? = color
        override fun snapshot(): PixelSnapshot? = snapshot
    }
}

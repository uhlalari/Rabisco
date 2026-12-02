package com.uhlalari.rabisco.feature.canvas.presentation

import app.cash.turbine.test
import com.uhlalari.rabisco.core.domain.engine.BrushEngine
import com.uhlalari.rabisco.core.domain.engine.StabilizerLevel
import com.uhlalari.rabisco.core.domain.engine.SymmetryMode
import com.uhlalari.rabisco.core.domain.export.DrawingExporter
import com.uhlalari.rabisco.core.domain.export.ExportResult
import com.uhlalari.rabisco.core.domain.geometry.TWO_PI_F
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Stroke
import com.uhlalari.rabisco.core.domain.recognition.ShapeRecognizer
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalCoroutinesApi::class)
class CanvasViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val exporter = FakeExporter()
    private lateinit var viewModel: CanvasViewModel

    private val state get() = viewModel.state.value

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        viewModel = CanvasViewModel(BrushEngine(), ShapeRecognizer(), exporter)
        viewModel.onIntent(CanvasIntent.DocumentMeasured(1000, 2000))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun pen(x: Float, y: Float, pressure: Float = 0.5f) = StylusSample(Vec2(x, y), Pressure.of(pressure))

    private fun send(input: CanvasInput) = viewModel.onIntent(CanvasIntent.Pointer(input))

    private fun down(point: Vec2, sideButton: Boolean = false, eraserTip: Boolean = false) =
        send(CanvasInput.StylusDown(listOf(pen(point.x, point.y)), sideButton, eraserTip))

    private fun move(points: List<Vec2>) = send(CanvasInput.StylusMove(points.map { pen(it.x, it.y) }, emptyList()))

    private fun draw(points: List<Vec2>, sideButton: Boolean = false) {
        down(points.first(), sideButton)
        move(points.drop(1))
        send(CanvasInput.StylusUp)
    }

    private fun line() = (0..10).map { Vec2(100f + it * 20f, 300f) }

    private fun circle() = (0..60).map {
        val t = TWO_PI_F * it / 60
        Vec2(500f + 150f * cos(t), 500f + 150f * sin(t))
    }

    @Test
    fun `drawing commits stroke with current tool`() {
        viewModel.onIntent(CanvasIntent.SelectBrush(BrushKind.CALLIGRAPHY))
        viewModel.onIntent(CanvasIntent.ChangeColor(InkColor(0xFFD93025.toInt())))
        viewModel.onIntent(CanvasIntent.ChangeSize(20f))

        draw(line())

        val stroke = state.strokes.single()
        assertEquals(BrushKind.CALLIGRAPHY, stroke.brush)
        assertEquals(InkColor(0xFFD93025.toInt()), stroke.color)
        assertEquals(20f, stroke.size.value)
        assertTrue(stroke.samples.size >= line().size)
        assertNull(state.activeStroke)
        assertTrue(state.canUndo)
    }

    @Test
    fun `side button and eraser tip erase`() {
        draw(line(), sideButton = true)
        down(Vec2.Zero, eraserTip = true)
        send(CanvasInput.StylusUp)

        assertEquals(listOf(BrushKind.ERASER, BrushKind.ERASER), state.strokes.map(Stroke::brush))
        assertEquals(BrushKind.PENCIL, state.tool.brush)
    }

    @Test
    fun `finger taps undo and redo`() {
        draw(line())
        send(CanvasInput.TwoFingerTap)
        assertTrue(state.strokes.isEmpty())
        assertTrue(state.canRedo)

        send(CanvasInput.ThreeFingerTap)
        assertEquals(1, state.strokes.size)

        viewModel.onIntent(CanvasIntent.Undo)
        viewModel.onIntent(CanvasIntent.Redo)
        assertEquals(1, state.strokes.size)
    }

    @Test
    fun `clear can be undone`() {
        draw(line())
        viewModel.onIntent(CanvasIntent.ClearCanvas)
        assertTrue(state.strokes.isEmpty())
        viewModel.onIntent(CanvasIntent.Undo)
        assertEquals(1, state.strokes.size)
    }

    @Test
    fun `cancel discards stroke`() {
        down(Vec2.Zero)
        move(line())
        send(CanvasInput.StylusCancel)
        assertNull(state.activeStroke)
        assertTrue(state.strokes.isEmpty())
    }

    @Test
    fun `zen mode hides chrome only while drawing`() {
        down(Vec2.Zero)
        assertTrue(state.isChromeHidden)
        send(CanvasInput.StylusUp)
        assertFalse(state.isChromeHidden)

        viewModel.onIntent(CanvasIntent.ToggleZenMode)
        down(Vec2.Zero)
        assertFalse(state.isChromeHidden)
    }

    @Test
    fun `symmetry commits mirrored strokes as one edit`() {
        viewModel.onIntent(CanvasIntent.ChangeSymmetry(SymmetryMode.QUAD))
        draw(line())
        assertEquals(4, state.strokes.size)
        viewModel.onIntent(CanvasIntent.Undo)
        assertTrue(state.strokes.isEmpty())
    }

    @Test
    fun `holding still snaps circle`() = runTest(dispatcher) {
        viewModel.events.test {
            down(circle().first())
            move(circle().drop(1))
            advanceTimeBy(600)
            runCurrent()

            assertTrue(state.activeStroke!!.snapped)
            assertEquals(CanvasEvent.ShapeSnapped, awaitItem())

            move(listOf(Vec2(900f, 900f)))
            send(CanvasInput.StylusUp)
            val snapped = state.strokes.single().samples
            assertTrue(snapped.none { it.position == Vec2(900f, 900f) })
        }
    }

    @Test
    fun `moving resets hold timer`() = runTest(dispatcher) {
        down(circle().first())
        move(circle().drop(1))
        advanceTimeBy(400)
        move(listOf(Vec2(800f, 800f)))
        advanceTimeBy(400)
        runCurrent()
        assertFalse(state.activeStroke!!.snapped)
    }

    @Test
    fun `scribble is not snapped`() = runTest(dispatcher) {
        down(Vec2(0f, 0f))
        move((1..40).map { Vec2(it * 15f, if (it % 2 == 0) 0f else 120f) })
        advanceTimeBy(1000)
        runCurrent()
        assertFalse(state.activeStroke!!.snapped)
    }

    @Test
    fun `stabilizer absorbs small jitter`() {
        viewModel.onIntent(CanvasIntent.ChangeStabilizer(StabilizerLevel.HIGH))
        down(Vec2(100f, 100f))
        move(listOf(Vec2(105f, 102f), Vec2(98f, 103f)))
        assertEquals(1, state.activeStroke!!.samples.size)
    }

    @Test
    fun `strokes are stored in document space`() {
        send(CanvasInput.Transform(pan = Vec2.Zero, zoom = 2f, rotation = 0f, pivot = Vec2.Zero))
        draw(listOf(Vec2(200f, 200f), Vec2(400f, 200f)))
        assertEquals(Vec2(100f, 100f), state.strokes.single().samples.first().position)

        viewModel.onIntent(CanvasIntent.ResetView)
        assertTrue(state.transform.isIdentity)
    }

    @Test
    fun `side button click opens radial and double click swaps brush`() {
        send(CanvasInput.SideButtonClick(Vec2(10f, 20f), timeMillis = 1_000))
        assertEquals(Vec2(10f, 20f), state.radialMenuAnchor)

        send(CanvasInput.SideButtonClick(Vec2(10f, 20f), timeMillis = 1_200))
        assertNull(state.radialMenuAnchor)
        assertEquals(BrushKind.TECHNICAL_PEN, state.tool.brush)
        assertEquals(BrushKind.PENCIL, state.tool.previousBrush)
    }

    @Test
    fun `selecting brush closes radial`() {
        send(CanvasInput.SideButtonClick(Vec2.Zero, timeMillis = 0))
        viewModel.onIntent(CanvasIntent.SelectBrush(BrushKind.HIGHLIGHTER))
        assertNull(state.radialMenuAnchor)
        assertEquals(BrushKind.HIGHLIGHTER, state.tool.brush)

        viewModel.onIntent(CanvasIntent.SelectBrush(BrushKind.HIGHLIGHTER))
        assertEquals(BrushKind.PENCIL, state.tool.previousBrush)

        send(CanvasInput.SideButtonClick(Vec2.Zero, timeMillis = 10_000))
        viewModel.onIntent(CanvasIntent.DismissRadialMenu)
        assertNull(state.radialMenuAnchor)
    }

    @Test
    fun `hover shows cursor and telemetry`() {
        send(CanvasInput.Hover(pen(50f, 60f, pressure = 0f), sideButtonPressed = true, eraserTip = false))
        val hover = requireNotNull(state.hover)
        assertEquals(BrushKind.ERASER, hover.brush)
        assertEquals(Vec2(50f, 60f), hover.position)
        assertNotNull(state.telemetry)

        send(CanvasInput.HoverExit)
        assertNull(state.hover)
        assertNull(state.telemetry)
    }

    @Test
    fun `settings toggles and size clamp`() {
        viewModel.onIntent(CanvasIntent.ToggleStylusOnly)
        viewModel.onIntent(CanvasIntent.ChangeSize(999f))
        assertFalse(state.tool.stylusOnly)
        assertEquals(BrushSize.MAX, state.tool.size.value)
    }

    @Test
    fun `document size is measured once`() {
        viewModel.onIntent(CanvasIntent.DocumentMeasured(10, 10))
        viewModel.onIntent(CanvasIntent.DocumentMeasured(0, 0))
        assertEquals(DocumentSize(1000, 2000), state.documentSize)
    }

    @Test
    fun `export success failure and empty`() = runTest(dispatcher) {
        viewModel.events.test {
            viewModel.onIntent(CanvasIntent.ExportDrawing)
            assertEquals(CanvasEvent.NothingToExport, awaitItem())

            draw(line())
            viewModel.onIntent(CanvasIntent.ExportDrawing)
            assertTrue(state.isExporting)
            advanceUntilIdle()
            assertEquals(CanvasEvent.ExportSucceeded("rabisco.png"), awaitItem())
            assertFalse(state.isExporting)
            assertEquals(1000 to 2000, exporter.lastSize)

            exporter.result = ExportResult.Failure
            viewModel.onIntent(CanvasIntent.ExportDrawing)
            advanceUntilIdle()
            assertEquals(CanvasEvent.ExportFailed, awaitItem())
        }
    }

    private class FakeExporter : DrawingExporter {
        var result: ExportResult = ExportResult.Success("rabisco.png")
        var lastSize: Pair<Int, Int>? = null

        override suspend fun export(strokes: List<Stroke>, width: Int, height: Int): ExportResult {
            lastSize = width to height
            return result
        }
    }
}

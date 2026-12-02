package com.uhlalari.rabisco.feature.canvas.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uhlalari.rabisco.core.domain.engine.BrushEngine
import com.uhlalari.rabisco.core.domain.engine.Stabilizer
import com.uhlalari.rabisco.core.domain.engine.StrokeSmoother
import com.uhlalari.rabisco.core.domain.engine.SymmetryProjector
import com.uhlalari.rabisco.core.domain.export.DrawingExporter
import com.uhlalari.rabisco.core.domain.export.ExportResult
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.ViewTransform
import com.uhlalari.rabisco.core.domain.geometry.toDegrees
import com.uhlalari.rabisco.core.domain.history.DrawingHistory
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.Orientation
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Stroke
import com.uhlalari.rabisco.core.domain.model.Tilt
import com.uhlalari.rabisco.core.domain.recognition.ShapeRecognizer
import com.uhlalari.rabisco.feature.canvas.input.CanvasInput
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Orquestra o fluxo unidirecional: [CanvasIntent] entra, [CanvasState] sai e efeitos de uma
 * vez só (háptico, mensagens) saem como [CanvasEvent]. Toda regra de pincel, histórico e
 * reconhecimento mora no domínio; aqui só se decide o que acontece com cada intenção.
 */
class CanvasViewModel(
    private val engine: BrushEngine,
    private val shapeRecognizer: ShapeRecognizer,
    private val exporter: DrawingExporter,
) : ViewModel() {

    private val _state = MutableStateFlow(CanvasState())
    val state: StateFlow<CanvasState> = _state.asStateFlow()

    private val _events = Channel<CanvasEvent>(Channel.BUFFERED)
    val events: Flow<CanvasEvent> = _events.receiveAsFlow()

    private var history = DrawingHistory()
    private var stabilizer: Stabilizer = Stabilizer.None
    private var holdJob: Job? = null
    private var holdAnchor: Vec2? = null
    private var lastSideClickAt: Long? = null

    fun onIntent(intent: CanvasIntent) {
        when (intent) {
            CanvasIntent.ClearCanvas -> commit(history.clear())
            CanvasIntent.DismissRadialMenu -> _state.update { it.copy(radialMenuAnchor = null) }
            CanvasIntent.ExportDrawing -> export()
            CanvasIntent.Redo -> commit(history.redo())
            CanvasIntent.ResetView -> _state.update { it.copy(transform = ViewTransform.Identity) }
            CanvasIntent.ToggleStylusOnly -> updateTool { it.copy(stylusOnly = !it.stylusOnly) }
            CanvasIntent.ToggleZenMode -> updateTool { it.copy(zenMode = !it.zenMode) }
            CanvasIntent.Undo -> commit(history.undo())
            is CanvasIntent.ChangeColor -> updateTool { it.copy(color = intent.color) }
            is CanvasIntent.ChangeSize -> updateTool { it.copy(size = BrushSize.of(intent.size)) }
            is CanvasIntent.ChangeStabilizer -> updateTool { it.copy(stabilizer = intent.level) }
            is CanvasIntent.ChangeSymmetry -> updateTool { it.copy(symmetry = intent.mode) }
            is CanvasIntent.DocumentMeasured -> onDocumentMeasured(intent)
            is CanvasIntent.Pointer -> onPointer(intent.input)
            is CanvasIntent.SelectBrush -> selectBrush(intent.brush)
        }
    }

    private fun onPointer(input: CanvasInput) {
        when (input) {
            CanvasInput.HoverExit -> _state.update { it.copy(hover = null, telemetry = null) }
            CanvasInput.StylusCancel -> cancelStroke()
            CanvasInput.StylusUp -> finishStroke()
            CanvasInput.ThreeFingerTap -> commit(history.redo())
            CanvasInput.TransformEnd -> Unit
            CanvasInput.TwoFingerTap -> commit(history.undo())
            is CanvasInput.Hover -> onHover(input)
            is CanvasInput.SideButtonClick -> onSideButtonClick(input)
            is CanvasInput.StylusDown -> startStroke(input)
            is CanvasInput.StylusMove -> extendStroke(input)
            is CanvasInput.Transform -> _state.update {
                it.copy(
                    transform = it.transform.transformedBy(input.pan, input.zoom, input.rotation, input.pivot),
                    hover = null,
                )
            }
        }
    }

    private fun startStroke(input: CanvasInput.StylusDown) {
        val current = _state.value
        val samples = input.samples.toDocument(current.transform)
        if (samples.isEmpty()) return
        val brush = if (input.sideButtonPressed || input.eraserTip) BrushKind.ERASER else current.tool.brush
        stabilizer = current.tool.stabilizer.create()
        holdAnchor = null
        trackHold(samples.last().position)
        _state.update {
            it.copy(
                activeStroke = ActiveStroke(
                    brush = brush,
                    color = it.tool.color,
                    predicted = emptyList(),
                    samples = samples.mapNotNull(stabilizer::process),
                    size = it.tool.size,
                ),
                hover = null,
                radialMenuAnchor = null,
                telemetry = input.samples.last().toTelemetry(),
            )
        }
    }

    private fun extendStroke(input: CanvasInput.StylusMove) {
        val current = _state.value
        val active = current.activeStroke ?: return
        if (active.snapped) return
        val samples = input.samples.toDocument(current.transform)
        if (samples.isEmpty()) return
        val room = (Stroke.MAX_SAMPLES - active.samples.size).coerceAtLeast(0)
        val accepted = samples.mapNotNull(stabilizer::process).take(room)
        trackHold(samples.last().position)
        _state.update {
            it.copy(
                activeStroke = active.copy(
                    samples = active.samples + accepted,
                    predicted = input.predicted.toDocument(current.transform),
                ),
                telemetry = input.samples.last().toTelemetry(),
            )
        }
    }

    private fun finishStroke() {
        cancelHold()
        val current = _state.value
        val active = current.activeStroke ?: return
        val finalSamples = if (active.snapped) active.samples else StrokeSmoother.densify(active.samples)
        if (finalSamples.isEmpty()) {
            _state.update { it.copy(activeStroke = null) }
            return
        }
        val center = current.documentSize?.center ?: Vec2.Zero
        val strokes = SymmetryProjector.project(finalSamples, current.tool.symmetry, center)
            .map { Stroke(it, active.brush, active.color, active.size) }
        history = history.add(strokes)
        _state.update { it.withHistory(history).copy(activeStroke = null, telemetry = null) }
    }

    private fun cancelStroke() {
        cancelHold()
        _state.update { it.copy(activeStroke = null, telemetry = null) }
    }

    private fun trackHold(position: Vec2) {
        val anchor = holdAnchor
        val slop = HOLD_SLOP_PX / _state.value.transform.scale
        if (anchor != null && anchor.distanceTo(position) <= slop) return
        holdAnchor = position
        holdJob?.cancel()
        holdJob = viewModelScope.launch {
            delay(HOLD_TO_SNAP_MS)
            snapActiveStroke()
        }
    }

    private fun cancelHold() {
        holdJob?.cancel()
        holdJob = null
        holdAnchor = null
    }

    private fun snapActiveStroke() {
        val active = _state.value.activeStroke ?: return
        if (active.snapped || active.brush == BrushKind.ERASER) return
        val shape = shapeRecognizer.recognize(active.samples.map { it.position }) ?: return
        val template = active.samples.averageSample()
        val outline = shape.outline(SNAP_SPACING_PX).map { template.copy(position = it) }
        _state.update {
            it.copy(activeStroke = active.copy(samples = outline, predicted = emptyList(), snapped = true))
        }
        _events.trySend(CanvasEvent.ShapeSnapped)
    }

    private fun onHover(input: CanvasInput.Hover) {
        val current = _state.value
        val brush = if (input.sideButtonPressed || input.eraserTip) BrushKind.ERASER else current.tool.brush
        val sample = input.sample.copy(
            position = current.transform.toDocument(input.sample.position),
            pressure = Pressure.Default,
        )
        _state.update {
            it.copy(
                hover = HoverCursor(brush, engine.footprint(brush, sample, it.tool.size), sample.position),
                telemetry = input.sample.toTelemetry(),
            )
        }
    }

    private fun onSideButtonClick(input: CanvasInput.SideButtonClick) {
        val previous = lastSideClickAt
        if (previous != null && input.timeMillis - previous <= DOUBLE_CLICK_MS) {
            lastSideClickAt = null
            val tool = _state.value.tool
            updateTool { it.copy(brush = tool.previousBrush, previousBrush = tool.brush) }
            _state.update { it.copy(radialMenuAnchor = null) }
        } else {
            lastSideClickAt = input.timeMillis
            _state.update { it.copy(radialMenuAnchor = input.position) }
        }
    }

    private fun selectBrush(brush: BrushKind) {
        updateTool { if (it.brush == brush) it else it.copy(brush = brush, previousBrush = it.brush) }
        _state.update { it.copy(radialMenuAnchor = null) }
    }

    private fun onDocumentMeasured(intent: CanvasIntent.DocumentMeasured) {
        if (intent.width <= 0 || intent.height <= 0) return
        _state.update {
            if (it.documentSize != null) it else it.copy(documentSize = DocumentSize(intent.width, intent.height))
        }
    }

    private fun export() {
        val current = _state.value
        if (current.isExporting) return
        val size = current.documentSize
        if (size == null || current.strokes.isEmpty()) {
            _events.trySend(CanvasEvent.NothingToExport)
            return
        }
        _state.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val event = when (val result = exporter.export(current.strokes, size.width, size.height)) {
                is ExportResult.Success -> CanvasEvent.ExportSucceeded(result.fileName)
                ExportResult.Failure -> CanvasEvent.ExportFailed
            }
            _state.update { it.copy(isExporting = false) }
            _events.send(event)
        }
    }

    private fun commit(updated: DrawingHistory) {
        if (updated === history) return
        history = updated
        _state.update { it.withHistory(updated).copy(radialMenuAnchor = null) }
    }

    private fun updateTool(transform: (ToolSettings) -> ToolSettings) =
        _state.update { it.copy(tool = transform(it.tool)) }

    private fun CanvasState.withHistory(history: DrawingHistory) =
        copy(strokes = history.strokes, canUndo = history.canUndo, canRedo = history.canRedo)

    private fun List<StylusSample>.toDocument(transform: ViewTransform): List<StylusSample> =
        if (transform.isIdentity) this else map { it.copy(position = transform.toDocument(it.position)) }

    private fun StylusSample.toTelemetry() = StylusTelemetry(
        orientationDegrees = orientation.radians.toDegrees(),
        pressure = pressure.value,
        tiltDegrees = tilt.radians.toDegrees(),
    )

    private fun List<StylusSample>.averageSample(): StylusSample = StylusSample(
        position = Vec2.Zero,
        pressure = Pressure.of(map { it.pressure.value }.average().toFloat()),
        tilt = Tilt.of(map { it.tilt.radians }.average().toFloat()),
        orientation = Orientation.of(last().orientation.radians),
        timeMillis = last().timeMillis,
    )

    private companion object {
        const val HOLD_TO_SNAP_MS = 550L
        const val HOLD_SLOP_PX = 10f
        const val SNAP_SPACING_PX = 3f
        const val DOUBLE_CLICK_MS = 350L
    }
}

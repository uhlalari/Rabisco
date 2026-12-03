package com.uhlalari.rabisco.feature.canvas.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.uhlalari.rabisco.core.domain.engine.BrushEngine
import com.uhlalari.rabisco.core.domain.engine.STAMP_RADIUS_FACTOR
import com.uhlalari.rabisco.core.domain.engine.Smudger
import com.uhlalari.rabisco.core.domain.engine.Stabilizer
import com.uhlalari.rabisco.core.domain.engine.StrokeSmoother
import com.uhlalari.rabisco.core.domain.engine.SymmetryProjector
import com.uhlalari.rabisco.core.domain.export.DrawingExporter
import com.uhlalari.rabisco.core.domain.export.ExportResult
import com.uhlalari.rabisco.core.domain.export.TimelapseExporter
import com.uhlalari.rabisco.core.domain.fill.FloodFill
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.ViewTransform
import com.uhlalari.rabisco.core.domain.geometry.toDegrees
import com.uhlalari.rabisco.core.domain.guide.Compass
import com.uhlalari.rabisco.core.domain.guide.CompassStroke
import com.uhlalari.rabisco.core.domain.guide.HorizonLock
import com.uhlalari.rabisco.core.domain.guide.Ruler
import com.uhlalari.rabisco.core.domain.guide.RulerEdge
import com.uhlalari.rabisco.core.domain.haptics.HapticPrimitive
import com.uhlalari.rabisco.core.domain.haptics.HapticPulse
import com.uhlalari.rabisco.core.domain.haptics.HapticTexture
import com.uhlalari.rabisco.core.domain.history.DrawingHistory
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.Orientation
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Stroke
import com.uhlalari.rabisco.core.domain.model.Tilt
import com.uhlalari.rabisco.core.domain.physics.CharcoalDust
import com.uhlalari.rabisco.core.domain.physics.ShakeDetector
import com.uhlalari.rabisco.core.domain.physics.WetPaint
import com.uhlalari.rabisco.core.domain.recognition.ShapeRecognizer
import com.uhlalari.rabisco.core.domain.replay.ReplayTimeline
import com.uhlalari.rabisco.feature.canvas.input.CanvasInput
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Orquestra o fluxo unidirecional: [CanvasIntent] entra, [CanvasState] sai e efeitos de uma
 * vez só (háptico, mensagens) saem como [CanvasEvent]. Toda regra de pincel, física,
 * histórico e reconhecimento mora no domínio; aqui só se decide o que acontece com cada intenção.
 *
 * @param paper leitura dos pixels do papel (conta-gotas, balde, esfuminho, aquarela).
 * @param clock relógio na mesma base de tempo das amostras da caneta (`uptimeMillis`).
 */
class CanvasViewModel(
    private val engine: BrushEngine,
    private val shapeRecognizer: ShapeRecognizer,
    private val exporter: DrawingExporter,
    private val timelapseExporter: TimelapseExporter = NoTimelapse,
    private val paper: PaperReader = PaperReader.Blank,
    private val coloringPages: ColoringPages = ColoringPages.None,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val clock: () -> Long = { System.nanoTime() / NANOS_PER_MILLI },
) : ViewModel() {

    private val _state = MutableStateFlow(CanvasState(coloringCatalog = coloringPages.catalog()))
    val state: StateFlow<CanvasState> = _state.asStateFlow()

    private val _events = Channel<CanvasEvent>(Channel.BUFFERED)
    val events: Flow<CanvasEvent> = _events.receiveAsFlow()

    private var history = DrawingHistory()
    private var stabilizer: Stabilizer = Stabilizer.None
    private var holdJob: Job? = null
    private var holdAnchor: Vec2? = null
    private var lastSideClickAt: Long? = null

    private var compassStroke: CompassStroke? = null
    private var rulerEdge: RulerEdge? = null
    private var smudger: Smudger? = null
    private var haptics: HapticTexture? = null
    private var ignoreUntilUp = false

    private var wet = WetPaint()
    private var pendingDried: List<Stroke> = emptyList()
    private var wetJob: Job? = null
    private var gravityScreen = Vec2.Zero

    private val shakeDetector = ShakeDetector()
    private var scatterSeed = 0
    private val hintsShown = mutableSetOf<BrushKind>()

    private var horizonLock: HorizonLock? = null
    private var horizonBase = ViewTransform.Identity

    private var replayJob: Job? = null

    fun onIntent(intent: CanvasIntent) {
        when (intent) {
            CanvasIntent.ClearCanvas -> {
                resetWet()
                commit(history.clear())
            }
            CanvasIntent.DismissRadialMenu -> _state.update { it.copy(radialMenuAnchor = null) }
            CanvasIntent.ExportDrawing -> export()
            CanvasIntent.ExportTimelapse -> exportTimelapse()
            CanvasIntent.Redo -> undoRedo(history.redo())
            CanvasIntent.ResetView -> resetView()
            CanvasIntent.StartReplay -> startReplay()
            CanvasIntent.StopReplay -> stopReplay()
            CanvasIntent.ToggleBlowToClean -> updateTool { it.copy(blowToClean = !it.blowToClean) }
            CanvasIntent.ToggleHapticTexture -> updateTool { it.copy(hapticTexture = !it.hapticTexture) }
            CanvasIntent.ToggleShakeToClean -> updateTool { it.copy(shakeToClean = !it.shakeToClean) }
            CanvasIntent.ToggleStylusOnly -> updateTool { it.copy(stylusOnly = !it.stylusOnly) }
            CanvasIntent.ToggleZenMode -> updateTool { it.copy(zenMode = !it.zenMode) }
            CanvasIntent.Undo -> undoRedo(history.undo())
            is CanvasIntent.Blow -> scatterDust(Vec2(0f, -1f).toDocumentDirection(), intent.strength)
            is CanvasIntent.ChangeColor -> updateTool { it.copy(color = intent.color) }
            is CanvasIntent.ChangePaperMode -> changePaperMode(intent.mode)
            is CanvasIntent.ChangeSize -> updateTool { it.copy(size = BrushSize.of(intent.size)) }
            is CanvasIntent.ChangeStabilizer -> updateTool { it.copy(stabilizer = intent.level) }
            is CanvasIntent.ChangeStamp -> updateTool { it.copy(stamp = intent.stamp, brush = BrushKind.STAMP) }
            is CanvasIntent.ChangeSymmetry -> updateTool { it.copy(symmetry = intent.mode) }
            is CanvasIntent.DeviceMotion -> onDeviceMotion(intent)
            is CanvasIntent.DeviceRotation -> onDeviceRotation(intent.matrix)
            is CanvasIntent.DocumentMeasured -> onDocumentMeasured(intent)
            is CanvasIntent.Gravity -> gravityScreen = intent.screen
            is CanvasIntent.Pointer -> onPointer(intent.input)
            is CanvasIntent.SelectBrush -> selectBrush(intent.brush)
            is CanvasIntent.SelectColoringPage -> selectColoringPage(intent.source)
        }
    }

    private fun onPointer(input: CanvasInput) {
        if (_state.value.replay != null) {
            if (input is CanvasInput.StylusDown) stopReplay()
            return
        }
        when (input) {
            CanvasInput.HoverExit -> _state.update { it.copy(hover = null, telemetry = null, eyedropper = null) }
            CanvasInput.RulerLift -> _state.update { it.copy(ruler = null) }
            CanvasInput.StylusCancel -> cancelStroke()
            CanvasInput.StylusUp -> finishStroke()
            CanvasInput.ThreeFingerTap -> undoRedo(history.redo())
            CanvasInput.TransformEnd -> Unit
            CanvasInput.TwoFingerTap -> undoRedo(history.undo())
            is CanvasInput.Hover -> onHover(input)
            is CanvasInput.RulerPlace -> placeRuler(input)
            is CanvasInput.SideButtonClick -> onSideButtonClick(input)
            is CanvasInput.SideButtonLongRelease -> pickColor(input.position)
            is CanvasInput.StylusDown -> startStroke(input)
            is CanvasInput.StylusMove -> extendStroke(input)
            is CanvasInput.Transform -> onTransform(input)
        }
    }

    // region Traço

    private fun startStroke(input: CanvasInput.StylusDown) {
        val current = _state.value
        val samples = input.samples.toDocument(current.transform)
        if (samples.isEmpty()) return
        val first = samples.first()
        val brush = when {
            input.eraserTip -> BrushKind.ERASER
            input.sideButtonPressed && first.tilt.normalized >= SMUDGE_TILT -> BrushKind.SMUDGE
            input.sideButtonPressed -> BrushKind.ERASER
            else -> current.tool.brush
        }
        ignoreUntilUp = false
        _state.update { it.copy(hover = null, eyedropper = null, radialMenuAnchor = null, telemetry = input.samples.last().toTelemetry()) }
        when (brush) {
            BrushKind.STAMP -> return placeStamp(first)
            BrushKind.BUCKET -> return fillAt(first)
            else -> Unit
        }

        stabilizer = current.tool.stabilizer.create()
        compassStroke = current.compassPin?.let { Compass(it).begin(first.position) }
        rulerEdge = current.ruler?.edgeNear(first.position, RULER_SNAP_PX / current.transform.scale)
        smudger = if (brush == BrushKind.SMUDGE) Smudger(current.tool.size, paper::colorAt) else null
        haptics = if (current.tool.hapticTexture) HapticTexture(brush, alongRuler = rulerEdge != null) else null
        holdAnchor = null
        trackHold(first.position)

        val accepted = process(samples)
        _state.update {
            it.copy(
                activeStroke = ActiveStroke(
                    brush = brush,
                    color = it.tool.color,
                    predicted = emptyList(),
                    samples = accepted,
                    size = it.tool.size,
                    segments = smudger?.strokes().orEmpty(),
                ),
            )
        }
    }

    private fun extendStroke(input: CanvasInput.StylusMove) {
        if (ignoreUntilUp) return
        val current = _state.value
        val active = current.activeStroke ?: return
        if (active.snapped) return
        val samples = input.samples.toDocument(current.transform)
        if (samples.isEmpty()) return
        val room = (Stroke.MAX_SAMPLES - active.samples.size).coerceAtLeast(0)
        val accepted = process(samples).take(room)
        trackHold(samples.last().position)
        _state.update {
            it.copy(
                activeStroke = active.copy(
                    samples = active.samples + accepted,
                    predicted = if (guided()) emptyList() else input.predicted.toDocument(current.transform),
                    segments = smudger?.strokes() ?: active.segments,
                ),
                telemetry = input.samples.last().toTelemetry(),
            )
        }
    }

    /** Guia (compasso, régua), estabilizador, esfuminho e textura tátil, nessa ordem. */
    private fun process(samples: List<StylusSample>): List<StylusSample> {
        val accepted = samples.map(::guide).mapNotNull(stabilizer::process)
        accepted.forEach { sample ->
            smudger?.add(sample)
            haptics?.onSample(sample)?.let { _events.trySend(CanvasEvent.Haptic(it)) }
        }
        return accepted
    }

    private fun guide(sample: StylusSample): StylusSample {
        var position = sample.position
        compassStroke?.let { position = it.constrain(position) }
        val ruler = _state.value.ruler
        val edge = rulerEdge
        if (ruler != null && edge != null) position = ruler.project(position, edge)
        return if (position == sample.position) sample else sample.copy(position = position)
    }

    private fun guided() = compassStroke != null || rulerEdge != null

    private fun finishStroke() {
        cancelHold()
        val wasIgnoring = ignoreUntilUp
        ignoreUntilUp = false
        val current = _state.value
        val active = current.activeStroke
        if (wasIgnoring || active == null) {
            clearStrokeTools()
            return
        }
        val strokes = when (active.brush) {
            BrushKind.SMUDGE -> smudger?.strokes().orEmpty()
            else -> buildStrokes(active, current)
        }
        clearStrokeTools()
        if (strokes.isEmpty()) {
            _state.update { it.copy(activeStroke = null, telemetry = null) }
            return
        }
        val dust = strokes.mapNotNull(CharcoalDust::generate)
        history = history.add(strokes + dust)
        if (active.brush == BrushKind.WATERCOLOR) {
            strokes.forEach { wet = wet.deposit(it.samples, it.color, it.size) }
            startWetLoop()
        }
        _state.update { it.withHistory(history).copy(activeStroke = null, telemetry = null, droplets = wet.droplets) }
    }

    private fun buildStrokes(active: ActiveStroke, current: CanvasState): List<Stroke> {
        val keepShape = active.snapped || guided()
        val finalSamples = if (keepShape) active.samples else StrokeSmoother.densify(active.samples)
        if (finalSamples.isEmpty()) return emptyList()
        val center = current.documentSize?.center ?: Vec2.Zero
        return SymmetryProjector.copies(finalSamples, current.tool.symmetry, center).map {
            Stroke(it.samples, active.brush, active.color, BrushSize.of(active.size.value * it.sizeScale))
        }
    }

    private fun cancelStroke() {
        cancelHold()
        clearStrokeTools()
        ignoreUntilUp = false
        _state.update { it.copy(activeStroke = null, telemetry = null) }
    }

    private fun clearStrokeTools() {
        compassStroke = null
        rulerEdge = null
        smudger = null
        haptics = null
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
        if (active.snapped || active.brush in NEVER_SNAP || guided()) return
        val shape = shapeRecognizer.recognize(active.samples.map { it.position }) ?: return
        val template = active.samples.averageSample()
        val outline = shape.outline(SNAP_SPACING_PX).map { template.copy(position = it) }
        _state.update {
            it.copy(activeStroke = active.copy(samples = outline, predicted = emptyList(), snapped = true))
        }
        _events.trySend(CanvasEvent.ShapeSnapped)
    }

    // endregion

    // region Carimbo e balde

    /** O carimbo gira com a orientação da S Pen e entra inteiro no toque, com simetria se houver. */
    private fun placeStamp(sample: StylusSample) {
        ignoreUntilUp = true
        val current = _state.value
        val outline = stampOutline(current, sample)
        val template = sample.copy(position = Vec2.Zero)
        val center = current.documentSize?.center ?: Vec2.Zero
        val strokes = SymmetryProjector.copies(outline.map { template.copy(position = it) }, current.tool.symmetry, center)
            .map { Stroke(it.samples, BrushKind.STAMP, current.tool.color, BrushSize.of(current.tool.size.value * it.sizeScale)) }
        commit(history.add(strokes))
        _events.trySend(CanvasEvent.Haptic(HapticPulse(HapticPrimitive.CLICK, STAMP_CLICK)))
    }

    private fun stampOutline(state: CanvasState, sample: StylusSample): List<Vec2> =
        state.tool.stamp.outline(sample.position, state.tool.size.value * STAMP_RADIUS_FACTOR, sample.orientation.radians)

    /** Balde: lê o papel (tinta e contorno do desenho de colorir) e pinta a área fechada. */
    private fun fillAt(sample: StylusSample) {
        ignoreUntilUp = true
        val snapshot = paper.snapshot() ?: return
        val color = _state.value.tool.color
        val size = _state.value.tool.size
        val x = sample.position.x.roundToInt()
        val y = sample.position.y.roundToInt()
        viewModelScope.launch {
            val region = withContext(computeDispatcher) { FloodFill.fill(snapshot, x, y) } ?: return@launch
            commit(history.add(listOf(Stroke(listOf(sample), BrushKind.FILL, color, size, region))))
        }
    }

    // endregion

    // region Botão lateral e hover

    private fun onHover(input: CanvasInput.Hover) {
        val current = _state.value
        val documentPosition = current.transform.toDocument(input.sample.position)
        if (input.sideButtonPressed && !input.eraserTip && input.sideButtonHeldMillis >= EYEDROPPER_DELAY_MS) {
            _state.update {
                it.copy(
                    eyedropper = Eyedropper(documentPosition, paper.colorAt(documentPosition)),
                    hover = null,
                    telemetry = input.sample.toTelemetry(),
                )
            }
            return
        }
        val brush = if (input.sideButtonPressed || input.eraserTip) BrushKind.ERASER else current.tool.brush
        val sample = input.sample.copy(position = documentPosition, pressure = Pressure.Default)
        val stamp = if (brush == BrushKind.STAMP) stampOutline(current, sample) else null
        _state.update {
            it.copy(
                eyedropper = null,
                hover = HoverCursor(brush, engine.footprint(brush, sample, it.tool.size), sample.position, stamp),
                telemetry = input.sample.toTelemetry(),
            )
        }
    }

    private fun pickColor(screenPosition: Vec2) {
        val current = _state.value
        val color = current.eyedropper?.color ?: paper.colorAt(current.transform.toDocument(screenPosition))
        _state.update { it.copy(eyedropper = null) }
        if (color == null) return
        updateTool { it.copy(color = color.opaque()) }
        _events.trySend(CanvasEvent.ColorPicked)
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
        if (brush in HINTED_BRUSHES && hintsShown.add(brush)) _events.trySend(CanvasEvent.BrushHint(brush))
    }

    // endregion

    // region Régua, compasso e horizonte

    private fun placeRuler(input: CanvasInput.RulerPlace) {
        val transform = _state.value.transform
        val ruler = Ruler.between(
            transform.toDocument(input.a),
            transform.toDocument(input.b),
            width = RULER_WIDTH_PX / transform.scale,
        )
        _state.update { it.copy(ruler = ruler) }
    }

    private fun changePaperMode(mode: PaperMode) {
        val current = _state.value
        horizonLock = null
        horizonBase = current.transform
        val pin = if (mode == PaperMode.COMPASS) {
            current.transform.toDocument(current.documentSize?.center ?: Vec2.Zero)
        } else {
            null
        }
        _state.update { it.copy(tool = it.tool.copy(paperMode = mode), compassPin = pin) }
    }

    private fun onDeviceRotation(matrix: FloatArray) {
        val current = _state.value
        if (current.tool.paperMode != PaperMode.HORIZON || current.activeStroke != null) return
        val lock = horizonLock ?: HorizonLock.start(matrix)?.also {
            horizonLock = it
            horizonBase = current.transform
        } ?: return
        val rotation = lock.paperRotation(matrix) ?: return
        val pivot = current.documentSize?.center ?: Vec2.Zero
        _state.update { it.copy(transform = horizonBase.transformedBy(Vec2.Zero, 1f, rotation, pivot)) }
    }

    private fun onTransform(input: CanvasInput.Transform) {
        horizonBase = horizonBase.transformedBy(input.pan, input.zoom, input.rotation, input.pivot)
        _state.update {
            it.copy(
                transform = it.transform.transformedBy(input.pan, input.zoom, input.rotation, input.pivot),
                hover = null,
            )
        }
    }

    private fun resetView() {
        horizonLock = null
        horizonBase = ViewTransform.Identity
        _state.update { it.copy(transform = ViewTransform.Identity) }
    }

    // endregion

    // region Física: aquarela e pó de carvão

    private fun startWetLoop() {
        if (wetJob?.isActive == true) return
        wetJob = viewModelScope.launch {
            while (wet.isWet) {
                delay(WET_TICK_MS)
                val step = wet.step(gravityScreen.toDocumentDirection(), WET_TICK_MS, clock(), paper::colorAt)
                wet = step.paint
                pendingDried = pendingDried + step.dried
                _state.update { it.copy(droplets = wet.droplets) }
            }
            if (pendingDried.isNotEmpty()) {
                val dried = pendingDried
                pendingDried = emptyList()
                commit(history.add(dried))
            }
        }
    }

    private fun resetWet() {
        wetJob?.cancel()
        wetJob = null
        wet = WetPaint()
        pendingDried = emptyList()
        _state.update { it.copy(droplets = emptyList()) }
    }

    private fun onDeviceMotion(intent: CanvasIntent.DeviceMotion) {
        if (!_state.value.needsMotion) return
        val shake = shakeDetector.onAcceleration(intent.acceleration, intent.z, intent.timeMillis) ?: return
        scatterDust(shake.direction.toDocumentDirection(), shake.strength)
    }

    /** Pó do carvão se espalha (sombreado) ou cai da folha; uma edição só, que dá para desfazer. */
    private fun scatterDust(direction: Vec2, strength: Float) {
        val current = _state.value
        if (current.activeStroke != null) return
        val dust = current.strokes.filter { it.brush == BrushKind.DUST }
        if (dust.isEmpty()) return
        val scattered = CharcoalDust.scatter(dust, direction, strength, seed = ++scatterSeed)
        commit(history.replace(dust, scattered))
        _events.trySend(CanvasEvent.DustScattered)
    }

    /** Vetor na tela para o espaço do documento: só a rotação da folha importa. */
    private fun Vec2.toDocumentDirection(): Vec2 = rotated(-_state.value.transform.rotation)

    // endregion

    // region Replay e exportação

    private fun startReplay() {
        val strokes = _state.value.strokes
        if (strokes.isEmpty()) {
            _events.trySend(CanvasEvent.NothingToExport)
            return
        }
        replayJob?.cancel()
        val timeline = ReplayTimeline(strokes, ReplayTimeline.speedToFit(strokes, REPLAY_TARGET_MS))
        replayJob = viewModelScope.launch {
            var elapsed = 0L
            while (elapsed <= timeline.totalMillis) {
                val progress = if (timeline.totalMillis == 0L) 1f else elapsed.toFloat() / timeline.totalMillis
                _state.update { it.copy(replay = ReplayState(timeline.frameAt(elapsed), progress.coerceAtMost(1f))) }
                delay(REPLAY_FRAME_MS)
                elapsed += REPLAY_FRAME_MS
            }
            _state.update { it.copy(replay = ReplayState(timeline.frameAt(timeline.totalMillis), 1f)) }
            delay(REPLAY_HOLD_MS)
            _state.update { it.copy(replay = null) }
        }
    }

    private fun stopReplay() {
        replayJob?.cancel()
        replayJob = null
        _state.update { it.copy(replay = null) }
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

    private fun exportTimelapse() {
        val current = _state.value
        if (current.videoProgress != null) return
        val size = current.documentSize
        if (size == null || current.strokes.isEmpty()) {
            _events.trySend(CanvasEvent.NothingToExport)
            return
        }
        _state.update { it.copy(videoProgress = 0f) }
        viewModelScope.launch {
            val result = timelapseExporter.export(current.strokes, size.width, size.height) { progress ->
                _state.update { it.copy(videoProgress = progress) }
            }
            _state.update { it.copy(videoProgress = null) }
            val uri = (result as? ExportResult.Success)?.uri
            _events.send(if (uri != null) CanvasEvent.VideoReady(uri) else CanvasEvent.VideoFailed)
        }
    }

    // endregion

    // region Colorir

    private fun selectColoringPage(source: ColoringSource?) {
        val size = _state.value.documentSize ?: return
        viewModelScope.launch {
            if (!coloringPages.load(source, size.width, size.height)) {
                _events.send(CanvasEvent.ColoringPageFailed)
                return@launch
            }
            if (source != _state.value.coloringPage) {
                resetWet()
                commit(history.clear())
            }
            _state.update { it.copy(coloringPage = source) }
        }
    }

    // endregion

    private fun onDocumentMeasured(intent: CanvasIntent.DocumentMeasured) {
        if (intent.width <= 0 || intent.height <= 0) return
        _state.update {
            if (it.documentSize != null) it else it.copy(documentSize = DocumentSize(intent.width, intent.height))
        }
    }

    /** Desfazer e refazer secam a tinta ainda molhada: o que escorria some junto. */
    private fun undoRedo(updated: DrawingHistory) {
        if (updated === history) return
        resetWet()
        commit(updated)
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
        val HINTED_BRUSHES = setOf(BrushKind.CHARCOAL, BrushKind.WATERCOLOR)
        const val HOLD_TO_SNAP_MS = 550L
        const val HOLD_SLOP_PX = 10f
        const val SNAP_SPACING_PX = 3f
        const val DOUBLE_CLICK_MS = 350L
        const val SMUDGE_TILT = 0.4f
        const val EYEDROPPER_DELAY_MS = 250L
        const val RULER_WIDTH_PX = 96f
        const val RULER_SNAP_PX = 36f
        const val WET_TICK_MS = 33L
        const val REPLAY_FRAME_MS = 16L
        const val REPLAY_TARGET_MS = 20_000L
        const val REPLAY_HOLD_MS = 800L
        const val STAMP_CLICK = 0.7f
        const val NANOS_PER_MILLI = 1_000_000L
        val NEVER_SNAP = setOf(BrushKind.ERASER, BrushKind.SMUDGE)
    }
}

private object NoTimelapse : TimelapseExporter {
    override suspend fun export(strokes: List<Stroke>, width: Int, height: Int, onProgress: (Float) -> Unit) =
        ExportResult.Failure
}

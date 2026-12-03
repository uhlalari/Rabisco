package com.uhlalari.rabisco.feature.canvas.presentation.composables

import android.view.ViewConfiguration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.core.domain.engine.SymmetryMode
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.ViewTransform
import com.uhlalari.rabisco.core.domain.geometry.toDegrees
import com.uhlalari.rabisco.core.domain.guide.Ruler
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.physics.Droplet
import com.uhlalari.rabisco.core.domain.physics.WetPaint
import com.uhlalari.rabisco.core.domain.model.Stroke as InkStroke
import com.uhlalari.rabisco.feature.canvas.R
import com.uhlalari.rabisco.feature.canvas.input.CanvasInputRouter
import com.uhlalari.rabisco.feature.canvas.input.MotionEventPredictorAdapter
import com.uhlalari.rabisco.feature.canvas.input.StylusInputView
import com.uhlalari.rabisco.feature.canvas.presentation.ActiveStroke
import com.uhlalari.rabisco.feature.canvas.presentation.CanvasIntent
import com.uhlalari.rabisco.feature.canvas.presentation.DocumentSize
import com.uhlalari.rabisco.feature.canvas.presentation.Eyedropper
import com.uhlalari.rabisco.feature.canvas.presentation.HoverCursor
import com.uhlalari.rabisco.feature.canvas.presentation.ReplayState
import com.uhlalari.rabisco.feature.canvas.render.DocumentCanvas
import com.uhlalari.rabisco.feature.canvas.render.InkRenderer
import com.uhlalari.rabisco.feature.canvas.render.toClosedPath
import com.uhlalari.rabisco.feature.canvas.render.toComposeColor
import com.uhlalari.rabisco.feature.canvas.render.toOffset

/** Tudo o que fica por cima do papel além da tinta: guias, cursores e a tinta ainda molhada. */
internal data class SurfaceOverlays(
    val droplets: List<Droplet> = emptyList(),
    val ruler: Ruler? = null,
    val compassPin: Vec2? = null,
    val eyedropper: Eyedropper? = null,
    val replay: ReplayState? = null,
)

@Composable
internal fun DrawingSurface(
    strokes: List<InkStroke>,
    activeStroke: ActiveStroke?,
    hover: HoverCursor?,
    transform: ViewTransform,
    documentSize: DocumentSize?,
    symmetry: SymmetryMode,
    stylusOnly: Boolean,
    overlays: SurfaceOverlays,
    renderer: InkRenderer,
    documentCanvas: DocumentCanvas,
    onIntent: (CanvasIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RabiscoTheme.colors
    val currentOnIntent by rememberUpdatedState(onIntent)
    val surfaceLabel = stringResource(R.string.canvas_surface_description)
    val lineArt = documentCanvas.lineArt

    Box(modifier = modifier.onSizeChanged { currentOnIntent(CanvasIntent.DocumentMeasured(it.width, it.height)) }) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(colors.desk)
            val document = documentSize ?: return@Canvas
            val replay = overlays.replay
            withTransform({
                translate(transform.translation.x, transform.translation.y)
                rotate(transform.rotation.toDegrees(), pivot = Offset.Zero)
                scale(transform.scale, transform.scale, pivot = Offset.Zero)
            }) {
                drawRect(colors.paper, size = Size(document.width.toFloat(), document.height.toFloat()))
                val ink = documentCanvas.rasterizer.render(replay?.frame?.completed ?: strokes, document.width, document.height)
                drawImage(ink)
                replay?.frame?.partial?.let { renderer.draw(this, it) }
                if (replay == null) {
                    drawDroplets(overlays.droplets, renderer)
                    activeStroke?.let { drawActive(it, renderer, colors.paper) }
                }
                lineArt?.let { drawImage(it) }
                if (replay == null) {
                    drawSymmetryGuides(symmetry, document, colors.guide, transform.scale)
                    overlays.compassPin?.let { drawCompassPin(it, colors.accent, transform.scale) }
                    overlays.ruler?.let { drawRuler(it, colors.accent, transform.scale, document) }
                    hover?.let { drawHoverCursor(it, transform.scale) }
                    overlays.eyedropper?.let { drawLoupe(it, ink, lineArt, colors.paper, document, transform.scale) }
                }
            }
            replay?.let { drawReplayProgress(it.progress, colors.accent) }
        }
        AndroidView(
            factory = { context ->
                StylusInputView(context, surfaceLabel).apply {
                    router = CanvasInputRouter(
                        predictor = MotionEventPredictorAdapter(this),
                        touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
                    ) { input -> currentOnIntent(CanvasIntent.Pointer(input)) }
                }
            },
            update = { view -> view.router?.stylusOnly = stylusOnly },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun DrawScope.drawActive(active: ActiveStroke, renderer: InkRenderer, paper: Color) {
    if (active.segments.isNotEmpty()) {
        active.segments.forEach { renderer.draw(this, it) }
    } else {
        renderer.draw(this, active.samples + active.predicted, active.brush, active.color, active.size, eraserPreview = paper)
    }
}

/** Tinta molhada: a poça brilha um pouco mais escura e o rastro que escorre vai junto. */
private fun DrawScope.drawDroplets(droplets: List<Droplet>, renderer: InkRenderer) {
    for (drop in droplets) {
        if (drop.trail.size >= 2) {
            renderer.draw(this, drop.trail, BrushKind.WATERCOLOR, drop.color, BrushSize.of(WetPaint.TRAIL_WIDTH), eraserPreview = null)
        }
        if (!drop.moved) continue
        // Conta molhada na ponta do rastro: miolo translúcido e borda um pouco mais forte.
        val ink = drop.color.toComposeColor()
        val center = drop.position.toOffset()
        drawCircle(ink.copy(alpha = 0.28f), radius = drop.radius * 0.8f, center = center, blendMode = BlendMode.Multiply)
        drawCircle(
            ink.copy(alpha = 0.35f),
            radius = drop.radius * 0.8f,
            center = center,
            style = Stroke(width = drop.radius * 0.25f),
            blendMode = BlendMode.Multiply,
        )
    }
}

private fun DrawScope.drawSymmetryGuides(mode: SymmetryMode, document: DocumentSize, color: Color, scale: Float) {
    if (mode == SymmetryMode.OFF) return
    val width = document.width.toFloat()
    val height = document.height.toFloat()
    val center = document.center.toOffset()
    val stroke = GUIDE_WIDTH / scale
    if (mode == SymmetryMode.SPIRAL) {
        drawCircle(color, radius = 6f / scale, center = center)
        drawCircle(color, radius = 18f / scale, center = center, style = Stroke(stroke))
        return
    }
    drawLine(color, Offset(center.x, 0f), Offset(center.x, height), stroke)
    if (mode == SymmetryMode.MIRROR) return
    drawLine(color, Offset(0f, center.y), Offset(width, center.y), stroke)
    if (mode == SymmetryMode.KALEIDOSCOPE) {
        val reach = maxOf(width, height)
        drawLine(color, center - Offset(reach, reach), center + Offset(reach, reach), stroke)
        drawLine(color, center - Offset(reach, -reach), center + Offset(reach, -reach), stroke)
    }
}

private fun DrawScope.drawCompassPin(pin: Vec2, color: Color, scale: Float) {
    val center = pin.toOffset()
    drawCircle(color, radius = 7f / scale, center = center)
    drawCircle(Color.White, radius = 3f / scale, center = center)
    drawCircle(color.copy(alpha = 0.4f), radius = 22f / scale, center = center, style = Stroke(1.5f / scale))
}

/** Régua translúcida com marcações a cada 10 px de tela e bordas magnéticas destacadas. */
private fun DrawScope.drawRuler(ruler: Ruler, color: Color, scale: Float, document: DocumentSize) {
    val reach = maxOf(document.width, document.height) * 2f
    val center = ruler.center.toOffset()
    val half = ruler.width / 2f
    rotate(ruler.angle.toDegrees(), pivot = center) {
        val topLeft = Offset(center.x - reach, center.y - half)
        drawRect(Color.White.copy(alpha = 0.55f), topLeft, Size(reach * 2f, ruler.width))
        drawLine(color, Offset(center.x - reach, center.y - half), Offset(center.x + reach, center.y - half), 2f / scale)
        drawLine(color, Offset(center.x - reach, center.y + half), Offset(center.x + reach, center.y + half), 2f / scale)
        val step = RULER_TICK_PX / scale
        val count = (reach / step).toInt().coerceAtMost(MAX_TICKS)
        for (i in -count..count) {
            val x = center.x + i * step
            val length = (if (i % 10 == 0) 0.4f else if (i % 5 == 0) 0.28f else 0.16f) * ruler.width
            drawLine(color.copy(alpha = 0.8f), Offset(x, center.y - half), Offset(x, center.y - half + length), 1f / scale)
            drawLine(color.copy(alpha = 0.8f), Offset(x, center.y + half), Offset(x, center.y + half - length), 1f / scale)
        }
    }
}

/** Cursor fantasma: mostra tamanho, alongamento pela inclinação e direção da caneta antes do toque. */
private fun DrawScope.drawHoverCursor(hover: HoverCursor, scale: Float) {
    hover.stamp?.let { outline ->
        val path = outline.toClosedPath()
        drawPath(path, Color.White, style = Stroke(width = 3f / scale))
        drawPath(path, Color.Black.copy(alpha = 0.7f), style = Stroke(width = 1.25f / scale))
        return
    }
    val center = hover.position.toOffset()
    val footprint = hover.footprint
    val minorAxis = footprint.width.coerceAtLeast(MIN_CURSOR / scale)
    val majorAxis = minorAxis * footprint.elongation
    rotate(degrees = footprint.angle.toDegrees(), pivot = center) {
        val topLeft = Offset(center.x - minorAxis / 2f, center.y - majorAxis / 2f)
        val ovalSize = Size(minorAxis, majorAxis)
        drawOval(Color.White, topLeft, ovalSize, style = Stroke(width = 3f / scale))
        drawOval(Color.Black.copy(alpha = 0.7f), topLeft, ovalSize, style = Stroke(width = 1.25f / scale))
    }
    drawCircle(Color.Black.copy(alpha = 0.7f), radius = 1.5f / scale, center = center)
}

/**
 * Lupa do conta-gotas: um círculo acima da ponta mostra o papel ampliado e um anel com a cor
 * exata que será capturada ao soltar o botão.
 */
private fun DrawScope.drawLoupe(
    eyedropper: Eyedropper,
    ink: ImageBitmap,
    lineArt: ImageBitmap?,
    paper: Color,
    document: DocumentSize,
    zoom: Float,
) {
    val target = eyedropper.position.toOffset()
    val radius = LOUPE_RADIUS / zoom
    val center = target - Offset(0f, LOUPE_OFFSET / zoom)
    val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(center, radius)) }
    clipPath(circle) {
        drawRect(paper, topLeft = center - Offset(radius, radius), size = Size(radius * 2f, radius * 2f))
        withTransform({
            translate(center.x, center.y)
            scale(LOUPE_ZOOM, LOUPE_ZOOM, pivot = Offset.Zero)
            translate(-target.x, -target.y)
        }) {
            drawRect(paper, size = Size(document.width.toFloat(), document.height.toFloat()))
            drawImage(ink)
            lineArt?.let { drawImage(it) }
        }
    }
    val picked = eyedropper.color?.toComposeColor() ?: Color.Transparent
    drawCircle(picked, radius = radius + 7f / zoom, center = center, style = Stroke(10f / zoom))
    drawCircle(Color.Black.copy(alpha = 0.6f), radius = radius + 12f / zoom, center = center, style = Stroke(1.5f / zoom))
    drawLine(Color.Black.copy(alpha = 0.6f), center - Offset(6f / zoom, 0f), center + Offset(6f / zoom, 0f), 1.5f / zoom)
    drawLine(Color.Black.copy(alpha = 0.6f), center - Offset(0f, 6f / zoom), center + Offset(0f, 6f / zoom), 1.5f / zoom)
}

private fun DrawScope.drawReplayProgress(progress: Float, color: Color) {
    val height = 6f
    drawRect(color.copy(alpha = 0.25f), topLeft = Offset(0f, size.height - height), size = Size(size.width, height))
    drawRect(color, topLeft = Offset(0f, size.height - height), size = Size(size.width * progress, height))
}

private const val GUIDE_WIDTH = 1.5f
private const val MIN_CURSOR = 6f
private const val RULER_TICK_PX = 10f
private const val MAX_TICKS = 600
private const val LOUPE_RADIUS = 56f
private const val LOUPE_OFFSET = 110f
private const val LOUPE_ZOOM = 3f

package com.uhlalari.rabisco.feature.canvas.presentation.composables

import android.view.ViewConfiguration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.core.domain.engine.SymmetryMode
import com.uhlalari.rabisco.core.domain.geometry.ViewTransform
import com.uhlalari.rabisco.core.domain.geometry.toDegrees
import com.uhlalari.rabisco.core.domain.model.Stroke as InkStroke
import com.uhlalari.rabisco.feature.canvas.R
import com.uhlalari.rabisco.feature.canvas.input.CanvasInputRouter
import com.uhlalari.rabisco.feature.canvas.input.MotionEventPredictorAdapter
import com.uhlalari.rabisco.feature.canvas.input.StylusInputView
import com.uhlalari.rabisco.feature.canvas.presentation.ActiveStroke
import com.uhlalari.rabisco.feature.canvas.presentation.CanvasIntent
import com.uhlalari.rabisco.feature.canvas.presentation.DocumentSize
import com.uhlalari.rabisco.feature.canvas.presentation.HoverCursor
import com.uhlalari.rabisco.feature.canvas.render.DocumentRasterizer
import com.uhlalari.rabisco.feature.canvas.render.InkRenderer
import com.uhlalari.rabisco.feature.canvas.render.toOffset

@Composable
internal fun DrawingSurface(
    strokes: List<InkStroke>,
    activeStroke: ActiveStroke?,
    hover: HoverCursor?,
    transform: ViewTransform,
    documentSize: DocumentSize?,
    symmetry: SymmetryMode,
    stylusOnly: Boolean,
    renderer: InkRenderer,
    onIntent: (CanvasIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RabiscoTheme.colors
    val rasterizer = remember(renderer) { DocumentRasterizer(renderer) }
    val currentOnIntent by rememberUpdatedState(onIntent)
    val surfaceLabel = stringResource(R.string.canvas_surface_description)

    Box(modifier = modifier.onSizeChanged { currentOnIntent(CanvasIntent.DocumentMeasured(it.width, it.height)) }) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(colors.desk)
            val document = documentSize ?: return@Canvas
            withTransform({
                translate(transform.translation.x, transform.translation.y)
                rotate(transform.rotation.toDegrees(), pivot = Offset.Zero)
                scale(transform.scale, transform.scale, pivot = Offset.Zero)
            }) {
                drawRect(colors.paper, size = Size(document.width.toFloat(), document.height.toFloat()))
                drawImage(rasterizer.render(strokes, document.width, document.height))
                activeStroke?.let {
                    renderer.draw(this, it.samples + it.predicted, it.brush, it.color, it.size, eraserPreview = colors.paper)
                }
                drawSymmetryGuides(symmetry, document, colors.guide, transform.scale)
                hover?.let { drawHoverCursor(it, transform.scale) }
            }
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

private fun DrawScope.drawSymmetryGuides(mode: SymmetryMode, document: DocumentSize, color: Color, scale: Float) {
    if (mode == SymmetryMode.OFF) return
    val width = document.width.toFloat()
    val height = document.height.toFloat()
    val center = document.center.toOffset()
    val stroke = GUIDE_WIDTH / scale
    drawLine(color, Offset(center.x, 0f), Offset(center.x, height), stroke)
    if (mode == SymmetryMode.MIRROR) return
    drawLine(color, Offset(0f, center.y), Offset(width, center.y), stroke)
    if (mode == SymmetryMode.KALEIDOSCOPE) {
        val reach = maxOf(width, height)
        drawLine(color, center - Offset(reach, reach), center + Offset(reach, reach), stroke)
        drawLine(color, center - Offset(reach, -reach), center + Offset(reach, -reach), stroke)
    }
}

/** Cursor fantasma: mostra tamanho, alongamento pela inclinação e direção da caneta antes do toque. */
private fun DrawScope.drawHoverCursor(hover: HoverCursor, scale: Float) {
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

private const val GUIDE_WIDTH = 1.5f
private const val MIN_CURSOR = 6f

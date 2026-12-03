package com.uhlalari.rabisco.feature.canvas.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.uhlalari.rabisco.core.domain.engine.BrushBlend
import com.uhlalari.rabisco.core.domain.engine.BrushEngine
import com.uhlalari.rabisco.core.domain.engine.BrushGeometry
import com.uhlalari.rabisco.core.domain.fill.RegionMask
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Stroke
import kotlin.math.max
import kotlin.math.min

/**
 * Desenha traços com largura e opacidade variáveis por segmento.
 *
 * Pincéis translúcidos são desenhados numa camada própria com `BlendMode.Src`: cada
 * segmento substitui o anterior em vez de somar alfa, então as juntas não viram "contas"
 * escuras. A camada é composta no papel uma vez só (com `Multiply` no marca-texto e na aquarela).
 */
class InkRenderer(private val engine: BrushEngine) {

    fun draw(scope: DrawScope, stroke: Stroke) =
        draw(scope, stroke.samples, stroke.brush, stroke.color, stroke.size, eraserPreview = null, region = stroke.region)

    /**
     * @param eraserPreview quando não nulo, a borracha é pintada com essa cor (a do papel) em
     * vez de abrir buraco na camada. Usado no traço ao vivo, que é desenhado sobre o papel.
     */
    fun draw(
        scope: DrawScope,
        samples: List<StylusSample>,
        brush: BrushKind,
        color: InkColor,
        size: BrushSize,
        eraserPreview: Color?,
        region: RegionMask? = null,
    ) {
        val dynamics = engine.dynamicsOf(brush)
        val ink = color.toComposeColor()
        when (dynamics.geometry) {
            BrushGeometry.REGION -> region?.let { scope.drawRegion(it, ink) }
            BrushGeometry.POLYGON -> scope.drawPolygon(samples, ink)
            BrushGeometry.PARTICLES -> scope.drawParticles(samples, brush, size, ink)
            BrushGeometry.SEGMENTS -> drawStroke(scope, samples, brush, ink, size, eraserPreview, dynamics.blend, dynamics.opaque)
        }
    }

    private fun drawStroke(
        scope: DrawScope,
        samples: List<StylusSample>,
        brush: BrushKind,
        ink: Color,
        size: BrushSize,
        eraserPreview: Color?,
        blend: BrushBlend,
        opaque: Boolean,
    ) {
        if (samples.isEmpty()) return
        when {
            blend == BrushBlend.ERASE && eraserPreview == null ->
                scope.drawSegments(samples, brush, size, Color.Black, BlendMode.Clear)

            blend == BrushBlend.ERASE ->
                scope.drawSegments(samples, brush, size, eraserPreview ?: Color.White, BlendMode.SrcOver)

            opaque -> scope.drawSegments(samples, brush, size, ink, BlendMode.SrcOver)

            else -> {
                val layerPaint = Paint().apply {
                    blendMode = if (blend == BrushBlend.MULTIPLY) BlendMode.Multiply else BlendMode.SrcOver
                }
                val canvas = scope.drawContext.canvas
                canvas.saveLayer(bounds(samples, size), layerPaint)
                scope.drawSegments(samples, brush, size, ink, BlendMode.Src)
                canvas.restore()
            }
        }
    }

    private fun DrawScope.drawSegments(
        samples: List<StylusSample>,
        brush: BrushKind,
        size: BrushSize,
        color: Color,
        blendMode: BlendMode,
    ) {
        if (samples.size == 1) {
            val only = samples.first()
            val style = engine.style(brush, only, only, size)
            drawCircle(
                color = color.copy(alpha = color.alpha * style.alpha),
                radius = style.width / 2f,
                center = only.position.toOffset(),
                blendMode = blendMode,
            )
            return
        }
        for (i in 1 until samples.size) {
            val from = samples[i - 1]
            val to = samples[i]
            val style = engine.style(brush, from, to, size)
            drawLine(
                color = color.copy(alpha = color.alpha * style.alpha),
                start = from.position.toOffset(),
                end = to.position.toOffset(),
                strokeWidth = style.width,
                cap = StrokeCap.Round,
                blendMode = blendMode,
            )
        }
    }

    private fun DrawScope.drawParticles(samples: List<StylusSample>, brush: BrushKind, size: BrushSize, color: Color) {
        for (particle in samples) {
            val style = engine.style(brush, particle, particle, size)
            drawCircle(color.copy(alpha = color.alpha * style.alpha), radius = style.width / 2f, center = particle.position.toOffset())
        }
    }

    private fun DrawScope.drawPolygon(samples: List<StylusSample>, color: Color) {
        if (samples.size < 3) return
        drawPath(samples.map { it.position }.toClosedPath(), color)
    }

    private fun DrawScope.drawRegion(region: RegionMask, color: Color) {
        region.forEachSpan { y, startX, endX ->
            drawRect(color, topLeft = Offset(startX.toFloat(), y.toFloat()), size = Size((endX - startX).toFloat(), 1f))
        }
    }

    private fun bounds(samples: List<StylusSample>, size: BrushSize): Rect {
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (sample in samples) {
            minX = min(minX, sample.position.x)
            minY = min(minY, sample.position.y)
            maxX = max(maxX, sample.position.x)
            maxY = max(maxY, sample.position.y)
        }
        val margin = size.value * MAX_WIDTH_FACTOR
        return Rect(minX - margin, minY - margin, maxX + margin, maxY + margin)
    }

    private companion object {
        const val MAX_WIDTH_FACTOR = 6f
    }
}

internal fun Vec2.toOffset() = Offset(x, y)

internal fun InkColor.toComposeColor() = Color(argb)

internal fun List<Vec2>.toClosedPath(): Path = Path().apply {
    forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
    close()
}

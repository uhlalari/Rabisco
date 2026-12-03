package com.uhlalari.rabisco.feature.canvas.render

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.uhlalari.rabisco.core.domain.model.Stroke

/**
 * Mantém o documento rasterizado num bitmap fora da tela. Traços novos são desenhados de
 * forma incremental; só desfazer e limpar redesenham tudo. Assim o custo por quadro não
 * cresce com o número de traços.
 */
class DocumentRasterizer(private val renderer: InkRenderer) {

    private val drawScope = CanvasDrawScope()
    private var bitmap: ImageBitmap? = null
    private var baked: List<Stroke> = emptyList()

    /** Último bitmap renderizado, para leitura de pixels (conta-gotas, balde, esfuminho). */
    val current: ImageBitmap? get() = bitmap

    fun render(strokes: List<Stroke>, width: Int, height: Int): ImageBitmap {
        val current = bitmap?.takeIf { it.width == width && it.height == height }
        val target = current ?: ImageBitmap(width, height).also {
            bitmap = it
            baked = emptyList()
        }
        val appendOnly = strokes.size >= baked.size && baked.indices.all { strokes[it] === baked[it] }
        val pending = if (appendOnly) strokes.subList(baked.size, strokes.size) else strokes
        if (!appendOnly || pending.isNotEmpty()) {
            paint(target, pending, clearFirst = !appendOnly)
            baked = strokes
        }
        return target
    }

    private fun paint(target: ImageBitmap, strokes: List<Stroke>, clearFirst: Boolean) {
        val size = Size(target.width.toFloat(), target.height.toFloat())
        drawScope.draw(Density(1f), LayoutDirection.Ltr, Canvas(target), size) {
            if (clearFirst) drawRect(Color.Transparent, blendMode = BlendMode.Clear)
            strokes.forEach { renderer.draw(this, it) }
        }
    }

    companion object {
        /** Gera um bitmap final, opaco: papel branco, tinta e, por cima, o contorno do desenho de colorir. */
        fun flatten(
            renderer: InkRenderer,
            strokes: List<Stroke>,
            width: Int,
            height: Int,
            paper: Color,
            lineArt: ImageBitmap? = null,
        ): ImageBitmap {
            val ink = DocumentRasterizer(renderer).render(strokes, width, height)
            val output = ImageBitmap(width, height)
            CanvasDrawScope().draw(
                Density(1f),
                LayoutDirection.Ltr,
                Canvas(output),
                Size(width.toFloat(), height.toFloat()),
            ) {
                drawRect(paper)
                drawImage(ink)
                lineArt?.let { drawImage(it) }
            }
            return output
        }
    }
}

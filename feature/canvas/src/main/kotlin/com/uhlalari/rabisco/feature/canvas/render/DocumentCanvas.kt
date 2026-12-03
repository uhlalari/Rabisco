package com.uhlalari.rabisco.feature.canvas.render

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import com.uhlalari.rabisco.core.domain.fill.PixelSnapshot
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.feature.canvas.presentation.PaperReader
import kotlin.math.roundToInt

/**
 * O papel inteiro: a tinta rasterizada e o contorno do desenho de colorir, se houver.
 *
 * É a única peça que conhece pixels. A ViewModel pergunta cores por [PaperReader] (conta-gotas,
 * balde, esfuminho, aquarela misturando) sem saber de bitmap.
 */
class DocumentCanvas(renderer: InkRenderer) : PaperReader {

    val rasterizer = DocumentRasterizer(renderer)

    /** Contorno do desenho de colorir, já no tamanho do documento e com fundo transparente. */
    var lineArt: ImageBitmap? by mutableStateOf(null)
        private set

    private var lineArtPixels: IntArray? = null

    fun setLineArt(bitmap: ImageBitmap?, pixels: IntArray?) {
        lineArt = bitmap
        lineArtPixels = pixels
    }

    override fun colorAt(point: Vec2): InkColor? {
        val ink = rasterizer.current ?: return null
        val x = point.x.roundToInt()
        val y = point.y.roundToInt()
        if (x !in 0 until ink.width || y !in 0 until ink.height) return null
        val pixel = IntArray(1)
        ink.readPixels(pixel, startX = x, startY = y, width = 1, height = 1)
        val line = lineArtPixels?.getOrNull(y * ink.width + x)
        return composite(pixel[0], line)
    }

    override fun snapshot(): PixelSnapshot? {
        val ink = rasterizer.current ?: return null
        val pixels = IntArray(ink.width * ink.height)
        ink.readPixels(pixels)
        val lines = lineArtPixels?.takeIf { it.size == pixels.size }
        for (i in pixels.indices) pixels[i] = composite(pixels[i], lines?.get(i)).argb
        return PixelSnapshot(ink.width, ink.height, pixels)
    }

    /** Tinta sobre papel branco e, por cima, o contorno. */
    private fun composite(ink: Int, line: Int?): InkColor {
        var color = InkColor.White.mix(InkColor(ink).opaque(), InkColor(ink).alpha / 255f)
        if (line != null) color = color.mix(InkColor(line).opaque(), InkColor(line).alpha / 255f)
        return color
    }
}

package com.uhlalari.rabisco.feature.canvas.coloring

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.util.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.uhlalari.rabisco.core.domain.coloring.LineArt
import com.uhlalari.rabisco.feature.canvas.presentation.ColoringPages
import com.uhlalari.rabisco.feature.canvas.presentation.ColoringSource
import com.uhlalari.rabisco.feature.canvas.render.DocumentCanvas
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.math.max
import kotlin.math.min

/**
 * Carrega desenhos de colorir: o da casinha (desenhado em código), as imagens embutidas em
 * `assets/coloring` e qualquer imagem escolhida da galeria pelo seletor de fotos do Android,
 * que não exige permissão de armazenamento.
 *
 * A imagem é encaixada no papel com margem, e o branco vira transparente ([LineArt]) para o
 * contorno ficar por cima da tinta.
 */
class ColoringPageLoader(
    private val context: Context,
    private val canvas: DocumentCanvas,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ColoringPages {

    override fun catalog(): List<ColoringSource> {
        val assets = try {
            context.assets.list(ASSET_FOLDER).orEmpty()
                .filter { name -> IMAGE_EXTENSIONS.any { name.endsWith(it, ignoreCase = true) } }
                .sorted()
                .map { ColoringSource.Asset("$ASSET_FOLDER/$it") }
        } catch (error: IOException) {
            emptyList()
        }
        return listOf(ColoringSource.HouseSunMountains) + assets
    }

    override suspend fun load(source: ColoringSource?, width: Int, height: Int): Boolean {
        if (source == null) {
            canvas.setLineArt(null, null)
            return true
        }
        if (width <= 0 || height <= 0) return false
        val page = withContext(dispatcher) { render(source, width, height) } ?: return false
        canvas.setLineArt(page.first, page.second)
        return true
    }

    /** Miniatura para a lista de escolha. */
    suspend fun thumbnail(source: ColoringSource, size: Int): ImageBitmap? = withContext(dispatcher) {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val drawn = drawInto(bitmap, source, margin = 0.04f)
        if (drawn) bitmap.asImageBitmap() else null
    }

    private fun render(source: ColoringSource, width: Int, height: Int): Pair<ImageBitmap, IntArray>? {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        if (!drawInto(bitmap, source, margin = MARGIN)) {
            bitmap.recycle()
            return null
        }
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val lines = LineArt.extract(pixels)
        bitmap.setPixels(lines, 0, width, 0, 0, width, height)
        return bitmap.asImageBitmap() to lines
    }

    private fun drawInto(target: Bitmap, source: ColoringSource, margin: Float): Boolean {
        val canvas = Canvas(target)
        canvas.drawColor(Color.WHITE)
        val inset = min(target.width, target.height) * margin
        val area = RectF(inset, inset, target.width - inset, target.height - inset)
        return when (source) {
            ColoringSource.HouseSunMountains -> {
                HouseSunMountainsPage.draw(canvas, area)
                true
            }

            is ColoringSource.Asset -> decode(ImageDecoder.createSource(context.assets, source.path), area)
                ?.let { drawFitted(canvas, it, area) } != null

            is ColoringSource.Picked -> decode(ImageDecoder.createSource(context.contentResolver, Uri.parse(source.uri)), area)
                ?.let { drawFitted(canvas, it, area) } != null
        }
    }

    /** Decodifica já reduzida ao tamanho da folha: imagem gigante da galeria não estoura a memória. */
    private fun decode(source: ImageDecoder.Source, area: RectF): Bitmap? = try {
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = min(area.width() / info.size.width, area.height() / info.size.height).coerceAtMost(1f)
            decoder.setTargetSize(
                max(1, (info.size.width * scale).toInt()),
                max(1, (info.size.height * scale).toInt()),
            )
        }
    } catch (error: IOException) {
        null
    } catch (error: SecurityException) {
        null
    } catch (error: IllegalArgumentException) {
        null
    }

    private fun drawFitted(canvas: Canvas, image: Bitmap, area: RectF) {
        val fitted = fit(Size(image.width, image.height), area)
        canvas.drawBitmap(image, null, fitted, Paint(Paint.FILTER_BITMAP_FLAG))
        image.recycle()
    }

    private fun fit(size: Size, area: RectF): RectF {
        val scale = min(area.width() / size.width, area.height() / size.height)
        val w = size.width * scale
        val h = size.height * scale
        return RectF(area.centerX() - w / 2f, area.centerY() - h / 2f, area.centerX() + w / 2f, area.centerY() + h / 2f)
    }

    private companion object {
        const val ASSET_FOLDER = "coloring"
        const val MARGIN = 0.03f
        val IMAGE_EXTENSIONS = listOf(".png", ".jpg", ".jpeg", ".webp")
    }
}

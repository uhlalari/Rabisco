package com.uhlalari.rabisco.feature.canvas.export

import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import com.uhlalari.rabisco.core.domain.export.DrawingExporter
import com.uhlalari.rabisco.core.domain.export.ExportResult
import com.uhlalari.rabisco.core.domain.model.Stroke
import com.uhlalari.rabisco.feature.canvas.render.DocumentRasterizer
import com.uhlalari.rabisco.feature.canvas.render.InkRenderer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Salva o desenho em `Pictures/Rabisco` pelo MediaStore.
 *
 * - Sem permissão de armazenamento: o app só escreve no arquivo que ele mesmo cria.
 * - `IS_PENDING` esconde o arquivo da galeria até ele estar completo; em qualquer falha o
 *   registro é apagado, sem deixar imagem corrompida.
 * - PNG gerado a partir do bitmap não carrega EXIF, localização nem dado do aparelho.
 */
class MediaStorePngExporter(
    private val resolver: ContentResolver,
    private val renderer: InkRenderer,
    private val lineArt: () -> ImageBitmap? = { null },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Date = ::Date,
) : DrawingExporter {

    override suspend fun export(strokes: List<Stroke>, width: Int, height: Int): ExportResult =
        withContext(ioDispatcher) {
            if (strokes.isEmpty() || width <= 0 || height <= 0) return@withContext ExportResult.Failure
            val fileName = "rabisco_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(now())}.png"
            val bitmap = DocumentRasterizer.flatten(renderer, strokes, width, height, Color.White, lineArt())
                .asAndroidBitmap()
            val pending = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Rabisco")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, pending) ?: return@withContext ExportResult.Failure.also {
                bitmap.recycle()
            }
            try {
                val written = resolver.openOutputStream(uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                if (written != true) throw IOException("Falha ao gravar o PNG")
                resolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
                ExportResult.Success(fileName)
            } catch (error: IOException) {
                resolver.delete(uri, null, null)
                ExportResult.Failure
            } catch (error: SecurityException) {
                resolver.delete(uri, null, null)
                ExportResult.Failure
            } finally {
                bitmap.recycle()
            }
        }
}

package com.uhlalari.rabisco.feature.canvas.export

import android.content.ContentResolver
import android.content.ContentValues
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.uhlalari.rabisco.core.domain.export.ExportResult
import com.uhlalari.rabisco.core.domain.export.TimelapseExporter
import com.uhlalari.rabisco.core.domain.model.Stroke
import com.uhlalari.rabisco.core.domain.replay.ReplayTimeline
import com.uhlalari.rabisco.feature.canvas.render.DocumentRasterizer
import com.uhlalari.rabisco.feature.canvas.render.InkRenderer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/**
 * Exporta o time-lapse em MP4 (H.264) com `MediaCodec` e `MediaMuxer`, só quando a pessoa
 * pede para compartilhar. Os quadros saem do mesmo [ReplayTimeline] do replay na tela: nada
 * foi gravado durante o desenho.
 *
 * Os quadros são convertidos para YUV à mão e entram no codificador com o tempo exato de
 * cada um, então o vídeo fica com ritmo certo, por mais lento que o aparelho renderize.
 */
class Mp4TimelapseExporter(
    private val resolver: ContentResolver,
    private val renderer: InkRenderer,
    private val lineArt: () -> ImageBitmap? = { null },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val now: () -> Date = ::Date,
) : TimelapseExporter {

    override suspend fun export(
        strokes: List<Stroke>,
        width: Int,
        height: Int,
        onProgress: (Float) -> Unit,
    ): ExportResult = withContext(ioDispatcher) {
        if (strokes.isEmpty() || width <= 0 || height <= 0) return@withContext ExportResult.Failure
        val fileName = "rabisco_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(now())}.mp4"
        val pending = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, MIME_MP4)
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Rabisco")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, pending) ?: return@withContext ExportResult.Failure
        try {
            val descriptor = resolver.openFileDescriptor(uri, "rw") ?: throw IOException("Sem descritor para o vídeo")
            descriptor.use { encode(strokes, width, height, MediaMuxer(it.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4), onProgress) }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }, null, null)
            ExportResult.Success(fileName, uri.toString())
        } catch (error: IOException) {
            resolver.delete(uri, null, null)
            ExportResult.Failure
        } catch (error: IllegalStateException) {
            resolver.delete(uri, null, null)
            ExportResult.Failure
        } catch (error: IllegalArgumentException) {
            resolver.delete(uri, null, null)
            ExportResult.Failure
        } catch (error: SecurityException) {
            resolver.delete(uri, null, null)
            ExportResult.Failure
        }
    }

    private suspend fun encode(
        strokes: List<Stroke>,
        width: Int,
        height: Int,
        muxer: MediaMuxer,
        onProgress: (Float) -> Unit,
    ) {
        val scale = min(1f, MAX_DIMENSION / maxOf(width, height).toFloat())
        val outWidth = align((width * scale).toInt())
        val outHeight = align((height * scale).toInt())
        val timeline = ReplayTimeline(strokes, ReplayTimeline.speedToFit(strokes, TARGET_MILLIS))
        val frameCount = (timeline.totalMillis * FPS / 1000).toInt() + HOLD_FRAMES

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, outWidth, outHeight).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
            setInteger(MediaFormat.KEY_BIT_RATE, outWidth * outHeight * BITS_PER_PIXEL)
            setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val ink = DocumentRasterizer(renderer)
        val frame = ImageBitmap(outWidth, outHeight)
        val argb = IntArray(outWidth * outHeight)
        val info = MediaCodec.BufferInfo()
        var track = -1
        var muxing = false
        val pages = lineArt()

        fun drain(endOfStream: Boolean) {
            while (true) {
                val index = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                when {
                    index == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) return
                    index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        track = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        muxing = true
                    }

                    index >= 0 -> {
                        val buffer = codec.getOutputBuffer(index)
                        val config = info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0
                        if (buffer != null && muxing && !config && info.size > 0) muxer.writeSampleData(track, buffer, info)
                        codec.releaseOutputBuffer(index, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                    }
                }
            }
        }

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            for (i in 0 until frameCount) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val replay = timeline.frameAt(i * 1000L / FPS)
                val baked = ink.render(replay.completed, width, height)
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(frame), Size(outWidth.toFloat(), outHeight.toFloat())) {
                    drawRect(Color.White)
                    scale(outWidth / width.toFloat(), outHeight / height.toFloat(), pivot = Offset.Zero) {
                        drawImage(baked)
                        replay.partial?.let { renderer.draw(this, it) }
                        pages?.let { drawImage(it) }
                    }
                }
                frame.readPixels(argb)
                var input = codec.dequeueInputBuffer(TIMEOUT_US)
                while (input < 0) {
                    drain(endOfStream = false)
                    input = codec.dequeueInputBuffer(TIMEOUT_US)
                }
                val image = codec.getInputImage(input) ?: throw IllegalStateException("Codificador sem imagem de entrada")
                writeYuv(image, argb, outWidth, outHeight)
                codec.queueInputBuffer(input, 0, outWidth * outHeight * 3 / 2, i * 1_000_000L / FPS, 0)
                drain(endOfStream = false)
                onProgress((i + 1f) / frameCount)
            }
            var last = codec.dequeueInputBuffer(TIMEOUT_US)
            while (last < 0) {
                drain(endOfStream = false)
                last = codec.dequeueInputBuffer(TIMEOUT_US)
            }
            codec.queueInputBuffer(last, 0, 0, frameCount * 1_000_000L / FPS, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            drain(endOfStream = true)
        } finally {
            codec.release()
            if (muxing) muxer.stop()
            muxer.release()
        }
    }

    /** ARGB para YUV 4:2:0 (BT.601), respeitando o passo de cada plano, sirva planar ou semiplanar. */
    private fun writeYuv(image: Image, argb: IntArray, width: Int, height: Int) {
        val (yPlane, uPlane, vPlane) = image.planes
        val yBuffer = yPlane.buffer
        val uBuffer = uPlane.buffer
        val vBuffer = vPlane.buffer
        for (y in 0 until height) {
            for (x in 0 until width) {
                val color = argb[y * width + x]
                val r = (color shr 16) and 0xFF
                val g = (color shr 8) and 0xFF
                val b = color and 0xFF
                yBuffer.put(y * yPlane.rowStride + x * yPlane.pixelStride, (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).toByte())
                if (y % 2 == 0 && x % 2 == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    uBuffer.put((y / 2) * uPlane.rowStride + (x / 2) * uPlane.pixelStride, u.toByte())
                    vBuffer.put((y / 2) * vPlane.rowStride + (x / 2) * vPlane.pixelStride, v.toByte())
                }
            }
        }
    }

    private fun align(value: Int): Int = (value / ALIGNMENT * ALIGNMENT).coerceAtLeast(ALIGNMENT)

    private companion object {
        const val MIME_MP4 = "video/mp4"
        const val MAX_DIMENSION = 1280f
        const val ALIGNMENT = 16
        const val FPS = 30
        const val BITS_PER_PIXEL = 4
        const val TARGET_MILLIS = 15_000L
        const val HOLD_FRAMES = FPS
        const val TIMEOUT_US = 10_000L
    }
}

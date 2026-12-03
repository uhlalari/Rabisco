package com.uhlalari.rabisco

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uhlalari.rabisco.core.domain.engine.BrushEngine
import com.uhlalari.rabisco.core.domain.export.DrawingExporter
import com.uhlalari.rabisco.core.domain.export.TimelapseExporter
import com.uhlalari.rabisco.core.domain.recognition.ShapeRecognizer
import com.uhlalari.rabisco.feature.canvas.coloring.ColoringPageLoader
import com.uhlalari.rabisco.feature.canvas.export.MediaStorePngExporter
import com.uhlalari.rabisco.feature.canvas.export.Mp4TimelapseExporter
import com.uhlalari.rabisco.feature.canvas.presentation.CanvasViewModel
import com.uhlalari.rabisco.feature.canvas.render.DocumentCanvas
import com.uhlalari.rabisco.feature.canvas.render.InkRenderer

/**
 * Raiz de composição: o único lugar que sabe como montar as peças.
 *
 * Injeção por construtor, sem framework e sem geração de código. Com meia dúzia de
 * dependências, um container explícito é verificado pelo compilador e não pesa no build.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val brushEngine = BrushEngine()

    val inkRenderer = InkRenderer(brushEngine)

    /** O papel: tinta rasterizada e contorno do desenho de colorir, lido pela ViewModel por pixels. */
    val documentCanvas = DocumentCanvas(inkRenderer)

    val coloringPages = ColoringPageLoader(appContext, documentCanvas)

    private val shapeRecognizer = ShapeRecognizer()

    private val exporter: DrawingExporter =
        MediaStorePngExporter(appContext.contentResolver, inkRenderer, lineArt = { documentCanvas.lineArt })

    private val timelapseExporter: TimelapseExporter =
        Mp4TimelapseExporter(appContext.contentResolver, inkRenderer, lineArt = { documentCanvas.lineArt })

    val canvasViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            CanvasViewModel(
                engine = brushEngine,
                shapeRecognizer = shapeRecognizer,
                exporter = exporter,
                timelapseExporter = timelapseExporter,
                paper = documentCanvas,
                coloringPages = coloringPages,
                clock = SystemClock::uptimeMillis,
            )
        }
    }
}

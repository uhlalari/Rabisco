package com.uhlalari.rabisco

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.uhlalari.rabisco.core.domain.engine.BrushEngine
import com.uhlalari.rabisco.core.domain.export.DrawingExporter
import com.uhlalari.rabisco.core.domain.recognition.ShapeRecognizer
import com.uhlalari.rabisco.feature.canvas.export.MediaStorePngExporter
import com.uhlalari.rabisco.feature.canvas.presentation.CanvasViewModel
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

    private val shapeRecognizer = ShapeRecognizer()

    private val exporter: DrawingExporter = MediaStorePngExporter(appContext.contentResolver, inkRenderer)

    val canvasViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer { CanvasViewModel(brushEngine, shapeRecognizer, exporter) }
    }
}

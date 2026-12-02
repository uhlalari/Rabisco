package com.uhlalari.rabisco.feature.canvas.presentation

sealed interface CanvasEvent {
    data object ExportFailed : CanvasEvent
    data object NothingToExport : CanvasEvent
    data object ShapeSnapped : CanvasEvent

    data class ExportSucceeded(val fileName: String) : CanvasEvent
}

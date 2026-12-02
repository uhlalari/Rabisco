package com.uhlalari.rabisco.feature.canvas.presentation

import com.uhlalari.rabisco.core.domain.engine.StabilizerLevel
import com.uhlalari.rabisco.core.domain.engine.SymmetryMode
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.feature.canvas.input.CanvasInput

sealed interface CanvasIntent {
    data object ClearCanvas : CanvasIntent
    data object DismissRadialMenu : CanvasIntent
    data object ExportDrawing : CanvasIntent
    data object Redo : CanvasIntent
    data object ResetView : CanvasIntent
    data object ToggleStylusOnly : CanvasIntent
    data object ToggleZenMode : CanvasIntent
    data object Undo : CanvasIntent

    data class ChangeColor(val color: InkColor) : CanvasIntent
    data class ChangeSize(val size: Float) : CanvasIntent
    data class ChangeStabilizer(val level: StabilizerLevel) : CanvasIntent
    data class ChangeSymmetry(val mode: SymmetryMode) : CanvasIntent
    data class DocumentMeasured(val width: Int, val height: Int) : CanvasIntent
    data class Pointer(val input: CanvasInput) : CanvasIntent
    data class SelectBrush(val brush: BrushKind) : CanvasIntent
}

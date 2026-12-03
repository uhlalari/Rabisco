package com.uhlalari.rabisco.feature.canvas.presentation

import com.uhlalari.rabisco.core.domain.engine.StabilizerLevel
import com.uhlalari.rabisco.core.domain.engine.SymmetryMode
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.core.domain.stamp.StampShape
import com.uhlalari.rabisco.feature.canvas.input.CanvasInput

sealed interface CanvasIntent {
    data object ClearCanvas : CanvasIntent
    data object DismissRadialMenu : CanvasIntent
    data object ExportDrawing : CanvasIntent
    data object ExportTimelapse : CanvasIntent
    data object Redo : CanvasIntent
    data object ResetView : CanvasIntent
    data object StartReplay : CanvasIntent
    data object StopReplay : CanvasIntent
    data object ToggleBlowToClean : CanvasIntent
    data object ToggleHapticTexture : CanvasIntent
    data object ToggleShakeToClean : CanvasIntent
    data object ToggleStylusOnly : CanvasIntent
    data object ToggleZenMode : CanvasIntent
    data object Undo : CanvasIntent

    /** Assopro detectado pelo microfone, de 0 a 1. */
    data class Blow(val strength: Float) : CanvasIntent
    data class ChangeColor(val color: InkColor) : CanvasIntent
    data class ChangePaperMode(val mode: PaperMode) : CanvasIntent
    data class ChangeSize(val size: Float) : CanvasIntent
    data class ChangeStabilizer(val level: StabilizerLevel) : CanvasIntent
    data class ChangeStamp(val stamp: StampShape) : CanvasIntent
    data class ChangeSymmetry(val mode: SymmetryMode) : CanvasIntent

    /** Aceleração sem gravidade, no plano da tela. */
    data class DeviceMotion(val acceleration: Vec2, val z: Float, val timeMillis: Long) : CanvasIntent

    /** Matriz de rotação do aparelho (3x3, aparelho → mundo). */
    class DeviceRotation(val matrix: FloatArray) : CanvasIntent
    data class DocumentMeasured(val width: Int, val height: Int) : CanvasIntent

    /** Gravidade no plano da tela, em m/s². */
    data class Gravity(val screen: Vec2) : CanvasIntent
    data class Pointer(val input: CanvasInput) : CanvasIntent
    data class SelectBrush(val brush: BrushKind) : CanvasIntent

    /** Escolhe um desenho de colorir; `null` volta para a folha em branco. */
    data class SelectColoringPage(val source: ColoringSource?) : CanvasIntent
}

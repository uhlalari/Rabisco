package com.uhlalari.rabisco.feature.canvas.input

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.StylusSample

/**
 * Entrada já interpretada, em coordenadas da tela. É a fronteira entre o hardware
 * (`MotionEvent`) e a apresentação: daqui para dentro ninguém conhece `MotionEvent`.
 */
sealed interface CanvasInput {
    data object HoverExit : CanvasInput
    data object StylusCancel : CanvasInput
    data object StylusUp : CanvasInput
    data object ThreeFingerTap : CanvasInput
    data object TransformEnd : CanvasInput
    data object TwoFingerTap : CanvasInput

    data class Hover(val sample: StylusSample, val sideButtonPressed: Boolean, val eraserTip: Boolean) : CanvasInput
    data class SideButtonClick(val position: Vec2, val timeMillis: Long) : CanvasInput
    data class StylusDown(val samples: List<StylusSample>, val sideButtonPressed: Boolean, val eraserTip: Boolean) :
        CanvasInput
    data class StylusMove(val samples: List<StylusSample>, val predicted: List<StylusSample>) : CanvasInput
    data class Transform(val pan: Vec2, val zoom: Float, val rotation: Float, val pivot: Vec2) : CanvasInput
}

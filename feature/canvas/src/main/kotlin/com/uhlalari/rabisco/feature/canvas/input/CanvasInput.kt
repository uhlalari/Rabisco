package com.uhlalari.rabisco.feature.canvas.input

import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.StylusSample

/**
 * Entrada já interpretada, em coordenadas da tela. É a fronteira entre o hardware
 * (`MotionEvent`) e a apresentação: daqui para dentro ninguém conhece `MotionEvent`.
 */
sealed interface CanvasInput {
    data object HoverExit : CanvasInput
    data object RulerLift : CanvasInput
    data object StylusCancel : CanvasInput
    data object StylusUp : CanvasInput
    data object ThreeFingerTap : CanvasInput
    data object TransformEnd : CanvasInput
    data object TwoFingerTap : CanvasInput

    /**
     * @param sideButtonHeldMillis há quanto tempo o botão lateral está apertado no ar (0 se solto).
     */
    data class Hover(
        val sample: StylusSample,
        val sideButtonPressed: Boolean,
        val eraserTip: Boolean,
        val sideButtonHeldMillis: Long = 0L,
    ) : CanvasInput

    /** Dois dedos apoiados: a régua fica entre eles. */
    data class RulerPlace(val a: Vec2, val b: Vec2) : CanvasInput
    data class SideButtonClick(val position: Vec2, val timeMillis: Long) : CanvasInput

    /** Botão lateral solto depois de segurado no ar: o conta-gotas captura a cor. */
    data class SideButtonLongRelease(val position: Vec2) : CanvasInput
    data class StylusDown(val samples: List<StylusSample>, val sideButtonPressed: Boolean, val eraserTip: Boolean) :
        CanvasInput
    data class StylusMove(val samples: List<StylusSample>, val predicted: List<StylusSample>) : CanvasInput
    data class Transform(val pan: Vec2, val zoom: Float, val rotation: Float, val pivot: Vec2) : CanvasInput
}

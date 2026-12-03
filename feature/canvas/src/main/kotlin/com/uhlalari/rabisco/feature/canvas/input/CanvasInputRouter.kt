package com.uhlalari.rabisco.feature.canvas.input

import android.view.MotionEvent
import com.uhlalari.rabisco.core.domain.geometry.Vec2

/**
 * Máquina de estados que transforma o fluxo bruto de `MotionEvent` em [CanvasInput].
 *
 * - Rejeição de palma: com a S Pen perto da tela (hover) ou desenhando, dedos são ignorados.
 *   Toques que o sistema marca como cancelados (`FLAG_CANCELED`) descartam o traço.
 * - Exceção intencional: dois dedos apoiados viram uma régua. Com a caneta perto ela aparece
 *   na hora; sem a caneta, os dedos precisam ficar parados um instante (senão é pinça).
 * - Modo só caneta: dedos nunca desenham, só fazem gestos. Fora dele, um dedo desenha.
 * - Botão lateral: clique rápido no ar abre o menu radial; segurar no ar e soltar captura a
 *   cor (conta-gotas); segurar enquanto desenha apaga ou esfuma.
 */
class CanvasInputRouter(
    private val predictor: StrokePredictor?,
    touchSlop: Float,
    private val emit: (CanvasInput) -> Unit,
) {
    var stylusOnly: Boolean = true

    private val fingers = FingerGestureTracker(touchSlop, emit)
    private var drawingPointerId = INVALID_POINTER
    private var drawingWithPen = false
    private var penHovering = false
    private var sideButtonDownAt = NOT_PRESSED
    private var suppressNextSideClick = false
    private var rulerActive = false

    fun onTouchEvent(event: MotionEvent): Boolean {
        if (drawingPointerId != INVALID_POINTER) {
            val withPen = drawingWithPen
            handleDrawing(event)
            if (withPen) trackRuler(event)
            return true
        }
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
            val index = event.actionIndex
            if (MotionEventReader.isPen(event, index)) {
                fingers.abort()
                beginDrawing(event, index, withPen = true)
                trackRuler(event)
                return true
            }
        }
        if (penHovering || rulerActive) {
            trackRuler(event)
            return true
        }
        if (!stylusOnly && action == MotionEvent.ACTION_DOWN) {
            beginDrawing(event, event.actionIndex, withPen = false)
            return true
        }
        fingers.onTouchEvent(event)
        if (fingers.isHoldingTwoFingers(event)) {
            fingers.abort()
            trackRuler(event)
        }
        return true
    }

    fun onHoverEvent(event: MotionEvent): Boolean {
        if (event.pointerCount == 0 || !MotionEventReader.isPen(event, 0)) return false
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_MOVE -> {
                penHovering = true
                val pressed = MotionEventReader.isSideButtonPressed(event)
                trackSideButton(event, pressed)
                MotionEventReader.current(event, 0, usePenAxes = true)?.let { sample ->
                    val held = if (pressed && sideButtonDownAt != NOT_PRESSED) event.eventTime - sideButtonDownAt else 0L
                    emit(CanvasInput.Hover(sample, pressed, MotionEventReader.isEraserTip(event, 0), held))
                }
            }

            MotionEvent.ACTION_HOVER_EXIT -> {
                penHovering = false
                sideButtonDownAt = NOT_PRESSED
                suppressNextSideClick = false
                emit(CanvasInput.HoverExit)
            }
        }
        return true
    }

    fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.pointerCount == 0 || !MotionEventReader.isPen(event, 0)) return false
        return when (event.actionMasked) {
            MotionEvent.ACTION_BUTTON_PRESS, MotionEvent.ACTION_BUTTON_RELEASE -> {
                trackSideButton(event, MotionEventReader.isSideButtonPressed(event))
                true
            }

            else -> false
        }
    }

    private fun trackSideButton(event: MotionEvent, pressed: Boolean) {
        val wasPressed = sideButtonDownAt != NOT_PRESSED
        when {
            pressed && !wasPressed -> sideButtonDownAt = event.eventTime
            !pressed && wasPressed -> {
                val quick = event.eventTime - sideButtonDownAt <= SIDE_CLICK_TIMEOUT_MS
                sideButtonDownAt = NOT_PRESSED
                when {
                    suppressNextSideClick -> suppressNextSideClick = false
                    quick -> emit(CanvasInput.SideButtonClick(Vec2(event.x, event.y), event.eventTime))
                    else -> emit(CanvasInput.SideButtonLongRelease(Vec2(event.x, event.y)))
                }
            }
        }
    }

    /**
     * Acompanha os dedos (nunca a caneta) que estão na tela. Exatamente dois formam a régua;
     * qualquer outra quantidade a recolhe.
     */
    private fun trackRuler(event: MotionEvent) {
        val leaving = when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> event.actionIndex
            else -> NO_INDEX
        }
        val canceled = event.actionMasked == MotionEvent.ACTION_CANCEL
        val points = if (canceled) {
            emptyList()
        } else {
            (0 until event.pointerCount)
                .filter { it != leaving && event.getPointerId(it) != drawingPointerId }
                .filter { event.getToolType(it) == MotionEvent.TOOL_TYPE_FINGER }
                .sortedBy(event::getPointerId)
                .map { Vec2(event.getX(it), event.getY(it)) }
                .filter { it.isFinite }
        }
        if (points.size == 2) {
            rulerActive = true
            emit(CanvasInput.RulerPlace(points[0], points[1]))
        } else if (rulerActive) {
            rulerActive = false
            emit(CanvasInput.RulerLift)
        }
    }

    private fun beginDrawing(event: MotionEvent, index: Int, withPen: Boolean) {
        val sample = MotionEventReader.current(event, index, usePenAxes = withPen) ?: return
        drawingPointerId = event.getPointerId(index)
        drawingWithPen = withPen
        val sideButton = withPen && MotionEventReader.isSideButtonPressed(event)
        if (sideButton) suppressNextSideClick = true
        predictor?.record(event)
        emit(
            CanvasInput.StylusDown(
                samples = listOf(sample),
                sideButtonPressed = sideButton,
                eraserTip = withPen && MotionEventReader.isEraserTip(event, index),
            ),
        )
    }

    private fun handleDrawing(event: MotionEvent) {
        val index = event.findPointerIndex(drawingPointerId)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (index >= 0) {
                predictor?.record(event)
                val samples = MotionEventReader.withHistory(event, index, drawingWithPen)
                if (samples.isNotEmpty()) emit(CanvasInput.StylusMove(samples, predictedSamples()))
            }

            MotionEvent.ACTION_POINTER_DOWN -> if (!drawingWithPen) {
                emit(CanvasInput.StylusCancel)
                resetDrawing()
                fingers.onTouchEvent(event)
            }

            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> if (event.actionIndex == index) {
                predictor?.record(event)
                emit(if (MotionEventReader.isCanceled(event)) CanvasInput.StylusCancel else CanvasInput.StylusUp)
                resetDrawing()
            }

            MotionEvent.ACTION_CANCEL -> {
                emit(CanvasInput.StylusCancel)
                resetDrawing()
            }
        }
    }

    private fun predictedSamples() = predictor?.predict()?.let { predicted ->
        try {
            val index = predicted.findPointerIndex(drawingPointerId).takeIf { it >= 0 } ?: 0
            if (index < predicted.pointerCount) {
                MotionEventReader.withHistory(predicted, index, drawingWithPen)
            } else {
                emptyList()
            }
        } finally {
            predicted.recycle()
        }
    }.orEmpty()

    private fun resetDrawing() {
        drawingPointerId = INVALID_POINTER
        drawingWithPen = false
    }

    private companion object {
        const val INVALID_POINTER = -1
        const val NO_INDEX = -1
        const val NOT_PRESSED = -1L
        const val SIDE_CLICK_TIMEOUT_MS = 400L
    }
}

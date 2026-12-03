package com.uhlalari.rabisco.feature.canvas.input

import android.view.MotionEvent
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.geometry.wrapAngle
import kotlin.math.abs

/**
 * Gestos dos dedos enquanto a S Pen desenha: toque com dois dedos desfaz, com três refaz,
 * pinça faz zoom e gira o papel, e arrastar move a folha.
 */
internal class FingerGestureTracker(
    private val touchSlop: Float,
    private val emit: (CanvasInput) -> Unit,
) {
    private var active = false
    private var transforming = false
    private var moved = false
    private var maxPointers = 0
    private var startTime = 0L
    private var startCentroid = Vec2.Zero
    private var startSpan = 0f
    private var lastCentroid = Vec2.Zero
    private var lastSpan = 0f
    private var lastAngle = 0f
    private var twoFingersSince = NOT_TWO_FINGERS

    /**
     * Dois dedos parados por [RULER_HOLD_MS]: em vez de pinça, o usuário está apoiando a régua.
     */
    fun isHoldingTwoFingers(event: MotionEvent): Boolean =
        active && !moved && event.pointerCount == 2 && twoFingersSince != NOT_TWO_FINGERS &&
            event.eventTime - twoFingersSince >= RULER_HOLD_MS

    fun onTouchEvent(event: MotionEvent) {
        twoFingersSince = when {
            event.actionMasked == MotionEvent.ACTION_POINTER_DOWN && event.pointerCount == 2 -> event.eventTime
            event.pointerCount != 2 || event.actionMasked == MotionEvent.ACTION_POINTER_UP -> NOT_TWO_FINGERS
            else -> twoFingersSince
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                active = true
                transforming = false
                moved = false
                maxPointers = 1
                startTime = event.eventTime
                resetReference(event, excludedIndex = NO_EXCLUSION)
                startCentroid = lastCentroid
                startSpan = lastSpan
            }

            MotionEvent.ACTION_POINTER_DOWN -> if (active) {
                maxPointers = maxOf(maxPointers, event.pointerCount)
                resetReference(event, excludedIndex = NO_EXCLUSION)
                startCentroid = lastCentroid
                startSpan = lastSpan
            }

            MotionEvent.ACTION_MOVE -> if (active) onMove(event)

            MotionEvent.ACTION_POINTER_UP -> if (active) resetReference(event, excludedIndex = event.actionIndex)

            MotionEvent.ACTION_UP -> if (active) finish(event)

            MotionEvent.ACTION_CANCEL -> abort()
        }
    }

    fun abort() {
        if (transforming) emit(CanvasInput.TransformEnd)
        active = false
        transforming = false
    }

    private fun onMove(event: MotionEvent) {
        val points = pointers(event, NO_EXCLUSION)
        val centroid = centroid(points)
        val span = span(points)
        if (!moved) {
            moved = centroid.distanceTo(startCentroid) > touchSlop || abs(span - startSpan) > touchSlop
            if (!moved) return
        }
        val zoom = if (points.size >= 2 && lastSpan > MIN_SPAN && span > MIN_SPAN) span / lastSpan else 1f
        val angle = angle(points)
        val rotation = if (points.size >= 2) wrapAngle(angle - lastAngle) else 0f
        emit(CanvasInput.Transform(pan = centroid - lastCentroid, zoom = zoom, rotation = rotation, pivot = centroid))
        transforming = true
        lastCentroid = centroid
        lastSpan = span
        lastAngle = angle
    }

    private fun finish(event: MotionEvent) {
        if (transforming) {
            emit(CanvasInput.TransformEnd)
        } else if (!moved && event.eventTime - startTime <= TAP_TIMEOUT_MS) {
            when (maxPointers) {
                2 -> emit(CanvasInput.TwoFingerTap)
                3 -> emit(CanvasInput.ThreeFingerTap)
            }
        }
        active = false
        transforming = false
    }

    private fun resetReference(event: MotionEvent, excludedIndex: Int) {
        val points = pointers(event, excludedIndex)
        if (points.isEmpty()) return
        lastCentroid = centroid(points)
        lastSpan = span(points)
        lastAngle = angle(points)
    }

    private fun pointers(event: MotionEvent, excludedIndex: Int): List<Vec2> =
        (0 until event.pointerCount)
            .filter { it != excludedIndex }
            .map { Vec2(event.getX(it), event.getY(it)) }
            .filter { it.isFinite }

    private fun centroid(points: List<Vec2>): Vec2 =
        if (points.isEmpty()) Vec2.Zero else points.reduce(Vec2::plus) / points.size.toFloat()

    private fun span(points: List<Vec2>): Float = if (points.size < 2) 0f else points[0].distanceTo(points[1])

    private fun angle(points: List<Vec2>): Float = if (points.size < 2) 0f else (points[1] - points[0]).angle()

    private companion object {
        const val NO_EXCLUSION = -1
        const val TAP_TIMEOUT_MS = 250L
        const val MIN_SPAN = 1f
        const val NOT_TWO_FINGERS = -1L
        const val RULER_HOLD_MS = 300L
    }
}

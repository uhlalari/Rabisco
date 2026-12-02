package com.uhlalari.rabisco.feature.canvas.input

import android.os.Build
import android.view.MotionEvent
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.Orientation
import com.uhlalari.rabisco.core.domain.model.Pressure
import com.uhlalari.rabisco.core.domain.model.StylusSample
import com.uhlalari.rabisco.core.domain.model.Tilt

/**
 * Leitura defensiva dos eixos da caneta. Coordenadas inválidas são descartadas e todos os
 * eixos passam pelos value objects do domínio, que saneiam `NaN` e valores fora da faixa.
 */
internal object MotionEventReader {

    fun isPen(event: MotionEvent, pointerIndex: Int): Boolean {
        val tool = event.getToolType(pointerIndex)
        return tool == MotionEvent.TOOL_TYPE_STYLUS || tool == MotionEvent.TOOL_TYPE_ERASER
    }

    fun isEraserTip(event: MotionEvent, pointerIndex: Int): Boolean =
        event.getToolType(pointerIndex) == MotionEvent.TOOL_TYPE_ERASER

    fun isSideButtonPressed(event: MotionEvent): Boolean =
        event.buttonState and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_SECONDARY) != 0

    /** Gesto cancelado pelo sistema, por exemplo quando ele reconhece a palma da mão. */
    fun isCanceled(event: MotionEvent): Boolean =
        event.actionMasked == MotionEvent.ACTION_CANCEL ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && event.flags and MotionEvent.FLAG_CANCELED != 0)

    fun current(event: MotionEvent, pointerIndex: Int, usePenAxes: Boolean): StylusSample? {
        val position = Vec2(event.getX(pointerIndex), event.getY(pointerIndex))
        if (!position.isFinite) return null
        return if (usePenAxes) {
            StylusSample(
                position = position,
                pressure = Pressure.of(event.getPressure(pointerIndex)),
                tilt = Tilt.of(event.getAxisValue(MotionEvent.AXIS_TILT, pointerIndex)),
                orientation = Orientation.of(event.getAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex)),
                timeMillis = event.eventTime,
            )
        } else {
            StylusSample(position = position, timeMillis = event.eventTime)
        }
    }

    /**
     * Todas as amostras agrupadas no evento: o painel do S25 Ultra entrega a caneta numa taxa
     * maior que a de quadros, e o histórico é o que mantém curvas rápidas redondas.
     */
    fun withHistory(event: MotionEvent, pointerIndex: Int, usePenAxes: Boolean): List<StylusSample> {
        val result = ArrayList<StylusSample>(event.historySize + 1)
        for (h in 0 until event.historySize) {
            val position = Vec2(event.getHistoricalX(pointerIndex, h), event.getHistoricalY(pointerIndex, h))
            if (!position.isFinite) continue
            result += if (usePenAxes) {
                StylusSample(
                    position = position,
                    pressure = Pressure.of(event.getHistoricalPressure(pointerIndex, h)),
                    tilt = Tilt.of(event.getHistoricalAxisValue(MotionEvent.AXIS_TILT, pointerIndex, h)),
                    orientation = Orientation.of(
                        event.getHistoricalAxisValue(MotionEvent.AXIS_ORIENTATION, pointerIndex, h),
                    ),
                    timeMillis = event.getHistoricalEventTime(h),
                )
            } else {
                StylusSample(position = position, timeMillis = event.getHistoricalEventTime(h))
            }
        }
        current(event, pointerIndex, usePenAxes)?.let(result::add)
        return result
    }
}

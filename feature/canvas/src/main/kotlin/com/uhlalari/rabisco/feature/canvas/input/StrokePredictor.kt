package com.uhlalari.rabisco.feature.canvas.input

import android.view.MotionEvent
import android.view.View
import androidx.input.motionprediction.MotionEventPredictor

/** Prevê para onde a caneta vai nos próximos milissegundos, escondendo a latência. */
interface StrokePredictor {
    fun record(event: MotionEvent)
    fun predict(): MotionEvent?
}

internal class MotionEventPredictorAdapter(view: View) : StrokePredictor {
    private val predictor = MotionEventPredictor.newInstance(view)

    override fun record(event: MotionEvent) = predictor.record(event)

    override fun predict(): MotionEvent? = predictor.predict()
}

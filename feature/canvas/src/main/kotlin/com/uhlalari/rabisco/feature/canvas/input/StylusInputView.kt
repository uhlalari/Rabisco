package com.uhlalari.rabisco.feature.canvas.input

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.View

/**
 * View transparente que recebe a caneta direto do sistema.
 *
 * Fica em View, e não num modificador do Compose, por três motivos: `requestUnbufferedDispatch`
 * entrega cada amostra da S Pen sem esperar o próximo quadro (menos latência), o
 * `MotionEventPredictor` exige uma View, e os eventos de hover chegam completos.
 * `filterTouchesWhenObscured` bloqueia tapjacking por sobreposição de outros apps.
 */
@SuppressLint("ViewConstructor")
internal class StylusInputView(context: Context, label: String) : View(context) {

    var router: CanvasInputRouter? = null

    init {
        filterTouchesWhenObscured = true
        contentDescription = label
        isHapticFeedbackEnabled = true
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val router = router ?: return false
        return when (event.actionMasked) {
            // Hospedada no Compose, a View pode receber o hover pelo mesmo caminho do toque.
            MotionEvent.ACTION_HOVER_ENTER,
            MotionEvent.ACTION_HOVER_MOVE,
            MotionEvent.ACTION_HOVER_EXIT,
            -> router.onHoverEvent(event)

            else -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) requestUnbufferedDispatch(event)
                router.onTouchEvent(event)
            }
        }
    }

    override fun onHoverEvent(event: MotionEvent): Boolean =
        router?.onHoverEvent(event) ?: super.onHoverEvent(event)

    override fun onGenericMotionEvent(event: MotionEvent): Boolean =
        router?.onGenericMotionEvent(event) == true || super.onGenericMotionEvent(event)
}

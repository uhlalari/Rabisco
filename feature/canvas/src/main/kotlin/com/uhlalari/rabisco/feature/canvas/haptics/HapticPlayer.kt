package com.uhlalari.rabisco.feature.canvas.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import com.uhlalari.rabisco.core.domain.haptics.HapticPrimitive
import com.uhlalari.rabisco.core.domain.haptics.HapticPulse

/**
 * Toca a textura tátil com `VibrationEffect.Composition` (Android 11+), que dá controle de
 * força a cada micro-pulso. Em aparelhos sem primitivas, cai para os efeitos prontos.
 */
class HapticPlayer(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager?)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator?
    }

    private val composition: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && vibrator?.areAllPrimitivesSupported(
            VibrationEffect.Composition.PRIMITIVE_TICK,
            VibrationEffect.Composition.PRIMITIVE_CLICK,
        ) == true

    fun play(pulse: HapticPulse) {
        val target = vibrator?.takeIf { it.hasVibrator() } ?: return
        val effect = if (composition && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            VibrationEffect.startComposition()
                .addPrimitive(pulse.primitive.toComposition(), pulse.scale.coerceIn(0f, 1f))
                .compose()
        } else {
            VibrationEffect.createPredefined(
                if (pulse.primitive == HapticPrimitive.CLICK) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK,
            )
        }
        target.vibrate(effect)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun HapticPrimitive.toComposition(): Int = when (this) {
        HapticPrimitive.TICK -> VibrationEffect.Composition.PRIMITIVE_TICK
        HapticPrimitive.LOW_TICK -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibrationEffect.Composition.PRIMITIVE_LOW_TICK
        } else {
            VibrationEffect.Composition.PRIMITIVE_TICK
        }
        HapticPrimitive.CLICK -> VibrationEffect.Composition.PRIMITIVE_CLICK
    }
}

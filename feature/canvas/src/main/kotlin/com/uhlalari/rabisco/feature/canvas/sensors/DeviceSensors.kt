package com.uhlalari.rabisco.feature.canvas.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import com.uhlalari.rabisco.core.domain.geometry.Vec2

/** Leituras já convertidas para o referencial da tela (x para a direita, y para baixo). */
sealed interface SensorReading {

    /** Para onde a gravidade puxa, no plano da tela, em m/s². Aparelho deitado: perto de zero. */
    data class Gravity(val screen: Vec2) : SensorReading

    /** Aceleração sem gravidade, para detectar sacudidas. */
    data class Motion(val screen: Vec2, val z: Float, val timeMillis: Long) : SensorReading

    /** Matriz de rotação 3x3 (aparelho → mundo), já ajustada à rotação da tela. */
    class Rotation(val matrix: FloatArray) : SensorReading
}

/**
 * Acelerômetro, gravidade e vetor de rotação do aparelho. Só fica registrado o que a tela
 * precisa no momento (tinta molhada, pó de carvão, trava de horizonte), para não gastar bateria.
 */
class DeviceSensors(private val context: Context) {

    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager?
    private var listener: SensorEventListener? = null
    private var linearFallback = false
    private val lowPass = FloatArray(3) { Float.NaN }

    fun start(gravity: Boolean, motion: Boolean, rotation: Boolean, onReading: (SensorReading) -> Unit) {
        stop()
        val sensorManager = manager ?: return
        val callback = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) = handle(event, onReading)

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        listener = callback
        if (gravity) {
            val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            sensor?.let { sensorManager.registerListener(callback, it, SensorManager.SENSOR_DELAY_GAME) }
        }
        if (motion) {
            // Sem acelerômetro linear, o bruto serve: a gravidade é tirada por um filtro passa-alta.
            linearFallback = false
            val linear = sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
            val sensor = linear ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.also {
                linearFallback = true
                lowPass.fill(Float.NaN)
            }
            sensor?.let { sensorManager.registerListener(callback, it, SensorManager.SENSOR_DELAY_GAME) }
        }
        if (rotation) {
            sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
                ?.let { sensorManager.registerListener(callback, it, SensorManager.SENSOR_DELAY_GAME) }
        }
    }

    fun stop() {
        listener?.let { manager?.unregisterListener(it) }
        listener = null
    }

    private fun handle(event: SensorEvent, onReading: (SensorReading) -> Unit) {
        val values = event.values
        when (event.sensor.type) {
            Sensor.TYPE_GRAVITY ->
                // O sensor mede a reação do apoio; a gravidade aponta para o lado oposto.
                onReading(SensorReading.Gravity(toScreen(-values[0], -values[1])))

            Sensor.TYPE_ACCELEROMETER -> {
                if (!linearFallback) {
                    onReading(SensorReading.Gravity(toScreen(-values[0], -values[1])))
                    return
                }
                for (axis in 0..2) {
                    lowPass[axis] = if (lowPass[axis].isNaN()) values[axis] else lowPass[axis] + LOW_PASS * (values[axis] - lowPass[axis])
                }
                val x = values[0] - lowPass[0]
                val y = values[1] - lowPass[1]
                onReading(SensorReading.Motion(toScreen(x, y), values[2] - lowPass[2], event.timestamp / 1_000_000))
            }

            Sensor.TYPE_LINEAR_ACCELERATION ->
                onReading(SensorReading.Motion(toScreen(values[0], values[1]), values[2], event.timestamp / 1_000_000))

            Sensor.TYPE_ROTATION_VECTOR -> onReading(SensorReading.Rotation(rotationMatrix(values)))
        }
    }

    /** Do referencial do aparelho (y para cima) para o da tela atual (y para baixo). */
    private fun toScreen(x: Float, y: Float): Vec2 {
        val (upX, upY) = when (displayRotation()) {
            Surface.ROTATION_90 -> -y to x
            Surface.ROTATION_180 -> -x to -y
            Surface.ROTATION_270 -> y to -x
            else -> x to y
        }
        return Vec2(upX, -upY)
    }

    private fun rotationMatrix(values: FloatArray): FloatArray {
        val raw = FloatArray(9)
        SensorManager.getRotationMatrixFromVector(raw, values)
        val (axisX, axisY) = when (displayRotation()) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> return raw
        }
        val remapped = FloatArray(9)
        SensorManager.remapCoordinateSystem(raw, axisX, axisY, remapped)
        return remapped
    }

    @Suppress("DEPRECATION")
    private fun displayRotation(): Int {
        val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display
        } else {
            (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager?)?.defaultDisplay
        }
        return display?.rotation ?: Surface.ROTATION_0
    }

    private companion object {
        const val LOW_PASS = 0.1f
    }
}

package com.uhlalari.rabisco.feature.canvas.sensors

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Lê só o volume do microfone para detectar um sopro. Cada bloco de áudio vira um número
 * (RMS em dBFS) e é descartado na hora: nada é gravado, guardado ou enviado (o app nem tem
 * permissão de rede).
 */
class MicrophoneLevel(private val context: Context) {

    @Volatile
    private var running = false
    private var thread: Thread? = null
    private val main = Handler(Looper.getMainLooper())

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start(onLevel: (rmsDb: Float, timeMillis: Long) -> Unit) {
        if (running || !hasPermission()) return
        val bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (bufferSize <= 0) return
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize * 2,
            )
        } catch (error: SecurityException) {
            return
        } catch (error: IllegalArgumentException) {
            return
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            return
        }
        running = true
        thread = Thread({ loop(record, onLevel) }, "rabisco-sopro").apply { start() }
    }

    fun stop() {
        running = false
        thread?.join(JOIN_TIMEOUT_MS)
        thread = null
    }

    private fun loop(record: AudioRecord, onLevel: (Float, Long) -> Unit) {
        val block = ShortArray(BLOCK_SIZE)
        try {
            record.startRecording()
            while (running) {
                val read = record.read(block, 0, block.size)
                if (read <= 0) continue
                var sum = 0.0
                for (i in 0 until read) sum += block[i].toDouble() * block[i]
                val rms = sqrt(sum / read) / Short.MAX_VALUE
                val db = if (rms > 0.0) (20 * log10(rms)).toFloat() else SILENCE_DB
                val now = SystemClock.uptimeMillis()
                main.post { onLevel(db, now) }
            }
        } catch (error: IllegalStateException) {
            running = false
        } finally {
            block.fill(0)
            record.stop()
            record.release()
        }
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val BLOCK_SIZE = 800
        const val SILENCE_DB = -120f
        const val JOIN_TIMEOUT_MS = 300L
    }
}

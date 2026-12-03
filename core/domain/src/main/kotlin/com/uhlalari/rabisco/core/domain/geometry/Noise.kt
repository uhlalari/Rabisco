package com.uhlalari.rabisco.core.domain.geometry

/**
 * Ruído determinístico: o mesmo ponto sempre dá o mesmo valor. Por isso a textura do carvão
 * sai idêntica no redesenho, no replay e no PNG exportado.
 */
object Noise {

    /** Valor em `[0, 1)` para uma célula inteira. */
    fun hash(x: Int, y: Int, seed: Int = 0): Float {
        var h = x * 374_761_393 + y * 668_265_263 + seed * 1_442_695_041
        h = (h xor (h ushr 13)) * 1_274_126_177
        h = h xor (h ushr 16)
        return (h ushr 8) / 16_777_216f
    }

    /** Ruído de valor suavizado numa grade de [cell] pixels. */
    fun value(position: Vec2, cell: Float, seed: Int = 0): Float {
        val gx = position.x / cell
        val gy = position.y / cell
        val x0 = kotlin.math.floor(gx).toInt()
        val y0 = kotlin.math.floor(gy).toInt()
        val fx = smoothstep(0f, 1f, gx - x0)
        val fy = smoothstep(0f, 1f, gy - y0)
        val top = lerp(hash(x0, y0, seed), hash(x0 + 1, y0, seed), fx)
        val bottom = lerp(hash(x0, y0 + 1, seed), hash(x0 + 1, y0 + 1, seed), fx)
        return lerp(top, bottom, fy)
    }
}

package com.uhlalari.rabisco.core.domain.coloring

import com.uhlalari.rabisco.core.domain.geometry.smoothstep
import com.uhlalari.rabisco.core.domain.model.InkColor

/**
 * Converte um desenho de colorir (traço escuro em fundo claro) num contorno transparente:
 * o branco some, o preto fica, e o cinza do serrilhado vira meia transparência. O contorno é
 * desenhado por cima da tinta, então pintar nunca cobre as linhas, como num livro de colorir.
 */
object LineArt {

    fun extract(pixels: IntArray): IntArray = IntArray(pixels.size) { index -> lineOf(InkColor(pixels[index])) }

    private fun lineOf(color: InkColor): Int {
        val darkness = (1f - color.luminance) * (color.alpha / 255f)
        val alpha = (smoothstep(LOW, HIGH, darkness) * 255f).toInt()
        return InkColor.of(alpha, INK, INK, INK).argb
    }

    private const val LOW = 0.18f
    private const val HIGH = 0.6f
    private const val INK = 0x1A
}

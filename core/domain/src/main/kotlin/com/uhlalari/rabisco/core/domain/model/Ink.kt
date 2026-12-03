package com.uhlalari.rabisco.core.domain.model

import com.uhlalari.rabisco.core.domain.geometry.lerp
import kotlin.math.abs
import kotlin.math.roundToInt

enum class BrushKind {
    TECHNICAL_PEN,
    PENCIL,
    CALLIGRAPHY,
    HIGHLIGHTER,
    WATERCOLOR,
    CHARCOAL,
    STAMP,
    BUCKET,
    ERASER,

    /** Esfuminho: arrasta e mistura a tinta que já está no papel. Nasce do botão da S Pen com a caneta inclinada. */
    SMUDGE,

    /** Pó solto do carvão. Cada amostra é uma partícula, nunca desenhada como linha. */
    DUST,

    /** Área pintada pelo balde. A forma vem de [Stroke.region], não das amostras. */
    FILL,
    ;

    companion object {
        /** Ferramentas da barra. As demais nascem de outras (esfuminho, pó, preenchimento). */
        val Toolbar: List<BrushKind> = listOf(
            TECHNICAL_PEN,
            PENCIL,
            CALLIGRAPHY,
            HIGHLIGHTER,
            WATERCOLOR,
            CHARCOAL,
            STAMP,
            BUCKET,
            ERASER,
        )
    }
}

/** Cor em ARGB, alfa nos 8 bits mais altos. */
@JvmInline
value class InkColor(val argb: Int) {
    val alpha: Int get() = argb ushr 24
    val red: Int get() = (argb shr 16) and 0xFF
    val green: Int get() = (argb shr 8) and 0xFF
    val blue: Int get() = argb and 0xFF

    /** Luminância relativa aproximada, de 0 (preto) a 1 (branco). */
    val luminance: Float get() = (0.2126f * red + 0.7152f * green + 0.0722f * blue) / 255f

    /** Mistura simples de pigmento: interpolação por canal, [fraction] é quanto de [other] entra. */
    fun mix(other: InkColor, fraction: Float): InkColor {
        val t = if (fraction.isFinite()) fraction.coerceIn(0f, 1f) else 0f
        fun channel(a: Int, b: Int) = lerp(a.toFloat(), b.toFloat(), t).roundToInt().coerceIn(0, 255)
        return of(
            alpha = channel(alpha, other.alpha),
            red = channel(red, other.red),
            green = channel(green, other.green),
            blue = channel(blue, other.blue),
        )
    }

    /** Maior diferença entre os canais, de 0 a 255. */
    fun distanceTo(other: InkColor): Int =
        maxOf(abs(red - other.red), abs(green - other.green), abs(blue - other.blue), abs(alpha - other.alpha))

    fun opaque(): InkColor = InkColor(argb or OPAQUE_MASK)

    /**
     * Esta cor é só [pigment] diluído no papel branco? Vale quando todos os canais clareiam na
     * mesma proporção: assim uma gota não "mistura" com a própria aguada que deixou.
     */
    fun isTintOf(pigment: InkColor): Boolean {
        val ratios = listOf(red to pigment.red, green to pigment.green, blue to pigment.blue)
            .filter { (_, p) -> p < 250 }
            .map { (c, p) -> (255f - c) / (255f - p) }
        if (ratios.isEmpty()) return luminance > 0.95f
        return ratios.all { it in -0.05f..1.05f } && ratios.max() - ratios.min() <= TINT_TOLERANCE
    }

    companion object {
        private const val OPAQUE_MASK = 0xFF000000.toInt()
        private const val TINT_TOLERANCE = 0.18f

        val Black = InkColor(0xFF000000.toInt())
        val White = InkColor(0xFFFFFFFF.toInt())

        fun of(alpha: Int, red: Int, green: Int, blue: Int): InkColor =
            InkColor((alpha shl 24) or (red shl 16) or (green shl 8) or blue)
    }
}

@JvmInline
value class BrushSize private constructor(val value: Float) {

    /**
     * Posição no controle deslizante, de 0 a 1. A escala é quadrática: metade do controle
     * cobre de 1 a 16, onde a diferença de um ponto aparece no traço.
     */
    val sliderPosition: Float get() = kotlin.math.sqrt((value - MIN) / (MAX - MIN))

    /** Um passo maior; o passo cresce com o tamanho para não precisar de dezenas de toques. */
    fun larger(): BrushSize = of(kotlin.math.round(value) + stepAt(value))

    fun smaller(): BrushSize = of(kotlin.math.round(value) - stepAt(value - 1f))

    companion object {
        const val MIN = 1f
        const val MAX = 64f
        val Default = BrushSize(8f)

        fun of(raw: Float): BrushSize = if (raw.isFinite()) BrushSize(raw.coerceIn(MIN, MAX)) else Default

        fun fromSlider(position: Float): BrushSize {
            val t = if (position.isFinite()) position.coerceIn(0f, 1f) else return Default
            return of(kotlin.math.round(MIN + (MAX - MIN) * t * t))
        }

        private fun stepAt(size: Float): Float = when {
            size < 12f -> 1f
            size < 32f -> 2f
            else -> 4f
        }
    }
}

object Palette {
    val Classic: List<InkColor> = listOf(
        0xFF000000,
        0xFF5F6368,
        0xFFFFFFFF,
        0xFFD93025,
        0xFFF57C00,
        0xFFFBC02D,
        0xFF188038,
        0xFF00ACC1,
        0xFF1A73E8,
        0xFF7B1FA2,
        0xFFD81B60,
        0xFF795548,
    ).map { InkColor(it.toInt()) }
}

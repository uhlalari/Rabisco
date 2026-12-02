package com.uhlalari.rabisco.core.domain.model

enum class BrushKind {
    TECHNICAL_PEN,
    PENCIL,
    CALLIGRAPHY,
    HIGHLIGHTER,
    ERASER,
}

/** Cor em ARGB, alfa nos 8 bits mais altos. */
@JvmInline
value class InkColor(val argb: Int) {
    val alpha: Int get() = argb ushr 24
    val red: Int get() = (argb shr 16) and 0xFF
    val green: Int get() = (argb shr 8) and 0xFF
    val blue: Int get() = argb and 0xFF

    companion object {
        val Black = InkColor(0xFF000000.toInt())
    }
}

@JvmInline
value class BrushSize private constructor(val value: Float) {
    companion object {
        const val MIN = 1f
        const val MAX = 64f
        val Default = BrushSize(8f)

        fun of(raw: Float): BrushSize = if (raw.isFinite()) BrushSize(raw.coerceIn(MIN, MAX)) else Default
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

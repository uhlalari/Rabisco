package com.uhlalari.rabisco.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Cores semânticas: o componente pede "superfície de ferramenta", nunca um hex.
 * Trocar o visual inteiro do app é trocar uma instância desta classe.
 */
@Immutable
data class RabiscoColors(
    val paper: Color,
    val desk: Color,
    val chrome: Color,
    val chromeBorder: Color,
    val onChrome: Color,
    val onChromeMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val selectionRing: Color,
    val danger: Color,
    val hud: Color,
    val onHud: Color,
    val guide: Color,
    val isDark: Boolean,
)

internal val LightColors = RabiscoColors(
    paper = Color(0xFFFFFFFF),
    desk = Color(0xFFE4E5EA),
    chrome = Color(0xF2F7F7FA),
    chromeBorder = Color(0x1F000000),
    onChrome = Color(0xFF1B1B1F),
    onChromeMuted = Color(0xFF5F6368),
    accent = Color(0xFF3D5AFE),
    onAccent = Color(0xFFFFFFFF),
    selectionRing = Color(0xFF3D5AFE),
    danger = Color(0xFFD93025),
    hud = Color(0xCC1B1B1F),
    onHud = Color(0xFFFFFFFF),
    guide = Color(0x553D5AFE),
    isDark = false,
)

internal val DarkColors = RabiscoColors(
    paper = Color(0xFFFFFFFF),
    desk = Color(0xFF121316),
    chrome = Color(0xF21E1F24),
    chromeBorder = Color(0x33FFFFFF),
    onChrome = Color(0xFFE6E6EB),
    onChromeMuted = Color(0xFFA8ABB3),
    accent = Color(0xFF8C9EFF),
    onAccent = Color(0xFF0B1442),
    selectionRing = Color(0xFF8C9EFF),
    danger = Color(0xFFF28B82),
    hud = Color(0xCC000000),
    onHud = Color(0xFFFFFFFF),
    guide = Color(0x558C9EFF),
    isDark = true,
)

@Immutable
data class RabiscoSpacing(
    val xxs: Dp = 2.dp,
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
)

/**
 * Dimensões pensadas para a ponta da S Pen e para o dedo: nada clicável abaixo de 48dp.
 */
@Immutable
data class RabiscoSizes(
    val minTouchTarget: Dp = 48.dp,
    val labeledTool: Dp = 68.dp,
    val sizePreview: Dp = 36.dp,
    val toolIcon: Dp = 22.dp,
    val swatch: Dp = 30.dp,
    val swatchRing: Dp = 3.dp,
    val radialRadius: Dp = 92.dp,
    val radialItem: Dp = 52.dp,
    val hairline: Dp = 1.dp,
)

@Immutable
data class RabiscoShapes(
    val toolbar: Shape = RoundedCornerShape(24.dp),
    val control: Shape = RoundedCornerShape(14.dp),
    val hud: Shape = RoundedCornerShape(10.dp),
)

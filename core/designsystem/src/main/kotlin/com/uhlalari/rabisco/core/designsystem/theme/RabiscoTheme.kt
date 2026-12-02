package com.uhlalari.rabisco.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalRabiscoColors = staticCompositionLocalOf { LightColors }
private val LocalRabiscoSpacing = staticCompositionLocalOf { RabiscoSpacing() }
private val LocalRabiscoSizes = staticCompositionLocalOf { RabiscoSizes() }
private val LocalRabiscoShapes = staticCompositionLocalOf { RabiscoShapes() }

@Composable
fun RabiscoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    val materialScheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            surface = colors.chrome,
            onSurface = colors.onChrome,
            surfaceContainerLow = colors.chrome,
            error = colors.danger,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            surface = colors.chrome,
            onSurface = colors.onChrome,
            surfaceContainerLow = colors.chrome,
            error = colors.danger,
        )
    }
    CompositionLocalProvider(LocalRabiscoColors provides colors) {
        MaterialTheme(colorScheme = materialScheme, content = content)
    }
}

object RabiscoTheme {
    val colors: RabiscoColors
        @Composable @ReadOnlyComposable get() = LocalRabiscoColors.current

    val spacing: RabiscoSpacing
        @Composable @ReadOnlyComposable get() = LocalRabiscoSpacing.current

    val sizes: RabiscoSizes
        @Composable @ReadOnlyComposable get() = LocalRabiscoSizes.current

    val shapes: RabiscoShapes
        @Composable @ReadOnlyComposable get() = LocalRabiscoShapes.current
}

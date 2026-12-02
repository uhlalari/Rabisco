package com.uhlalari.rabisco.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme

/** Superfície flutuante das barras de ferramentas, sobre o papel. */
@Composable
fun ChromeSurface(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = RabiscoTheme.colors
    Surface(
        modifier = modifier,
        shape = RabiscoTheme.shapes.toolbar,
        color = colors.chrome,
        contentColor = colors.onChrome,
        border = BorderStroke(RabiscoTheme.sizes.hairline, colors.chromeBorder),
        shadowElevation = 6.dp,
    ) {
        Box(modifier = Modifier.padding(RabiscoTheme.spacing.xs), content = content)
    }
}

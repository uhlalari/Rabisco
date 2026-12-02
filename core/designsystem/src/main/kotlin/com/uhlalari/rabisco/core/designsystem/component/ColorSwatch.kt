package com.uhlalari.rabisco.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme

@Composable
fun ColorSwatch(
    color: Color,
    contentDescription: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = RabiscoTheme.sizes
    val ring by animateDpAsState(if (selected) sizes.swatchRing else sizes.hairline, label = "swatchRing")
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizes.minTouchTarget)
            .semantics { this.contentDescription = contentDescription }
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .size(sizes.swatch)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = ring,
                    color = if (selected) RabiscoTheme.colors.selectionRing else RabiscoTheme.colors.chromeBorder,
                    shape = CircleShape,
                ),
        )
    }
}

package com.uhlalari.rabisco.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme

@Composable
fun ToolButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    enabled: Boolean = true,
    label: String? = null,
) {
    val colors = RabiscoTheme.colors
    val background by animateColorAsState(
        targetValue = if (selected) colors.accent else Color.Transparent,
        label = "toolBackground",
    )
    val tint by animateColorAsState(
        targetValue = if (selected) colors.onAccent else colors.onChrome,
        label = "toolTint",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(
                if (label == null) {
                    Modifier.size(RabiscoTheme.sizes.minTouchTarget)
                } else {
                    Modifier
                        .width(RabiscoTheme.sizes.labeledTool)
                        .height(RabiscoTheme.sizes.labeledTool)
                },
            )
            .clip(RabiscoTheme.shapes.control)
            .background(background)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Button,
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                onClick = onClick,
            )
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
    ) {
        if (label == null) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(RabiscoTheme.sizes.toolIcon),
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RabiscoTheme.spacing.xxs),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.size(RabiscoTheme.sizes.toolIcon),
                )
                Text(
                    text = label,
                    color = tint,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private const val DISABLED_ALPHA = 0.38f

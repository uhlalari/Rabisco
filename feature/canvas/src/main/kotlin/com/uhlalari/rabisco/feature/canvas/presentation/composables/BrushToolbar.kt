package com.uhlalari.rabisco.feature.canvas.presentation.composables

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.uhlalari.rabisco.core.designsystem.component.ChromeSurface
import com.uhlalari.rabisco.core.designsystem.component.ToolButton
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.feature.canvas.R

/** Barra de pincéis. Rola na horizontal quando a tela não comporta todas as ferramentas. */
@Composable
internal fun BrushToolbar(
    selected: BrushKind,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelect: (BrushKind) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ChromeSurface(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            BrushKind.Toolbar.forEach { brush ->
                ToolButton(
                    icon = brush.icon,
                    contentDescription = brush.label(),
                    label = brush.shortLabel(),
                    selected = brush == selected,
                    onClick = { onSelect(brush) },
                )
            }
            Spacer(modifier = Modifier.width(RabiscoTheme.spacing.sm))
            ToolButton(
                icon = Icons.AutoMirrored.Outlined.Undo,
                contentDescription = stringResource(R.string.action_undo),
                enabled = canUndo,
                onClick = onUndo,
            )
            ToolButton(
                icon = Icons.AutoMirrored.Outlined.Redo,
                contentDescription = stringResource(R.string.action_redo),
                enabled = canRedo,
                onClick = onRedo,
            )
        }
    }
}

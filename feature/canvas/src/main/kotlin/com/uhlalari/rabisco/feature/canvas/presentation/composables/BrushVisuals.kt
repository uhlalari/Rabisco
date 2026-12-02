package com.uhlalari.rabisco.feature.canvas.presentation.composables

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.uhlalari.rabisco.core.designsystem.icon.RabiscoIcons
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.feature.canvas.R

internal val BrushKind.icon: ImageVector
    get() = when (this) {
        BrushKind.TECHNICAL_PEN -> Icons.Outlined.Create
        BrushKind.PENCIL -> Icons.Outlined.Edit
        BrushKind.CALLIGRAPHY -> Icons.Outlined.HistoryEdu
        BrushKind.HIGHLIGHTER -> Icons.Outlined.BorderColor
        BrushKind.ERASER -> RabiscoIcons.Eraser
    }

@Composable
internal fun BrushKind.label(): String = stringResource(
    when (this) {
        BrushKind.TECHNICAL_PEN -> R.string.brush_technical_pen
        BrushKind.PENCIL -> R.string.brush_pencil
        BrushKind.CALLIGRAPHY -> R.string.brush_calligraphy
        BrushKind.HIGHLIGHTER -> R.string.brush_highlighter
        BrushKind.ERASER -> R.string.brush_eraser
    },
)

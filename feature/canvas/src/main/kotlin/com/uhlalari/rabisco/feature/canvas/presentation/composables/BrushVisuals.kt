package com.uhlalari.rabisco.feature.canvas.presentation.composables

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.uhlalari.rabisco.core.designsystem.icon.RabiscoIcons
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.stamp.StampShape
import com.uhlalari.rabisco.feature.canvas.R

internal val BrushKind.icon: ImageVector
    get() = when (this) {
        BrushKind.TECHNICAL_PEN -> Icons.Outlined.Create
        BrushKind.PENCIL -> Icons.Outlined.Edit
        BrushKind.CALLIGRAPHY -> Icons.Outlined.HistoryEdu
        BrushKind.HIGHLIGHTER -> Icons.Outlined.BorderColor
        BrushKind.WATERCOLOR -> Icons.Outlined.WaterDrop
        BrushKind.CHARCOAL -> Icons.Outlined.Brush
        BrushKind.STAMP -> Icons.Outlined.Approval
        BrushKind.BUCKET, BrushKind.FILL -> Icons.Outlined.FormatColorFill
        BrushKind.ERASER -> RabiscoIcons.Eraser
        BrushKind.SMUDGE -> Icons.Outlined.BlurOn
        BrushKind.DUST -> Icons.Outlined.Grain
    }

@Composable
internal fun BrushKind.label(): String = stringResource(
    when (this) {
        BrushKind.TECHNICAL_PEN -> R.string.brush_technical_pen
        BrushKind.PENCIL -> R.string.brush_pencil
        BrushKind.CALLIGRAPHY -> R.string.brush_calligraphy
        BrushKind.HIGHLIGHTER -> R.string.brush_highlighter
        BrushKind.WATERCOLOR -> R.string.brush_watercolor
        BrushKind.CHARCOAL -> R.string.brush_charcoal
        BrushKind.STAMP -> R.string.brush_stamp
        BrushKind.BUCKET, BrushKind.FILL -> R.string.brush_bucket
        BrushKind.ERASER -> R.string.brush_eraser
        BrushKind.SMUDGE -> R.string.brush_smudge
        BrushKind.DUST -> R.string.brush_dust
    },
)

/** Nome curto que cabe embaixo do ícone na barra de pincéis. */
@Composable
internal fun BrushKind.shortLabel(): String = when (this) {
    BrushKind.TECHNICAL_PEN -> stringResource(R.string.brush_short_technical_pen)
    BrushKind.CALLIGRAPHY -> stringResource(R.string.brush_short_calligraphy)
    BrushKind.BUCKET, BrushKind.FILL -> stringResource(R.string.brush_short_bucket)
    else -> label()
}

@Composable
internal fun StampShape.label(): String = stringResource(
    when (this) {
        StampShape.STAR -> R.string.stamp_star
        StampShape.HEART -> R.string.stamp_heart
        StampShape.FLOWER -> R.string.stamp_flower
        StampShape.SUN -> R.string.stamp_sun
        StampShape.HOUSE -> R.string.stamp_house
        StampShape.CLOUD -> R.string.stamp_cloud
    },
)

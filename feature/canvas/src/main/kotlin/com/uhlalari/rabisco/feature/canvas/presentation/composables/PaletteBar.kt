package com.uhlalari.rabisco.feature.canvas.presentation.composables

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.uhlalari.rabisco.core.designsystem.component.ChromeSurface
import com.uhlalari.rabisco.core.designsystem.component.ColorSwatch
import com.uhlalari.rabisco.core.designsystem.component.LabeledSlider
import com.uhlalari.rabisco.core.designsystem.component.ToolButton
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.core.domain.model.InkColor
import com.uhlalari.rabisco.feature.canvas.R
import com.uhlalari.rabisco.feature.canvas.render.toComposeColor
import kotlin.math.roundToInt

@Composable
internal fun PaletteBar(
    colors: List<InkColor>,
    selectedColor: InkColor,
    size: BrushSize,
    canClear: Boolean,
    isExporting: Boolean,
    onColor: (InkColor) -> Unit,
    onSize: (Float) -> Unit,
    onClear: () -> Unit,
    onExport: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val names = stringArrayResource(R.array.palette_names)
    ChromeSurface(modifier = modifier) {
        Column {
            LazyRow {
                itemsIndexed(colors, key = { _, color -> color.argb }) { index, color ->
                    ColorSwatch(
                        color = color.toComposeColor(),
                        contentDescription = names.getOrElse(index) { "#%08X".format(color.argb) },
                        selected = color == selectedColor,
                        onClick = { onColor(color) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LabeledSlider(
                    label = stringResource(R.string.size_label),
                    valueText = size.value.roundToInt().toString(),
                    value = size.value,
                    valueRange = BrushSize.MIN..BrushSize.MAX,
                    onValueChange = onSize,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = RabiscoTheme.spacing.md),
                )
                ToolButton(
                    icon = Icons.Outlined.DeleteSweep,
                    contentDescription = stringResource(R.string.action_clear),
                    enabled = canClear,
                    onClick = onClear,
                )
                ToolButton(
                    icon = Icons.Outlined.SaveAlt,
                    contentDescription = stringResource(R.string.action_export),
                    enabled = !isExporting,
                    onClick = onExport,
                )
                ToolButton(
                    icon = Icons.Outlined.Tune,
                    contentDescription = stringResource(R.string.action_settings),
                    onClick = onSettings,
                )
            }
        }
    }
}

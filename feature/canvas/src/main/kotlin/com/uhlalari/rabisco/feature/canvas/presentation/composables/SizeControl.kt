package com.uhlalari.rabisco.feature.canvas.presentation.composables

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.uhlalari.rabisco.core.designsystem.component.ToolButton
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.core.domain.model.BrushSize
import com.uhlalari.rabisco.feature.canvas.R
import kotlin.math.roundToInt

/**
 * Tamanho do pincel numa linha só dele: botões de um passo para o ajuste fino, controle
 * deslizante em escala quadrática e uma bolinha que mostra a espessura na cor atual.
 */
@Composable
internal fun SizeControl(
    size: BrushSize,
    color: Color,
    onSize: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RabiscoTheme.colors
    val label = stringResource(R.string.size_label)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RabiscoTheme.spacing.xs),
    ) {
        ToolButton(
            icon = Icons.Outlined.Remove,
            contentDescription = stringResource(R.string.size_smaller),
            enabled = size.value > BrushSize.MIN,
            onClick = { onSize(size.smaller().value) },
        )
        Slider(
            value = size.sliderPosition,
            onValueChange = { onSize(BrushSize.fromSlider(it).value) },
            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent),
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = label },
        )
        ToolButton(
            icon = Icons.Outlined.Add,
            contentDescription = stringResource(R.string.size_larger),
            enabled = size.value < BrushSize.MAX,
            onClick = { onSize(size.larger().value) },
        )
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(RabiscoTheme.sizes.sizePreview)) {
            val preview = RabiscoTheme.sizes.sizePreview
            Canvas(modifier = Modifier.size(preview)) {
                val radius = (size.value / 2f).coerceIn(1f, this.size.minDimension / 2f)
                drawCircle(colors.paper, radius = this.size.minDimension / 2f)
                drawCircle(color, radius = radius)
            }
        }
        Text(
            text = size.value.roundToInt().toString(),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onChrome,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 24.dp),
        )
    }
}

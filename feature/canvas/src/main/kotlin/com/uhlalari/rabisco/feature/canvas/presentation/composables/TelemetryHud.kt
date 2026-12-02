package com.uhlalari.rabisco.feature.canvas.presentation.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.feature.canvas.R
import com.uhlalari.rabisco.feature.canvas.presentation.StylusTelemetry
import kotlin.math.roundToInt

/** Leitura ao vivo dos sensores da S Pen e do zoom. Tocar no zoom volta para 100%. */
@Composable
internal fun TelemetryHud(
    telemetry: StylusTelemetry?,
    scale: Float,
    onResetView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RabiscoTheme.colors
    val spacing = RabiscoTheme.spacing
    val zoomed = (scale * 100).roundToInt() != 100
    if (telemetry == null && !zoomed) return
    Row(
        horizontalArrangement = Arrangement.spacedBy(spacing.md),
        modifier = modifier
            .clip(RabiscoTheme.shapes.hud)
            .background(colors.hud)
            .padding(horizontal = spacing.md, vertical = spacing.xs),
    ) {
        val style = MaterialTheme.typography.labelMedium
        telemetry?.let {
            Text(stringResource(R.string.telemetry_pressure, (it.pressure * 100).roundToInt()), style = style, color = colors.onHud)
            Text(stringResource(R.string.telemetry_tilt, it.tiltDegrees.roundToInt()), style = style, color = colors.onHud)
            Text(
                stringResource(R.string.telemetry_orientation, it.orientationDegrees.roundToInt()),
                style = style,
                color = colors.onHud,
            )
        }
        if (zoomed) {
            Text(
                text = stringResource(R.string.telemetry_zoom, (scale * 100).roundToInt()),
                style = style,
                color = colors.accent,
                modifier = Modifier.clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.action_reset_view),
                    onClick = onResetView,
                ),
            )
        }
    }
}

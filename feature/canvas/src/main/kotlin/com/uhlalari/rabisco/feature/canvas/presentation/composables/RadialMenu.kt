package com.uhlalari.rabisco.feature.canvas.presentation.composables

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import com.uhlalari.rabisco.core.designsystem.component.ChromeSurface
import com.uhlalari.rabisco.core.designsystem.component.ToolButton
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.core.domain.geometry.Vec2
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.feature.canvas.R
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Menu circular que abre onde a ponta da S Pen está, ao clicar o botão lateral no ar.
 * Troca de pincel sem levar a mão até a barra.
 */
@Composable
internal fun RadialMenu(
    anchor: Vec2,
    selected: BrushKind,
    canUndo: Boolean,
    canRedo: Boolean,
    onSelect: (BrushKind) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sizes = RabiscoTheme.sizes
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(anchor) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, spring(dampingRatio = 0.7f))
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    ) {
        val density = LocalDensity.current
        val radiusPx = with(density) { sizes.radialRadius.toPx() }
        val itemPx = with(density) { sizes.radialItem.toPx() }
        val margin = radiusPx + itemPx
        val maxX = with(density) { maxWidth.toPx() }
        val maxY = with(density) { maxHeight.toPx() }
        val center = Vec2(
            anchor.x.coerceIn(margin, (maxX - margin).coerceAtLeast(margin)),
            anchor.y.coerceIn(margin, (maxY - margin).coerceAtLeast(margin)),
        )

        val items: List<Pair<RadialItem, Boolean>> =
            BrushKind.entries.map { RadialItem.Brush(it) to true } +
                listOf(RadialItem.Undo to canUndo, RadialItem.Redo to canRedo)

        items.forEachIndexed { index, (item, enabled) ->
            val angle = -HALF_TURN_START + index * FULL_TURN / items.size
            Box(
                modifier = Modifier
                    .offset {
                        val distance = radiusPx * reveal.value
                        IntOffset(
                            (center.x + distance * cos(angle) - itemPx / 2f).roundToInt(),
                            (center.y + distance * sin(angle) - itemPx / 2f).roundToInt(),
                        )
                    }
                    .graphicsLayer {
                        alpha = reveal.value.coerceIn(0f, 1f)
                        scaleX = reveal.value
                        scaleY = reveal.value
                    },
            ) {
                ChromeSurface {
                    when (item) {
                        is RadialItem.Brush -> ToolButton(
                            icon = item.brush.icon,
                            contentDescription = item.brush.label(),
                            selected = item.brush == selected,
                            onClick = { onSelect(item.brush) },
                        )

                        RadialItem.Undo -> ToolButton(
                            icon = Icons.AutoMirrored.Outlined.Undo,
                            contentDescription = stringResource(R.string.action_undo),
                            enabled = enabled,
                            onClick = onUndo,
                        )

                        RadialItem.Redo -> ToolButton(
                            icon = Icons.AutoMirrored.Outlined.Redo,
                            contentDescription = stringResource(R.string.action_redo),
                            enabled = enabled,
                            onClick = onRedo,
                        )
                    }
                }
            }
        }
    }
}

private sealed interface RadialItem {
    data object Redo : RadialItem
    data object Undo : RadialItem

    data class Brush(val brush: BrushKind) : RadialItem
}

private const val FULL_TURN = (2 * Math.PI).toFloat()
private const val HALF_TURN_START = (Math.PI / 2).toFloat()

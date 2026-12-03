package com.uhlalari.rabisco.feature.canvas.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.core.domain.model.Palette
import com.uhlalari.rabisco.feature.canvas.R
import com.uhlalari.rabisco.feature.canvas.presentation.composables.BrushToolbar
import com.uhlalari.rabisco.feature.canvas.presentation.composables.ColoringSheet
import com.uhlalari.rabisco.feature.canvas.presentation.composables.DrawingSurface
import com.uhlalari.rabisco.feature.canvas.presentation.composables.PaletteBar
import com.uhlalari.rabisco.feature.canvas.presentation.composables.RadialMenu
import com.uhlalari.rabisco.feature.canvas.presentation.composables.SettingsSheet
import com.uhlalari.rabisco.feature.canvas.presentation.composables.SurfaceOverlays
import com.uhlalari.rabisco.feature.canvas.presentation.composables.TelemetryHud
import com.uhlalari.rabisco.feature.canvas.render.DocumentCanvas
import com.uhlalari.rabisco.feature.canvas.render.InkRenderer

@Composable
fun CanvasScreen(
    state: CanvasState,
    renderer: InkRenderer,
    documentCanvas: DocumentCanvas,
    snackbarHostState: SnackbarHostState,
    onIntent: (CanvasIntent) -> Unit,
    onToggleBlow: () -> Unit,
    onPickFromGallery: () -> Unit,
    thumbnail: suspend (ColoringSource) -> ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showColoring by rememberSaveable { mutableStateOf(false) }
    val spacing = RabiscoTheme.spacing
    val chromeVisible = !state.isChromeHidden

    Box(modifier = modifier.fillMaxSize()) {
        DrawingSurface(
            strokes = state.strokes,
            activeStroke = state.activeStroke,
            hover = state.hover,
            transform = state.transform,
            documentSize = state.documentSize,
            symmetry = state.tool.symmetry,
            stylusOnly = state.tool.stylusOnly,
            overlays = SurfaceOverlays(
                droplets = state.droplets,
                ruler = state.ruler,
                compassPin = state.compassPin,
                eyedropper = state.eyedropper,
                replay = state.replay,
            ),
            renderer = renderer,
            documentCanvas = documentCanvas,
            onIntent = onIntent,
            modifier = Modifier.fillMaxSize(),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = spacing.sm, start = spacing.sm, end = spacing.sm),
        ) {
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
            ) {
                BrushToolbar(
                    selected = state.tool.brush,
                    canUndo = state.canUndo,
                    canRedo = state.canRedo,
                    onSelect = { onIntent(CanvasIntent.SelectBrush(it)) },
                    onUndo = { onIntent(CanvasIntent.Undo) },
                    onRedo = { onIntent(CanvasIntent.Redo) },
                )
            }
            TelemetryHud(
                telemetry = state.telemetry,
                scale = state.transform.scale,
                onResetView = { onIntent(CanvasIntent.ResetView) },
                modifier = Modifier.padding(top = spacing.sm),
            )
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = spacing.sm, vertical = spacing.sm),
        ) {
            PaletteBar(
                colors = Palette.Classic,
                selectedColor = state.tool.color,
                size = state.tool.size,
                canClear = state.strokes.isNotEmpty(),
                isExporting = state.isExporting,
                onColor = { onIntent(CanvasIntent.ChangeColor(it)) },
                onSize = { onIntent(CanvasIntent.ChangeSize(it)) },
                onClear = { onIntent(CanvasIntent.ClearCanvas) },
                onExport = { onIntent(CanvasIntent.ExportDrawing) },
                onColoring = { showColoring = true },
                onReplay = { onIntent(CanvasIntent.StartReplay) },
                onSettings = { showSettings = true },
                modifier = Modifier.widthIn(max = 640.dp),
            )
        }

        if (state.replay != null) {
            TextButton(
                onClick = { onIntent(CanvasIntent.StopReplay) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = spacing.lg),
            ) {
                Text(stringResource(R.string.action_stop_replay))
            }
        }

        state.radialMenuAnchor?.let { anchor ->
            RadialMenu(
                anchor = anchor,
                selected = state.tool.brush,
                canUndo = state.canUndo,
                canRedo = state.canRedo,
                onSelect = { onIntent(CanvasIntent.SelectBrush(it)) },
                onUndo = { onIntent(CanvasIntent.Undo) },
                onRedo = { onIntent(CanvasIntent.Redo) },
                onDismiss = { onIntent(CanvasIntent.DismissRadialMenu) },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 140.dp),
        )
    }

    if (showSettings) {
        SettingsSheet(
            tool = state.tool,
            videoProgress = state.videoProgress,
            onStabilizer = { onIntent(CanvasIntent.ChangeStabilizer(it)) },
            onSymmetry = { onIntent(CanvasIntent.ChangeSymmetry(it)) },
            onStamp = { onIntent(CanvasIntent.ChangeStamp(it)) },
            onPaperMode = { onIntent(CanvasIntent.ChangePaperMode(it)) },
            onToggleStylusOnly = { onIntent(CanvasIntent.ToggleStylusOnly) },
            onToggleZen = { onIntent(CanvasIntent.ToggleZenMode) },
            onToggleHaptics = { onIntent(CanvasIntent.ToggleHapticTexture) },
            onToggleShake = { onIntent(CanvasIntent.ToggleShakeToClean) },
            onToggleBlow = onToggleBlow,
            onShareTimelapse = { onIntent(CanvasIntent.ExportTimelapse) },
            onDismiss = { showSettings = false },
        )
    }

    if (showColoring) {
        ColoringSheet(
            catalog = state.coloringCatalog,
            selected = state.coloringPage,
            thumbnail = thumbnail,
            onSelect = {
                showColoring = false
                onIntent(CanvasIntent.SelectColoringPage(it))
            },
            onPickFromGallery = {
                showColoring = false
                onPickFromGallery()
            },
            onDismiss = { showColoring = false },
        )
    }
}

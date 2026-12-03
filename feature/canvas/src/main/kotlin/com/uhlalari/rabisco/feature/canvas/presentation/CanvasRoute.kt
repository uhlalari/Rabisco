package com.uhlalari.rabisco.feature.canvas.presentation

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uhlalari.rabisco.core.domain.model.BrushKind
import com.uhlalari.rabisco.core.domain.physics.BlowDetector
import com.uhlalari.rabisco.feature.canvas.R
import com.uhlalari.rabisco.feature.canvas.coloring.ColoringPageLoader
import com.uhlalari.rabisco.feature.canvas.haptics.HapticPlayer
import com.uhlalari.rabisco.feature.canvas.render.DocumentCanvas
import com.uhlalari.rabisco.feature.canvas.render.InkRenderer
import com.uhlalari.rabisco.feature.canvas.sensors.DeviceSensors
import com.uhlalari.rabisco.feature.canvas.sensors.MicrophoneLevel
import com.uhlalari.rabisco.feature.canvas.sensors.SensorReading
import kotlinx.coroutines.launch

@Composable
fun CanvasRoute(
    viewModelFactory: ViewModelProvider.Factory,
    renderer: InkRenderer,
    documentCanvas: DocumentCanvas,
    coloringPages: ColoringPageLoader,
    modifier: Modifier = Modifier,
) {
    val viewModel: CanvasViewModel = viewModel(factory = viewModelFactory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val view = LocalView.current
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()

    val sensors = remember(context) { DeviceSensors(context) }
    val microphone = remember(context) { MicrophoneLevel(context.applicationContext) }
    val haptics = remember(context) { HapticPlayer(context) }
    val blowDetector = remember { BlowDetector() }

    val microphonePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            viewModel.onIntent(CanvasIntent.ToggleBlowToClean)
        } else {
            scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.blow_permission_denied)) }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        uri?.let { viewModel.onIntent(CanvasIntent.SelectColoringPage(ColoringSource.Picked(it.toString()))) }
    }

    LaunchedEffect(viewModel, lifecycle) {
        viewModel.events.flowWithLifecycle(lifecycle).collect { event ->
            when (event) {
                CanvasEvent.ShapeSnapped, CanvasEvent.ColorPicked, CanvasEvent.DustScattered -> view.performHapticFeedback(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.VIRTUAL_KEY
                    },
                )

                is CanvasEvent.Haptic -> haptics.play(event.pulse)

                is CanvasEvent.BrushHint -> {
                    val hint = if (event.brush == BrushKind.CHARCOAL) R.string.hint_charcoal else R.string.hint_watercolor
                    launch { snackbarHostState.showSnackbar(context.getString(hint), duration = SnackbarDuration.Long) }
                }

                is CanvasEvent.ExportSucceeded ->
                    launch { snackbarHostState.showSnackbar(context.getString(R.string.export_success, event.fileName)) }

                CanvasEvent.ExportFailed ->
                    launch { snackbarHostState.showSnackbar(context.getString(R.string.export_failure)) }

                CanvasEvent.NothingToExport ->
                    launch { snackbarHostState.showSnackbar(context.getString(R.string.export_empty)) }

                CanvasEvent.ColoringPageFailed ->
                    launch { snackbarHostState.showSnackbar(context.getString(R.string.coloring_failure)) }

                CanvasEvent.VideoFailed ->
                    launch { snackbarHostState.showSnackbar(context.getString(R.string.video_failure)) }

                is CanvasEvent.VideoReady -> {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "video/mp4"
                        putExtra(Intent.EXTRA_STREAM, Uri.parse(event.uri))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    try {
                        context.startActivity(Intent.createChooser(send, context.getString(R.string.action_share_timelapse)))
                    } catch (error: ActivityNotFoundException) {
                        launch { snackbarHostState.showSnackbar(context.getString(R.string.video_saved)) }
                    }
                }
            }
        }
    }

    LifecycleResumeEffect(state.needsGravity, state.needsMotion, state.needsRotation) {
        sensors.start(gravity = state.needsGravity, motion = state.needsMotion, rotation = state.needsRotation) { reading ->
            viewModel.onIntent(
                when (reading) {
                    is SensorReading.Gravity -> CanvasIntent.Gravity(reading.screen)
                    is SensorReading.Motion -> CanvasIntent.DeviceMotion(reading.screen, reading.z, reading.timeMillis)
                    is SensorReading.Rotation -> CanvasIntent.DeviceRotation(reading.matrix)
                },
            )
        }
        onPauseOrDispose { sensors.stop() }
    }

    LifecycleResumeEffect(state.needsMicrophone) {
        if (state.needsMicrophone) {
            microphone.start { db, time -> blowDetector.onLevel(db, time)?.let { viewModel.onIntent(CanvasIntent.Blow(it)) } }
        }
        onPauseOrDispose { microphone.stop() }
    }

    CanvasScreen(
        state = state,
        renderer = renderer,
        documentCanvas = documentCanvas,
        snackbarHostState = snackbarHostState,
        onIntent = viewModel::onIntent,
        onToggleBlow = {
            if (state.tool.blowToClean || microphone.hasPermission()) {
                viewModel.onIntent(CanvasIntent.ToggleBlowToClean)
            } else {
                microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onPickFromGallery = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        thumbnail = { coloringPages.thumbnail(it, THUMBNAIL_PX) },
        modifier = modifier,
    )
}

private const val THUMBNAIL_PX = 320

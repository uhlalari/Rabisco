package com.uhlalari.rabisco.feature.canvas.presentation

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.flowWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uhlalari.rabisco.feature.canvas.R
import com.uhlalari.rabisco.feature.canvas.render.InkRenderer
import kotlinx.coroutines.launch

@Composable
fun CanvasRoute(
    viewModelFactory: ViewModelProvider.Factory,
    renderer: InkRenderer,
    modifier: Modifier = Modifier,
) {
    val viewModel: CanvasViewModel = viewModel(factory = viewModelFactory)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val view = LocalView.current
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(viewModel, lifecycle) {
        viewModel.events.flowWithLifecycle(lifecycle).collect { event ->
            when (event) {
                CanvasEvent.ShapeSnapped -> view.performHapticFeedback(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.VIRTUAL_KEY
                    },
                )

                is CanvasEvent.ExportSucceeded ->
                    launch { snackbarHostState.showSnackbar(context.getString(R.string.export_success, event.fileName)) }

                CanvasEvent.ExportFailed ->
                    launch { snackbarHostState.showSnackbar(context.getString(R.string.export_failure)) }

                CanvasEvent.NothingToExport ->
                    launch { snackbarHostState.showSnackbar(context.getString(R.string.export_empty)) }
            }
        }
    }

    CanvasScreen(
        state = state,
        renderer = renderer,
        snackbarHostState = snackbarHostState,
        onIntent = viewModel::onIntent,
        modifier = modifier,
    )
}

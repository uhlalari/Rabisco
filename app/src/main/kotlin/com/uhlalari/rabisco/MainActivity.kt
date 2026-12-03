package com.uhlalari.rabisco

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.feature.canvas.presentation.CanvasRoute

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.setHideOverlayWindows(true)
        }
        enterImmersiveMode()

        val container = (application as RabiscoApplication).container
        setContent {
            RabiscoTheme {
                CanvasRoute(
                    viewModelFactory = container.canvasViewModelFactory,
                    renderer = container.inkRenderer,
                    documentCanvas = container.documentCanvas,
                    coloringPages = container.coloringPages,
                )
            }
        }
    }

    /** Tela cheia: as barras do sistema só voltam com um gesto da borda, evitando toques acidentais da caneta. */
    private fun enterImmersiveMode() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

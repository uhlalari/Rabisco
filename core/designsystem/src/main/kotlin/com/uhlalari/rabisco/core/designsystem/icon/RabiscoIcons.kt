package com.uhlalari.rabisco.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object RabiscoIcons {

    val Eraser: ImageVector by lazy {
        ImageVector.Builder(
            name = "Eraser",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).path(fill = SolidColor(Color.Black)) {
            moveTo(15.1f, 3.6f)
            lineTo(20.4f, 8.9f)
            curveTo(21.2f, 9.7f, 21.2f, 10.9f, 20.4f, 11.7f)
            lineTo(13.1f, 19f)
            lineTo(21f, 19f)
            lineTo(21f, 21f)
            lineTo(7.8f, 21f)
            lineTo(3.6f, 16.8f)
            curveTo(2.8f, 16f, 2.8f, 14.8f, 3.6f, 14f)
            lineTo(12.3f, 4.4f)
            curveTo(13.1f, 3.4f, 14.3f, 2.8f, 15.1f, 3.6f)
            close()
            moveTo(8.6f, 19f)
            lineTo(10.3f, 19f)
            lineTo(13.4f, 15.9f)
            lineTo(8.1f, 10.6f)
            lineTo(5f, 13.7f)
            lineTo(5f, 15.4f)
            close()
        }.build()
    }
}

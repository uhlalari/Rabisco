package com.uhlalari.rabisco.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.uhlalari.rabisco.core.designsystem.icon.RabiscoIcons
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ComponentsPreview() {
    RabiscoTheme {
        ChromeSurface(modifier = Modifier.padding(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row {
                    ToolButton(icon = Icons.Outlined.Edit, contentDescription = "Lápis", selected = true, onClick = {})
                    ToolButton(icon = RabiscoIcons.Eraser, contentDescription = "Borracha", onClick = {})
                    ToolButton(
                        icon = Icons.AutoMirrored.Outlined.Undo,
                        contentDescription = "Desfazer",
                        enabled = false,
                        onClick = {},
                    )
                }
                Row {
                    ColorSwatch(color = Color.Black, contentDescription = "Preto", selected = true, onClick = {})
                    ColorSwatch(color = Color.Red, contentDescription = "Vermelho", selected = false, onClick = {})
                }
                OptionChip(label = "Média", selected = true, onClick = {})
                LabeledSlider(
                    label = "Tamanho",
                    valueText = "8",
                    value = 8f,
                    valueRange = 1f..64f,
                    onValueChange = {},
                    modifier = Modifier.width(280.dp),
                )
            }
        }
    }
}

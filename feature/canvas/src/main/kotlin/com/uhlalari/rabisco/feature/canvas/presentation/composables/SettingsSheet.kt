package com.uhlalari.rabisco.feature.canvas.presentation.composables

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.uhlalari.rabisco.core.designsystem.component.OptionChip
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.core.domain.engine.StabilizerLevel
import com.uhlalari.rabisco.core.domain.engine.SymmetryMode
import com.uhlalari.rabisco.feature.canvas.R
import com.uhlalari.rabisco.feature.canvas.presentation.ToolSettings

@Composable
internal fun SettingsSheet(
    tool: ToolSettings,
    onStabilizer: (StabilizerLevel) -> Unit,
    onSymmetry: (SymmetryMode) -> Unit,
    onToggleStylusOnly: () -> Unit,
    onToggleZen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = RabiscoTheme.spacing
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = RabiscoTheme.colors.chrome) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.lg),
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.xl)
                .padding(bottom = spacing.xl)
                .navigationBarsPadding(),
        ) {
            Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.titleLarge)

            ChoiceGroup(
                title = stringResource(R.string.settings_stabilizer),
                options = StabilizerLevel.entries,
                selected = tool.stabilizer,
                label = { it.label() },
                onSelect = onStabilizer,
            )

            ChoiceGroup(
                title = stringResource(R.string.settings_symmetry),
                options = SymmetryMode.entries,
                selected = tool.symmetry,
                label = { it.label() },
                onSelect = onSymmetry,
            )

            ToggleRow(
                title = stringResource(R.string.settings_stylus_only),
                hint = stringResource(R.string.settings_stylus_only_hint),
                checked = tool.stylusOnly,
                onToggle = onToggleStylusOnly,
            )

            ToggleRow(
                title = stringResource(R.string.settings_zen),
                hint = stringResource(R.string.settings_zen_hint),
                checked = tool.zenMode,
                onToggle = onToggleZen,
            )

            Text(
                text = stringResource(R.string.settings_gestures),
                style = MaterialTheme.typography.bodySmall,
                color = RabiscoTheme.colors.onChromeMuted,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceGroup(
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(RabiscoTheme.spacing.sm)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(RabiscoTheme.spacing.sm)) {
            options.forEach { option ->
                OptionChip(label = label(option), selected = option == selected, onClick = { onSelect(option) })
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, hint: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = { onToggle() }),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = RabiscoTheme.colors.onChromeMuted)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun StabilizerLevel.label(): String = stringResource(
    when (this) {
        StabilizerLevel.OFF -> R.string.stabilizer_off
        StabilizerLevel.LOW -> R.string.stabilizer_low
        StabilizerLevel.MEDIUM -> R.string.stabilizer_medium
        StabilizerLevel.HIGH -> R.string.stabilizer_high
    },
)

@Composable
private fun SymmetryMode.label(): String = stringResource(
    when (this) {
        SymmetryMode.OFF -> R.string.symmetry_off
        SymmetryMode.MIRROR -> R.string.symmetry_mirror
        SymmetryMode.QUAD -> R.string.symmetry_quad
        SymmetryMode.KALEIDOSCOPE -> R.string.symmetry_kaleidoscope
    },
)

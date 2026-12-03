package com.uhlalari.rabisco.feature.canvas.presentation.composables

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.uhlalari.rabisco.core.designsystem.theme.RabiscoTheme
import com.uhlalari.rabisco.feature.canvas.R
import com.uhlalari.rabisco.feature.canvas.presentation.ColoringSource

/**
 * Escolha do desenho de colorir: os que vêm no app, uma imagem da galeria (pelo seletor de
 * fotos, sem permissão de armazenamento) ou a folha em branco.
 */
@Composable
internal fun ColoringSheet(
    catalog: List<ColoringSource>,
    selected: ColoringSource?,
    thumbnail: suspend (ColoringSource) -> ImageBitmap?,
    onSelect: (ColoringSource?) -> Unit,
    onPickFromGallery: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spacing = RabiscoTheme.spacing
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = RabiscoTheme.colors.chrome) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.md),
            modifier = Modifier
                .padding(horizontal = spacing.xl)
                .padding(bottom = spacing.xl)
                .navigationBarsPadding(),
        ) {
            Text(stringResource(R.string.coloring_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.coloring_hint),
                style = MaterialTheme.typography.bodySmall,
                color = RabiscoTheme.colors.onChromeMuted,
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 120.dp),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalArrangement = Arrangement.spacedBy(spacing.sm),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(catalog, key = { it.toString() }) { page ->
                    PageTile(page, page == selected, thumbnail) { onSelect(page) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                FilledTonalButton(onClick = onPickFromGallery) { Text(stringResource(R.string.coloring_gallery)) }
                OutlinedButton(onClick = { onSelect(null) }) { Text(stringResource(R.string.coloring_blank)) }
            }
        }
    }
}

@Composable
private fun PageTile(
    page: ColoringSource,
    selected: Boolean,
    thumbnail: suspend (ColoringSource) -> ImageBitmap?,
    onClick: () -> Unit,
) {
    val colors = RabiscoTheme.colors
    val image by produceState<ImageBitmap?>(initialValue = null, page) { value = thumbnail(page) }
    val title = page.title()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RabiscoTheme.shapes.control)
                .background(Color.White)
                .border(
                    width = if (selected) RabiscoTheme.sizes.swatchRing else RabiscoTheme.sizes.hairline,
                    color = if (selected) colors.selectionRing else colors.chromeBorder,
                    shape = RabiscoTheme.shapes.control,
                )
                .clickable(role = Role.Button, onClickLabel = title, onClick = onClick),
        ) {
            image?.let { Image(bitmap = it, contentDescription = title) }
        }
        Text(title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = RabiscoTheme.spacing.xs))
    }
}

@Composable
private fun ColoringSource.title(): String = when (this) {
    ColoringSource.HouseSunMountains -> stringResource(R.string.coloring_house)
    is ColoringSource.Asset -> title.replaceFirstChar { it.uppercase() }
    is ColoringSource.Picked -> stringResource(R.string.coloring_picked)
}

package com.thunder.lockstyles.ui.home

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.thunder.lockstyles.R
import com.thunder.lockstyles.domain.model.WallpaperEntry
import com.thunder.lockstyles.ui.components.AppIcon
import com.thunder.lockstyles.ui.components.LocalWallpaper
import com.thunder.lockstyles.ui.components.fadingEdges
import com.thunder.lockstyles.ui.theme.Accent
import com.thunder.lockstyles.ui.theme.OnInk
import com.thunder.lockstyles.ui.theme.OnInkMuted

@Composable
internal fun WallpaperGrid(
    ui: WallpaperUi,
    thumbnail: suspend (WallpaperEntry, Boolean, Int) -> Bitmap?,
    onSelect: (WallpaperEntry, Boolean) -> Unit,
    onPickPhoto: () -> Unit,
    onApply: () -> Unit = {},
    onCancel: () -> Unit = {}
) {
    Box(Modifier.fillMaxSize()) {
        WallpaperTiles(ui, thumbnail, onSelect, onPickPhoto, bottomInset = if (ui.previewing) APPLY_BAR else 0.dp)
        androidx.compose.animation.AnimatedVisibility(
            visible = ui.previewing,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) +
                androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(220)) { it / 2 },
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) +
                androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(160)) { it / 2 }
        ) {
            androidx.compose.foundation.layout.Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
            ) {
                androidx.compose.material3.FilledTonalButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f).height(48.dp)
                ) { Text(stringResource(R.string.action_cancel)) }
                androidx.compose.material3.Button(
                    onClick = onApply,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.White)
                ) { Text(stringResource(R.string.action_apply)) }
            }
        }
    }
}

@Composable
private fun WallpaperTiles(
    ui: WallpaperUi,
    thumbnail: suspend (WallpaperEntry, Boolean, Int) -> Bitmap?,
    onSelect: (WallpaperEntry, Boolean) -> Unit,
    onPickPhoto: () -> Unit,
    bottomInset: androidx.compose.ui.unit.Dp
) {
    val dark = isSystemInDarkTheme()
    val widthPx = with(androidx.compose.ui.platform.LocalDensity.current) { TILE_WIDTH.roundToPx() }
    val grid = rememberLazyGridState()
    val outside = ui.currentKey.startsWith("id:")
    val sections = ui.entries.groupBy { it.category }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(TILE_WIDTH),
        state = grid,
        modifier = Modifier
            .fillMaxSize()
            .fadingEdges(grid, Orientation.Vertical, FADE),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 20.dp, top = FADE, end = 20.dp, bottom = FADE + bottomInset)
    ) {
        item(key = "pick") {
            Tile(selected = false, linked = false, onClick = onPickPhoto) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AppIcon(R.drawable.ic_plus, tint = Accent, size = 28.dp)
                }
                Text(
                    stringResource(R.string.wallpaper_gallery),
                    style = MaterialTheme.typography.labelSmall,
                    color = OnInk,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                )
            }
        }
        if (outside) {
            item(key = "current") {
                val wallpaper = LocalWallpaper.current
                Tile(selected = true, linked = ui.linkedKeys.contains(ui.currentKey), onClick = {}) {
                    if (wallpaper != null) {
                        Image(wallpaper, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    Text(
                        stringResource(R.string.wallpaper_current),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    )
                }
            }
        }
        sections.forEach { (category, entries) ->
            item(key = "header_$category", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    entries.first().categoryTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = OnInkMuted,
                    modifier = Modifier.padding(start = 2.dp, top = 4.dp)
                )
            }
            items(entries.size, key = { entries[it].key }) { index ->
                val entry = entries[index]
                val bitmap by produceState<Bitmap?>(null, entry, dark) { value = thumbnail(entry, dark, widthPx) }
                Tile(
                    selected = entry.key == ui.currentKey,
                    linked = ui.linkedKeys.contains(entry.key),
                    onClick = { onSelect(entry, dark) }
                ) {
                    bitmap?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    if (!entry.isPhoto) {
                        Text(
                            entry.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(Color.Black.copy(alpha = 0.3f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Tile(selected: Boolean, linked: Boolean, onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(TILE_RATIO)
            .clip(shape)
            .background(OnInk.copy(alpha = 0.08f))
            .then(if (selected) Modifier.border(BorderStroke(2.dp, Accent), shape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        content()
        if (linked) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) { AppIcon(R.drawable.ic_kind_clock, tint = Color.White, size = 14.dp) }
        }
        if (selected) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Accent),
                contentAlignment = Alignment.Center
            ) { AppIcon(R.drawable.ic_check, tint = Color.White, size = 14.dp) }
        }
    }
}

private val TILE_WIDTH = 96.dp
private val FADE = 22.dp
private val APPLY_BAR = 64.dp
private const val TILE_RATIO = 9f / 18f

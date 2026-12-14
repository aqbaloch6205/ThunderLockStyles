package com.thunder.lockstyles.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thunder.lockstyles.R
import com.thunder.lockstyles.ui.components.AppButton
import com.thunder.lockstyles.ui.components.BackdropScreen
import com.thunder.lockstyles.ui.components.GlassIconButton
import com.thunder.lockstyles.ui.components.LocalClockGeometry
import com.thunder.lockstyles.ui.components.LocalDepth
import com.thunder.lockstyles.ui.components.LocalWallpaper
import com.thunder.lockstyles.ui.components.LockscreenPreview
import com.thunder.lockstyles.ui.theme.Accent
import com.thunder.lockstyles.ui.theme.OnInk
import com.thunder.lockstyles.ui.theme.OnInkMuted
import com.thunder.lockstyles.ui.theme.onTint
import kotlin.math.abs
import kotlinx.coroutines.launch

/**
 * Saved lock screens: swipe between them, tap one to use it, Customise or + to open the editor, Delete to remove.
 * A screen is a lock screen and a home screen that share one wallpaper (the wallpaper is set on both).
 */
@Composable
fun ScreensScreen(
    viewModel: ScreensViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val dark = isSystemInDarkTheme()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val pager = rememberPagerState { state.items.size.coerceAtLeast(1) }
    val scope = rememberCoroutineScope()
    var confirming by remember { mutableStateOf(false) }
    val openingPage = remember { mutableStateOf(-1) }

    // start on the screen that is in use
    LaunchedEffect(state.loaded) {
        if (!state.loaded) return@LaunchedEffect
        val index = state.items.indexOfFirst { it.screen.id == state.activeId }
        if (index >= 0 && openingPage.value < 0) pager.scrollToPage(index)
        openingPage.value = 0
    }
    LaunchedEffect(pager.currentPage) { confirming = false }

    BackdropScreen(
        content = {
            if (!state.loaded || state.items.isEmpty()) return@BackdropScreen
            val shown = pager.currentPage.coerceIn(0, state.items.lastIndex)
            val current = state.items[shown]
            val aspect = LocalClockGeometry.current.aspect
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(top = statusTop + 56.dp, bottom = navBottom + 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(
                        if (current.screen.id == state.activeId) R.string.screens_caption_in_use else R.string.screens_caption_tap,
                        shown + 1,
                        state.items.size
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnInkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val cardHeight = maxHeight
                    val cardWidth = minOf(cardHeight * aspect, maxWidth * 0.72f)
                    HorizontalPager(
                        state = pager,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = (maxWidth - cardWidth) / 2),
                        pageSpacing = 16.dp,
                        key = { state.items.getOrNull(it)?.screen?.id ?: it }
                    ) { page ->
                        val item = state.items.getOrNull(page) ?: return@HorizontalPager
                        val offset = abs(pager.currentPage - page + pager.currentPageOffsetFraction).coerceAtMost(1f)
                        Box(
                            Modifier
                                .width(cardWidth)
                                .height(cardWidth / aspect)
                                .graphicsLayer {
                                    val s = 1f - 0.08f * offset
                                    scaleX = s
                                    scaleY = s
                                }
                                .clickable {
                                    if (page != pager.currentPage) scope.launch { pager.animateScrollToPage(page) }
                                    else viewModel.onUse(item.screen.id, dark)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            ScreenCard(item, item.screen.id == state.activeId, state.currentKey, dark, viewModel)
                        }
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, start = 20.dp, end = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.width(112.dp), contentAlignment = Alignment.CenterStart) {
                        if (state.items.size > 1) {
                            AppButton(onClick = {
                                if (!confirming) confirming = true
                                else {
                                    confirming = false
                                    viewModel.onDelete(current.screen.id, dark)
                                }
                            }) {
                                Text(stringResource(if (confirming) R.string.screens_confirm else R.string.action_delete))
                            }
                        }
                    }
                    AppButton(onClick = { viewModel.onCustomise(current.screen.id, dark, onEdit) }, tint = Accent) {
                        Text(stringResource(R.string.screens_customise))
                    }
                    Box(Modifier.width(112.dp), contentAlignment = Alignment.CenterEnd) {
                        GlassIconButton(R.drawable.ic_plus, { viewModel.onAdd(current.screen.id, dark, onEdit) }, description = stringResource(R.string.screens_add))
                    }
                }
            }
        },
        overlay = {
            Box(Modifier.padding(start = 12.dp, top = statusTop + 8.dp)) {
                GlassIconButton(R.drawable.ic_back, onBack)
            }
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = statusTop + 8.dp)
                    .height(44.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.screens_title), style = MaterialTheme.typography.titleLarge, color = OnInk)
            }
        }
    )
}

@Composable
private fun ScreenCard(item: ScreenItem, active: Boolean, currentKey: String, dark: Boolean, viewModel: ScreensViewModel) {
    val outer = LocalWallpaper.current
    val key = item.screen.wallKey
    // the screen in use always shows the live wallpaper; `outer` is a key so the card updates when it finishes loading
    val live = active || key == currentKey
    val wallpaper by produceState<ImageBitmap?>(null, key, currentKey, dark, live, outer) {
        value = (if (live) outer else null) ?: viewModel.wallpaper(key, dark, CARD_PIXELS)?.asImageBitmap() ?: value
    }
    CompositionLocalProvider(LocalWallpaper provides wallpaper, LocalDepth provides null) {
        LockscreenPreview(
            face = item.face,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 28.dp,
            animateChanges = false
        ) {
            if (active) {
                Text(
                    stringResource(R.string.screens_in_use),
                    style = MaterialTheme.typography.labelLarge,
                    color = onTint(Accent),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Accent)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

private const val CARD_PIXELS = 720

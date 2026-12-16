package com.thunder.lockstyles.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.mutableIntStateOf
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
import com.thunder.lockstyles.ui.components.BusyOverlay
import com.thunder.lockstyles.ui.components.GlassIconButton
import com.thunder.lockstyles.ui.components.LocalClockGeometry
import com.thunder.lockstyles.ui.components.LocalDepth
import com.thunder.lockstyles.ui.components.LocalWallpaper
import com.thunder.lockstyles.ui.components.LockscreenPreview
import com.thunder.lockstyles.ui.theme.Accent
import com.thunder.lockstyles.ui.theme.Negative
import com.thunder.lockstyles.ui.theme.OnInk
import com.thunder.lockstyles.ui.theme.OnInkMuted
import com.thunder.lockstyles.ui.theme.onTint
import kotlin.math.abs
import kotlinx.coroutines.delay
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
    var removing by remember { mutableStateOf<Long?>(null) }
    var knownCount by remember { mutableIntStateOf(-1) }

    // start on the screen that is in use
    LaunchedEffect(state.loaded) {
        if (!state.loaded) return@LaunchedEffect
        val index = state.items.indexOfFirst { it.screen.id == state.activeId }
        if (index >= 0 && openingPage.value < 0) pager.scrollToPage(index)
        openingPage.value = 0
    }
    LaunchedEffect(pager.currentPage) { confirming = false }
    // the wallpaper of the card that was swiped to is decoded in the background, so using it is quick
    LaunchedEffect(pager.settledPage, state.items.size) {
        state.items.getOrNull(pager.settledPage)?.let { viewModel.onPageSettled(it.screen.id) }
    }
    // a new screen: the pager glides to it while its card animates in
    LaunchedEffect(state.items.size, state.loaded) {
        if (!state.loaded) return@LaunchedEffect
        if (knownCount >= 0 && state.items.size > knownCount && state.addedId >= 0) {
            val index = state.items.indexOfFirst { it.screen.id == state.addedId }
            if (index >= 0) pager.animateScrollToPage(index, animationSpec = tween(320, easing = FastOutSlowInEasing))
        }
        knownCount = state.items.size
    }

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
                val caption = stringResource(
                    if (current.screen.id == state.activeId) R.string.screens_caption_in_use else R.string.screens_caption_tap,
                    shown + 1,
                    state.items.size
                )
                AnimatedContent(
                    targetState = caption,
                    transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) },
                    modifier = Modifier.padding(vertical = 8.dp),
                    label = "caption"
                ) { text ->
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnInkMuted,
                        textAlign = TextAlign.Center
                    )
                }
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
                        val id = item.screen.id
                        // a new card grows in, a deleted card shrinks and fades out
                        val entering = remember(id) { Animatable(if (id == state.addedId) 0f else 1f) }
                        LaunchedEffect(id) {
                            if (entering.value < 1f) entering.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
                        }
                        val leaving by animateFloatAsState(if (removing == id) 0f else 1f, tween(240, easing = FastOutSlowInEasing), label = "leaving")
                        Box(
                            Modifier
                                .width(cardWidth)
                                .height(cardWidth / aspect)
                                .graphicsLayer {
                                    val presence = entering.value * leaving
                                    val s = (1f - 0.08f * offset) * (0.84f + 0.16f * presence)
                                    scaleX = s
                                    scaleY = s
                                    // alpha only while a card is created or deleted: a see-through layer over the clock views is an extra pass per frame
                                    alpha = presence
                                }
                                .clickable(enabled = removing == null) {
                                    if (page != pager.currentPage) scope.launch { pager.animateScrollToPage(page) }
                                    else viewModel.onUse(item.screen.id, dark)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            ScreenCard(item, item.screen.id == state.activeId, dark, viewModel)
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
                                if (removing != null) return@AppButton
                                if (!confirming) confirming = true
                                else {
                                    confirming = false
                                    val id = current.screen.id
                                    val index = state.items.indexOfFirst { it.screen.id == id }
                                    val neighbour = if (index < state.items.lastIndex) index + 1 else index - 1
                                    removing = id
                                    scope.launch {
                                        // the card fades out while the pager glides to its neighbour, then it is removed
                                        launch { pager.animateScrollToPage(neighbour, animationSpec = tween(260, easing = FastOutSlowInEasing)) }
                                        delay(260)
                                        viewModel.onDelete(id, dark)
                                        removing = null
                                    }
                                }
                            }) {
                                Text(
                                    stringResource(if (confirming) R.string.screens_confirm else R.string.action_delete),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (confirming) Negative else OnInk
                                )
                            }
                        }
                    }
                    AppButton(onClick = { viewModel.onCustomise(current.screen.id, dark, onEdit) }, tint = Accent) {
                        Text(stringResource(R.string.screens_customise), style = MaterialTheme.typography.labelLarge, color = onTint(Accent))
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
            BusyOverlay(state.busy, stringResource(R.string.screen_applying))
        }
    )
}

@Composable
private fun ScreenCard(item: ScreenItem, active: Boolean, dark: Boolean, viewModel: ScreensViewModel) {
    val outer = LocalWallpaper.current
    val screen = item.screen
    // every card shows its own wallpaper (library picture or the screen's snapshot); the screen in use shows the live one
    // as soon as it has loaded (`outer` is a key, so the card updates by itself)
    val wallpaper by produceState<ImageBitmap?>(null, screen.id, screen.wallKey, dark, active, outer) {
        value = (if (active) outer else null) ?: viewModel.wallpaper(screen, dark, CARD_PIXELS)?.asImageBitmap() ?: value
    }
    // using a screen: the card settles with a small spring
    val bump = remember { Animatable(1f) }
    LaunchedEffect(active) {
        if (active) {
            bump.snapTo(0.95f)
            bump.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        }
    }
    CompositionLocalProvider(LocalWallpaper provides wallpaper, LocalDepth provides null) {
        LockscreenPreview(
            face = item.face,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = bump.value
                    scaleY = bump.value
                },
            cornerRadius = 28.dp,
            animateChanges = false
        ) {
            AnimatedVisibility(
                visible = active,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 0.8f),
                exit = fadeOut(tween(120)) + scaleOut(tween(160), targetScale = 0.8f)
            ) {
                Text(
                    stringResource(R.string.screens_in_use),
                    style = MaterialTheme.typography.labelLarge,
                    color = onTint(Accent),
                    modifier = Modifier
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

package com.drdisagree.xmorphclock.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.drdisagree.xmorphclock.R
import com.drdisagree.xmorphclock.domain.model.AppWidgetOption
import com.drdisagree.xmorphclock.ui.components.GlassDialogFrame
import com.drdisagree.xmorphclock.ui.components.MarqueeText
import com.drdisagree.xmorphclock.ui.components.fadingEdges
import com.drdisagree.xmorphclock.ui.theme.OnInk
import com.drdisagree.xmorphclock.ui.theme.OnInkMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppWidgetPickerDialog(
    visible: Boolean,
    options: List<AppWidgetOption>?,
    preview: suspend (String) -> Bitmap?,
    onPick: (AppWidgetOption) -> Unit,
    onDismiss: () -> Unit
) {
    GlassDialogFrame(visible, onDismiss) {
        Text(
            stringResource(R.string.app_widgets_title),
            style = MaterialTheme.typography.titleLarge,
            color = OnInk,
            modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 4.dp)
        )
        AnimatedContent(
            targetState = options,
            transitionSpec = { fadeIn(tween(FADE_MS)) togetherWith fadeOut(tween(FADE_MS)) },
            contentKey = { it == null },
            label = "appWidgets"
        ) { list ->
            when {
                list == null -> Box(Modifier.fillMaxWidth().height(LOADING_HEIGHT))
                list.isEmpty() -> Text(
                    stringResource(R.string.app_widgets_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnInkMuted,
                    modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 12.dp, bottom = 28.dp)
                )
                else -> AppWidgetGroups(list, preview, onPick)
            }
        }
    }
}

@Composable
private fun AppWidgetGroups(options: List<AppWidgetOption>, preview: suspend (String) -> Bitmap?, onPick: (AppWidgetOption) -> Unit) {
    val groups = remember(options) { options.groupBy { it.packageName }.values.toList() }
    val list = rememberLazyListState()
    LazyColumn(
        state = list,
        modifier = Modifier
            .heightIn(max = LIST_MAX)
            .fadingEdges(list, Orientation.Vertical),
        contentPadding = PaddingValues(bottom = 20.dp)
    ) {
        items(groups, key = { it.first().packageName }) { group ->
            Column {
                Text(
                    group.first().appName,
                    style = MaterialTheme.typography.labelLarge,
                    color = OnInkMuted,
                    modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 16.dp, bottom = 8.dp)
                )
                val row = rememberLazyListState()
                LazyRow(
                    state = row,
                    modifier = Modifier.fadingEdges(row, Orientation.Horizontal),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(group, key = { it.provider }) { option -> AppWidgetCard(option, preview) { onPick(option) } }
                }
            }
        }
    }
}

@Composable
private fun AppWidgetCard(option: AppWidgetOption, load: suspend (String) -> Bitmap?, onClick: () -> Unit) {
    val preview by produceState<ImageBitmap?>(null, option.provider) {
        value = load(option.provider)?.let { bitmap -> withContext(Dispatchers.Default) { bitmap.asImageBitmap().also { it.prepareToDraw() } } }
    }
    val shown by animateFloatAsState(if (preview != null) 1f else 0f, tween(FADE_MS), label = "preview")
    val width = (PREVIEW_HEIGHT * option.aspect).coerceIn(MIN_WIDTH, MAX_WIDTH)
    Column(
        Modifier
            .width(width)
            .clip(CardShape)
            .clickable(role = Role.Button, onClick = onClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(PREVIEW_HEIGHT)
                .clip(CardShape)
                .background(OnInk.copy(alpha = PREVIEW_FILL)),
            contentAlignment = Alignment.Center
        ) {
            preview?.let {
                Image(it, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(PREVIEW_HEIGHT).alpha(shown))
            }
        }
        MarqueeText(
            option.label,
            style = MaterialTheme.typography.labelLarge,
            color = OnInk,
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 8.dp),
            alignment = Alignment.CenterStart
        )
        Text(
            stringResource(R.string.app_widget_cells, option.columns, option.rows),
            style = MaterialTheme.typography.labelMedium,
            color = OnInkMuted,
            modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 6.dp)
        )
    }
}

private val CardShape = RoundedCornerShape(16.dp)
private val PREVIEW_HEIGHT = 96.dp
private val MIN_WIDTH = 96.dp
private val MAX_WIDTH = 220.dp
private val LIST_MAX = 520.dp
private val LOADING_HEIGHT = 160.dp
private const val PREVIEW_FILL = 0.06f
private const val FADE_MS = 220

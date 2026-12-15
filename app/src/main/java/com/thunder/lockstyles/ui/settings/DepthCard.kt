package com.thunder.lockstyles.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.thunder.lockstyles.R
import com.thunder.lockstyles.domain.model.CutoutSettings
import com.thunder.lockstyles.domain.model.DepthSettings
import com.thunder.lockstyles.domain.model.DepthStatus
import com.thunder.lockstyles.domain.model.ModelDownload
import com.thunder.lockstyles.ui.components.ModelDownloadBlock
import com.thunder.lockstyles.ui.components.AppSlider
import com.thunder.lockstyles.ui.components.AppSwitch
import com.thunder.lockstyles.ui.components.LocalBackdrop
import com.thunder.lockstyles.ui.components.StatusGlyph
import com.thunder.lockstyles.ui.components.StatusTone
import com.thunder.lockstyles.ui.components.toneTextColor
import com.thunder.lockstyles.ui.theme.Accent
import com.thunder.lockstyles.ui.theme.OnInk
import com.thunder.lockstyles.ui.theme.OnInkMuted
import com.kyant.backdrop.backdrops.emptyBackdrop
import kotlin.math.roundToInt

@Composable
fun DepthCard(
    settings: DepthSettings,
    status: DepthStatus,
    download: ModelDownload,
    opacity: Float,
    onEnabledChange: (Boolean) -> Unit,
    onOpacityDrag: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onWidgetsFrontChange: (Boolean) -> Unit,
    onCutoutChange: (CutoutSettings) -> Unit,
    onRetry: () -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit
) {
    val ready = download.ready
    val cutout = settings.cutout
    var sensitivity by remember(cutout.sensitivity) { mutableFloatStateOf(cutout.sensitivity) }
    var edge by remember(cutout.edge) { mutableFloatStateOf(cutout.edge) }
    var softness by remember(cutout.softness) { mutableFloatStateOf(cutout.softness) }
    fun applyCutout() = onCutoutChange(CutoutSettings(sensitivity, edge, softness))
    AnimatedVisibility(
        visible = !ready,
        enter = fadeIn(tween(240)) + expandVertically(tween(320)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(280))
    ) {
        Column(Modifier.padding(bottom = 12.dp)) {
            GlassCard {
                ModelDownloadBlock(download, onDownload, onPause, Modifier.padding(vertical = 18.dp))
            }
        }
    }
    GlassCard {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(enabled = ready, interactionSource = null, indication = null, role = Role.Switch) { onEnabledChange(!settings.enabled) }
                .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.depth_switch), style = MaterialTheme.typography.titleSmall, color = OnInk)
                if (!ready) {
                    Text(stringResource(R.string.depth_model_locked), style = MaterialTheme.typography.bodySmall, color = OnInkMuted)
                } else AnimatedContent(
                    targetState = status,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                    label = "depthStatus"
                ) { current ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (current != DepthStatus.OFF && depthToneOf(current) == StatusTone.BUSY) StatusGlyph(StatusTone.BUSY, size = 12.dp)
                        Text(
                            stringResource(depthStatusLabel(current)),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (current == DepthStatus.OFF) OnInkMuted else toneTextColor(depthToneOf(current))
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            AppSwitch(settings.enabled && ready, { if (ready) onEnabledChange(it) }, modifier = Modifier.alpha(if (ready) 1f else LOCKED_ALPHA), backdrop = emptyBackdrop())
        }
        AnimatedVisibility(
            visible = ready && (status == DepthStatus.NO_SUBJECT || status == DepthStatus.UNAVAILABLE),
            enter = fadeIn(tween(240)) + expandVertically(tween(320)),
            exit = fadeOut(tween(160)) + shrinkVertically(tween(280))
        ) {
            Box(Modifier.padding(start = 20.dp, bottom = 8.dp)) {
                Text(
                    stringResource(R.string.action_retry),
                    style = MaterialTheme.typography.labelLarge,
                    color = Accent,
                    modifier = Modifier
                        .clickable(role = Role.Button, onClick = onRetry)
                        .padding(vertical = 6.dp)
                )
            }
        }
    }
    AnimatedVisibility(
        visible = settings.enabled && ready,
        enter = fadeIn(tween(240)) + expandVertically(tween(320)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(280))
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(interactionSource = null, indication = null, role = Role.Switch) { onWidgetsFrontChange(!settings.widgetsFront) }
                        .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.depth_widgets_front), style = MaterialTheme.typography.titleSmall, color = OnInk)
                        Text(stringResource(R.string.depth_widgets_front_summary), style = MaterialTheme.typography.bodySmall, color = OnInkMuted)
                    }
                    Spacer(Modifier.width(12.dp))
                    AppSwitch(settings.widgetsFront, onWidgetsFrontChange, backdrop = emptyBackdrop())
                }
            }
            GlassCard {
                Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.depth_opacity),
                        style = MaterialTheme.typography.titleSmall,
                        color = OnInk,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        stringResource(R.string.percent_value, (opacity * PERCENT).roundToInt()),
                        style = MaterialTheme.typography.labelLarge,
                        color = OnInk
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AppSlider(
                        value = opacity,
                        onValueChange = onOpacityDrag,
                        valueRange = MIN_OPACITY..1f,
                        backdrop = LocalBackdrop.current,
                        onValueChangeFinished = { onOpacityChange(opacity) }
                    )
                }
            }
            GlassCard {
                Text(
                    stringResource(R.string.depth_cutout),
                    style = MaterialTheme.typography.titleSmall,
                    color = OnInk,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)
                )
                CutoutSliderRow(R.string.depth_sensitivity, "${(sensitivity * PERCENT).roundToInt()}%", sensitivity, 0f..1f, { sensitivity = it }, ::applyCutout)
                CutoutSliderRow(R.string.depth_edge, signedPercent(edge), edge, -1f..1f, { edge = it }, ::applyCutout)
                CutoutSliderRow(R.string.depth_softness, "${(softness * PERCENT).roundToInt()}%", softness, 0f..1f, { softness = it }, ::applyCutout)
            }
        }
    }
}

@Composable
private fun CutoutSliderRow(
    @StringRes title: Int,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onDrag: (Float) -> Unit,
    onFinished: () -> Unit
) {
    Row(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(title), style = MaterialTheme.typography.bodyMedium, color = OnInkMuted, modifier = Modifier.weight(1f))
        Text(valueLabel, style = MaterialTheme.typography.labelLarge, color = OnInk)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        AppSlider(value = value, onValueChange = onDrag, valueRange = range, backdrop = LocalBackdrop.current, onValueChangeFinished = onFinished)
    }
}

private fun signedPercent(value: Float): String {
    val steps = (value * PERCENT).roundToInt()
    return if (steps > 0) "+$steps" else steps.toString()
}

private const val PERCENT = 100f
private const val LOCKED_ALPHA = 0.4f
private const val MIN_OPACITY = 0.1f

internal fun depthStatusLabel(status: DepthStatus): Int = when (status) {
    DepthStatus.OFF -> R.string.depth_summary
    DepthStatus.WAITING -> R.string.depth_status_waiting
    DepthStatus.PREPARING -> R.string.depth_status_preparing
    DepthStatus.EXTRACTING -> R.string.depth_status_extracting
    DepthStatus.READY -> R.string.depth_status_ready
    DepthStatus.NO_SUBJECT -> R.string.depth_status_no_subject
    DepthStatus.UNAVAILABLE -> R.string.depth_status_unavailable
}

internal fun depthToneOf(status: DepthStatus): StatusTone = when (status) {
    DepthStatus.READY -> StatusTone.OK
    DepthStatus.NO_SUBJECT, DepthStatus.UNAVAILABLE -> StatusTone.WARNING
    else -> StatusTone.BUSY
}

package com.thunder.lockstyles.ui.home

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.thunder.lockstyles.R
import com.thunder.lockstyles.domain.model.CutoutSettings
import com.thunder.lockstyles.domain.model.DepthStatus
import com.thunder.lockstyles.ui.components.ModelDownloadBlock
import com.thunder.lockstyles.ui.components.StatusGlyph
import com.thunder.lockstyles.ui.components.StatusTone
import com.thunder.lockstyles.ui.components.fadingEdges
import com.thunder.lockstyles.ui.components.toneTextColor
import com.thunder.lockstyles.ui.editor.ActionRow
import com.thunder.lockstyles.ui.editor.EditorBlock
import com.thunder.lockstyles.ui.editor.RangeSlider
import com.thunder.lockstyles.ui.editor.StateSwitch
import com.thunder.lockstyles.ui.settings.depthStatusLabel
import com.thunder.lockstyles.ui.settings.depthToneOf
import com.thunder.lockstyles.ui.theme.Accent
import com.thunder.lockstyles.ui.theme.OnInk
import com.thunder.lockstyles.ui.theme.OnInkMuted
import kotlin.math.roundToInt

/**
 * The Depth tab of the left segment (Clock | Widgets | Wallpapers | Depth): the subject model download, on / off, subject
 * opacity and the cutout controls. The switch stays off and locked until the model is downloaded. Sliders show their
 * value while dragging and apply when released, because every cutout change re-shapes the subject mask.
 */
@Composable
fun DepthTab(depth: DepthUi, actions: DepthActions, modifier: Modifier = Modifier) {
    val settings = depth.settings
    val status = depth.status
    val ready = depth.download.ready
    val cutout = settings.cutout
    var opacity by remember(settings.opacity) { mutableFloatStateOf(settings.opacity) }
    var sensitivity by remember(cutout.sensitivity) { mutableFloatStateOf(cutout.sensitivity) }
    var edge by remember(cutout.edge) { mutableFloatStateOf(cutout.edge) }
    var softness by remember(cutout.softness) { mutableFloatStateOf(cutout.softness) }
    fun applyCutout() = actions.onCutoutChange(CutoutSettings(sensitivity, edge, softness))

    val list = rememberScrollState()
    Column(
        modifier
            .fillMaxSize()
            .fadingEdges(list, Orientation.Vertical)
            .verticalScroll(list)
            .padding(bottom = 16.dp)
    ) {
        if (!ready) {
            Column(Modifier.padding(top = 18.dp)) {
                ModelDownloadBlock(depth.download, actions.onDownload, actions.onPause)
            }
        }
        EditorBlock(
            stringResource(R.string.depth_switch),
            trailing = { StateSwitch(settings.enabled && ready, actions.onEnabledChange, enabled = ready) }
        ) {
            if (!ready) {
                Text(
                    stringResource(R.string.depth_model_locked),
                    style = MaterialTheme.typography.bodySmall,
                    color = OnInkMuted,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            } else {
                Row(
                    Modifier.padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tone = depthToneOf(status)
                    if (status != DepthStatus.OFF && tone == StatusTone.BUSY) StatusGlyph(StatusTone.BUSY, size = 12.dp)
                    Text(
                        stringResource(depthStatusLabel(status)),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (status == DepthStatus.OFF) OnInkMuted else toneTextColor(tone)
                    )
                }
                if (status == DepthStatus.NO_SUBJECT || status == DepthStatus.UNAVAILABLE) {
                    ActionRow(stringResource(R.string.action_retry), Accent, onClick = actions.onRetry)
                }
            }
        }
        if (!settings.enabled || !ready) return@Column
        EditorBlock(stringResource(R.string.depth_opacity), percent(opacity)) {
            RangeSlider(opacity, MIN_OPACITY..1f, { opacity = it }, onChangeFinished = { actions.onOpacityChange(opacity) })
        }
        EditorBlock(stringResource(R.string.depth_cutout)) {
            Text(
                stringResource(R.string.depth_cutout_hint),
                style = MaterialTheme.typography.bodySmall,
                color = OnInkMuted,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp)
            )
        }
        EditorBlock(stringResource(R.string.depth_sensitivity), percent(sensitivity)) {
            RangeSlider(sensitivity, 0f..1f, { sensitivity = it }, onChangeFinished = ::applyCutout)
        }
        EditorBlock(stringResource(R.string.depth_edge), signed(edge)) {
            RangeSlider(edge, -1f..1f, { edge = it }, onChangeFinished = ::applyCutout)
        }
        EditorBlock(stringResource(R.string.depth_softness), percent(softness)) {
            RangeSlider(softness, 0f..1f, { softness = it }, onChangeFinished = ::applyCutout)
        }
        if (sensitivity != CutoutSettings.DEFAULT_SENSITIVITY || edge != CutoutSettings.DEFAULT_EDGE || softness != CutoutSettings.DEFAULT_SOFTNESS) {
            ActionRow(stringResource(R.string.depth_cutout_reset), OnInk) {
                sensitivity = CutoutSettings.DEFAULT_SENSITIVITY
                edge = CutoutSettings.DEFAULT_EDGE
                softness = CutoutSettings.DEFAULT_SOFTNESS
                applyCutout()
            }
        }
    }
}

private fun percent(value: Float) = "${(value * PERCENT).roundToInt()}%"

private fun signed(value: Float): String {
    val steps = (value * PERCENT).roundToInt()
    return if (steps > 0) "+$steps" else steps.toString()
}

private const val PERCENT = 100f
private const val MIN_OPACITY = 0.1f

package com.thunder.lockstyles.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thunder.lockstyles.R
import com.thunder.lockstyles.domain.model.CutoutSettings
import com.thunder.lockstyles.domain.model.DepthStatus
import com.thunder.lockstyles.ui.components.StatusGlyph
import com.thunder.lockstyles.ui.components.StatusTone
import com.thunder.lockstyles.ui.components.toneTextColor
import com.thunder.lockstyles.ui.settings.depthStatusLabel
import com.thunder.lockstyles.ui.settings.depthToneOf
import com.thunder.lockstyles.ui.theme.Accent
import com.thunder.lockstyles.ui.theme.OnInk
import com.thunder.lockstyles.ui.theme.OnInkMuted
import kotlin.math.roundToInt

/**
 * Depth effect controls inside the editor: on/off, how solid the subject is, and how the cutout is shaped
 * (sensitivity, edge, softness). Sliders show their value while dragging and apply when released, because
 * every cutout change re-shapes the subject mask.
 */
@Composable
fun DepthSection(viewModel: EditorViewModel) {
    val settings by viewModel.depthSettings.collectAsStateWithLifecycle()
    val status by viewModel.depthStatus.collectAsStateWithLifecycle()
    val cutout = settings.cutout
    var opacity by remember(settings.opacity) { mutableFloatStateOf(settings.opacity) }
    var sensitivity by remember(cutout.sensitivity) { mutableFloatStateOf(cutout.sensitivity) }
    var edge by remember(cutout.edge) { mutableFloatStateOf(cutout.edge) }
    var softness by remember(cutout.softness) { mutableFloatStateOf(cutout.softness) }
    fun applyCutout() = viewModel.onDepthCutoutChange(CutoutSettings(sensitivity, edge, softness))

    Column(Modifier.fillMaxWidth()) {
        PanelHeading(stringResource(R.string.section_depth))
        EditorBlock(
            stringResource(R.string.depth_switch),
            trailing = { StateSwitch(settings.enabled, viewModel::onDepthEnabledChange) }
        ) {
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
                ActionRow(stringResource(R.string.action_retry), Accent, onClick = viewModel::onDepthRetry)
            }
        }
        if (!settings.enabled) return@Column
        EditorBlock(stringResource(R.string.depth_opacity), percent(opacity)) {
            RangeSlider(opacity, MIN_OPACITY..1f, { opacity = it }, onChangeFinished = { viewModel.onDepthOpacityChange(opacity) })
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

@Composable
private fun PanelHeading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleLarge,
        color = OnInk,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp)
    )
}

private fun percent(value: Float) = "${(value * PERCENT).roundToInt()}%"

private fun signed(value: Float): String {
    val steps = (value * PERCENT).roundToInt()
    return if (steps > 0) "+$steps" else steps.toString()
}

private const val PERCENT = 100f
private const val MIN_OPACITY = 0.1f

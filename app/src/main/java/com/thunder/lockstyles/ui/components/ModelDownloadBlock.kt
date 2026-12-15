package com.thunder.lockstyles.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.thunder.lockstyles.R
import com.thunder.lockstyles.domain.model.ModelDownload
import com.thunder.lockstyles.domain.model.ModelDownload.Phase
import com.thunder.lockstyles.ui.theme.Accent
import com.thunder.lockstyles.ui.theme.OnInk
import com.thunder.lockstyles.ui.theme.OnInkMuted
import com.thunder.lockstyles.ui.theme.onTint

/**
 * The download of the subject model, shown wherever the depth effect can be turned on: progress, Pause / Resume and the
 * state it will continue from. It matches the "Thunder Intelligence" notification.
 */
@Composable
fun ModelDownloadBlock(download: ModelDownload, onDownload: () -> Unit, onPause: () -> Unit, modifier: Modifier = Modifier) {
    val start = rememberStartDownload(onDownload)
    val megabytes = 1024L * 1024L
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.depth_model_title), style = MaterialTheme.typography.labelLarge, color = OnInkMuted)
        when (download.phase) {
            Phase.IDLE, Phase.READY -> Text(stringResource(R.string.depth_model_hint), style = MaterialTheme.typography.bodySmall, color = OnInkMuted)
            Phase.VERIFYING -> Text(stringResource(R.string.depth_model_verifying), style = MaterialTheme.typography.bodySmall, color = OnInk)
            Phase.DOWNLOADING -> Text(
                if (download.total > 0) {
                    stringResource(R.string.depth_model_progress, download.percent, (download.downloaded / megabytes).toInt(), (download.total / megabytes).toInt())
                } else stringResource(R.string.depth_model_starting),
                style = MaterialTheme.typography.bodySmall,
                color = OnInk
            )
            Phase.PAUSED -> Text(stringResource(R.string.depth_model_paused_at, download.percent), style = MaterialTheme.typography.bodySmall, color = OnInk)
            Phase.FAILED -> Text(stringResource(R.string.depth_model_failed_at, download.percent), style = MaterialTheme.typography.bodySmall, color = OnInk)
        }
        if (download.phase != Phase.IDLE) {
            val track = OnInk.copy(alpha = TRACK_ALPHA)
            val bar = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
            if (download.phase == Phase.VERIFYING || (download.phase == Phase.DOWNLOADING && download.total <= 0)) {
                LinearProgressIndicator(modifier = bar, color = Accent, trackColor = track)
            } else {
                LinearProgressIndicator(progress = { download.fraction }, modifier = bar, color = Accent, trackColor = track, drawStopIndicator = {})
            }
        }
        if (download.phase != Phase.VERIFYING) {
            Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                val label = when (download.phase) {
                    Phase.DOWNLOADING -> R.string.depth_action_pause
                    Phase.PAUSED, Phase.FAILED -> R.string.depth_action_resume
                    else -> R.string.depth_action_download
                }
                AppButton(
                    onClick = if (download.phase == Phase.DOWNLOADING) onPause else start,
                    tint = Accent,
                    height = 44.dp,
                    horizontalPadding = 24.dp
                ) {
                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = onTint(Accent))
                }
            }
        }
    }
}

/** Asks for the notification permission first (the progress notification needs it), then starts whatever the answer is. */
@Composable
private fun rememberStartDownload(onDownload: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onDownload() }
    return remember(context, launcher, onDownload) {
        {
            val needed = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            if (needed) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else onDownload()
        }
    }
}

private const val TRACK_ALPHA = 0.14f

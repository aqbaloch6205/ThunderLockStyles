package com.drdisagree.xmorphclock.ui.home

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.drdisagree.xmorphclock.R
import com.drdisagree.xmorphclock.ui.components.DialogButton
import com.drdisagree.xmorphclock.ui.components.GlassDialogFrame
import com.drdisagree.xmorphclock.ui.theme.OnInk
import com.drdisagree.xmorphclock.ui.theme.OnInkMuted

@Composable
fun SmartspacerDialog(visible: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    GlassDialogFrame(visible, onDismiss) {
        Text(
            stringResource(R.string.smartspacer_dialog_title),
            style = MaterialTheme.typography.titleLarge,
            color = OnInk,
            modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 8.dp)
        )
        Text(
            stringResource(R.string.smartspacer_dialog_message),
            style = MaterialTheme.typography.bodyMedium,
            color = OnInkMuted,
            modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 4.dp, bottom = 12.dp)
        )
        STEPS.forEachIndexed { index, step -> SmartspacerStep(index + 1, stringResource(step)) }
        Row(
            Modifier
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DialogButton(stringResource(R.string.action_cancel), primary = false, onClick = onDismiss, modifier = Modifier.weight(1f))
            DialogButton(stringResource(R.string.smartspacer_dialog_confirm), primary = true, onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, SMARTSPACER_RELEASES.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                onDismiss()
            }, modifier = Modifier.weight(1f))
        }
    }
}

private val STEPS = listOf(
    R.string.smartspacer_step_install,
    R.string.smartspacer_step_cards,
    R.string.smartspacer_step_add,
    R.string.smartspacer_step_allow
)

private const val SMARTSPACER_RELEASES = "https://github.com/KieronQuinn/Smartspacer/releases/latest"

package com.drdisagree.xmorphclock.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.drdisagree.xmorphclock.R
import com.drdisagree.xmorphclock.ui.components.DialogButton
import com.drdisagree.xmorphclock.ui.components.GlassDialogFrame
import com.drdisagree.xmorphclock.ui.theme.OnInk
import com.drdisagree.xmorphclock.ui.theme.OnInkMuted

@Composable
fun LyricsNetworkDialog(visible: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    GlassDialogFrame(visible, onDismiss) {
        Text(
            stringResource(R.string.lyrics_network_dialog_title),
            style = MaterialTheme.typography.titleLarge,
            color = OnInk,
            modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 8.dp)
        )
        Text(
            stringResource(R.string.lyrics_network_dialog_message),
            style = MaterialTheme.typography.bodyMedium,
            color = OnInkMuted,
            modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp)
        )
        Row(
            Modifier
                .padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DialogButton(stringResource(R.string.action_cancel), primary = false, onClick = onDismiss, modifier = Modifier.weight(1f))
            DialogButton(stringResource(R.string.lyrics_network_dialog_confirm), primary = true, onClick = onConfirm, modifier = Modifier.weight(1f))
        }
    }
}

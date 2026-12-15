package com.thunder.lockstyles.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.thunder.lockstyles.ui.theme.Accent
import com.thunder.lockstyles.ui.theme.FlatSurface
import com.thunder.lockstyles.ui.theme.OnInk

/**
 * A progress that holds the screen while the system rebuilds its colours and the launcher (like the OEM "applying" dialogs):
 * touches and Back are held, so the person waits on a clear signal instead of watching the stutter.
 */
@Composable
fun BusyOverlay(visible: Boolean, label: String, modifier: Modifier = Modifier) {
    BackHandler(enabled = visible) {}
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(200))
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.38f))
                .clickable(interactionSource = null, indication = null) {},
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(visible = visible, enter = scaleIn(tween(220), initialScale = 0.9f), exit = scaleOut(tween(160), targetScale = 0.95f)) {
                Column(
                    Modifier
                        .background(FlatSurface, RoundedCornerShape(24.dp))
                        .padding(horizontal = 32.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(Modifier.size(36.dp), color = Accent, strokeWidth = 3.dp)
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnInk,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        }
    }
}

package com.drdisagree.xmorphclock.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.drdisagree.xmorphclock.ui.theme.Negative
import com.drdisagree.xmorphclock.ui.theme.OnInk
import com.drdisagree.xmorphclock.ui.theme.Surface
import com.drdisagree.xmorphclock.ui.theme.Warning

@Composable
fun StatusPill(text: String, tone: StatusTone, modifier: Modifier = Modifier) {
    val surface = Surface
    val target = when (tone) {
        StatusTone.WARNING -> Warning.copy(alpha = surface.alpha)
        StatusTone.ERROR -> Negative.copy(alpha = surface.alpha)
        else -> surface
    }
    val chip by animateColorAsState(target, tween(COLOR_MS), label = "pillChip")
    Row(
        modifier
            .height(32.dp)
            .glass(LocalBackdrop.current, CircleShape, tint = { chip })
            .padding(start = 10.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusGlyph(tone, size = 14.dp)
        Text(text, style = MaterialTheme.typography.labelMedium, color = OnInk)
    }
}

private const val COLOR_MS = 260

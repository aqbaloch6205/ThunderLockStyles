package com.thunder.lockstyles.ui.about

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.thunder.lockstyles.BuildConfig
import com.thunder.lockstyles.R
import com.thunder.lockstyles.ui.components.AppIcon
import com.thunder.lockstyles.ui.components.LocalBackdrop
import com.thunder.lockstyles.ui.components.PageScaffold
import com.thunder.lockstyles.ui.components.glass
import com.thunder.lockstyles.ui.components.openUrl
import com.thunder.lockstyles.ui.theme.Accent
import com.thunder.lockstyles.ui.theme.OnInk
import com.thunder.lockstyles.ui.theme.OnInkFaint
import com.thunder.lockstyles.ui.theme.OnInkMuted

@Composable
fun AboutScreen(onBack: () -> Unit, onOpenLicenses: () -> Unit) {
    val context = LocalContext.current
    val developerUrl = stringResource(R.string.developer_url)
    val sourceUrl = stringResource(R.string.source_url)
    val supportUrl = stringResource(R.string.support_url)
    val githubUrl = stringResource(R.string.qcloud_github_url)
    val telegramUrl = stringResource(R.string.qcloud_telegram_url)
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    PageScaffold(stringResource(R.string.action_about), onBack) {
        item(key = "identity") { Entrance(entered, 0) { Identity() } }
        item(key = "links") {
            Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                    Entrance(entered, 1, Modifier.weight(1f)) {
                        LinkTile(R.drawable.ic_code, stringResource(R.string.about_github), stringResource(R.string.about_github_hint)) { openUrl(context, githubUrl) }
                    }
                    Entrance(entered, 2, Modifier.weight(1f)) {
                        LinkTile(R.drawable.ic_export, stringResource(R.string.about_telegram), stringResource(R.string.about_telegram_hint)) { openUrl(context, telegramUrl) }
                    }
                }
                Entrance(entered, 3) {
                    LinkTile(R.drawable.ic_coffee, stringResource(R.string.about_support), stringResource(R.string.about_support_hint)) { openUrl(context, supportUrl) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
                    Entrance(entered, 4, Modifier.weight(1f)) {
                        LinkTile(R.drawable.ic_kind_mine, stringResource(R.string.about_developer), stringResource(R.string.about_developer_name)) { openUrl(context, developerUrl) }
                    }
                    Entrance(entered, 5, Modifier.weight(1f)) {
                        LinkTile(R.drawable.ic_code, stringResource(R.string.about_source), stringResource(R.string.about_source_hint)) { openUrl(context, sourceUrl) }
                    }
                }
                Entrance(entered, 6) {
                    LinkTile(R.drawable.ic_document, stringResource(R.string.licenses), stringResource(R.string.about_licenses_hint), onOpenLicenses)
                }
            }
        }
        item(key = "credit") {
            Entrance(entered, 7) {
                Text(
                    stringResource(R.string.about_credit),
                    style = MaterialTheme.typography.bodySmall,
                    color = OnInkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, start = 12.dp, end = 12.dp)
                )
            }
        }
        item(key = "footer") {
            Entrance(entered, 8) {
                Text(
                    stringResource(R.string.about_footer),
                    style = MaterialTheme.typography.labelMedium,
                    color = OnInkFaint,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 28.dp, bottom = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun Entrance(entered: Boolean, index: Int, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val progress by animateFloatAsState(
        if (entered) 1f else 0f,
        tween(ENTER_MS, delayMillis = index * STAGGER_MS, easing = Emphasized),
        label = "entrance"
    )
    Box(
        modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * with(density) { ENTER_SHIFT.toPx() }
        }
    ) { content() }
}

@Composable
private fun Identity() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(64.dp).clip(IconShape), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .requiredSize(96.dp)
                    .background(Brush.linearGradient(listOf(Color(0xFF6F8DFF), Color(0xFF8B5CF6)), Offset.Zero, Offset.Infinite))
            )
            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(96.dp))
        }
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = OnInk,
            modifier = Modifier.padding(top = 14.dp)
        )
        Text(
            stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.labelMedium,
            color = OnInkMuted,
            modifier = Modifier
                .padding(top = 8.dp)
                .glass(LocalBackdrop.current, CircleShape)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        )
        Text(
            stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = OnInkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 14.dp, start = 24.dp, end = 24.dp)
        )
        Text(
            stringResource(R.string.about_crafted_by),
            style = MaterialTheme.typography.titleSmall,
            color = Accent,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp)
        )
    }
}

@Composable
private fun LinkTile(@DrawableRes icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, tween(PRESS_MS), label = "press")
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .glass(LocalBackdrop.current, TileShape)
            .clip(TileShape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(18.dp)
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Accent.copy(alpha = ICON_FILL)),
            contentAlignment = Alignment.Center
        ) {
            AppIcon(icon, tint = Accent, size = 20.dp)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = OnInk, maxLines = 1, modifier = Modifier.padding(top = 18.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = OnInkMuted, maxLines = 1)
    }
}

private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val TileShape = RoundedCornerShape(28.dp)
private val IconShape = RoundedCornerShape(18.dp)
private val TILE_GAP = 12.dp
private val ENTER_SHIFT = 24.dp
private const val ENTER_MS = 520
private const val STAGGER_MS = 70
private const val PRESS_MS = 160
private const val PRESSED_SCALE = 0.96f
private const val ICON_FILL = 0.16f

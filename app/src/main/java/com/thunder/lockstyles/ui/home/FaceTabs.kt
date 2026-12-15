package com.thunder.lockstyles.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thunder.lockstyles.R
import com.thunder.lockstyles.ui.components.AppIcon
import com.thunder.lockstyles.ui.components.AppTab
import com.thunder.lockstyles.ui.components.AppTabs
import com.thunder.lockstyles.ui.components.LocalBackdrop
import com.thunder.lockstyles.ui.theme.OnInk
import com.thunder.lockstyles.ui.theme.OnInkMuted

@Composable
fun FaceTabs(selected: FaceTab, onSelect: (FaceTab) -> Unit, height: Dp, modifier: Modifier = Modifier) {
    AppTabs(
        selectedIndex = selected.ordinal,
        onSelected = { onSelect(FaceTab.entries[it]) },
        backdrop = LocalBackdrop.current,
        tabsCount = FaceTab.entries.size,
        height = height,
        modifier = modifier
    ) {
        FaceTab.entries.forEach { tab ->
            val label = stringResource(tabLabel(tab))
            val tint by animateColorAsState(if (tab == selected) OnInk else OnInkMuted, label = "tabTint")
            AppTab(onClick = { onSelect(tab) }, modifier = Modifier.semantics { contentDescription = label }) {
                AppIcon(tabIcon(tab), tint = tint, size = ICON_SIZE)
            }
        }
    }
}

private fun tabIcon(tab: FaceTab): Int = when (tab) {
    FaceTab.CLOCK -> R.drawable.ic_kind_clock
    FaceTab.WIDGETS -> R.drawable.ic_kind_widgets
    FaceTab.WALLPAPERS -> R.drawable.ic_kind_wallpaper
    FaceTab.DEPTH -> R.drawable.ic_depth
}

private val ICON_SIZE = 18.dp

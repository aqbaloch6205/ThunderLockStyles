package com.thunder.lockstyles.ui.editor

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thunder.lockstyles.R
import com.thunder.lockstyles.domain.model.EditScope
import com.thunder.lockstyles.ui.components.AppTab
import com.thunder.lockstyles.ui.components.AppTabs
import com.thunder.lockstyles.ui.components.FitText
import com.thunder.lockstyles.ui.components.LocalBackdrop
import com.thunder.lockstyles.ui.theme.OnInk

@Composable
fun EditorScopeTabs(
    scope: EditScope,
    onScopeChange: (EditScope) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    smallEnabled: Boolean = true
) {
    AppTabs(
        selectedIndex = scope.ordinal,
        onSelected = { onScopeChange(EditScope.entries[it]) },
        backdrop = LocalBackdrop.current,
        tabsCount = EditScope.entries.size,
        height = height,
        modifier = modifier,
        enabled = { smallEnabled || it != EditScope.SMALL.ordinal }
    ) {
        EditScope.entries.forEach { entry ->
            val enabled = smallEnabled || entry != EditScope.SMALL
            AppTab(onClick = { onScopeChange(entry) }, enabled = enabled) {
                FitText(
                    stringResource(scopeLabel(entry)),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (enabled) OnInk else OnInk.copy(alpha = DISABLED_ALPHA),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

private const val DISABLED_ALPHA = 0.38f

private fun scopeLabel(scope: EditScope): Int = when (scope) {
    EditScope.LARGE -> R.string.scope_large
    EditScope.SMALL -> R.string.scope_small
    EditScope.AOD -> R.string.scope_aod
}

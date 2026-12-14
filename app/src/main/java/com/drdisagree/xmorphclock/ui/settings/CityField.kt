package com.drdisagree.xmorphclock.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.drdisagree.xmorphclock.R
import com.drdisagree.xmorphclock.domain.model.CityMatch
import com.drdisagree.xmorphclock.ui.components.AppIcon
import com.drdisagree.xmorphclock.ui.theme.Accent
import com.drdisagree.xmorphclock.ui.theme.OnInk
import com.drdisagree.xmorphclock.ui.theme.OnInkMuted

@Composable
fun CityField(
    value: String,
    region: String,
    suggestions: List<CityMatch>,
    notFound: Boolean,
    onQuery: (String) -> Unit,
    onCommit: (String) -> Unit,
    onPick: (CityMatch) -> Unit
) {
    var text by remember(value) { mutableStateOf(value) }
    var focused by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val editing = text.trim() != value
    val pending = editing && text.isNotBlank()
    val listed = focused && editing && suggestions.isNotEmpty()
    fun commit() {
        onCommit(text)
        focus.clearFocus()
    }
    Column {
        Row(
            Modifier
                .padding(start = 16.dp, end = 16.dp, top = 8.dp)
                .fillMaxWidth()
                .height(44.dp)
                .clip(CircleShape)
                .background(OnInk.copy(alpha = CITY_FIELD_FILL))
                .padding(start = 18.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (text.isEmpty()) {
                    Text(stringResource(R.string.weather_city), style = MaterialTheme.typography.bodyMedium, color = OnInkMuted)
                }
                BasicTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        onQuery(it)
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = OnInk),
                    cursorBrush = SolidColor(Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { if (text.isNotBlank()) commit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focused = it.isFocused }
                )
            }
            AnimatedVisibility(
                visible = pending,
                enter = fadeIn(tween(180)) + scaleIn(tween(220), initialScale = 0.6f),
                exit = fadeOut(tween(140)) + scaleOut(tween(180), targetScale = 0.6f)
            ) {
                Box(
                    Modifier
                        .padding(start = 8.dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Accent)
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.action_save)) { commit() },
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(R.drawable.ic_check, tint = Color.White, size = 18.dp)
                }
            }
        }
        AnimatedVisibility(
            visible = listed,
            enter = fadeIn(tween(200)) + expandVertically(tween(280)),
            exit = fadeOut(tween(140)) + shrinkVertically(tween(220))
        ) {
            Column(
                Modifier
                    .padding(start = 16.dp, end = 16.dp, top = 6.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(OnInk.copy(alpha = CITY_FIELD_FILL))
                    .padding(vertical = 4.dp)
            ) {
                suggestions.forEach { city ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) {
                                text = city.name
                                onPick(city)
                                focus.clearFocus()
                            }
                            .padding(horizontal = 18.dp, vertical = 8.dp)
                    ) {
                        Text(city.name, style = MaterialTheme.typography.bodyMedium, color = OnInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (city.region.isNotEmpty()) {
                            Text(city.region, style = MaterialTheme.typography.bodySmall, color = OnInkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
        AnimatedVisibility(visible = !listed && !editing && !notFound && region.isNotEmpty()) {
            Text(
                region,
                style = MaterialTheme.typography.bodySmall,
                color = OnInkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 34.dp, end = 20.dp, top = 6.dp)
            )
        }
        AnimatedVisibility(visible = notFound) {
            Text(
                stringResource(R.string.weather_city_not_found),
                style = MaterialTheme.typography.bodySmall,
                color = OnInkMuted,
                modifier = Modifier.padding(start = 34.dp, end = 20.dp, top = 6.dp)
            )
        }
    }
}

private const val CITY_FIELD_FILL = 0.08f

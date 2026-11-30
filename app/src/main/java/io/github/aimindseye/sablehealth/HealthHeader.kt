package io.github.aimindseye.sablehealth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun HeaderBrand(
    title: String,
    subtitle: String,
    compactQ25: Boolean,
    scopeAction: (() -> Unit)?,
    modifier: Modifier,
) {
    val titleStyle = if (compactQ25) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
    val subtitleStyle = if (compactQ25) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall
    val interactive =
        if (scopeAction == null) {
            modifier
        } else {
            modifier.sizeIn(minHeight = 48.dp).testTag("m3-source-selector").clickable(onClick = scopeAction)
        }
    Column(interactive) {
        Text(title, style = titleStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            subtitle,
            style = subtitleStyle,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun FocusButton(
    label: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier =
            modifier
                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                .onFocusChanged { focused = it.isFocused }
                .then(r7FocusOutline(focused, colors.primary, MaterialTheme.shapes.small))
                .clickable(onClick = onClick)
                .focusable(),
        color = if (selected) colors.surfaceVariant else colors.surface,
        shape = MaterialTheme.shapes.small,
    ) {
        Box(
            Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.primary else colors.onSurface,
            )
        }
    }
}

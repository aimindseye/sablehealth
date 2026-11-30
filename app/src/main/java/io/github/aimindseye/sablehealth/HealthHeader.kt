package io.github.aimindseye.sablehealth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private const val Q25_HEADER_ACTION_WIDTH_DP = 76

internal data class HeaderActions(
    val onBack: (() -> Unit)?,
    val onSources: () -> Unit,
    val onSettings: () -> Unit,
    val onRefresh: (() -> Unit)? = null,
    val iconChrome: Boolean = false,
    val onSourceFilter: (() -> Unit)? = null,
)

@Composable
internal fun HealthHeader(
    title: String,
    subtitle: String,
    compactQ25: Boolean,
    actions: HeaderActions,
) {
    Column(
        Modifier.fillMaxWidth().padding(
            horizontal = 10.dp,
            vertical = if (compactQ25) 0.dp else 4.dp,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            actions.onBack?.let { goBack ->
                if (actions.iconChrome) {
                    R6IconButton("Back", R.drawable.ic_r6_back, goBack)
                } else {
                    FocusButton("←", goBack, modifier = Modifier.width(48.dp))
                }
            }
            HeaderBrand(title, subtitle, compactQ25, actions.onSourceFilter, Modifier.weight(1f))
            if (actions.iconChrome) {
                actions.onRefresh?.let { R6IconButton("Refresh", R.drawable.ic_r6_refresh, it) }
                R6IconButton("Sources", R.drawable.ic_r6_sources, actions.onSources)
                R6IconButton("Settings", R.drawable.ic_r6_settings, actions.onSettings)
            } else if (compactQ25) {
                // Constrain the row's actions before measuring the weighted brand column.
                // A full-width child in an unbounded Row used to hide the brand and Settings.
                Q25ChromeButton(
                    "Sources",
                    actions.onSources,
                    modifier = Modifier.width(Q25_HEADER_ACTION_WIDTH_DP.dp),
                )
                Q25ChromeButton(
                    "Settings",
                    actions.onSettings,
                    modifier = Modifier.width(Q25_HEADER_ACTION_WIDTH_DP.dp),
                )
            } else {
                FocusButton("Sources", actions.onSources)
                FocusButton("Settings", actions.onSettings)
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun HeaderBrand(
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

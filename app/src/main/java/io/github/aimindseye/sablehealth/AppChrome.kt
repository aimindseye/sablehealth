package io.github.aimindseye.sablehealth

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.sp
import io.github.aimindseye.sablehealth.core.DeviceProfile

@Composable
internal fun HealthAppContent(
    state: SableAppState,
    profile: DeviceProfile,
    foreground: Boolean = true,
) {
    CompositionLocalProvider(
        LocalM3Mappings provides state.m3.mappings,
        LocalM3Foreground provides foreground,
    ) {
        HealthAppBody(state, profile)
    }
}

@Composable
private fun HealthAppBody(
    state: SableAppState,
    profile: DeviceProfile,
) {
    var showSources by remember { mutableStateOf(false) }
    val dashboardOnQ25 =
        profile == DeviceProfile.Q25 && state.page == Page.MAIN && state.section == Section.DASHBOARD
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (state.page != Page.MAIN) {
            R7aSubscreen(state, profile)
            return@Column
        }
        HealthHeader(
            title =
                if (profile == DeviceProfile.Q25 || state.page == Page.MAIN) {
                    "Sable Health"
                } else {
                    state.page.name
                        .lowercase()
                        .replaceFirstChar(Char::uppercaseChar)
                },
            subtitle = healthSubtitle(state, profile, dashboardOnQ25),
            compactQ25 = profile == DeviceProfile.Q25,
            actions =
                HeaderActions(
                    onBack = if (state.page == Page.MAIN) null else state::back,
                    onSources = { state.page = Page.SOURCES },
                    onSettings = { state.page = Page.SETTINGS },
                    onRefresh = if (state.live && state.page == Page.MAIN) state::refreshLive else null,
                    iconChrome = state.live,
                    onSourceFilter = if (state.live) ({ showSources = true }) else null,
                ),
        )
        Box(Modifier.weight(1f)) {
            RefreshableHealthPage(state, profile)
        }
        if (state.page == Page.MAIN) {
            BottomTabs(state.section, profile == DeviceProfile.Q25, state.live) { state.section = it }
        }
    }
    if (showSources && state.live && state.page == Page.MAIN && LocalM3Foreground.current) {
        M3ScopeDialog(state) { showSources = false }
    }
}

private fun healthSubtitle(
    state: SableAppState,
    profile: DeviceProfile,
    dashboardOnQ25: Boolean,
): String =
    if (state.live && state.page == Page.MAIN) {
        liveHeaderStatus(state)
    } else if (dashboardOnQ25) {
        when {
            state.live -> "DASHBOARD · REAL DATA"
            state.demo -> "DASHBOARD · DEMO"
            else -> "DASHBOARD · NO RECORDS"
        }
    } else if (profile == DeviceProfile.Q25 && state.page != Page.MAIN) {
        state.page.name + " · " + profile.label
    } else if (state.live) {
        "REAL DATA · ${profile.label}"
    } else if (state.demo) {
        "DEMO DATA · ${profile.label}"
    } else {
        "NO RECORDS IMPORTED · ${profile.label}"
    }

private fun liveHeaderStatus(state: SableAppState): String {
    val window = state.liveHealth.snapshot?.window
    val status =
        when {
            state.liveHealth.loading -> "Refreshing"
            state.liveHealth.failed -> "Refresh failed"
            window != null -> "Checked ${localTime(window.now, window.zone)}"
            else -> "Not loaded"
        }
    return "${state.m3.scopeLabel()} ▾ · $status"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RefreshableHealthPage(
    state: SableAppState,
    profile: DeviceProfile,
) {
    if (state.live && state.page == Page.MAIN) {
        PullToRefreshBox(isRefreshing = state.liveHealth.loading, onRefresh = state::refreshLive) {
            ScrollableHealthPage(state, profile)
        }
    } else {
        ScrollableHealthPage(state, profile)
    }
}

@Composable
internal fun ScrollableHealthPage(
    state: SableAppState,
    profile: DeviceProfile,
) {
    val scroll = rememberScrollState()
    LaunchedEffect(
        state.page,
        state.section,
        state.modeFor(state.section),
        state.r6.detailMetric(state.section),
        state.widgetBrowsing,
    ) {
        scroll.scrollTo(0)
    }
    val expanded = d1ExpandedSquare()
    val padding = if (profile == DeviceProfile.Q25) 2.dp else 4.dp
    BoxWithConstraints(Modifier.fillMaxSize().testTag("d1-page-viewport")) {
        val body = if (expanded && constraints.hasBoundedHeight) (maxHeight - padding * 2).coerceAtLeast(0.dp) else 0.dp
        CompositionLocalProvider(LocalD1BodyHeight provides body) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .padding(horizontal = 10.dp, vertical = padding),
                verticalArrangement = Arrangement.spacedBy(if (profile == DeviceProfile.Q25) 4.dp else 7.dp),
            ) {
                HealthPage(state, profile)
            }
        }
    }
}

@Composable
private fun HealthPage(
    state: SableAppState,
    profile: DeviceProfile,
) {
    when (state.page) {
        Page.MAIN -> {
            if (state.live) {
                LiveHealthPage(state, showRefresh = false)
            } else {
                Dashboard(state, profile == DeviceProfile.Q25)
                if (state.section == Section.MOVE) M2HeartRateCalculator()
            }
        }
        Page.SOURCES -> SourcesPage(state)
        Page.SOURCE_DETAIL -> SourceDetailPage(state)
        Page.SOURCE_PRIVACY -> SourcePrivacyPage()
        Page.M1_DISCOVERY -> M1DiscoveryPage(state.discovery, appState = state)
        Page.SETTINGS -> SettingsPage(state, profile)
        Page.WIDGETS -> WidgetPickerPage(state)
        Page.PHONE_INPUT -> PhoneInputPage(state, profile)
        Page.SETTINGS_PRIVACY -> SettingsPrivacyPage()
        Page.HELP -> HelpPage(profile, state::back)
        else -> R7aAdditionalPage(state)
    }
}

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
    val titleStyle = if (compactQ25) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
    val subtitleStyle = if (compactQ25) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall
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
            val scopeAction = actions.onSourceFilter
            val brand = Modifier.weight(1f)
            val interactive =
                if (scopeAction == null) {
                    brand
                } else {
                    brand.sizeIn(minHeight = 48.dp).testTag("m3-source-selector").clickable(onClick = scopeAction)
                }
            Column(interactive) {
                Text(
                    title,
                    style = titleStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    subtitle,
                    style = subtitleStyle,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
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

private const val Q25_HEADER_ACTION_WIDTH_DP = 76
private const val Q25_TOUCH_HEIGHT_DP = 48
private const val Q25_VISUAL_HEIGHT_DP = 36
private const val Q25_CHROME_TEXT_SP = 12

/** Tighter visual pill with a full 48dp hit target for touch, trackpad and accessibility. */
@Composable
private fun Q25ChromeButton(
    label: String,
    onClick: () -> Unit,
    selected: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .sizeIn(minWidth = 48.dp, minHeight = Q25_TOUCH_HEIGHT_DP.dp)
                .onFocusChanged { focused = it.isFocused }
                .clickable(onClick = onClick)
                .focusable(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(Q25_VISUAL_HEIGHT_DP.dp)
                    .then(r7FocusOutline(focused, colors.primary, MaterialTheme.shapes.small)),
            shape = MaterialTheme.shapes.small,
            color = if (selected) colors.surfaceVariant else colors.surface,
        ) {
            Box(Modifier.padding(horizontal = 3.dp), contentAlignment = Alignment.Center) {
                Text(
                    label,
                    fontSize = Q25_CHROME_TEXT_SP.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (selected) colors.primary else colors.onSurface,
                )
            }
        }
    }
}

@Composable
private fun BottomTabs(
    active: Section,
    compactQ25: Boolean,
    iconChrome: Boolean,
    onClick: (Section) -> Unit,
) {
    if (iconChrome) {
        R6BottomTabs(active, onClick)
        return
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    BoxWithConstraints {
        val compact = maxWidth < 310.dp
        val modifier =
            if (compact) {
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            } else {
                Modifier.fillMaxWidth()
            }
        Row(
            modifier.padding(
                horizontal = if (compactQ25) 1.dp else 4.dp,
                vertical = if (compactQ25) 0.dp else 2.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Section.entries.forEach { tab ->
                if (compactQ25) {
                    Q25ChromeButton(
                        label = tab.title,
                        onClick = { onClick(tab) },
                        selected = tab == active,
                        modifier = if (compact) Modifier else Modifier.weight(1f),
                    )
                } else {
                    FocusButton(
                        label = tab.title,
                        onClick = { onClick(tab) },
                        selected = tab == active,
                        modifier = if (compact) Modifier else Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

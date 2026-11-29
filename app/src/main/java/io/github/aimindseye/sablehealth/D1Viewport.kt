package io.github.aimindseye.sablehealth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private const val EXPANDED_MIN_DP = 520f
private const val MAX_SQUARE_RATIO = 1.12f
private const val MAX_EXPANDED_FONT = 1.3f

/** Presentation policy only: measured window, not manufacturer or model. */
internal fun expandedSquare(
    widthDp: Float,
    heightDp: Float,
    fontScale: Float,
): Boolean =
    widthDp >= EXPANDED_MIN_DP &&
        heightDp >= EXPANDED_MIN_DP &&
        widthDp <= heightDp * MAX_SQUARE_RATIO &&
        heightDp <= widthDp * MAX_SQUARE_RATIO &&
        fontScale <= MAX_EXPANDED_FONT

@Composable
internal fun d1ExpandedSquare(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    val font = LocalConfiguration.current.fontScale
    return with(LocalDensity.current) {
        expandedSquare(size.width.toDp().value, size.height.toDp().value, font)
    }
}

/** Body bounds after safe insets, app header and navigation, before the scroll modifier. */
internal val LocalD1BodyHeight = compositionLocalOf { 0.dp }

private const val DASHBOARD_RESERVE_DP = 52
private const val HERO_SHARE = .42f
private const val WIDE_SHARE = .31f
private const val COMPACT_SHARE = .27f
private const val OVERVIEW_RESERVE_DP = 64
private const val MOVE_CALCULATOR_RESERVE_DP = 56
private const val OVERVIEW_ROWS = 3
private const val OVERVIEW_READING_DP = 68
private const val TIMELINE_RESERVE_DP = 215
private const val DONUT_RESERVE_DP = 160

internal data class D1DashboardHeights(
    val hero: Dp,
    val wide: Dp,
    val compact: Dp,
)

/** Minimums rather than exact heights: long readings can still grow and scroll. */
internal fun d1DashboardHeights(body: Dp): D1DashboardHeights {
    val rows = (body - DASHBOARD_RESERVE_DP.dp).coerceAtLeast(0.dp)
    return D1DashboardHeights(
        hero = maxOf(140.dp, rows * HERO_SHARE),
        wide = maxOf(94.dp, rows * WIDE_SHARE),
        compact = maxOf(68.dp, rows * COMPACT_SHARE),
    )
}

internal fun d1OverviewHeight(
    body: Dp,
    move: Boolean,
): Dp {
    val reserve = OVERVIEW_RESERVE_DP + if (move) MOVE_CALCULATOR_RESERVE_DP else 0
    return ((body - reserve.dp) / OVERVIEW_ROWS).coerceAtLeast(0.dp)
}

internal fun d1OverviewPlotHeight(row: Dp): Dp = (row - OVERVIEW_READING_DP.dp).coerceAtLeast(0.dp)

internal fun d1SleepPlotHeight(
    body: Dp,
    timeline: Boolean,
    extra: Dp = 0.dp,
): Dp {
    val reserve = if (timeline) TIMELINE_RESERVE_DP else DONUT_RESERVE_DP
    val minimum = if (timeline) 172.dp else 148.dp
    return maxOf(minimum, body - reserve.dp - extra)
}

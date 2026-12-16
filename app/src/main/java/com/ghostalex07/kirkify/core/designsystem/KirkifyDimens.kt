package com.ghostalex07.kirkify.core.designsystem

import androidx.compose.ui.unit.dp

/** Constrained spacing rhythm used across the studio UI. */
object KirkifySpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 28.dp
    val xxl = 36.dp
    val huge = 48.dp
}

/** Constrained corner shapes: small controls, cards, sheets, pills. */
object KirkifyRadius {
    val small = 12.dp
    val medium = 18.dp
    val large = 24.dp
    val pill = 50
}

/** Small elevation system; shadows communicate selection only. */
object KirkifyElevation {
    val none = 0.dp
    val selected = 8.dp
}

object KirkifyLayout {
    val minimumTouchTarget = 48.dp
    val maxHomeContentWidth = 760.dp
    val maxReadingWidth = 680.dp
    val compactWidth = 360.dp
    val twoPaneBreakpoint = 640.dp
    val expandedBreakpoint = 840.dp
}

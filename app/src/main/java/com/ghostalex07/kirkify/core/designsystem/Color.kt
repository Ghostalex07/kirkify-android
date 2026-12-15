package com.ghostalex07.kirkify.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

val Ink = Color(0xFF0F0D0A)
val InkRaised = Color(0xFF18140F)
val InkSoft = Color(0xFF211B14)
val Cream = Color(0xFFF3EADB)
val CreamDim = Color(0xFFC9BCA7)
val Sand = Color(0xFFA2947F)
val Line = Color(0xFF352D23)
val Lime = Color(0xFFC8F25A)
val LimeDeep = Color(0xFF9BC42E)
val Coral = Color(0xFFFF735E)
val CoralDeep = Color(0xFFCB4C3B)

val KirkifyColorScheme = darkColorScheme(
    primary = Lime,
    onPrimary = Ink,
    primaryContainer = Lime,
    onPrimaryContainer = Ink,
    inversePrimary = LimeDeep,
    secondary = Coral,
    onSecondary = Ink,
    secondaryContainer = InkSoft,
    onSecondaryContainer = Cream,
    tertiary = Cream,
    onTertiary = Ink,
    background = Ink,
    onBackground = Cream,
    surface = InkRaised,
    onSurface = Cream,
    surfaceVariant = InkSoft,
    onSurfaceVariant = CreamDim,
    surfaceTint = Lime,
    inverseSurface = Cream,
    inverseOnSurface = Ink,
    error = Coral,
    onError = Ink,
    errorContainer = CoralDeep,
    onErrorContainer = Cream,
    outline = Line,
    outlineVariant = Line,
    scrim = Ink,
)

package com.ghostalex07.kirkify.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ghostalex07.kirkify.R

/**
 * Display headlines are brand expression, not body copy. Cap their rendered
 * size under large accessibility font scales so heroes stay proportional and
 * never crowd out the primary workflow; body/label text still scales fully.
 */
@Composable
fun cappedDisplayStyle(base: TextStyle, maxRenderedSp: Float): TextStyle {
    val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    val baseSize = base.fontSize.value
    val capped = if (fontScale > 1f) minOf(baseSize, maxRenderedSp / fontScale) else baseSize
    val ratio = if (baseSize > 0f && base.lineHeight.value > 0f) base.lineHeight.value / baseSize else 1f
    return base.copy(
        fontSize = capped.sp,
        lineHeight = (capped * ratio).sp,
    )
}

val BricolageDisplay = FontFamily(
    Font(R.font.bricolage_display_black, FontWeight.Black),
    Font(R.font.bricolage_display_bold, FontWeight.Bold),
)

val BricolageText = FontFamily(
    Font(R.font.bricolage_text_regular, FontWeight.Normal),
    Font(R.font.bricolage_text_medium, FontWeight.Medium),
    Font(R.font.bricolage_text_semibold, FontWeight.SemiBold),
    Font(R.font.bricolage_display_bold, FontWeight.Bold),
)

val KirkifyTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = BricolageDisplay,
        fontWeight = FontWeight.Black,
        fontSize = 64.sp,
        lineHeight = 60.sp,
        letterSpacing = (-2.8).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = BricolageDisplay,
        fontWeight = FontWeight.Black,
        fontSize = 48.sp,
        lineHeight = 45.sp,
        letterSpacing = (-2.0).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = BricolageDisplay,
        fontWeight = FontWeight.Black,
        fontSize = 38.sp,
        lineHeight = 37.sp,
        letterSpacing = (-1.4).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = BricolageDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 33.sp,
        letterSpacing = (-1.0).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = BricolageDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.7).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = BricolageDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = BricolageText,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = BricolageText,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = BricolageText,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BricolageText,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.05.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BricolageText,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = BricolageText,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.15.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = BricolageText,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.6.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = BricolageText,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.1.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = BricolageText,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
        letterSpacing = 1.4.sp,
    ),
)

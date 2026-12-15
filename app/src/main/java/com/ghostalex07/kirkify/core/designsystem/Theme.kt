package com.ghostalex07.kirkify.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KirkifyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun KirkifyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KirkifyColorScheme,
        typography = KirkifyTypography,
        shapes = KirkifyShapes,
        content = content,
    )
}

/**
 * Warm studio backdrop: a lime wash from the top, a coral low light and a
 * faint ruled texture. Deliberately static so it never distracts from motion
 * in the content.
 */
@Composable
fun StudioBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Ink)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Lime.copy(alpha = 0.11f), Color.Transparent),
                        center = Offset(size.width * 0.18f, -size.height * 0.02f),
                        radius = size.width * 0.95f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Coral.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.94f, size.height * 0.82f),
                        radius = size.width * 0.85f,
                    ),
                )
                val step = 44.dp.toPx()
                var y = step
                while (y < size.height) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.022f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f,
                    )
                    y += step
                }
            },
        content = content,
    )
}

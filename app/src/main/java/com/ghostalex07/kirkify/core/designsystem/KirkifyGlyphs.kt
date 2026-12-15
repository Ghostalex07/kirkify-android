package com.ghostalex07.kirkify.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun InfoGlyph(modifier: Modifier = Modifier, color: Color = Cream) {
    Canvas(modifier.size(22.dp)) {
        val stroke = 1.5.dp.toPx()
        drawCircle(color, radius = size.minDimension * 0.42f, style = Stroke(stroke))
        drawCircle(color, radius = 1.3.dp.toPx(), center = Offset(size.width / 2f, size.height * 0.32f))
        drawLine(
            color = color,
            start = Offset(size.width / 2f, size.height * 0.46f),
            end = Offset(size.width / 2f, size.height * 0.70f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun BackGlyph(modifier: Modifier = Modifier, color: Color = Cream) {
    Canvas(modifier.size(22.dp)) {
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.78f, size.height * 0.5f),
            end = Offset(size.width * 0.22f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.22f, size.height * 0.5f),
            end = Offset(size.width * 0.44f, size.height * 0.28f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.22f, size.height * 0.5f),
            end = Offset(size.width * 0.44f, size.height * 0.72f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun ArrowRightGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val stroke = 2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.18f, size.height * 0.5f),
            end = Offset(size.width * 0.82f, size.height * 0.5f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.82f, size.height * 0.5f),
            end = Offset(size.width * 0.60f, size.height * 0.28f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.82f, size.height * 0.5f),
            end = Offset(size.width * 0.60f, size.height * 0.72f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun CheckGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(14.dp)) {
        val stroke = 2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(size.width * 0.16f, size.height * 0.54f),
            end = Offset(size.width * 0.42f, size.height * 0.80f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(size.width * 0.42f, size.height * 0.80f),
            end = Offset(size.width * 0.86f, size.height * 0.22f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun PhotoGlyph(modifier: Modifier = Modifier, color: Color = Cream) {
    Canvas(modifier.size(22.dp)) {
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.10f, size.height * 0.16f),
            size = Size(size.width * 0.80f, size.height * 0.68f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
            style = Stroke(stroke),
        )
        drawCircle(
            color = color,
            radius = size.width * 0.07f,
            center = Offset(size.width * 0.66f, size.height * 0.36f),
        )
        val path = Path().apply {
            moveTo(size.width * 0.16f, size.height * 0.76f)
            lineTo(size.width * 0.40f, size.height * 0.50f)
            lineTo(size.width * 0.56f, size.height * 0.66f)
            lineTo(size.width * 0.68f, size.height * 0.55f)
            lineTo(size.width * 0.84f, size.height * 0.76f)
        }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun CameraGlyph(modifier: Modifier = Modifier, color: Color = Cream) {
    Canvas(modifier.size(22.dp)) {
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width * 0.08f, size.height * 0.28f),
            size = Size(size.width * 0.84f, size.height * 0.54f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()),
            style = Stroke(stroke),
        )
        val bump = Path().apply {
            moveTo(size.width * 0.30f, size.height * 0.28f)
            lineTo(size.width * 0.38f, size.height * 0.16f)
            lineTo(size.width * 0.62f, size.height * 0.16f)
            lineTo(size.width * 0.70f, size.height * 0.28f)
        }
        drawPath(bump, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(
            color = color,
            radius = size.width * 0.16f,
            center = Offset(size.width * 0.5f, size.height * 0.55f),
            style = Stroke(stroke),
        )
    }
}

/**
 * Original, abstract "casting mark" artwork. No portrait, photograph or
 * third-party likeness is used: the seed changes eye spacing and mouth
 * geometry so each tile has its own small character.
 */
@Composable
fun FaceMark(
    seed: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val stroke = 1.4.dp.toPx()

        val headW = w * 0.46f
        val headH = h * 0.52f
        val headTop = h * 0.10f
        drawOval(
            color = color.copy(alpha = 0.12f),
            topLeft = Offset(cx - headW / 2f, headTop),
            size = Size(headW, headH),
        )
        drawOval(
            color = color.copy(alpha = 0.62f),
            topLeft = Offset(cx - headW / 2f, headTop),
            size = Size(headW, headH),
            style = Stroke(stroke),
        )

        val shoulderTop = h * 0.66f
        drawArc(
            color = color.copy(alpha = 0.40f),
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(cx - w * 0.38f, shoulderTop),
            size = Size(w * 0.76f, h * 0.42f),
            style = Stroke(stroke, cap = StrokeCap.Round),
        )

        val eyeY = headTop + headH * (0.38f + (seed % 3) * 0.025f)
        val gap = headW * (0.20f + (seed % 4) * 0.018f)
        val eyeRadius = 1.5.dp.toPx()
        drawCircle(color, eyeRadius, Offset(cx - gap, eyeY))
        drawCircle(color, eyeRadius, Offset(cx + gap, eyeY))

        val mouthY = headTop + headH * 0.68f
        val mouthWidth = headW * 0.24f
        val bend = ((seed % 3) - 1) * 2.2.dp.toPx()
        val mouth = Path().apply {
            moveTo(cx - mouthWidth, mouthY)
            quadraticTo(cx, mouthY + bend, cx + mouthWidth, mouthY)
        }
        drawPath(
            path = mouth,
            color = color,
            style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

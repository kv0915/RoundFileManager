package com.kv0915.roundfilemanager.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun FolderIcon(
    tint: Color = Color(0xFF81D4FA),
    size: Dp = 22.dp
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.1f, h * 0.25f)
            lineTo(w * 0.42f, h * 0.25f)
            lineTo(w * 0.52f, h * 0.36f)
            lineTo(w * 0.9f, h * 0.36f)
            lineTo(w * 0.9f, h * 0.80f)
            lineTo(w * 0.1f, h * 0.80f)
            close()
        }
        drawPath(
            path = path,
            color = tint.copy(alpha = 0.22f)
        )
        drawPath(
            path = path,
            color = tint,
            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun FileTypeIcon(
    extension: String,
    size: Dp = 22.dp
) {
    val tint = when {
        extension in setOf("txt", "md", "json", "log") -> Color(0xFFA5D6A7)
        extension in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp") -> Color(0xFFCE93D8)
        extension == "apk" -> Color(0xFFFFCC80)
        else -> Color(0xFF90A4AE)
    }
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            color = tint.copy(alpha = 0.15f),
            topLeft = Offset(w * 0.18f, h * 0.12f),
            size = Size(w * 0.64f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.18f, h * 0.12f),
            size = Size(w * 0.64f, h * 0.76f),
            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f),
            style = Stroke(width = w * 0.08f)
        )
        // Minimalist inner lines
        drawLine(
            color = tint,
            start = Offset(w * 0.33f, h * 0.42f),
            end = Offset(w * 0.67f, h * 0.42f),
            strokeWidth = w * 0.07f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.33f, h * 0.60f),
            end = Offset(w * 0.56f, h * 0.60f),
            strokeWidth = w * 0.07f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun WifiTransferIcon(
    tint: Color = Color(0xFF81D4FA),
    size: Dp = 20.dp
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = w * 0.09f
        // Up/Down transfer arrows
        drawLine(
            color = tint,
            start = Offset(w * 0.35f, h * 0.78f),
            end = Offset(w * 0.35f, h * 0.22f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.20f, h * 0.38f),
            end = Offset(w * 0.35f, h * 0.22f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.38f),
            end = Offset(w * 0.35f, h * 0.22f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )

        drawLine(
            color = tint,
            start = Offset(w * 0.65f, h * 0.22f),
            end = Offset(w * 0.65f, h * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.50f, h * 0.62f),
            end = Offset(w * 0.65f, h * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.80f, h * 0.62f),
            end = Offset(w * 0.65f, h * 0.78f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

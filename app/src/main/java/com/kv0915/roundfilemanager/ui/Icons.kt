package com.kv0915.roundfilemanager.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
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
    Spacer(
        modifier = Modifier
            .size(size)
            .drawWithCache {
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
                val fill = tint.copy(alpha = 0.22f)
                val stroke = Stroke(width = w * 0.08f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                onDrawBehind {
                    drawPath(path = path, color = fill)
                    drawPath(path = path, color = tint, style = stroke)
                }
            }
    )
}

@Composable
fun FileTypeIcon(
    extension: String,
    size: Dp = 22.dp
) {
    val tint = when (extension) {
        "txt", "md", "json", "log", "xml", "csv", "ini", "conf" -> Color(0xFFA5D6A7)
        "jpg", "jpeg", "png", "webp", "gif", "bmp" -> Color(0xFFCE93D8)
        "epub", "pdf" -> Color(0xFF80CBC4)
        "apk" -> Color(0xFFFFCC80)
        else -> Color(0xFF90A4AE)
    }
    Spacer(
        modifier = Modifier
            .size(size)
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val topLeft = Offset(w * 0.18f, h * 0.12f)
                val rectSize = Size(w * 0.64f, h * 0.76f)
                val corner = CornerRadius(w * 0.1f, w * 0.1f)
                val fill = tint.copy(alpha = 0.15f)
                val stroke = Stroke(width = w * 0.08f)
                val line1Start = Offset(w * 0.33f, h * 0.42f)
                val line1End = Offset(w * 0.67f, h * 0.42f)
                val line2Start = Offset(w * 0.33f, h * 0.60f)
                val line2End = Offset(w * 0.56f, h * 0.60f)
                val lineStroke = w * 0.07f
                onDrawBehind {
                    drawRoundRect(color = fill, topLeft = topLeft, size = rectSize, cornerRadius = corner)
                    drawRoundRect(color = tint, topLeft = topLeft, size = rectSize, cornerRadius = corner, style = stroke)
                    drawLine(color = tint, start = line1Start, end = line1End, strokeWidth = lineStroke, cap = StrokeCap.Round)
                    drawLine(color = tint, start = line2Start, end = line2End, strokeWidth = lineStroke, cap = StrokeCap.Round)
                }
            }
    )
}

@Composable
fun WifiTransferIcon(
    tint: Color = Color(0xFF81D4FA),
    size: Dp = 20.dp
) {
    Spacer(
        modifier = Modifier
            .size(size)
            .drawWithCache {
                val w = this.size.width
                val h = this.size.height
                val stroke = w * 0.09f
                onDrawBehind {
                    drawLine(tint, Offset(w * 0.35f, h * 0.78f), Offset(w * 0.35f, h * 0.22f), stroke, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.20f, h * 0.38f), Offset(w * 0.35f, h * 0.22f), stroke, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.50f, h * 0.38f), Offset(w * 0.35f, h * 0.22f), stroke, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.65f, h * 0.22f), Offset(w * 0.65f, h * 0.78f), stroke, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.50f, h * 0.62f), Offset(w * 0.65f, h * 0.78f), stroke, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.80f, h * 0.62f), Offset(w * 0.65f, h * 0.78f), stroke, StrokeCap.Round)
                }
            }
    )
}

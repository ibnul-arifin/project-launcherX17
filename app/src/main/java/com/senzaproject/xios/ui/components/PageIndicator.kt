package com.senzaproject.xios.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Titik halaman; titik pertama berupa kaca pembesar (Today/Spotlight), seperti iOS. */
@Composable
fun PageIndicator(pagerState: PagerState, modifier: Modifier = Modifier) {
    val n = pagerState.pageCount
    Canvas(modifier.size(width = (n * 14).dp, height = 14.dp)) {
        val dp = 1.dp.toPx()
        val pos = pagerState.currentPage + pagerState.currentPageOffsetFraction
        val slot = size.width / n
        for (i in 0 until n) {
            val near = (1f - abs(i - pos)).coerceIn(0f, 1f)
            val cx = (i + 0.5f) * slot
            val cy = size.height / 2f
            val alpha = 0.38f + 0.62f * near
            val color = Color.White.copy(alpha = alpha)
            val r = (3f + 1.3f * near) * dp
            if (i == 0) {
                val lens = r * 0.95f
                drawCircle(color, lens, Offset(cx - lens * 0.2f, cy - lens * 0.2f), style = Stroke(width = 1.4f * dp))
                drawLine(
                    color,
                    Offset(cx + lens * 0.45f, cy + lens * 0.45f),
                    Offset(cx + lens * 1.2f, cy + lens * 1.2f),
                    strokeWidth = 1.4f * dp,
                    cap = StrokeCap.Round
                )
            } else {
                drawCircle(color, r, Offset(cx, cy))
            }
        }
    }
}

@Composable
fun ClearGlyph(color: Color, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 18.dp) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        drawCircle(color.copy(alpha = color.alpha * 0.45f), s * 0.5f, Offset(s * 0.5f, s * 0.5f))
        val stroke = s * 0.09f
        drawLine(Color.Black.copy(alpha = 0.7f), Offset(s * 0.35f, s * 0.35f), Offset(s * 0.65f, s * 0.65f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(Color.Black.copy(alpha = 0.7f), Offset(s * 0.65f, s * 0.35f), Offset(s * 0.35f, s * 0.65f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun SlidersGlyph(color: Color, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 20.dp) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val stroke = s * 0.09f
        drawLine(color, Offset(s * 0.16f, s * 0.34f), Offset(s * 0.84f, s * 0.34f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(s * 0.16f, s * 0.68f), Offset(s * 0.84f, s * 0.68f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawCircle(color, s * 0.11f, Offset(s * 0.38f, s * 0.34f))
        drawCircle(color, s * 0.11f, Offset(s * 0.64f, s * 0.68f))
    }
}

/** Kaca pembesar kecil (digambar sendiri, tanpa dependensi ikon). */
@Composable
fun SearchGlyph(color: Color, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 18.dp) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val stroke = s * 0.11f
        drawCircle(color, s * 0.30f, Offset(s * 0.42f, s * 0.42f), style = Stroke(width = stroke))
        drawLine(color, Offset(s * 0.66f, s * 0.66f), Offset(s * 0.90f, s * 0.90f), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

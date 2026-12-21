package com.senzaproject.xios.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.data.IconShape
import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.ui.theme.LocalLook
import com.senzaproject.xios.ui.theme.LocalSettings
import kotlin.math.min
import kotlin.math.roundToInt

private val fallbackColor = Color(0xFF3A3A3C)

private fun iconColor(bitmap: ImageBitmap?): Color {
    if (bitmap == null) return fallbackColor
    val src = bitmap.asAndroidBitmap()
    val w = src.width
    val h = src.height
    if (w < 8 || h < 8) return fallbackColor
    val x0 = w / 5
    val x1 = w - w / 5 - 1
    val y0 = h / 5
    val y1 = h - h / 5 - 1
    var r = 0L
    var g = 0L
    var b = 0L
    var n = 0L
    for (iy in 0 until 8) {
        for (ix in 0 until 8) {
            val px = src.getPixel(x0 + (x1 - x0) * ix / 7, y0 + (y1 - y0) * iy / 7)
            if (android.graphics.Color.alpha(px) > 200) {
                r += android.graphics.Color.red(px)
                g += android.graphics.Color.green(px)
                b += android.graphics.Color.blue(px)
                n++
            }
        }
    }
    if (n == 0L) return fallbackColor
    return Color(android.graphics.Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt()))
}

@Composable
fun AppMorph(
    app: AppInfo,
    from: Rect,
    progress: () -> Float,
    containerW: Float,
    containerH: Float
) {
    val settings = LocalSettings.current
    val accent = LocalLook.current.accent.toArgb()
    val px = from.width.roundToInt().coerceIn(48, 256)
    val bitmap by produceState<ImageBitmap?>(
        Graph.icons.peek(app, px, settings.iconShape, settings.iconMode, accent),
        app.key, px, settings.iconShape, settings.iconMode, accent
    ) {
        value = Graph.icons.peek(app, px, settings.iconShape, settings.iconMode, accent)
            ?: Graph.icons.load(app, px, settings.iconShape, settings.iconMode, accent)
    }
    val color = remember(bitmap) { iconColor(bitmap) }
    val startFactor = when (settings.iconShape) {
        IconShape.CIRCLE -> 0.5f
        IconShape.TEARDROP, IconShape.LEAF, IconShape.ARCH, IconShape.FLOWER -> 0.42f
        IconShape.HEXAGON, IconShape.OCTAGON, IconShape.PETAL, IconShape.PETAL_FLIP, IconShape.SHIELD -> 0.3f
        IconShape.ORIGINAL -> 0.12f
        else -> 0.225f
    }

    Canvas(Modifier.fillMaxSize()) {
        val p = progress().coerceAtLeast(0f)
        val t = p.coerceAtMost(1f)
        val left = from.left * (1f - p)
        val top = from.top * (1f - p)
        val right = from.right + (containerW - from.right) * p
        val bottom = from.bottom + (containerH - from.bottom) * p
        val startRadius = min(from.width, from.height) * startFactor
        val endRadius = 44.dp.toPx()
        val radius = startRadius + (endRadius - startRadius) * t
        val fill = (t * 3f).coerceIn(0f, 1f)
        drawRoundRect(
            color = color.copy(alpha = fill),
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            cornerRadius = CornerRadius(radius, radius)
        )
        val img = bitmap
        if (img != null) {
            val glyphEnd = min(containerW, containerH) * 0.3f
            val glyph = from.width + (glyphEnd - from.width) * (t * 1.5f).coerceIn(0f, 1f)
            val cx = (left + right) / 2f
            val cy = (top + bottom) / 2f
            drawImage(
                image = img,
                dstOffset = IntOffset((cx - glyph / 2f).roundToInt(), (cy - glyph / 2f).roundToInt()),
                dstSize = IntSize(glyph.roundToInt(), glyph.roundToInt()),
                alpha = 1f - 0.55f * t
            )
        }
    }
}

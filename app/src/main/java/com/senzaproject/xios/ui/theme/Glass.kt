package com.senzaproject.xios.ui.theme

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max

/**
 * Satu-satunya komponen efek Liquid Glass. Lapisan:
 * blur (potongan backdrop bersama) -> tint -> sorotan atas -> highlight tepi 1dp -> bayangan lembut.
 * Tanpa blur (perangkat low-end / hemat daya / dimatikan), jatuh ke gradien semi-transparan.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    tint: Float = 1f,
    elevation: Dp = 12.dp,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val look = LocalLook.current
    val backdrop = LocalBackdrop.current
    var pos by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .onGloballyPositioned { pos = it.positionInRoot() }
            .clip(shape)
            .drawBehind {
                val useBackdrop = look.blurOn && backdrop != null
                if (useBackdrop && backdrop != null) {
                    drawBackdropRegion(backdrop, pos)
                } else {
                    drawRect(Color.Black.copy(alpha = 0.22f))
                }
                if (look.wallpaperBright) drawRect(Color.Black.copy(alpha = 0.14f))
                val base = if (look.dark) 0.10f else 0.26f
                drawRect(Color.White.copy(alpha = (base * tint).coerceIn(0f, 0.7f)))
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = (0.16f * tint).coerceIn(0f, 0.5f)), Color.Transparent),
                        endY = size.height * 0.65f
                    )
                )
            }
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.28f))
                ),
                shape
            ),
        content = content
    )
}

private fun DrawScope.drawBackdropRegion(b: Backdrop, pos: Offset) {
    val img = b.image
    val kx = img.width / b.virtualW
    val ky = img.height / b.virtualH
    val sx = ((pos.x - b.dx()) * kx).toInt().coerceIn(0, max(0, img.width - 1))
    val sy = ((pos.y + b.offsetY) * ky).toInt().coerceIn(0, max(0, img.height - 1))
    val sw = (size.width * kx).toInt().coerceIn(1, img.width - sx)
    val sh = (size.height * ky).toInt().coerceIn(1, img.height - sy)
    drawImage(
        image = img,
        srcOffset = IntOffset(sx, sy),
        srcSize = IntSize(sw, sh),
        dstSize = IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.Medium
    )
}

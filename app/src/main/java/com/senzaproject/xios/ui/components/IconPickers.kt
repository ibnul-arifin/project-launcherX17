package com.senzaproject.xios.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senzaproject.xios.core.apps.IconLoader
import com.senzaproject.xios.core.data.IconShape
import com.senzaproject.xios.ui.theme.LocalLook
import com.senzaproject.xios.ui.theme.LocalMotion

private val shapeOrder = listOf(
    IconShape.CIRCLE,
    IconShape.SQUIRCLE,
    IconShape.TEARDROP,
    IconShape.PETAL,
    IconShape.PETAL_FLIP,
    IconShape.ROUNDED,
    IconShape.LEAF,
    IconShape.ARCH,
    IconShape.SHIELD,
    IconShape.HEXAGON,
    IconShape.OCTAGON,
    IconShape.FLOWER,
    IconShape.ORIGINAL
)

fun iconClipShape(shape: IconShape): Shape =
    if (shape == IconShape.ORIGINAL) {
        RoundedCornerShape(percent = 24)
    } else {
        GenericShape { size, _ -> addPath(IconLoader.shapePath(shape, size.minDimension).asComposePath()) }
    }

@Composable
fun ShapePicker(selected: IconShape, onSelect: (IconShape) -> Unit) {
    val accent = LocalLook.current.accent
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        for (shape in shapeOrder) {
            ShapeTile(shape, shape == selected, accent) { onSelect(shape) }
        }
    }
}

@Composable
private fun ShapeTile(shape: IconShape, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (selected) 1f else 0.9f, LocalMotion.current.fast<Float>(), label = "tile")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.plainClickable(onClick)) {
        Canvas(
            Modifier
                .size(64.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            val stroke = 3.dp.toPx()
            val inner = size.minDimension - stroke * 2f
            val path = IconLoader.shapePath(shape, inner).asComposePath()
            translate(left = stroke, top = stroke) {
                drawPath(path, Color.White.copy(alpha = if (selected) 0.5f else 0.28f))
                drawCircle(Color.White.copy(alpha = 0.55f), inner * 0.16f, Offset(inner / 2f, inner / 2f))
                if (selected) drawPath(path, accent, style = Stroke(width = stroke))
            }
        }
        Text(
            shape.label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = if (selected) 1f else 0.7f),
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
fun PillSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    mark: Float? = null
) {
    val accent = LocalLook.current.accent
    val currentOnChange by rememberUpdatedState(onChange)
    val thumbR = with(LocalDensity.current) { 13.dp.toPx() }
    var widthPx by remember { mutableStateOf(1f) }

    fun pick(x: Float) {
        val usable = (widthPx - thumbR * 2f).coerceAtLeast(1f)
        val f = ((x - thumbR) / usable).coerceIn(0f, 1f)
        currentOnChange(range.start + (range.endInclusive - range.start) * f)
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            .onSizeChanged { widthPx = it.width.toFloat() }
            .pointerInput(range) { detectTapGestures { pick(it.x) } }
            .pointerInput(range) {
                detectHorizontalDragGestures(onDragStart = { pick(it.x) }) { change, _ ->
                    change.consume()
                    pick(change.position.x)
                }
            }
    ) {
        val trackH = 12.dp.toPx()
        val cy = size.height / 2f
        val usable = size.width - thumbR * 2f
        val span = range.endInclusive - range.start
        val f = ((value - range.start) / span).coerceIn(0f, 1f)
        val tx = thumbR + usable * f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.28f),
            topLeft = Offset(0f, cy - trackH / 2f),
            size = Size(size.width, trackH),
            cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
        )
        drawRoundRect(
            color = accent,
            topLeft = Offset(0f, cy - trackH / 2f),
            size = Size(tx, trackH),
            cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
        )
        val m = mark
        if (m != null) {
            val mf = ((m - range.start) / span).coerceIn(0f, 1f)
            drawCircle(Color.White.copy(alpha = 0.85f), 3.dp.toPx(), Offset(thumbR + usable * mf, cy))
        }
        drawCircle(accent, thumbR, Offset(tx, cy))
        drawCircle(Color.White, thumbR - 3.dp.toPx(), Offset(tx, cy))
    }
}

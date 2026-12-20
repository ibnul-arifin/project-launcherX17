@file:OptIn(ExperimentalFoundationApi::class)

package com.senzaproject.xios.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.senzaproject.xios.ui.theme.LocalMotion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senzaproject.xios.ui.theme.GlassSurface

/** Klik tanpa ripple (kontrol launcher memakai efek skala, bukan ripple Material). */
@Composable
fun Modifier.plainClickable(onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick
    )

/** Area ketuk yang melaporkan batasnya (untuk animasi buka aplikasi) dan mendukung tekan-lama. */
@Composable
fun TapTarget(
    modifier: Modifier = Modifier,
    onLongTap: ((Rect) -> Unit)? = null,
    onTap: (Rect) -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    var bounds by remember { mutableStateOf(Rect.Zero) }
    Box(
        modifier
            .onGloballyPositioned { bounds = it.boundsInRoot() }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onLongClick = onLongTap?.let { handler -> { handler(bounds) } },
                onClick = { onTap(bounds) }
            ),
        content = content
    )
}

@Composable
fun GlassButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, LocalMotion.current.fast<Float>(), label = "press")
    GlassSurface(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(interactionSource = source, indication = null, onClick = onClick),
        shape = RoundedCornerShape(50),
        elevation = 6.dp,
        tint = 1.6f
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp).align(Alignment.Center)
        )
    }
}

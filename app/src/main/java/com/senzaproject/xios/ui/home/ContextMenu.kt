package com.senzaproject.xios.ui.home

import android.content.pm.ShortcutInfo
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.senzaproject.xios.ui.components.GlassButton
import com.senzaproject.xios.ui.components.plainClickable
import com.senzaproject.xios.ui.theme.GlassSurface
import com.senzaproject.xios.ui.theme.LocalMotion
import kotlin.math.roundToInt

@Composable
private fun MenuRow(text: String, danger: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .plainClickable(onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = if (danger) Color(0xFFFF6B63) else Color.White
        )
    }
}

@Composable
private fun MenuDivider() {
    Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.18f)))
}

/** Menu konteks bergaya iOS: ikon terangkat + panel kaca berisi pintasan dan aksi. */
@Composable
fun ContextMenu(
    menu: MenuState,
    isFolder: Boolean,
    visible: Boolean,
    shortcuts: List<ShortcutInfo>,
    containerW: Float,
    containerH: Float,
    lifted: @Composable () -> Unit,
    onDismiss: () -> Unit,
    onShortcut: (ShortcutInfo) -> Unit,
    onEditHome: () -> Unit,
    onOpenFolder: () -> Unit,
    onRemove: () -> Unit,
    onInfo: () -> Unit
) {
    val density = LocalDensity.current
    val motion = LocalMotion.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        progress.animateTo(if (visible) 1f else 0f, if (visible) motion.open<Float>() else motion.dismiss<Float>())
    }

    val menuWpx = with(density) { 236.dp.toPx() }
    val margin = with(density) { 12.dp.toPx() }
    var menuH by remember { mutableIntStateOf(0) }
    val below = menu.anchor.center.y < containerH * 0.55f
    val x = (menu.anchor.center.x - menuWpx / 2f).coerceIn(margin, (containerW - menuWpx - margin).coerceAtLeast(margin))
    val y = if (below) menu.anchor.bottom + with(density) { 30.dp.toPx() } else menu.anchor.top - margin - menuH

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = 0.32f))
                .plainClickable(onDismiss)
        )
        // Ikon terangkat di atas scrim.
        Box(
            Modifier
                .offset { IntOffset(menu.anchor.left.roundToInt(), menu.anchor.top.roundToInt()) }
                .size(
                    with(density) { menu.anchor.width.toDp() },
                    with(density) { menu.anchor.height.toDp() }
                )
                .graphicsLayer {
                    val s = 1f + 0.08f * progress.value
                    scaleX = s
                    scaleY = s
                }
        ) { lifted() }

        GlassSurface(
            modifier = Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .width(236.dp)
                .onSizeChanged { menuH = it.height }
                .graphicsLayer {
                    val s = 0.6f + 0.4f * progress.value
                    scaleX = s
                    scaleY = s
                    alpha = progress.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, if (below) 0f else 1f)
                },
            shape = RoundedCornerShape(22.dp),
            tint = 2.4f
        ) {
            Column {
                shortcuts.forEach { sc ->
                    MenuRow((sc.shortLabel ?: sc.longLabel ?: sc.id).toString()) { onShortcut(sc) }
                    MenuDivider()
                }
                if (isFolder) {
                    MenuRow("Buka / Ganti Nama") { onOpenFolder() }
                    MenuDivider()
                }
                MenuRow("Edit Layar Utama") { onEditHome() }
                MenuDivider()
                if (!isFolder) {
                    MenuRow("Info Aplikasi") { onInfo() }
                    MenuDivider()
                }
                MenuRow(if (isFolder) "Hapus Folder" else "Hapus dari Layar Utama", danger = true) { onRemove() }
            }
        }
        if (!visible) Box(Modifier.fillMaxSize().plainClickable { })
    }
}

/** Dialog konfirmasi hapus: dari Home saja (tetap di App Library) atau copot aplikasi. */
@Composable
fun RemoveDialog(
    title: String,
    isFolder: Boolean,
    visible: Boolean,
    onRemoveFromHome: () -> Unit,
    onUninstall: (() -> Unit)?,
    onCancel: () -> Unit
) {
    val motion = LocalMotion.current
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        progress.animateTo(if (visible) 1f else 0f, if (visible) motion.open<Float>() else motion.dismiss<Float>())
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = 0.4f))
                .plainClickable(onCancel)
        )
        GlassSurface(
            modifier = Modifier
                .width(300.dp)
                .graphicsLayer {
                    val s = 0.82f + 0.18f * progress.value
                    scaleX = s
                    scaleY = s
                    alpha = progress.value.coerceIn(0f, 1f)
                }
                .plainClickable { },
            shape = RoundedCornerShape(26.dp),
            tint = 2.4f
        ) {
            Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Hapus “$title”?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (isFolder) "Aplikasi di dalam folder tetap tersedia di App Library."
                    else "Hapus dari Layar Utama menyimpan aplikasi di App Library.",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)
                )
                GlassButton("Hapus dari Layar Utama", onRemoveFromHome, Modifier.fillMaxWidth())
                if (onUninstall != null) {
                    Box(Modifier.height(8.dp))
                    GlassButton("Hapus Aplikasi", onUninstall, Modifier.fillMaxWidth())
                }
                Box(Modifier.height(8.dp))
                GlassButton("Batal", onCancel, Modifier.fillMaxWidth())
            }
        }
        if (!visible) Box(Modifier.fillMaxSize().plainClickable { })
    }
}

package com.senzaproject.xios.ui.folder

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.common.Haptics
import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.core.model.HomeItem
import com.senzaproject.xios.ui.components.IconBody
import com.senzaproject.xios.ui.components.labelStyle
import com.senzaproject.xios.ui.components.plainClickable
import com.senzaproject.xios.ui.theme.GlassSurface
import com.senzaproject.xios.ui.theme.LocalMotion
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Folder terbuka: kartu kaca yang tumbuh dari ikon folder. Isi dipaginasi 3x3,
 * judul bisa diganti, dan item bisa diseret keluar (lepas di luar kartu) atau diurutkan ulang.
 */
@Composable
fun FolderOverlay(
    title: String,
    items: List<Pair<HomeItem, AppInfo>>,
    origin: Rect,
    progress: () -> Float,
    containerW: Float,
    containerH: Float,
    onClose: () -> Unit,
    onRename: (String) -> Unit,
    onLaunch: (AppInfo, Rect) -> Unit,
    onReorder: (HomeItem, Int) -> Unit,
    onDragOut: (HomeItem) -> Unit
) {
    val density = LocalDensity.current
    val motion = LocalMotion.current
    val view = androidx.compose.ui.platform.LocalView.current
    val focus = LocalFocusManager.current
    val imeInsets = WindowInsets.ime

    val cardW = containerW * 0.88f
    val pad = with(density) { 18.dp.toPx() }
    val titleH = with(density) { 58.dp.toPx() }
    val cell = (cardW - pad * 2f) / 3f
    val iconPx = cell * 0.60f
    val labelH = with(density) { 18.dp.toPx() }
    val cellH = iconPx + labelH + with(density) { 16.dp.toPx() }
    val pages = max(1, ceil(items.size / 9f).toInt())
    val indicatorH = if (pages > 1) with(density) { 22.dp.toPx() } else 0f
    val cardH = titleH + cellH * 3f + pad + indicatorH
    val cardLeft = (containerW - cardW) / 2f
    val cardTop = (containerH - cardH) * 0.42f
    val cardCx = cardLeft + cardW / 2f
    val cardCy = cardTop + cardH / 2f

    val itemsState = rememberUpdatedState(items)
    val pagerState = rememberPagerState { pages }
    var dragId by remember { mutableStateOf<Long?>(null) }
    var dragPos by remember { mutableStateOf(Offset.Zero) }
    var text by remember(title) { mutableStateOf(title) }

    fun indexAt(local: Offset): Int? {
        val gx = local.x - pad
        val gy = local.y - titleH
        if (gx < 0f || gy < 0f || gx >= cell * 3f || gy >= cellH * 3f) return null
        val c = (gx / cell).toInt()
        val r = (gy / cellH).toInt()
        val idx = pagerState.currentPage * 9 + r * 3 + c
        return if (idx < itemsState.value.size) idx else null
    }

    fun iconRectOf(i: Int): Rect {
        val local = i - pagerState.currentPage * 9
        val c = local % 3
        val r = local / 3
        val left = cardLeft + pad + c * cell + (cell - iconPx) / 2f
        val top = cardTop + titleH + r * cellH + with(density) { 4.dp.toPx() }
        return Rect(left, top, left + iconPx, top + iconPx)
    }

    fun finishDrag() {
        val id = dragId ?: return
        dragId = null
        val list = itemsState.value
        val item = list.firstOrNull { it.first.id == id }?.first ?: return
        val inside = dragPos.x in 0f..cardW && dragPos.y in 0f..cardH
        if (!inside) {
            onDragOut(item)
        } else {
            onReorder(item, indexAt(dragPos) ?: (list.size - 1))
        }
        Graph.haptics.perform(view, Haptics.Kind.DROP)
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = progress().coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = 0.30f))
                .plainClickable {
                    onRename(text)
                    onClose()
                }
        )
        Box(
            Modifier
                .offset { IntOffset(cardLeft.roundToInt(), (cardTop - imeInsets.getBottom(density) * 0.45f).roundToInt()) }
                .size(with(density) { cardW.toDp() }, with(density) { cardH.toDp() })
                .graphicsLayer {
                    val p = progress().coerceAtLeast(0f)
                    val s0 = (origin.width / cardW).coerceIn(0.06f, 1f)
                    val s = s0 + (1f - s0) * p
                    scaleX = s
                    scaleY = s
                    translationX = (origin.center.x - cardCx) * (1f - p)
                    translationY = (origin.center.y - cardCy) * (1f - p)
                    alpha = (p * 2.2f).coerceIn(0f, 1f)
                }
                .pointerInput(Unit) { detectTapGestures { } }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { off ->
                        indexAt(off)?.let { i ->
                            val (_, app) = itemsState.value[i]
                            onLaunch(app, iconRectOf(i))
                        }
                    })
                }
                .pointerInput(Unit) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { off ->
                            val i = indexAt(off)
                            if (i != null) {
                                dragId = itemsState.value[i].first.id
                                dragPos = off
                                Graph.haptics.perform(view, Haptics.Kind.LIFT)
                            }
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            dragPos = change.position
                        },
                        onDragEnd = { finishDrag() },
                        onDragCancel = { dragId = null }
                    )
                }
        ) {
            GlassSurface(Modifier.fillMaxSize(), shape = RoundedCornerShape(36.dp), tint = 1.7f, elevation = 18.dp) {}

            Column(Modifier.fillMaxSize()) {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it.take(24) },
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(Color.White),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        onRename(text)
                        focus.clearFocus()
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(density) { titleH.toDp() })
                        .wrapContentHeight(Alignment.CenterVertically)
                        .padding(horizontal = 24.dp)
                        .onFocusChanged { if (!it.isFocused) onRename(text) }
                )
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = dragId == null,
                    modifier = Modifier
                        .padding(horizontal = with(density) { pad.toDp() })
                        .fillMaxWidth()
                        .height(with(density) { (cellH * 3f).toDp() })
                ) { page ->
                    Box(Modifier.fillMaxSize()) {
                        for (idx in page * 9 until minOf(page * 9 + 9, items.size)) {
                            val (item, app) = items[idx]
                            val local = idx - page * 9
                            val appear = remember(item.id) { Animatable(0f) }
                            LaunchedEffect(item.id) {
                                delay(local * 22L)
                                appear.animateTo(1f, motion.open<Float>())
                            }
                            Column(
                                Modifier
                                    .offset { IntOffset(((local % 3) * cell).roundToInt(), ((local / 3) * cellH).roundToInt()) }
                                    .size(with(density) { cell.toDp() }, with(density) { cellH.toDp() })
                                    .graphicsLayer {
                                        val a = appear.value
                                        alpha = if (dragId == item.id) 0f else a.coerceIn(0f, 1f)
                                        val s = 0.6f + 0.4f * a
                                        scaleX = s
                                        scaleY = s
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(Modifier.padding(top = 4.dp)) { IconBody(item, app, emptyList(), iconPx) }
                                Text(
                                    app.label,
                                    style = labelStyle(11f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp).width(with(density) { (cell - 6.dp.toPx()).toDp() })
                                )
                            }
                        }
                    }
                }
            }

            val dragged = items.firstOrNull { it.first.id == dragId }
            if (dragged != null) {
                Box(
                    Modifier
                        .zIndex(5f)
                        .offset { IntOffset((dragPos.x - iconPx / 2f).roundToInt(), (dragPos.y - iconPx / 2f).roundToInt()) }
                        .graphicsLayer {
                            scaleX = 1.12f
                            scaleY = 1.12f
                        }
                ) { IconBody(dragged.first, dragged.second, emptyList(), iconPx) }
            }
        }
    }
}

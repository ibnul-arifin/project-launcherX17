package com.senzaproject.xios.ui.home

import android.app.ActivityOptions
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateIntOffsetAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.senzaproject.xios.app.Graph
import com.senzaproject.xios.core.common.Haptics
import com.senzaproject.xios.core.data.DOCK_SIZE
import com.senzaproject.xios.core.data.LayoutData
import com.senzaproject.xios.core.data.LayoutOps
import com.senzaproject.xios.core.data.WallpaperData
import com.senzaproject.xios.core.model.AppInfo
import com.senzaproject.xios.core.model.HomeItem
import com.senzaproject.xios.core.model.ItemType
import com.senzaproject.xios.feature.badge.BadgeStore
import com.senzaproject.xios.feature.gesture.GestureHit
import com.senzaproject.xios.feature.gesture.HomeGestureHandler
import com.senzaproject.xios.feature.gesture.homeGestures
import com.senzaproject.xios.ui.components.GlassButton
import com.senzaproject.xios.ui.components.HomeIcon
import com.senzaproject.xios.ui.components.IconBody
import com.senzaproject.xios.ui.components.PageIndicator
import com.senzaproject.xios.ui.folder.FolderOverlay
import com.senzaproject.xios.ui.library.LibraryScreen
import com.senzaproject.xios.ui.search.SpotlightOverlay
import com.senzaproject.xios.ui.settings.SettingsScreen
import com.senzaproject.xios.ui.theme.Backdrop
import com.senzaproject.xios.ui.theme.GlassSurface
import com.senzaproject.xios.ui.theme.LocalBackdrop
import com.senzaproject.xios.ui.theme.LocalLook
import com.senzaproject.xios.ui.theme.LocalMotion
import com.senzaproject.xios.ui.theme.LocalSettings
import com.senzaproject.xios.ui.widgets.TodayView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private class WallGeo(val vw: Float, val vh: Float, val offY: Float)

@Composable
private fun WallpaperLayer(wp: WallpaperData?, geo: WallGeo?, dx: () -> Float) {
    Canvas(Modifier.fillMaxSize()) {
        if (wp == null || geo == null) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0B1A3A), Color(0xFF3A1E7A))))
            return@Canvas
        }
        drawImage(
            image = wp.sharp,
            dstOffset = IntOffset(dx().roundToInt(), -geo.offY.roundToInt()),
            dstSize = IntSize(geo.vw.roundToInt() + 1, geo.vh.roundToInt() + 1),
            filterQuality = FilterQuality.Low
        )
        drawRect(Color.Black.copy(alpha = 0.10f))
    }
}

/**
 * Layar Home: pager (Today | halaman Home | App Library), dock, indikator halaman, dan semua overlay.
 * Gestur ditangani satu handler di level pager; posisi ikon dihitung dari [GridMetrics] yang sama
 * dengan yang dipakai untuk menggambar, sehingga hit-test tidak bergantung pada tampilan.
 */
@Composable
fun HomeScreen(vm: HomeViewModel) {
    val settings = LocalSettings.current
    val look = LocalLook.current
    val motion = LocalMotion.current
    val view = LocalView.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = Graph.haptics
    SideEffect { haptics.enabled = settings.haptics }

    val wallpaper by Graph.wallpaper.data.collectAsState()
    val appMap by vm.appMap.collectAsState()
    val installed by vm.apps.collectAsState()
    val badges by BadgeStore.counts.collectAsState()
    val widgets by vm.widgets.collectAsState()
    val layout = vm.layout
    val cols = settings.gridCols
    val cap = cols * settings.gridRows

    var drag by remember { mutableStateOf<DragState?>(null) }
    var pressedId by remember { mutableStateOf<Long?>(null) }
    var folderOrigin by remember { mutableStateOf(Rect.Zero) }
    var shownFolderId by remember { mutableStateOf<Long?>(null) }
    val lp = remember { LongPressHolder() }

    val homePageCount = max(1, ceil(layout.home.size / cap.toFloat()).toInt())
    val extraPage = drag != null && layout.home.size >= homePageCount * cap
    val dragPages = homePageCount + if (extraPage) 1 else 0
    val pageCount = 2 + dragPages
    val libraryIndex = pageCount - 1
    val pageCountState = rememberUpdatedState(pageCount)
    val pagerState = rememberPagerState(initialPage = 1) { pageCountState.value }

    val clock = remember { mutableFloatStateOf(0f) }
    var resumed by remember { mutableStateOf(true) }
    val folderProg = remember { Animatable(0f) }
    val spotProg = remember { Animatable(0f) }
    val launchProg = remember { Animatable(0f) }
    val settingsProg = remember { Animatable(0f) }
    val morphProg = remember { Animatable(0f) }
    var morphApp by remember { mutableStateOf<AppInfo?>(null) }
    var morphRect by remember { mutableStateOf(Rect.Zero) }
    var shownMenu by remember { mutableStateOf<MenuState?>(null) }
    var shownDelete by remember { mutableStateOf<HomeItem?>(null) }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { resumed = false }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        resumed = true
        vm.launching = false
    }
    // Jiggle hanya berjalan saat mode edit aktif, layar tampil, dan gerakan tidak dikurangi.
    LaunchedEffect(vm.editMode, resumed, motion.reduce) {
        if (vm.editMode && resumed && !motion.reduce) {
            while (isActive) {
                androidx.compose.runtime.withFrameMillis { clock.floatValue = (it % 1_000_000L) / 1000f }
            }
        }
    }
    LaunchedEffect(vm.openFolderId) {
        val id = vm.openFolderId
        if (id != null) {
            shownFolderId = id
            folderProg.animateTo(1f, motion.open<Float>())
        } else {
            folderProg.animateTo(0f, motion.dismiss<Float>())
            shownFolderId = null
        }
    }
    LaunchedEffect(vm.spotlightOpen) {
        spotProg.animateTo(
            if (vm.spotlightOpen) 1f else 0f,
            if (vm.spotlightOpen) motion.open<Float>() else motion.dismiss<Float>()
        )
    }
    LaunchedEffect(vm.launching) {
        launchProg.animateTo(if (vm.launching) 1f else 0f, motion.swift<Float>(true))
    }
    LaunchedEffect(vm.launching) {
        if (vm.launching) {
            morphProg.snapTo(0f)
            morphProg.animateTo(1f, motion.swift<Float>(true))
            delay(2600L)
            if (resumed) vm.launching = false
        } else if (morphApp != null) {
            delay(if (motion.reduce) 0L else 160L)
            morphProg.animateTo(0f, motion.swift<Float>(false))
            morphApp = null
        }
    }
    LaunchedEffect(vm.showSettings) {
        settingsProg.animateTo(
            if (vm.showSettings) 1f else 0f,
            if (vm.showSettings) motion.open<Float>() else motion.dismiss<Float>()
        )
    }
    LaunchedEffect(vm.menu) {
        val current = vm.menu
        if (current != null) {
            shownMenu = current
        } else if (shownMenu != null) {
            delay(if (motion.reduce) 110L else 240L)
            shownMenu = null
        }
    }
    LaunchedEffect(vm.pendingDelete) {
        val current = vm.pendingDelete
        if (current != null) {
            shownDelete = current
        } else if (shownDelete != null) {
            delay(if (motion.reduce) 110L else 240L)
            shownDelete = null
        }
    }
    LaunchedEffect(Unit) { vm.homeEvents.collect { pagerState.animateScrollToPage(1) } }
    LaunchedEffect(layout.folders) {
        val id = vm.openFolderId
        if (id != null && id !in layout.folders) vm.openFolderId = null
    }

    // Back: tutup lapisan teratas dulu, lalu mode edit, lalu kembali ke halaman 1.
    BackHandler(enabled = true) {
        if (pagerState.currentPage != 1) scope.launch { pagerState.animateScrollToPage(1) }
    }
    BackHandler(enabled = vm.editMode) { vm.editMode = false }
    BackHandler(enabled = vm.openFolderId != null) { vm.openFolderId = null }
    BackHandler(enabled = vm.spotlightOpen) { vm.spotlightOpen = false }
    BackHandler(enabled = vm.menu != null || vm.pendingDelete != null) {
        vm.menu = null
        vm.pendingDelete = null
    }

    // Drag: dwell untuk membuat folder, dan geser halaman saat jari di tepi layar.
    val hoverId = drag?.hoverTargetId
    LaunchedEffect(hoverId) {
        val d = drag
        if (d != null) {
            d.folderReady = false
            if (hoverId != null) {
                delay(300)
                d.folderReady = true
                haptics.perform(view, Haptics.Kind.TICK)
            }
        }
    }
    val edge = drag?.edge ?: 0
    LaunchedEffect(edge) {
        if (edge != 0) {
            delay(500)
            while (isActive && (drag?.edge ?: 0) == edge) {
                val target = pagerState.currentPage + edge
                if (target in 1..dragPages) {
                    haptics.perform(view, Haptics.Kind.TICK)
                    pagerState.animateScrollToPage(target)
                }
                delay(700)
            }
        }
    }

    val spotVisible by remember { derivedStateOf { spotProg.value > 0.001f || vm.spotlightOpen } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val topPx = WindowInsets.statusBars.getTop(density).toFloat()
        val bottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
        val topDp = with(density) { topPx.toDp() }
        val bottomDp = with(density) { bottomPx.toDp() }
        val dp = density.density
        val m = remember(wPx, hPx, topPx, bottomPx, settings.gridCols, settings.gridRows, settings.iconScale, settings.labelScale, settings.showLabels, dp) {
            computeMetrics(wPx, hPx, topPx, bottomPx, dp, settings)
        }

        // ---- Wallpaper + backdrop blur bersama ----
        val wp = wallpaper
        val geo = remember(wp, wPx, hPx) {
            if (wp == null) null else {
                val sw = wp.sharp.width.toFloat()
                val sh = wp.sharp.height.toFloat()
                val scale = max((wPx * 1.12f) / sw, hPx / sh)
                WallGeo(sw * scale, sh * scale, (sh * scale - hPx) / 2f)
            }
        }
        val parallax = settings.parallax
        val dx: () -> Float = remember(geo, parallax, wPx, pagerState) {
            {
                val g = geo
                if (g == null) 0f else {
                    val range = (g.vw - wPx).coerceAtLeast(0f)
                    if (!parallax) -range / 2f else {
                        val n = (pagerState.pageCount - 1).coerceAtLeast(1)
                        val pos = ((pagerState.currentPage + pagerState.currentPageOffsetFraction) / n).coerceIn(0f, 1f)
                        -range * pos
                    }
                }
            }
        }
        val backdrop = remember(wp, geo, settings.blurStrength, dx) {
            if (wp != null && geo != null) Backdrop(wp.blurred(settings.blurStrength), geo.vw, geo.vh, geo.offY, dx) else null
        }

        // ---- Fungsi bantu ----
        fun launchApp(app: AppInfo, rect: Rect) {
            val r = if (rect == Rect.Zero) Rect(wPx / 2f - 24f, hPx / 2f - 24f, wPx / 2f + 24f, hPx / 2f + 24f) else rect
            val bounds = android.graphics.Rect(r.left.roundToInt(), r.top.roundToInt(), r.right.roundToInt(), r.bottom.roundToInt())
            val options = try {
                ActivityOptions.makeCustomAnimation(view.context, android.R.anim.fade_in, android.R.anim.fade_out).toBundle()
            } catch (_: Exception) {
                null
            }
            morphApp = app
            morphRect = r
            vm.launching = true
            vm.spotlightOpen = false
            scope.launch {
                delay(if (motion.reduce) 0L else 110L)
                if (!Graph.apps.launch(app, bounds, options)) vm.launching = false
            }
        }

        fun folderAppsOf(item: HomeItem): List<AppInfo> =
            if (item.type != ItemType.FOLDER) emptyList()
            else layout.children[item.refId].orEmpty().mapNotNull { c -> c.appKey?.let { appMap[it] } }

        fun visibleHomeList(d: DragState?): List<HomeItem> {
            if (d == null) return layout.home
            val others = layout.home.filter { it.id != d.item.id }
            if (d.intoDock) return others
            val list = others.toMutableList()
            list.add(d.previewIndex.coerceIn(0, list.size), d.item)
            return list
        }

        fun visibleDockList(d: DragState?): List<HomeItem> {
            if (d == null) return layout.dock
            val others = layout.dock.filter { it.id != d.item.id }.toMutableList()
            if (d.intoDock) others.add(d.dockIndex.coerceIn(0, others.size), d.item)
            return others.take(DOCK_SIZE)
        }

        fun movePage(item: HomeItem, dir: Int) {
            val idx = vm.layout.home.indexOfFirst { it.id == item.id }
            if (idx >= 0) vm.mutate { LayoutOps.moveToHome(it, item.id, (idx + dir * cap).coerceIn(0, it.home.size)) }
        }

        fun onBadge(iconRect: Rect, p: Offset): Boolean {
            val lo = 14f * dp
            val hi = 24f * dp
            return p.x in (iconRect.left - lo)..(iconRect.left + hi) && p.y in (iconRect.top - lo)..(iconRect.top + hi)
        }

        fun startDrag(hit: GestureHit, p: Offset) {
            val d = DragState(
                item = hit.item,
                fromDock = hit.inDock,
                grab = p - hit.rect.center,
                originIndex = if (hit.inDock) layout.home.size else hit.index
            )
            d.pos = p
            if (hit.inDock) d.dockIndex = hit.index
            drag = d
        }

        fun updateDrag(p: Offset) {
            val d = drag ?: return
            d.pos = p
            val c = p - d.grab
            val edgePx = 28f * dp
            d.edge = when {
                p.x < edgePx -> -1
                p.x > wPx - edgePx -> 1
                else -> 0
            }
            if (m.dock.contains(c) && d.item.type == ItemType.APP) {
                val others = layout.dock.count { it.id != d.item.id }
                d.intoDock = true
                d.dockIndex = m.dockIndexAt(c).coerceAtMost(others)
                d.hoverTargetId = null
                return
            }
            d.intoDock = false
            val page = pagerState.currentPage
            if (page < 1 || page > dragPages) {
                d.hoverTargetId = null
                return
            }
            val cell = m.cellAt(c)
            if (cell == null) {
                d.hoverTargetId = null
                return
            }
            val visible = visibleHomeList(d)
            val others = layout.home.count { it.id != d.item.id }
            val raw = (page - 1) * cap + cell.second * cols + cell.first
            if (raw >= visible.size) {
                d.hoverTargetId = null
                if (d.previewIndex != others) {
                    d.previewIndex = others
                    haptics.perform(view, Haptics.Kind.TICK)
                }
                return
            }
            val target = visible[raw]
            if (target.id == d.item.id) {
                d.hoverTargetId = null
                return
            }
            val iconRect = m.iconRect(cell.first, cell.second)
            val onCenter = (c - iconRect.center).getDistance() < iconRect.width * 0.36f
            val canMerge = d.item.type == ItemType.APP && (target.type == ItemType.APP || target.type == ItemType.FOLDER)
            if (onCenter && canMerge) {
                d.hoverTargetId = target.id
            } else {
                d.hoverTargetId = null
                if (d.previewIndex != raw) {
                    d.previewIndex = raw
                    haptics.perform(view, Haptics.Kind.TICK)
                }
            }
        }

        fun finishDrag() {
            val d = drag ?: return
            drag = null
            val targetId = d.hoverTargetId
            when {
                d.folderReady && targetId != null -> vm.mutate { LayoutOps.createFolder(it, d.item.id, targetId) }
                d.intoDock -> vm.mutate { LayoutOps.moveToDock(it, d.item.id, d.dockIndex, d.originIndex) }
                else -> vm.mutate { LayoutOps.moveToHome(it, d.item.id, d.previewIndex) }
            }
            haptics.perform(view, Haptics.Kind.DROP)
        }

        val handler = object : HomeGestureHandler {
            override fun hitTest(p: Offset): GestureHit? {
                if (pagerState.isScrollInProgress) return null
                val page = pagerState.currentPage
                if (page < 1 || page > homePageCount) return null
                if (m.dock.contains(p)) {
                    val i = m.dockIndexAt(p)
                    val item = layout.dock.getOrNull(i) ?: return null
                    val rect = m.dockSlotRect(i)
                    return GestureHit(item, true, i, rect, vm.editMode && onBadge(rect, p))
                }
                val cell = m.cellAt(p) ?: return null
                val idx = (page - 1) * cap + cell.second * cols + cell.first
                val item = layout.home.getOrNull(idx) ?: return null
                val rect = m.iconRect(cell.first, cell.second)
                return GestureHit(item, false, idx, rect, vm.editMode && onBadge(rect, p))
            }

            override fun isEdit() = vm.editMode

            override fun canLongPressEmpty(p: Offset) =
                !vm.editMode && !settings.lockLayout && pagerState.currentPage in 0..homePageCount

            override fun canSwipeVertical(start: Offset) =
                !vm.editMode && drag == null && pagerState.currentPage in 1..homePageCount

            override fun onPress(hit: GestureHit?) {
                pressedId = hit?.item?.id
            }

            override fun onRelease() {
                pressedId = null
            }

            override fun onTap(p: Offset, hit: GestureHit?) {
                if (vm.editMode) {
                    if (hit != null) {
                        if (hit.onBadge) vm.pendingDelete = hit.item
                    } else if (p.y > m.topBarBottom && pagerState.currentPage in 1..homePageCount) {
                        vm.editMode = false
                    }
                    return
                }
                val h = hit ?: return
                when (h.item.type) {
                    ItemType.APP -> h.item.appKey?.let { key -> appMap[key]?.let { launchApp(it, h.rect) } }
                    ItemType.FOLDER -> {
                        folderOrigin = h.rect
                        vm.openFolderId = h.item.refId
                        haptics.perform(view, Haptics.Kind.TICK)
                    }
                }
            }

            override fun onLongPress(p: Offset, hit: GestureHit?): Boolean {
                if (hit == null) {
                    if (vm.editMode || settings.lockLayout) return false
                    haptics.perform(view, Haptics.Kind.LIFT)
                    vm.editMode = true
                    return false
                }
                haptics.perform(view, Haptics.Kind.LIFT)
                lp.hit = hit
                lp.start = p
                if (!vm.editMode) {
                    vm.menu = MenuState(hit.item, hit.rect, hit.inDock)
                    return true
                }
                if (settings.lockLayout) return false
                startDrag(hit, p)
                return true
            }

            override fun onDragMove(p: Offset) {
                if (drag != null) {
                    updateDrag(p)
                    return
                }
                val h = lp.hit
                if (h != null && vm.menu != null && !settings.lockLayout && (p - lp.start).getDistance() > 12f * dp) {
                    vm.menu = null
                    vm.editMode = true
                    startDrag(h, p)
                }
            }

            override fun onDragEnd(p: Offset) {
                if (drag != null) finishDrag()
                lp.hit = null
            }

            override fun onVerticalDrag(totalDy: Float, start: Offset) {
                if (m.dock.contains(start)) return
                val progress = if (totalDy <= 0f) 0f else (totalDy / (hPx * 0.22f)).coerceIn(0f, 1f)
                scope.launch { spotProg.snapTo(progress) }
            }

            override fun onVerticalEnd(totalDy: Float, velocityY: Float, start: Offset) {
                if (m.dock.contains(start)) {
                    if (totalDy < -48f * dp || velocityY < -900f) {
                        scope.launch { pagerState.animateScrollToPage(libraryIndex) }
                    }
                    return
                }
                val open = totalDy > hPx * 0.10f || velocityY > 1200f
                vm.spotlightOpen = open
                scope.launch {
                    spotProg.animateTo(if (open) 1f else 0f, if (open) motion.open<Float>() else motion.dismiss<Float>())
                }
            }
        }
        val handlerState = rememberUpdatedState(handler)

        // ---- Tampilan ----
        val d = drag
        val visibleHome = visibleHomeList(d)
        val visibleDock = visibleDockList(d)

        @Composable
        fun CellIcon(item: HomeItem, modifier: Modifier, cw: Float, ch: Float, iconPx: Float, showLabel: Boolean) {
            val app = item.appKey?.let { appMap[it] }
            if (item.type == ItemType.APP && app == null) return
            val kids = folderAppsOf(item)
            val title = if (item.type == ItemType.FOLDER) layout.folders[item.refId] ?: "Folder" else app?.label.orEmpty()
            val badge = if (item.type == ItemType.FOLDER) {
                layout.children[item.refId].orEmpty().sumOf { badges[it.packageName] ?: 0 }
            } else badges[item.packageName] ?: 0
            val actions = remember(item.id) {
                listOf(
                    CustomAccessibilityAction("Pindah ke halaman berikutnya") { movePage(item, 1); true },
                    CustomAccessibilityAction("Pindah ke halaman sebelumnya") { movePage(item, -1); true },
                    CustomAccessibilityAction("Hapus dari Layar Utama") { vm.pendingDelete = item; true }
                )
            }
            HomeIcon(
                item = item,
                app = app,
                label = title,
                folderApps = kids,
                iconPx = iconPx,
                cellW = cw,
                cellH = ch,
                labelPx = m.labelH,
                showLabel = showLabel && settings.showLabels,
                labelScale = settings.labelScale,
                editing = vm.editMode,
                clock = clock,
                pressed = pressedId == item.id,
                hovered = d != null && d.folderReady && d.hoverTargetId == item.id,
                hidden = d != null && d.item.id == item.id,
                badge = badge,
                badgeMode = settings.badgeMode,
                a11yActions = actions,
                onActivate = {
                    if (item.type == ItemType.FOLDER) vm.openFolderId = item.refId
                    else app?.let { launchApp(it, Rect.Zero) }
                },
                modifier = modifier
            )
        }

        val dockAlpha: () -> Float = {
            val pos = pagerState.currentPage + pagerState.currentPageOffsetFraction
            val toLibrary = (pos - (libraryIndex - 1)).coerceIn(0f, 1f)
            val toToday = (1f - pos).coerceIn(0f, 1f)
            1f - max(toLibrary, toToday)
        }

        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            Box(Modifier.fillMaxSize()) {
                WallpaperLayer(wp, geo, dx)

                // ===== Konten utama =====
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val o = max(folderProg.value, spotProg.value)
                            val shrink = 0.06f * spotProg.value + 0.04f * folderProg.value
                            val sc = 1f - shrink + 0.05f * launchProg.value
                            scaleX = sc
                            scaleY = sc
                            translationX = -0.26f * wPx * settingsProg.value
                            alpha = 1f - 0.6f * launchProg.value
                            renderEffect = if (Build.VERSION.SDK_INT >= 31 && look.blurOn && o > 0.01f) {
                                BlurEffect(o * 22f, o * 22f, TileMode.Clamp)
                            } else null
                        }
                        .homeGestures { handlerState.value }
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = d == null && vm.openFolderId == null && !vm.spotlightOpen && vm.menu == null
                    ) { page ->
                        when {
                            page == 0 -> TodayView(vm, widgets, vm.editMode, topDp, bottomDp)
                            page == libraryIndex -> LibraryScreen(
                                apps = installed.orEmpty(),
                                libraryOnly = layout.libraryOnly.mapNotNull { it.appKey }.toSet(),
                                topPad = topDp + 8.dp,
                                bottomPad = bottomDp,
                                active = pagerState.currentPage == libraryIndex,
                                onLaunch = { app, rect -> launchApp(app, rect) },
                                onAddToHome = { app ->
                                    layout.libraryOnly.firstOrNull { it.appKey == app.key }?.let { vm.addToHome(it.id) }
                                }
                            )
                            else -> {
                                val start = (page - 1) * cap
                                val end = min(start + cap, visibleHome.size)
                                Box(Modifier.fillMaxSize()) {
                                    for (idx in start until end) {
                                        val item = visibleHome[idx]
                                        key(item.id) {
                                            val local = idx - start
                                            val target = IntOffset(
                                                (m.gridLeft + (local % cols) * m.cellW).roundToInt(),
                                                (m.gridTop + (local / cols) * m.cellH).roundToInt()
                                            )
                                            val animated by animateIntOffsetAsState(target, motion.glide<IntOffset>(), label = "cell")
                                            CellIcon(item, Modifier.offset { animated }, m.cellW, m.cellH, m.iconPx, true)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Dock
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = dockAlpha() }) {
                        GlassSurface(
                            modifier = Modifier
                                .offset { IntOffset(m.dock.left.roundToInt(), m.dock.top.roundToInt()) }
                                .size(with(density) { m.dock.width.toDp() }, with(density) { m.dock.height.toDp() }),
                            shape = RoundedCornerShape(32.dp),
                            tint = 0.5f + settings.dockTint * 1.5f
                        ) {}
                        visibleDock.forEachIndexed { i, item ->
                            key(item.id) {
                                val target = IntOffset(
                                    (m.dock.left + i * m.dockSlotW).roundToInt(),
                                    m.dock.top.roundToInt()
                                )
                                val animated by animateIntOffsetAsState(target, motion.glide<IntOffset>(), label = "dock")
                                CellIcon(item, Modifier.offset { animated }, m.dockSlotW, m.dock.height, m.dockIconPx, false)
                            }
                        }
                    }

                    // Indikator halaman
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .offset { IntOffset(0, m.indicatorY.roundToInt()) }
                            .graphicsLayer { alpha = dockAlpha() },
                        contentAlignment = Alignment.TopCenter
                    ) { PageIndicator(pagerState) }

                    // Bilah atas mode edit
                    AnimatedVisibility(
                        visible = vm.editMode,
                        modifier = Modifier.align(Alignment.TopCenter),
                        enter = fadeIn(motion.open<Float>()) + slideInVertically(motion.open<IntOffset>()) { -it / 2 },
                        exit = fadeOut(motion.fast<Float>()) + slideOutVertically(motion.dismiss<IntOffset>()) { -it / 2 }
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = topDp + 4.dp, start = 16.dp, end = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            GlassButton("Setelan", { vm.showSettings = true })
                            GlassButton("Selesai", { vm.editMode = false })
                        }
                    }
                }

                // ===== Bayangan item yang sedang diseret =====
                if (d != null) {
                    val ghostApp = d.item.appKey?.let { appMap[it] }
                    Box(
                        Modifier
                            .offset {
                                IntOffset(
                                    (d.pos.x - d.grab.x - m.iconPx / 2f).roundToInt(),
                                    (d.pos.y - d.grab.y - m.iconPx / 2f).roundToInt()
                                )
                            }
                            .graphicsLayer {
                                scaleX = 1.12f
                                scaleY = 1.12f
                                alpha = 0.96f
                            }
                    ) { IconBody(d.item, ghostApp, folderAppsOf(d.item), m.iconPx) }
                }

                // ===== Folder =====
                val sf = shownFolderId
                if (sf != null && layout.folders.containsKey(sf)) {
                    val kids = layout.children[sf].orEmpty().mapNotNull { c ->
                        c.appKey?.let { k -> appMap[k]?.let { a -> c to a } }
                    }
                    val origin = if (folderOrigin == Rect.Zero) Rect(wPx / 2f - 30f, hPx / 2f - 30f, wPx / 2f + 30f, hPx / 2f + 30f) else folderOrigin
                    FolderOverlay(
                        title = layout.folders[sf] ?: "Folder",
                        items = kids,
                        origin = origin,
                        progress = { folderProg.value },
                        containerW = wPx,
                        containerH = hPx,
                        onClose = { vm.openFolderId = null },
                        onRename = { vm.renameFolder(sf, it) },
                        onLaunch = { app, rect ->
                            vm.openFolderId = null
                            launchApp(app, rect)
                        },
                        onReorder = { item, index -> vm.reorderInFolder(sf, item.id, index) },
                        onDragOut = { item ->
                            vm.moveOutOfFolder(item.id)
                            vm.openFolderId = null
                        }
                    )
                }

                // ===== Spotlight =====
                if (spotVisible) {
                    SpotlightOverlay(
                        progress = { spotProg.value },
                        open = vm.spotlightOpen,
                        apps = installed.orEmpty(),
                        topPad = topDp,
                        onClose = { vm.spotlightOpen = false },
                        onLaunch = { app, rect -> launchApp(app, rect) },
                        onOpenXiosSettings = {
                            vm.spotlightOpen = false
                            vm.showSettings = true
                        }
                    )
                }

                // ===== Menu konteks =====
                val menu = shownMenu
                if (menu != null) {
                    val item = menu.item
                    val isFolder = item.type == ItemType.FOLDER
                    val shortcuts by produceState<List<ShortcutInfo>>(emptyList(), item.id) {
                        value = if (isFolder) emptyList() else withContext(Dispatchers.Default) {
                            Graph.apps.shortcuts(item.packageName.orEmpty())
                        }
                    }
                    ContextMenu(
                        menu = menu,
                        isFolder = isFolder,
                        visible = vm.menu != null,
                        shortcuts = shortcuts,
                        containerW = wPx,
                        containerH = hPx,
                        lifted = {
                            IconBody(item, item.appKey?.let { appMap[it] }, folderAppsOf(item), m.iconPx)
                        },
                        onDismiss = { vm.menu = null },
                        onShortcut = { sc ->
                            vm.menu = null
                            Graph.apps.startShortcut(
                                sc,
                                android.graphics.Rect(menu.anchor.left.roundToInt(), menu.anchor.top.roundToInt(), menu.anchor.right.roundToInt(), menu.anchor.bottom.roundToInt()),
                                null
                            )
                        },
                        onEditHome = {
                            vm.menu = null
                            if (!settings.lockLayout) vm.editMode = true
                        },
                        onOpenFolder = {
                            vm.menu = null
                            folderOrigin = menu.anchor
                            vm.openFolderId = item.refId
                        },
                        onRemove = {
                            vm.menu = null
                            if (!settings.lockLayout) vm.pendingDelete = item
                        },
                        onInfo = {
                            vm.menu = null
                            try {
                                view.context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${item.packageName}"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) {
                            }
                        }
                    )
                }

                // ===== Konfirmasi hapus =====
                val del = shownDelete
                if (del != null) {
                    val isFolder = del.type == ItemType.FOLDER
                    val title = if (isFolder) layout.folders[del.refId] ?: "Folder" else del.appKey?.let { appMap[it]?.label } ?: "Aplikasi"
                    RemoveDialog(
                        title = title,
                        isFolder = isFolder,
                        visible = vm.pendingDelete != null,
                        onRemoveFromHome = {
                            vm.pendingDelete = null
                            vm.removeFromHome(del.id)
                        },
                        onUninstall = if (isFolder) null else ({
                            vm.pendingDelete = null
                            try {
                                view.context.startActivity(
                                    Intent(Intent.ACTION_DELETE, Uri.parse("package:${del.packageName}"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            } catch (_: Exception) {
                            }
                        }),
                        onCancel = { vm.pendingDelete = null }
                    )
                }

                // ===== Setelan =====
                AnimatedVisibility(
                    visible = vm.showSettings,
                    enter = slideInHorizontally(motion.open<IntOffset>()) { it },
                    exit = slideOutHorizontally(motion.dismiss<IntOffset>()) { it }
                ) {
                    SettingsScreen(vm, settings, topDp, bottomDp) { vm.showSettings = false }
                }

                val morph = morphApp
                if (morph != null) {
                    AppMorph(morph, morphRect, { morphProg.value }, wPx, hPx)
                }
            }
        }
    }
}

package com.senzaproject.xios.ui.home

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import com.senzaproject.xios.core.data.DOCK_SIZE
import com.senzaproject.xios.core.data.XiosSettings
import com.senzaproject.xios.core.model.HomeItem
import kotlin.math.min

/** Geometri grid, dock, dan indikator. Rendering dan hit-test memakai angka yang sama. */
class GridMetrics(
    val width: Float,
    val height: Float,
    val cols: Int,
    val rows: Int,
    val gridLeft: Float,
    val gridTop: Float,
    val cellW: Float,
    val cellH: Float,
    val iconPx: Float,
    val labelH: Float,
    val dock: Rect,
    val dockIconPx: Float,
    val indicatorY: Float,
    val topBarBottom: Float,
    val dp: Float
) {
    fun cellRect(col: Int, row: Int) =
        Rect(gridLeft + col * cellW, gridTop + row * cellH, gridLeft + (col + 1) * cellW, gridTop + (row + 1) * cellH)

    fun iconRect(col: Int, row: Int): Rect {
        val c = cellRect(col, row)
        val contentH = iconPx + labelH + (if (labelH > 0f) 4f * dp else 0f)
        val top = c.top + (c.height - contentH) / 2f
        val left = c.left + (c.width - iconPx) / 2f
        return Rect(left, top, left + iconPx, top + iconPx)
    }

    fun cellAt(p: Offset): Pair<Int, Int>? {
        val x = p.x - gridLeft
        val y = p.y - gridTop
        if (x < 0f || y < 0f) return null
        val c = (x / cellW).toInt()
        val r = (y / cellH).toInt()
        if (c >= cols || r >= rows) return null
        return c to r
    }

    val dockSlotW: Float get() = dock.width / DOCK_SIZE

    fun dockSlotRect(i: Int): Rect {
        val cx = dock.left + dockSlotW * (i + 0.5f)
        val cy = dock.center.y
        return Rect(cx - dockIconPx / 2f, cy - dockIconPx / 2f, cx + dockIconPx / 2f, cy + dockIconPx / 2f)
    }

    fun dockIndexAt(p: Offset): Int = ((p.x - dock.left) / dockSlotW).toInt().coerceIn(0, DOCK_SIZE - 1)
}

fun computeMetrics(
    width: Float,
    height: Float,
    topInset: Float,
    bottomInset: Float,
    dp: Float,
    s: XiosSettings
): GridMetrics {
    val side = 14f * dp
    val cols = s.gridCols
    val rows = s.gridRows
    val cellW = (width - 2f * side) / cols
    val baseIcon = min(cellW * 0.74f * s.iconScale, 68f * dp)
    val dockH = baseIcon + 24f * dp
    val dockBottom = height - bottomInset - 10f * dp
    val dock = Rect(side, dockBottom - dockH, width - side, dockBottom)
    val indicatorH = 22f * dp
    val gridTop = topInset + 46f * dp
    val gridBottom = dock.top - indicatorH - 6f * dp
    val cellH = ((gridBottom - gridTop) / rows).coerceAtLeast(40f * dp)
    val labelH = if (s.showLabels) 15f * dp * s.labelScale else 0f
    val fit = (cellH - labelH - 10f * dp).coerceAtLeast(24f * dp)
    val iconPx = min(baseIcon, fit)
    return GridMetrics(
        width, height, cols, rows, side, gridTop, cellW, cellH, iconPx, labelH,
        dock, baseIcon, dock.top - indicatorH - 2f * dp, topInset + 46f * dp, dp
    )
}

/** Status drag yang sedang berlangsung. Setiap properti adalah state agar UI bereaksi tepat sasaran. */
@Stable
class DragState(val item: HomeItem, val fromDock: Boolean, val grab: Offset, val originIndex: Int) {
    var pos by mutableStateOf(Offset.Zero)
    var previewIndex by mutableIntStateOf(originIndex)
    var intoDock by mutableStateOf(fromDock)
    var dockIndex by mutableIntStateOf(0)
    var hoverTargetId by mutableStateOf<Long?>(null)
    var folderReady by mutableStateOf(false)
    var edge by mutableIntStateOf(0)
}

internal class LongPressHolder {
    var hit: com.senzaproject.xios.feature.gesture.GestureHit? = null
    var start: Offset = Offset.Zero
}

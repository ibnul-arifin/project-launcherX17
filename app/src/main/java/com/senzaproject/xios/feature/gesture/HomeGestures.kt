package com.senzaproject.xios.feature.gesture

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import com.senzaproject.xios.core.model.HomeItem
import kotlin.math.abs

/** Hasil hit-test: item yang tertekan beserta posisinya. */
class GestureHit(
    val item: HomeItem,
    val inDock: Boolean,
    val index: Int,
    val rect: Rect,
    val onBadge: Boolean
)

interface HomeGestureHandler {
    fun hitTest(p: Offset): GestureHit?
    fun isEdit(): Boolean
    fun canLongPressEmpty(p: Offset): Boolean
    fun canSwipeVertical(start: Offset): Boolean
    fun onPress(hit: GestureHit?)
    fun onRelease()
    fun onTap(p: Offset, hit: GestureHit?)
    /** true bila gestur diteruskan sebagai drag (event berikutnya dikonsumsi). */
    fun onLongPress(p: Offset, hit: GestureHit?): Boolean
    fun onDragMove(p: Offset)
    fun onDragEnd(p: Offset)
    fun onVerticalDrag(totalDy: Float, start: Offset)
    fun onVerticalEnd(totalDy: Float, velocityY: Float, start: Offset)
}

private enum class Outcome { NONE, TAP, MOVE, CANCEL }

/**
 * Satu-satunya pointerInput untuk Home: tap, long-press, drag item, dan swipe vertikal.
 * Berjalan di pass Initial (sebelum pager) dan hanya mengonsumsi event setelah niat gestur jelas,
 * sehingga geser horizontal antarhalaman tetap ditangani pager.
 */
fun Modifier.homeGestures(handler: () -> HomeGestureHandler): Modifier = pointerInput(Unit) {
    val slop = viewConfiguration.touchSlop
    val longPressMs = viewConfiguration.longPressTimeoutMillis

    awaitEachGesture {
        // Handler diambil ulang tiap pemanggilan agar selalu memakai state Compose terbaru (mis. jumlah halaman saat drag).
        fun h(): HomeGestureHandler = handler()
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val pointerId = down.id
        val start = down.position
        val hit = h().hitTest(start)
        h().onPress(hit)

        val canLongPress = hit != null || h().canLongPressEmpty(start)
        val timeout = when {
            !canLongPress -> 600_000L
            hit != null && h().isEdit() -> 130L
            else -> longPressMs
        }

        var outcome = Outcome.NONE
        var last = start
        val completed = withTimeoutOrNull(timeout) {
            while (outcome == Outcome.NONE) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == pointerId }
                if (change == null || change.isConsumed) {
                    outcome = Outcome.CANCEL
                } else if (change.changedToUpIgnoreConsumed()) {
                    last = change.position
                    outcome = Outcome.TAP
                } else {
                    last = change.position
                    if ((change.position - start).getDistance() > slop) outcome = Outcome.MOVE
                }
            }
            true
        }

        if (completed == null) {
            // Long press.
            val tracking = h().onLongPress(start, hit)
            if (!tracking) {
                h().onRelease()
                return@awaitEachGesture
            }
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                change.consume()
                if (change.changedToUpIgnoreConsumed()) {
                    h().onDragEnd(change.position)
                    break
                }
                h().onDragMove(change.position)
            }
            h().onRelease()
            return@awaitEachGesture
        }

        h().onRelease()
        when (outcome) {
            Outcome.TAP -> h().onTap(last, hit)
            Outcome.MOVE -> {
                val dx = last.x - start.x
                val dy = last.y - start.y
                if (abs(dy) > abs(dx) && h().canSwipeVertical(start)) {
                    val tracker = VelocityTracker()
                    var total = dy
                    h().onVerticalDrag(total, start)
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        change.consume()
                        tracker.addPointerInputChange(change)
                        total = change.position.y - start.y
                        if (change.changedToUpIgnoreConsumed()) {
                            h().onVerticalEnd(total, tracker.calculateVelocity().y, start)
                            break
                        }
                        h().onVerticalDrag(total, start)
                    }
                }
            }
            else -> Unit
        }
    }
}

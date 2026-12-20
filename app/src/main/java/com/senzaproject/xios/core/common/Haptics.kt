package com.senzaproject.xios.core.common

import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View

/** Haptic lewat HapticFeedbackConstants, dibatasi satu kali per 50 ms. */
class Haptics {
    enum class Kind { LIFT, DROP, TICK, CONFIRM }

    @Volatile var enabled: Boolean = true
    private var last = 0L

    fun perform(view: View, kind: Kind) {
        if (!enabled) return
        val now = SystemClock.uptimeMillis()
        if (now - last < 50L) return
        last = now
        val constant = when (kind) {
            Kind.LIFT -> HapticFeedbackConstants.LONG_PRESS
            Kind.DROP ->
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.GESTURE_END
                else HapticFeedbackConstants.VIRTUAL_KEY
            Kind.TICK ->
                if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.SEGMENT_TICK
                else HapticFeedbackConstants.CLOCK_TICK
            Kind.CONFIRM ->
                if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
                else HapticFeedbackConstants.CONTEXT_CLICK
        }
        view.performHapticFeedback(constant)
    }
}

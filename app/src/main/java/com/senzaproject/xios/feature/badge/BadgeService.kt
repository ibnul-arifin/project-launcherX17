package com.senzaproject.xios.feature.badge

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.math.max

/** Hitungan badge per paket. Hanya aktif jika pengguna memberi izin akses notifikasi. */
object BadgeStore {
    val counts = MutableStateFlow<Map<String, Int>>(emptyMap())
}

class BadgeService : NotificationListenerService() {

    override fun onListenerConnected() = refresh()

    override fun onListenerDisconnected() {
        BadgeStore.counts.value = emptyMap()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()

    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val result = HashMap<String, Int>()
        try {
            activeNotifications?.forEach { sbn ->
                val n = sbn.notification
                if (sbn.isOngoing || (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return@forEach
                result[sbn.packageName] = (result[sbn.packageName] ?: 0) + max(1, n.number)
            }
        } catch (_: SecurityException) {
        }
        BadgeStore.counts.value = result
    }
}

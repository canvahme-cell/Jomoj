package com.jomoj.app.vault

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jomoj.app.JomojApp

/**
 * Hides the content of notifications from locked phone apps: the original notification is
 * removed at once and replaced by Jomoj's own "New notification" with the app's icon.
 *
 * Calls and ongoing notifications (music, uploads, foreground services) are left alone, so
 * incoming calls can still be answered.
 */
class VaultNotificationListener : NotificationListenerService() {

    private val seenKeys = HashSet<String>()

    override fun onListenerConnected() {
        runCatching { activeNotifications }.getOrNull()?.forEach { handle(it) }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        handle(sbn)
    }

    private fun handle(sbn: StatusBarNotification) {
        val c = (applicationContext as JomojApp).container ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        if (pkg !in c.lockedAppsNow()) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        if (n.category == Notification.CATEGORY_CALL) return

        runCatching { cancelNotification(sbn.key) }
        // A group summary carries no message of its own; the child notifications are handled.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        if (seenKeys.size > 500) seenKeys.clear()
        val update = !seenKeys.add(sbn.key)
        val silentUpdate = update && n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0
        VaultNotifier.post(this, pkg, n.contentIntent, newAlert = !silentUpdate)
    }
}

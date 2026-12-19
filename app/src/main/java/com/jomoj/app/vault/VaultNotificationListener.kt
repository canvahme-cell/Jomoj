package com.jomoj.app.vault

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jomoj.app.JomojApp
import com.jomoj.app.data.VaultNotif

/**
 * Applies each Vault app's notification choice. Every copy of an app (normal app, the phone's
 * dual-app copy) is its own Vault entry, matched by package and Android user.
 *
 * - NORMAL: left alone.
 * - MASKED: the original is removed at once and Jomoj posts "New notification" with the app's icon.
 * - NONE: the original is removed, nothing is shown.
 * While the app is unlocked (and "normal while unlocked" is on) notifications are left alone.
 *
 * Calls and ongoing notifications (music, uploads, foreground services) are never touched,
 * so incoming calls can still be answered.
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
        val userId = PhoneApps.idOf(sbn.user)
        val entry = c.vaultAppsNow().firstOrNull { it.pkg == pkg && it.userId == userId } ?: return
        if (entry.notif == VaultNotif.NORMAL) return
        if (entry.normalWhileUnlocked && c.appLock.isUnlocked(entry.key, c.relockSeconds(entry.relockSeconds))) return

        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        if (n.category == Notification.CATEGORY_CALL) return

        runCatching { cancelNotification(sbn.key) }
        if (entry.notif == VaultNotif.NONE) return
        // A group summary carries no message of its own; the child notifications are handled.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        if (seenKeys.size > 500) seenKeys.clear()
        val update = !seenKeys.add(sbn.key)
        val silentUpdate = update && n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0
        VaultNotifier.post(this, pkg, userId, n.contentIntent, newAlert = !silentUpdate)
    }
}

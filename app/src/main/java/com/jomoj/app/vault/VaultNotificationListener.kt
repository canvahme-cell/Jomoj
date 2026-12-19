package com.jomoj.app.vault

import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.jomoj.app.JomojApp
import com.jomoj.app.data.ClonePolicyFile
import com.jomoj.app.data.VaultNotif

/**
 * Applies each Vault app's notification choice. Every copy of an app (normal app, the phone's
 * dual-app copy) is its own Vault entry, matched by package and Android user.
 *
 * For a LOCKED app the app's own notification never stays in the shade while it is locked,
 * because tapping it would open the app without PIN/fingerprint. It is removed and Jomoj posts
 * its own notification, whose tap goes through the unlock screen:
 * - NORMAL: Jomoj's copy shows the sender and message.
 * - MASKED: Jomoj's copy says only "New notification".
 * - NONE: nothing is shown.
 * While the app is unlocked (and "normal while unlocked" is on) the app's own notifications
 * are left alone; when it locks again (timer or screen off) the ones still showing are
 * replaced the same way.
 *
 * An app that is in the Vault but not locked keeps its old behaviour (NORMAL untouched).
 * Calls and ongoing notifications (music, uploads, foreground services) are never touched,
 * so incoming calls can still be answered.
 */
class VaultNotificationListener : NotificationListenerService() {

    private val seenKeys = HashSet<String>()
    private val main = Handler(Looper.getMainLooper())
    private var recheckScheduled = false

    private val recheck = Runnable {
        recheckScheduled = false
        rescan()
    }

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            // Screen off locks every Vault app (also done by the app-lock service, if running).
            (applicationContext as JomojApp).container?.appLock?.lockAll()
            ClonePolicyFile.clearUnlocks(applicationContext)
            main.postDelayed({ rescan() }, 300)
        }
    }

    override fun onListenerConnected() {
        instance = this
        runCatching { registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF)) }
        rescan()
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        runCatching { unregisterReceiver(screenOff) }
        main.removeCallbacks(recheck)
        recheckScheduled = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        handle(sbn, rescan = false)
    }

    /** Re-applies the rules to what is in the shade now, e.g. after an app locked again. */
    fun rescan() {
        runCatching { activeNotifications }.getOrNull()?.forEach { handle(it, rescan = true) }
    }

    private fun handle(sbn: StatusBarNotification, rescan: Boolean) {
        val c = (applicationContext as JomojApp).container ?: return
        val pkg = sbn.packageName ?: return
        if (pkg == packageName) return
        val userId = PhoneApps.idOf(sbn.user)
        val entry = c.vaultAppsNow().firstOrNull { it.pkg == pkg && it.userId == userId } ?: return
        if (entry.notif == VaultNotif.NORMAL && !entry.lock) return

        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        if (n.category == Notification.CATEGORY_CALL) return

        val showOriginalWhileUnlocked = entry.normalWhileUnlocked || entry.notif == VaultNotif.NORMAL
        if (showOriginalWhileUnlocked && c.appLock.isUnlocked(entry.key, c.relockSeconds(entry.relockSeconds))) {
            // Left as it is for now; check again later, the app may lock before it is tapped.
            if (entry.lock) scheduleRecheck()
            return
        }

        runCatching { cancelNotification(sbn.key) }
        if (entry.notif == VaultNotif.NONE) return
        // A group summary carries no message of its own; the child notifications are handled.
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        if (seenKeys.size > 500) seenKeys.clear()
        val update = !seenKeys.add(sbn.key)
        val silentUpdate = rescan || (update && n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        val content = if (entry.notif == VaultNotif.NORMAL) VaultNotifier.Content.of(n) else null
        VaultNotifier.post(this, pkg, userId, n.contentIntent, newAlert = !silentUpdate, content = content)
    }

    private fun scheduleRecheck() {
        if (recheckScheduled) return
        recheckScheduled = true
        main.postDelayed(recheck, RECHECK_MS)
    }

    companion object {
        private const val RECHECK_MS = 30_000L

        @Volatile
        var instance: VaultNotificationListener? = null
            private set

        /** Asks the running listener (if any) to re-apply the rules soon. */
        fun requestRescan() {
            val l = instance ?: return
            l.main.post { l.rescan() }
        }
    }
}

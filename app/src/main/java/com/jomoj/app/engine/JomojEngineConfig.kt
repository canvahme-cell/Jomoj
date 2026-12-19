package com.jomoj.app.engine

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.jomoj.app.R
import com.jomoj.app.data.ClonePolicyFile
import com.jomoj.app.data.NotificationMode
import com.jomoj.app.vault.CloneUnlockActivity
import top.niunaijun.blackbox.app.configuration.ClientConfiguration
import java.io.File

/**
 * Engine configuration. This object exists in every Jomoj process (main UI, the engine
 * service process ":black" and each clone process ":pN"), so it must stay lightweight.
 */
class JomojEngineConfig(private val context: Context) : ClientConfiguration() {

    override fun getHostPackageName(): String = context.packageName

    override fun isEnableDaemonService(): Boolean = true

    override fun requestInstallPackage(file: File?, userId: Int): Boolean = false

    /** Runs in the ":black" process for every notification a clone posts. */
    override fun onPostNotification(packageName: String, userId: Int, id: Int, notification: Notification): Notification? {
        val policy = ClonePolicyFile.get(context, packageName, userId) ?: return notification
        // Vault: while the clone is unlocked its notifications show normally.
        val unlocked = policy.normalWhileUnlocked && ClonePolicyFile.isUnlocked(context, packageName, userId)
        var n = when (if (unlocked) NotificationMode.FULL else policy.mode) {
            NotificationMode.NONE -> return null
            NotificationMode.GENERIC -> generic(notification, policy.label, policy.color)
            NotificationMode.FULL -> notification.also {
                // Make it obvious which clone the message belongs to.
                it.extras.putCharSequence(Notification.EXTRA_SUB_TEXT, policy.label)
                it.color = policy.color
            }
        }
        if (policy.muted) n = silence(n)
        // Vault: a locked clone must never open straight from its notification.
        if (policy.locked) n = protect(n, packageName, userId, id)
        return n
    }

    /**
     * Sends every tap on a locked clone's notification through Jomoj's unlock screen. The
     * clone's own tap action is handed to that screen and only sent after PIN/fingerprint.
     * Actions that could open the app are dropped; reply actions (they open nothing) stay.
     * Incoming-call screens are kept so calls can still be answered.
     */
    private fun protect(n: Notification, packageName: String, userId: Int, id: Int): Notification {
        val requestCode = (packageName.hashCode() * 31 + userId) * 31 + id
        n.contentIntent = CloneUnlockActivity.pendingIntent(context, packageName, userId, requestCode, n.contentIntent)
        if (n.category != Notification.CATEGORY_CALL) n.fullScreenIntent = null
        n.actions = n.actions?.filter { a -> !a.remoteInputs.isNullOrEmpty() }?.toTypedArray()
        if (Build.VERSION.SDK_INT >= 29) runCatching {
            // A bubble would open the chat without unlock.
            Notification::class.java.getDeclaredField("mBubbleMetadata").apply { isAccessible = true }.set(n, null)
        }
        return n
    }

    private fun generic(src: Notification, label: String, color: Int): Notification {
        val channel = if (Build.VERSION.SDK_INT >= 26) src.channelId else null
        val b = if (Build.VERSION.SDK_INT >= 26 && channel != null) Notification.Builder(context, channel)
        else @Suppress("DEPRECATION") Notification.Builder(context)
        val smallIcon = src.smallIcon
        if (smallIcon != null) b.setSmallIcon(smallIcon) else b.setSmallIcon(R.drawable.ic_notification)
        b.setContentTitle(label)
            .setContentText(context.getString(R.string.notif_generic_text))
            .setContentIntent(src.contentIntent)
            .setDeleteIntent(src.deleteIntent)
            .setAutoCancel(true)
            .setWhen(src.`when`)
            .setShowWhen(true)
            .setColor(color)
            .setCategory(src.category)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
        src.group?.let { b.setGroup(it) }
        if (src.flags and Notification.FLAG_GROUP_SUMMARY != 0) b.setGroupSummary(true)
        if (src.number > 0) b.setNumber(src.number)
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < 26) b.setPriority(src.priority)
        return b.build()
    }

    private fun silence(n: Notification): Notification {
        @Suppress("DEPRECATION")
        run {
            n.sound = null
            n.vibrate = null
            n.defaults = 0
        }
        n.flags = n.flags or Notification.FLAG_ONLY_ALERT_ONCE
        if (Build.VERSION.SDK_INT >= 26) {
            ensureSilentChannel()
            runCatching {
                val f = Notification::class.java.getDeclaredField("mChannelId")
                f.isAccessible = true
                f.set(n, SILENT_CHANNEL)
            }
        }
        return n
    }

    private fun ensureSilentChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(SILENT_CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(SILENT_CHANNEL, context.getString(R.string.notif_silent_channel), NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    companion object {
        const val SILENT_CHANNEL = "jomoj_muted_clones"
    }
}

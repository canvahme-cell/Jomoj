package com.jomoj.app.vault

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import com.jomoj.app.R
import com.jomoj.app.data.VaultApp
import java.util.concurrent.ConcurrentHashMap

/**
 * Posts Jomoj's own, content-free notification for a locked phone app ("WhatsApp · New
 * notification") and remembers where the original notification pointed, so that after unlock
 * the user lands in the right chat. Each copy of an app (per Android user) is kept apart.
 */
object VaultNotifier {
    const val CHANNEL = "jomoj_vault_apps"
    private const val ID_BASE = 0x4A4D0000

    private val targets = ConcurrentHashMap<String, PendingIntent>()
    private val counts = ConcurrentHashMap<String, Int>()

    private fun idFor(key: String) = ID_BASE + (key.hashCode() and 0xFFFF)

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, ctx.getString(R.string.vault_notif_channel), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = ctx.getString(R.string.vault_notif_channel_desc)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setShowBadge(true)
                }
            )
        }
    }

    /** Label and icon for one copy of an app; the phone's second copy gets its badge and "(2)". */
    fun labelOf(ctx: Context, pkg: String, userId: Int): String {
        val pm = ctx.packageManager
        val label = runCatching { pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString() }.getOrDefault(pkg)
        return if (userId == PhoneApps.myUserId) label else ctx.getString(R.string.vault_second_copy, label)
    }

    /** Sender and message copied from the app's notification (NORMAL mode of a locked app). */
    data class Content(val title: CharSequence?, val text: CharSequence?) {
        companion object {
            fun of(n: Notification): Content? {
                val e = n.extras ?: return null
                val title = e.getCharSequence(Notification.EXTRA_TITLE)
                val text = e.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: e.getCharSequence(Notification.EXTRA_TEXT)
                return if (title == null && text == null) null else Content(title, text)
            }
        }
    }

    /**
     * @param newAlert false for silent updates of a notification the user was already told about.
     * @param content shown instead of "New notification" when not null.
     */
    fun post(ctx: Context, pkg: String, userId: Int, original: PendingIntent?, newAlert: Boolean, content: Content? = null) {
        ensureChannel(ctx)
        val key = VaultApp.keyOf(pkg, userId)
        if (original != null) targets[key] = original
        val count = if (newAlert) counts.merge(key, 1, Int::plus) ?: 1 else counts[key] ?: 1
        val inst = runCatching { PhoneApps.find(ctx, pkg, userId) }.getOrNull()
        val label = labelOf(ctx, pkg, userId)
        val icon: Bitmap? = runCatching {
            (inst?.icon ?: ctx.packageManager.getApplicationIcon(pkg)).toBitmap(128, 128)
        }.getOrNull()

        val tap = PendingIntent.getActivity(
            ctx, idFor(key),
            Intent(ctx, VaultUnlockActivity::class.java)
                .putExtra(VaultUnlockActivity.EXTRA_PACKAGE, pkg)
                .putExtra(VaultUnlockActivity.EXTRA_USERS, intArrayOf(userId))
                .putExtra(VaultUnlockActivity.EXTRA_FROM_NOTIFICATION, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val generic = if (count > 1) ctx.getString(R.string.vault_notif_many, count) else ctx.getString(R.string.vault_notif_one)
        val title: CharSequence = content?.title ?: label
        val text: CharSequence = content?.text ?: generic
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .apply { if (icon != null) setLargeIcon(icon) }
            .setContentTitle(title)
            .setContentText(text)
            .apply {
                if (content != null) {
                    setSubText(label)
                    setStyle(Notification.BigTextStyle().bigText(text))
                }
            }
            .setNumber(count)
            .setCategory(Notification.CATEGORY_MESSAGE)
            .apply {
                if (content != null) {
                    // On the lock screen only "App · New notification" is shown, not the message.
                    setVisibility(Notification.VISIBILITY_PRIVATE)
                    setPublicVersion(
                        Notification.Builder(ctx, CHANNEL)
                            .setSmallIcon(R.drawable.ic_notification)
                            .setContentTitle(label)
                            .setContentText(generic)
                            .build()
                    )
                } else {
                    setVisibility(Notification.VISIBILITY_PUBLIC)
                }
            }
            .setOnlyAlertOnce(!newAlert)
            .setAutoCancel(true)
            .setShowWhen(true)
            .setContentIntent(tap)
            .build()
        ctx.getSystemService(NotificationManager::class.java).notify(idFor(key), n)
    }

    /** Where the last notification of this copy wanted to go; consumed by the unlock screen. */
    fun takeTarget(pkg: String, userId: Int): PendingIntent? = targets.remove(VaultApp.keyOf(pkg, userId))

    fun clear(ctx: Context, pkg: String, userId: Int) {
        val key = VaultApp.keyOf(pkg, userId)
        counts.remove(key)
        targets.remove(key)
        ctx.getSystemService(NotificationManager::class.java).cancel(idFor(key))
    }
}

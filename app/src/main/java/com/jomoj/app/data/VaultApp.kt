package com.jomoj.app.data

import org.json.JSONArray
import org.json.JSONObject

/** What a vault app's notifications look like while it is locked. */
enum class VaultNotif { NORMAL, MASKED, NONE }

/** Seconds choices for "ask again after"; [RELOCK_DEFAULT] = the Vault default (Settings → Auto-lock). */
const val RELOCK_DEFAULT = -1
const val RELOCK_SCREEN_OFF = Int.MAX_VALUE
val RelockChoices = listOf(RELOCK_DEFAULT, 0, 30, 60, 300, 900, 3600, RELOCK_SCREEN_OFF)

/**
 * One instance of an app installed on the phone, kept in the Vault. [userId] is the Android
 * user it runs in: 0 for the normal app, another id for the phone's own dual-app / clone copy.
 * Every instance is a separate entry, so locking one never locks the others.
 */
data class VaultApp(
    val pkg: String,
    val userId: Int,
    val lock: Boolean = true,
    /** The user chose "Lock + Hide" (the phone itself hides the icon; Jomoj can't). */
    val hide: Boolean = false,
    val notif: VaultNotif = VaultNotif.MASKED,
    /** Show notifications normally while this app is unlocked. */
    val normalWhileUnlocked: Boolean = true,
    val relockSeconds: Int = RELOCK_DEFAULT,
) {
    val key: String get() = keyOf(pkg, userId)

    companion object {
        fun keyOf(pkg: String, userId: Int) = "app:$pkg:$userId"

        fun encode(list: List<VaultApp>): String = JSONArray().apply {
            list.forEach { a ->
                put(JSONObject().apply {
                    put("pkg", a.pkg)
                    put("user", a.userId)
                    put("lock", a.lock)
                    put("hide", a.hide)
                    put("notif", a.notif.name)
                    put("normalUnlocked", a.normalWhileUnlocked)
                    put("relock", a.relockSeconds)
                })
            }
        }.toString()

        fun decode(text: String?): List<VaultApp> {
            if (text.isNullOrBlank()) return emptyList()
            return runCatching {
                val arr = JSONArray(text)
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    VaultApp(
                        pkg = o.getString("pkg"),
                        userId = o.optInt("user", 0),
                        lock = o.optBoolean("lock", true),
                        hide = o.optBoolean("hide", false),
                        notif = runCatching { VaultNotif.valueOf(o.getString("notif")) }.getOrDefault(VaultNotif.MASKED),
                        normalWhileUnlocked = o.optBoolean("normalUnlocked", true),
                        relockSeconds = o.optInt("relock", RELOCK_DEFAULT),
                    )
                }
            }.getOrDefault(emptyList())
        }
    }
}

fun VaultNotif.toCloneMode(): NotificationMode = when (this) {
    VaultNotif.NORMAL -> NotificationMode.FULL
    VaultNotif.MASKED -> NotificationMode.GENERIC
    VaultNotif.NONE -> NotificationMode.NONE
}

/** Key used by the app-lock state for a Jomoj clone. */
fun cloneLockKey(cloneId: Long) = "clone:$cloneId"

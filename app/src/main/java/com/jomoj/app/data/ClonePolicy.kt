package com.jomoj.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Per-clone runtime policy shared with the engine's service process (":black").
 *
 * The Room database lives in the main process, but notifications are posted from the
 * engine process, so the main process mirrors the few fields it needs into a small
 * JSON file in app-private storage. Both processes run under the same Linux uid.
 */
data class ClonePolicy(
    val packageName: String,
    val userId: Int,
    val label: String,
    val color: Int,
    val mode: NotificationMode,
    val muted: Boolean,
    val hidden: Boolean,
    val normalWhileUnlocked: Boolean = true,
    /** Opening needs PIN/fingerprint (locked or in the Vault); notification taps go through the gate. */
    val locked: Boolean = false,
    val cloneId: Long = -1,
)

object ClonePolicyFile {
    private const val NAME = "clone_policy.json"

    @Volatile private var cache: Map<String, ClonePolicy> = emptyMap()
    @Volatile private var cacheStamp = -1L

    private fun file(context: Context) = File(context.filesDir, NAME)
    private fun key(pkg: String, userId: Int) = "$pkg#$userId"

    fun write(context: Context, clones: List<Clone>, appLabel: (String) -> String) {
        val arr = JSONArray()
        clones.forEach { c ->
            arr.put(JSONObject().apply {
                put("pkg", c.packageName)
                put("uid", c.engineUserId)
                put("label", "${appLabel(c.packageName)} · ${c.displayName}")
                put("color", c.badgeColor.toInt())
                put("mode", c.notificationMode.name)
                put("muted", c.muted)
                put("hidden", c.inVault)
                put("normalUnlocked", c.normalWhileUnlocked)
                put("locked", c.locked || c.inVault)
                put("id", c.id)
            })
        }
        val target = file(context)
        val tmp = File(context.filesDir, "$NAME.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(target)
    }

    /** Read (cached by mtime) — safe to call for every notification. */
    fun get(context: Context, pkg: String, userId: Int): ClonePolicy? {
        val f = file(context)
        val stamp = if (f.exists()) f.lastModified() else 0L
        if (stamp != cacheStamp) {
            cache = runCatching { parse(f.readText()) }.getOrDefault(emptyMap())
            cacheStamp = stamp
        }
        return cache[key(pkg, userId)]
    }

    private fun parse(text: String): Map<String, ClonePolicy> {
        val arr = JSONArray(text)
        val out = HashMap<String, ClonePolicy>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val p = ClonePolicy(
                packageName = o.getString("pkg"),
                userId = o.getInt("uid"),
                label = o.optString("label"),
                color = o.optInt("color"),
                mode = runCatching { NotificationMode.valueOf(o.getString("mode")) }.getOrDefault(NotificationMode.FULL),
                muted = o.optBoolean("muted"),
                hidden = o.optBoolean("hidden"),
                normalWhileUnlocked = o.optBoolean("normalUnlocked", true),
                // Older files have no "locked": treat Vault clones as locked (safe side).
                locked = o.optBoolean("locked", o.optBoolean("hidden")),
                cloneId = o.optLong("id", -1),
            )
            out[key(p.packageName, p.userId)] = p
        }
        return out
    }

    // --- unlock state, written by the main process, read by the engine process ---
    private const val UNLOCKS = "clone_unlocks.json"

    /** Marks a clone unlocked until [untilMs] (wall clock), so its notifications show normally. */
    fun markUnlocked(context: Context, pkg: String, userId: Int, untilMs: Long) = editUnlocks(context) {
        it.put(key(pkg, userId), untilMs)
    }

    fun clearUnlocks(context: Context) = editUnlocks(context) { o -> o.keys().asSequence().toList().forEach { o.remove(it) } }

    fun isUnlocked(context: Context, pkg: String, userId: Int): Boolean {
        val f = File(context.filesDir, UNLOCKS)
        if (!f.exists()) return false
        val until = runCatching { JSONObject(f.readText()).optLong(key(pkg, userId), 0L) }.getOrDefault(0L)
        return System.currentTimeMillis() < until
    }

    @Synchronized
    private fun editUnlocks(context: Context, change: (JSONObject) -> Unit) {
        val f = File(context.filesDir, UNLOCKS)
        val o = runCatching { JSONObject(f.readText()) }.getOrDefault(JSONObject())
        change(o)
        val tmp = File(context.filesDir, "$UNLOCKS.tmp")
        tmp.writeText(o.toString())
        tmp.renameTo(f)
    }
}

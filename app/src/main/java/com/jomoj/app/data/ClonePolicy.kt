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
            )
            out[key(p.packageName, p.userId)] = p
        }
        return out
    }
}

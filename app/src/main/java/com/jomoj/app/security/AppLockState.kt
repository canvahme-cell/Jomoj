package com.jomoj.app.security

import android.os.SystemClock
import com.jomoj.app.data.RELOCK_SCREEN_OFF

/**
 * Which Vault apps are unlocked right now. Keys are per instance ("app:<pkg>:<user>" for phone
 * apps, "clone:<id>" for Jomoj clones), so unlocking one copy never unlocks another.
 *
 * An unlocked app stays unlocked while it is in front. When another app comes to the front its
 * relock timer starts; coming back after the timer runs out asks again. Screen off locks all.
 */
class AppLockState {
    private class Entry(var leftAt: Long)

    private val unlocked = HashMap<String, Entry>()

    @Synchronized
    fun markUnlocked(key: String) {
        unlocked[key] = Entry(0L)
    }

    /** Called when the app with [key] (null: some other app) comes to the front. */
    @Synchronized
    fun onForeground(key: String?) {
        val now = SystemClock.elapsedRealtime()
        for ((k, e) in unlocked) if (k != key && e.leftAt == 0L) e.leftAt = now
    }

    /** Checks and, if still valid, keeps the unlock (the app is coming back to the front). */
    @Synchronized
    fun resumeIfUnlocked(key: String, relockSeconds: Int): Boolean {
        val ok = isUnlocked(key, relockSeconds)
        if (ok) unlocked[key]?.leftAt = 0L else unlocked.remove(key)
        return ok
    }

    /** Read-only check, e.g. for notifications. */
    @Synchronized
    fun isUnlocked(key: String, relockSeconds: Int): Boolean {
        val e = unlocked[key] ?: return false
        if (e.leftAt == 0L) return true
        if (relockSeconds == RELOCK_SCREEN_OFF) return true
        if (relockSeconds <= 0) return false
        return SystemClock.elapsedRealtime() - e.leftAt < relockSeconds * 1000L
    }

    @Synchronized
    fun lockAll() = unlocked.clear()
}

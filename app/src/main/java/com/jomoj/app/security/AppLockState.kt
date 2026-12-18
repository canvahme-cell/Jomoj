package com.jomoj.app.security

import android.os.SystemClock

/**
 * Which locked phone app (if any) the user has unlocked, and since when they left it.
 *
 * One app at a time stays unlocked while it is in front. Once another app comes to the
 * front, the auto-lock delay starts; coming back after it (or with "Immediately") asks again.
 * Screen off locks everything.
 */
class AppLockState {
    private var unlockedPkg: String? = null
    private var leftAt = 0L

    @Synchronized
    fun markUnlocked(pkg: String) {
        unlockedPkg = pkg
        leftAt = 0L
    }

    /** Called for every app that comes to the front (ignoring Jomoj, System UI and keyboards). */
    @Synchronized
    fun onForeground(pkg: String) {
        val u = unlockedPkg ?: return
        if (pkg != u && leftAt == 0L) leftAt = SystemClock.elapsedRealtime()
    }

    @Synchronized
    fun isUnlocked(pkg: String, autoLockSeconds: Int): Boolean {
        if (pkg != unlockedPkg) return false
        if (leftAt == 0L) return true
        val away = SystemClock.elapsedRealtime() - leftAt
        return if (autoLockSeconds > 0 && away < autoLockSeconds * 1000L) {
            leftAt = 0L
            true
        } else {
            unlockedPkg = null
            false
        }
    }

    @Synchronized
    fun lockAll() {
        unlockedPkg = null
        leftAt = 0L
    }
}

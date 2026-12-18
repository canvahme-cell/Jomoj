package com.jomoj.app.security

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Tracks whether the user has authenticated in this session. Jomoj re-locks after it
 * has been in the background longer than the configured auto-lock delay.
 */
class LockManager {
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private var backgroundedAt = 0L
    private val failures = MutableStateFlow(0)
    private var lockoutUntil = 0L

    fun unlock() {
        _unlocked.value = true
        failures.value = 0
    }

    fun lock() { _unlocked.value = false }

    fun onBackground() { backgroundedAt = SystemClock.elapsedRealtime() }

    fun onForeground(autoLockSeconds: Int) {
        if (backgroundedAt == 0L) return
        val away = SystemClock.elapsedRealtime() - backgroundedAt
        if (autoLockSeconds == 0 || away >= autoLockSeconds * 1000L) lock()
    }

    /** Returns remaining lockout millis after a failed attempt (0 = may retry now). */
    fun registerFailure(): Long {
        failures.value += 1
        if (failures.value >= 5) {
            val step = (failures.value - 4).coerceAtMost(6)
            lockoutUntil = SystemClock.elapsedRealtime() + 30_000L * step
        }
        return lockoutRemaining()
    }

    fun lockoutRemaining(): Long = (lockoutUntil - SystemClock.elapsedRealtime()).coerceAtLeast(0)
}

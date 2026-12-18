package com.jomoj.app.vault

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.jomoj.app.JomojApp

/**
 * Shows Jomoj's unlock screen whenever a locked phone app comes to the front.
 * Only window-change events are read (which app is in front); no screen content.
 */
class AppLockService : AccessibilityService() {

    private var lastGatePkg: String? = null
    private var lastGateAt = 0L

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            (applicationContext as JomojApp).container?.appLock?.lockAll()
        }
    }

    override fun onServiceConnected() {
        registerReceiver(screenOff, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenOff) }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg in IGNORED || pkg == currentKeyboard()) return
        val c = (applicationContext as JomojApp).container ?: return

        c.appLock.onForeground(pkg)
        if (pkg !in c.lockedAppsNow()) return
        if (c.appLock.isUnlocked(pkg, c.settingsNow.value.autoLockSeconds)) return

        val now = SystemClock.elapsedRealtime()
        if (pkg == lastGatePkg && now - lastGateAt < 800) return
        lastGatePkg = pkg
        lastGateAt = now
        VaultUnlockActivity.gate(this, pkg)
    }

    override fun onInterrupt() {}

    private fun currentKeyboard(): String? =
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')

    companion object {
        /** Overlays that come and go on top of apps without the user switching app. */
        private val IGNORED = setOf("com.android.systemui", "android", "com.vivo.upslide", "com.android.permissioncontroller")
    }
}

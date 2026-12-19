package com.jomoj.app.vault

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.jomoj.app.JomojApp
import com.jomoj.app.data.ClonePolicyFile
import com.jomoj.app.data.VaultApp

/**
 * Shows Jomoj's unlock screen whenever a locked Vault app comes to the front.
 * Only window-change events are read (which app is in front); no screen content.
 *
 * Accessibility events name the package but not which copy (normal app or the phone's
 * dual-app copy). When both copies exist and only one is locked, usage events tell them apart;
 * without usage access, opening either copy asks for unlock (safe side).
 */
class AppLockService : AccessibilityService() {

    private val main = Handler(Looper.getMainLooper())
    private var lastGateKey: String? = null
    private var lastGateAt = 0L

    private val screenOff = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            (applicationContext as JomojApp).container?.appLock?.lockAll()
            ClonePolicyFile.clearUnlocks(applicationContext)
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

        val entries = c.vaultAppsNow().filter { it.pkg == pkg }
        if (entries.isEmpty()) { c.appLock.onForeground(null); return }

        val users = PhoneApps.usersOf(this, pkg)
        if (users.size <= 1) {
            handle(entries.firstOrNull { it.userId == (users.firstOrNull() ?: PhoneApps.myUserId) }?.let { listOf(it) } ?: emptyList(), pkg)
            return
        }
        // Several copies installed: find out which one is in front.
        decideCopy(pkg, entries, attempt = 0)
    }

    private fun decideCopy(pkg: String, entries: List<VaultApp>, attempt: Int) {
        val mainInFront = PhoneApps.mainCopyInFront(this, pkg)
        when {
            mainInFront == null -> handle(entries, pkg) // can't tell: any locked copy asks
            mainInFront -> handle(entries.filter { it.userId == PhoneApps.myUserId }, pkg)
            attempt == 0 -> main.postDelayed({ decideCopy(pkg, entries, 1) }, 250) // usage event may lag
            else -> handle(entries.filter { it.userId != PhoneApps.myUserId }, pkg)
        }
    }

    /** [candidates]: Vault entries that may be the copy in front (more than one = undecided). */
    private fun handle(candidates: List<VaultApp>, pkg: String) {
        val c = (applicationContext as JomojApp).container ?: return
        val locked = candidates.filter { it.lock }
        val frontKey = candidates.singleOrNull()?.key
        c.appLock.onForeground(frontKey)
        if (locked.isEmpty()) return
        val needs = locked.filterNot { c.appLock.resumeIfUnlocked(it.key, c.relockSeconds(it.relockSeconds)) }
        if (needs.isEmpty()) return

        val gateKey = needs.joinToString(",") { it.key }
        val now = SystemClock.elapsedRealtime()
        if (gateKey == lastGateKey && now - lastGateAt < 800) return
        lastGateKey = gateKey
        lastGateAt = now
        VaultUnlockActivity.gate(this, pkg, needs.map { it.userId })
    }

    override fun onInterrupt() {}

    private fun currentKeyboard(): String? =
        Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)?.substringBefore('/')

    companion object {
        /** Overlays that come and go on top of apps without the user switching app. */
        private val IGNORED = setOf(
            "com.android.systemui", "android", "com.vivo.upslide", "com.android.permissioncontroller",
            "com.vivo.doubleinstance",
        )
    }
}

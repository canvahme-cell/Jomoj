package com.jomoj.app.vault

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import com.jomoj.app.R
import com.jomoj.app.container
import com.jomoj.app.security.PinHasher
import com.jomoj.app.ui.LocaleHelper
import com.jomoj.app.ui.lock.PinEntry
import com.jomoj.app.ui.theme.JomojTheme
import kotlinx.coroutines.runBlocking

/**
 * PIN / fingerprint screen in front of a locked phone app.
 *
 * Opened either by the app-lock service when the locked app comes to the front (gate mode:
 * unlock reveals the app, cancel goes home), or from Jomoj's masked notification
 * (unlock opens the chat the original notification pointed to).
 */
class VaultUnlockActivity : FragmentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the locked app's content out of screenshots and the recents preview.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    private fun render(intent: Intent) {
        val pkg = intent.getStringExtra(EXTRA_PACKAGE)
        if (pkg == null) { finish(); return }
        val fromNotification = intent.getBooleanExtra(EXTRA_FROM_NOTIFICATION, false)
        val c = container
        // Read fresh: on a cold start the cached snapshot may not be loaded yet.
        val settings = runBlocking { c.settings.current() }
        val pm = packageManager
        val label = runCatching { pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString() }.getOrDefault(pkg)
        setContent {
            JomojTheme(settings.palette) {
                PinEntry(
                    title = getString(R.string.vault_app_locked_title, label),
                    subtitle = getString(R.string.lock_body),
                    biometricEnabled = settings.biometricEnabled,
                    verify = { PinHasher.verify(it, settings.pinHash) },
                    onFailure = { c.lock.registerFailure() },
                    lockoutRemaining = { c.lock.lockoutRemaining() },
                    onSuccess = { onUnlocked(pkg, fromNotification) },
                    onCancel = { cancel(fromNotification) },
                )
            }
        }
    }

    private fun onUnlocked(pkg: String, fromNotification: Boolean) {
        val c = container
        c.appLock.markUnlocked(pkg)
        val target = VaultNotifier.takeTarget(pkg)
        VaultNotifier.clear(this, pkg)
        if (fromNotification) {
            if (target == null || !sendTarget(target)) {
                pm().getLaunchIntentForPackage(pkg)?.let {
                    startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun pm() = packageManager

    private fun sendTarget(target: android.app.PendingIntent): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 34) {
            val opts = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            target.send(this, 0, null, null, null, null, opts.toBundle())
        } else {
            target.send()
        }
    }.isSuccess

    private fun cancel(fromNotification: Boolean) {
        if (!fromNotification) {
            // Gate mode: don't reveal the locked app, go to the home screen instead.
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE = "vault_package"
        const val EXTRA_FROM_NOTIFICATION = "vault_from_notification"

        fun gate(ctx: Context, pkg: String) {
            ctx.startActivity(
                Intent(ctx, VaultUnlockActivity::class.java)
                    .putExtra(EXTRA_PACKAGE, pkg)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or
                            Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
            )
        }
    }
}

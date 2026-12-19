package com.jomoj.app.vault

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.jomoj.app.R
import com.jomoj.app.container
import com.jomoj.app.data.Clone
import com.jomoj.app.engine.EngineResult
import com.jomoj.app.security.PinHasher
import com.jomoj.app.ui.LocaleHelper
import com.jomoj.app.ui.lock.PinEntry
import com.jomoj.app.ui.theme.JomojTheme
import kotlinx.coroutines.launch

/**
 * Unlock screen for a tap on a locked clone's notification.
 *
 * The engine replaces the notification's tap action with this screen and passes the clone's
 * own action along. It is sent only after PIN/fingerprint, or right away while the clone is
 * still unlocked (its own "ask again after" time). Jomoj itself being unlocked does not count:
 * a notification tap always needs the clone's own unlock.
 */
class CloneUnlockActivity : FragmentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        val pkg = intent.getStringExtra(EXTRA_PACKAGE)
        val userId = intent.getIntExtra(EXTRA_USER, -1)
        if (pkg == null || userId < 0) { finish(); return }
        @Suppress("DEPRECATION")
        val target: PendingIntent? = intent.getParcelableExtra(EXTRA_TARGET)
        val c = container
        lifecycleScope.launch {
            val clone = c.repository.find(pkg, userId)
            if (clone == null) { finish(); return@launch }
            if (!c.cloneNeedsUnlock(clone)) { open(clone, target); return@launch }
            val settings = c.settings.current()
            val label = "${c.engine.appLabel(clone.packageName)} · ${clone.displayName}"
            setContent {
                JomojTheme(settings.palette) {
                    PinEntry(
                        title = getString(R.string.vault_app_locked_title, label),
                        subtitle = getString(R.string.lock_body),
                        biometricEnabled = settings.biometricEnabled,
                        verify = { PinHasher.verify(it, settings.pinHash) },
                        onFailure = { c.lock.registerFailure() },
                        lockoutRemaining = { c.lock.lockoutRemaining() },
                        onSuccess = { lifecycleScope.launch { open(clone, target) } },
                        onCancel = { finish() },
                    )
                }
            }
        }
    }

    private suspend fun open(clone: Clone, target: PendingIntent?) {
        val c = container
        c.onCloneOpened(clone)
        val sent = target != null && send(target)
        if (!sent) {
            when (val r = c.engine.launch(clone.packageName, clone.engineUserId)) {
                EngineResult.Ok -> Unit
                is EngineResult.Error -> Toast.makeText(this, getString(R.string.open_failed, r.message), Toast.LENGTH_LONG).show()
            }
        }
        c.repository.markOpened(clone)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }

    private fun send(target: PendingIntent): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 34) {
            val opts = ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            target.send(this, 0, null, null, null, null, opts.toBundle())
        } else {
            target.send()
        }
    }.isSuccess

    companion object {
        private const val EXTRA_PACKAGE = "clone_package"
        private const val EXTRA_USER = "clone_user"
        private const val EXTRA_TARGET = "clone_target"

        /** Tap action for a locked clone's notification. Called in the engine process. */
        fun pendingIntent(ctx: Context, pkg: String, userId: Int, requestCode: Int, target: PendingIntent?): PendingIntent =
            PendingIntent.getActivity(
                ctx, requestCode,
                Intent(ctx, CloneUnlockActivity::class.java)
                    .putExtra(EXTRA_PACKAGE, pkg)
                    .putExtra(EXTRA_USER, userId)
                    .apply { if (target != null) putExtra(EXTRA_TARGET, target) }
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
    }
}

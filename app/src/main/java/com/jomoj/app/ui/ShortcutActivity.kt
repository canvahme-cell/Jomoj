package com.jomoj.app.ui

import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.jomoj.app.R
import com.jomoj.app.container
import com.jomoj.app.data.Clone
import com.jomoj.app.engine.EngineResult
import com.jomoj.app.security.PinHasher
import com.jomoj.app.ui.lock.PinEntry
import com.jomoj.app.ui.theme.JomojTheme
import kotlinx.coroutines.launch

/** Opens a single clone from a home-screen shortcut, asking for unlock when the clone is protected. */
class ShortcutActivity : FragmentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getLongExtra(ShortcutHelper.EXTRA_ID, -1)
        val c = container
        lifecycleScope.launch {
            val clone = c.repository.get(id)
            if (clone == null) { finish(); return@launch }
            val settings = c.settings.current()
            val needsAuth = !c.lock.unlocked.value && c.cloneNeedsUnlock(clone)
            if (!needsAuth) { open(clone); return@launch }
            setContent {
                JomojTheme(settings.palette) {
                    PinEntry(
                        title = getString(R.string.lock_title),
                        subtitle = getString(R.string.lock_body),
                        biometricEnabled = settings.biometricEnabled,
                        verify = { PinHasher.verify(it, settings.pinHash) },
                        onFailure = { c.lock.registerFailure() },
                        lockoutRemaining = { c.lock.lockoutRemaining() },
                        onSuccess = { c.lock.unlock(); lifecycleScope.launch { open(clone) } },
                        onCancel = { finish() },
                    )
                }
            }
        }
    }

    private suspend fun open(clone: Clone) {
        val c = container
        when (val r = c.engine.launch(clone.packageName, clone.engineUserId)) {
            EngineResult.Ok -> { c.onCloneOpened(clone); c.repository.markOpened(clone) }
            is EngineResult.Error -> Toast.makeText(this, getString(R.string.open_failed, r.message), Toast.LENGTH_LONG).show()
        }
        finish()
    }
}

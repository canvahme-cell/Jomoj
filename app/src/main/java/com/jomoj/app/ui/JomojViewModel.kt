package com.jomoj.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jomoj.app.R
import com.jomoj.app.container
import com.jomoj.app.data.Clone
import com.jomoj.app.data.Palette
import com.jomoj.app.data.Settings
import com.jomoj.app.data.VaultApp
import com.jomoj.app.data.VaultNotif
import com.jomoj.app.data.toCloneMode
import com.jomoj.app.vault.PhoneApps
import com.jomoj.app.data.SettingsStore
import com.jomoj.app.engine.EngineResult
import com.jomoj.app.engine.InstalledApp
import com.jomoj.app.security.PinHasher
import com.jomoj.app.vault.VaultNotifier
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JomojViewModel(app: Application) : AndroidViewModel(app) {
    private val c = app.container
    val engine get() = c.engine

    val settings: StateFlow<Settings?> = c.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val clones: StateFlow<List<Clone>> = c.repository.clones
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val unlocked: StateFlow<Boolean> = c.lock.unlocked


    private val _apps = MutableStateFlow<List<InstalledApp>?>(null)
    val apps: StateFlow<List<InstalledApp>?> = _apps.asStateFlow()

    /** Package currently being cloned (drives the progress dialog). */
    private val _cloning = MutableStateFlow<String?>(null)
    val cloning: StateFlow<String?> = _cloning.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private fun str(id: Int, vararg args: Any) = getApplication<Application>().getString(id, *args)
    private fun toast(s: String) { _messages.trySend(s) }

    fun loadApps() {
        if (_apps.value != null) return
        viewModelScope.launch { _apps.value = engine.cloneableApps() }
    }

    fun createClone(app: InstalledApp, onDone: (Clone?) -> Unit = {}) {
        if (_cloning.value != null) return
        _cloning.value = app.label
        viewModelScope.launch {
            val r = c.repository.create(app.packageName)
            _cloning.value = null
            r.onSuccess { toast(str(R.string.clone_created, app.label)); onDone(it) }
                .onFailure { toast(str(R.string.clone_failed, it.message ?: "?")); onDone(null) }
        }
    }

    fun launch(clone: Clone) {
        viewModelScope.launch {
            if (!engine.isOriginalInstalled(clone.packageName)) {
                toast(str(R.string.original_missing)); return@launch
            }
            toast(str(R.string.opening, "${engine.appLabel(clone.packageName)} · ${clone.displayName}"))
            when (val r = engine.launch(clone.packageName, clone.engineUserId)) {
                EngineResult.Ok -> { c.onCloneOpened(clone); c.repository.markOpened(clone) }
                is EngineResult.Error -> toast(str(R.string.open_failed, r.message))
            }
        }
    }

    fun update(clone: Clone) = viewModelScope.launch { c.repository.update(clone) }
    fun delete(clone: Clone) = viewModelScope.launch { c.repository.delete(clone) }
    fun stop(clone: Clone) = viewModelScope.launch { engine.stop(clone.packageName, clone.engineUserId); toast(str(R.string.stopped)) }
    fun clearData(clone: Clone) = viewModelScope.launch { engine.clearData(clone.packageName, clone.engineUserId); toast(str(R.string.data_cleared)) }

    // --- vault: phone apps (each copy separately) ---
    val vaultApps: StateFlow<List<VaultApp>> = c.settings.vaultApps
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun putVaultApp(app: VaultApp) = viewModelScope.launch { c.settings.putVaultApp(app) }

    fun addVaultApp(app: VaultApp, label: String) = viewModelScope.launch {
        c.settings.putVaultApp(app)
        toast(str(R.string.locked_app_added, label))
    }

    fun removeVaultApp(app: VaultApp, label: String) = viewModelScope.launch {
        c.settings.removeVaultApp(app.key)
        VaultNotifier.clear(getApplication(), app.pkg, app.userId)
        toast(str(R.string.locked_app_removed, label))
    }

    /** Opens a Vault phone app from inside the (already unlocked) Vault. */
    fun openVaultApp(app: VaultApp) {
        val ctx = getApplication<Application>()
        c.appLock.markUnlocked(app.key)
        VaultNotifier.clear(ctx, app.pkg, app.userId)
        if (!PhoneApps.open(ctx, app.pkg, app.userId)) toast(str(R.string.original_missing))
    }

    /** Puts a Jomoj clone in the Vault with the chosen lock / hide / notification options. */
    fun addCloneToVault(clone: Clone, hide: Boolean, notif: VaultNotif) = viewModelScope.launch {
        c.repository.update(clone.copy(locked = true, inVault = hide, notificationMode = notif.toCloneMode()))
        toast(str(R.string.locked_app_added, "${engine.appLabel(clone.packageName)} · ${clone.displayName}"))
    }

    // --- security ---
    fun verifyPin(pin: String): Boolean = PinHasher.verify(pin, settings.value?.pinHash)
    fun unlock() = c.lock.unlock()
    fun lockNow() = c.lock.lock()
    fun registerFailure(): Long = c.lock.registerFailure()
    fun lockoutRemaining(): Long = c.lock.lockoutRemaining()

    fun setPin(pin: String, then: () -> Unit = {}) = viewModelScope.launch {
        c.settings.setPinHash(PinHasher.hash(pin)); then()
    }
    fun pinChanged() = toast(str(R.string.pin_changed))
    fun setBiometric(v: Boolean) = viewModelScope.launch { c.settings.setBiometric(v) }
    fun finishOnboarding() = viewModelScope.launch { c.settings.setOnboardingDone(); c.lock.unlock() }
    fun setPalette(p: Palette) = viewModelScope.launch { c.settings.setPalette(p) }
    fun setAutoLock(s: Int) = viewModelScope.launch { c.settings.setAutoLock(s) }
    fun setLockAppOnOpen(v: Boolean) = viewModelScope.launch { c.settings.setLockAppOnOpen(v) }
    fun setLanguage(lang: String) = viewModelScope.launch {
        SettingsStore.setLanguageSync(getApplication(), lang)
        c.settings.setLanguage(lang)
    }
    fun message(s: String) = toast(s)
}

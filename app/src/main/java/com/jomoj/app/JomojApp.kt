package com.jomoj.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.jomoj.app.data.AppDatabase
import com.jomoj.app.data.CloneRepository
import com.jomoj.app.data.Settings
import com.jomoj.app.data.SettingsStore
import com.jomoj.app.engine.CloneEngine
import com.jomoj.app.engine.JomojEngineConfig
import com.jomoj.app.security.AppLockState
import com.jomoj.app.security.LockManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import top.niunaijun.blackbox.BlackBoxCore

class JomojApp : Application() {

    /** Created only in the main (UI) process; null in engine and clone processes. */
    var container: AppContainer? = null
        private set

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(base)
        // Must run in every process: it decides whether this is the UI, the engine
        // service, or a clone process, and installs the engine's hooks accordingly.
        BlackBoxCore.get().doAttachBaseContext(base, JomojEngineConfig(base))
    }

    override fun onCreate() {
        super.onCreate()
        BlackBoxCore.get().doCreate()
        if (BlackBoxCore.get().isMainProcess) {
            val c = AppContainer(this)
            container = c
            ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
                override fun onStop(owner: LifecycleOwner) = c.lock.onBackground()
                override fun onStart(owner: LifecycleOwner) {
                    c.scope.launch { c.lock.onForeground(c.settings.current().autoLockSeconds) }
                }
            })
            c.scope.launch { c.repository.syncPolicy() }
        }
    }
}

class AppContainer(app: Application) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val engine = CloneEngine(app)
    val database = AppDatabase.create(app)
    val settings = SettingsStore(app)
    val repository = CloneRepository(app, database.clones(), engine)
    val lock = LockManager()

    /** Snapshots for services (notification listener, app lock) that need values synchronously. */
    val settingsNow: StateFlow<Settings> = settings.settings.stateIn(scope, SharingStarted.Eagerly, Settings())
    val appLock = AppLockState()

    @Volatile private var lockedCache: Set<String>? = null
    init { scope.launch { settings.lockedApps.collect { lockedCache = it } } }

    /** Locked phone apps, read synchronously; blocks briefly only before the first DataStore read. */
    fun lockedAppsNow(): Set<String> = lockedCache ?: runBlocking { settings.lockedApps.first() }
}

val Context.container: AppContainer
    get() = (applicationContext as JomojApp).container
        ?: error("AppContainer is only available in the main process")

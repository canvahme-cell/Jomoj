package com.jomoj.app.engine

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.niunaijun.blackbox.BlackBoxCore

/** An app installed on the phone that can be cloned. */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: Drawable,
    val isSystem: Boolean,
)

sealed interface EngineResult {
    data object Ok : EngineResult
    data class Error(val message: String) : EngineResult
}

/**
 * Thin wrapper over the virtualization engine. Every call is binder IPC to the engine
 * service process, so all of it runs on [Dispatchers.IO].
 */
class CloneEngine(private val context: Context) {
    private val core get() = BlackBoxCore.get()
    private val pm: PackageManager = context.packageManager

    /** Launchable apps installed on the phone, excluding Jomoj itself. */
    suspend fun cloneableApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val launcher = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(launcher, 0)
            .asSequence()
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .map {
                InstalledApp(
                    packageName = it.packageName,
                    label = it.loadLabel(pm).toString(),
                    icon = it.loadIcon(pm),
                    isSystem = it.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                )
            }
            .sortedWith(compareBy<InstalledApp> { it.isSystem }.thenBy { it.label.lowercase() })
            .toList()
    }

    /** Creates a fresh virtual user and installs [packageName] into it. */
    suspend fun install(packageName: String, userId: Int): EngineResult = withContext(Dispatchers.IO) {
        try {
            core.createUser(userId)
            val r = core.installPackageAsUser(packageName, userId)
            if (r.success) EngineResult.Ok else EngineResult.Error(r.msg ?: "Install failed")
        } catch (t: Throwable) {
            EngineResult.Error(t.message ?: t.javaClass.simpleName)
        }
    }

    suspend fun launch(packageName: String, userId: Int): EngineResult = withContext(Dispatchers.IO) {
        try {
            if (!core.isInstalled(packageName, userId)) {
                // Data survives in the engine, but re-register the package if needed (e.g. after an app update).
                val r = install(packageName, userId)
                if (r is EngineResult.Error) return@withContext r
            }
            if (core.launchApk(packageName, userId)) EngineResult.Ok
            else EngineResult.Error("No launcher activity")
        } catch (t: Throwable) {
            EngineResult.Error(t.message ?: t.javaClass.simpleName)
        }
    }

    suspend fun stop(packageName: String, userId: Int) = withContext(Dispatchers.IO) {
        runCatching { core.stopPackage(packageName, userId) }
    }

    suspend fun clearData(packageName: String, userId: Int) = withContext(Dispatchers.IO) {
        runCatching { core.clearPackage(packageName, userId) }
    }

    /** Removes the clone's package registration, all its data and its virtual user. */
    suspend fun remove(packageName: String, userId: Int) = withContext(Dispatchers.IO) {
        runCatching { core.stopPackage(packageName, userId) }
        runCatching { core.uninstallPackageAsUser(packageName, userId) }
        runCatching { core.deleteUser(userId) }
    }

    /** Finds disabled apps and apps hidden by the phone (e.g. vivo App hiding) too. */
    private val visibleFlags = PackageManager.MATCH_DISABLED_COMPONENTS or PackageManager.MATCH_DISABLED_UNTIL_USED_COMPONENTS

    /**
     * The app's info from the phone, or, when the phone hides it from other apps (vivo
     * "App hiding") or it is disabled, from the engine's own record of a clone of it.
     */
    private fun appInfo(packageName: String): ApplicationInfo? =
        runCatching { pm.getApplicationInfo(packageName, visibleFlags) }.getOrNull()
            ?: engineAppInfo(packageName)

    private fun engineAppInfo(packageName: String): ApplicationInfo? = runCatching {
        core.users.asSequence()
            .mapNotNull { u -> runCatching { BlackBoxCore.getBPackageManager().getApplicationInfo(packageName, 0, u.id) }.getOrNull() }
            .firstOrNull { it.sourceDir != null && File(it.sourceDir).exists() }
    }.getOrNull()

    fun appLabel(packageName: String): String = runCatching {
        appInfo(packageName)!!.loadLabel(pm).toString()
    }.getOrDefault(packageName)

    fun appIcon(packageName: String): Drawable? = runCatching { appInfo(packageName)!!.loadIcon(pm) }.getOrNull()

    /**
     * Whether a clone of [packageName] can still run. Clones run from the original app's APK,
     * which stays on the phone while the app is hidden or turned off, so those count as installed.
     */
    fun isOriginalInstalled(packageName: String): Boolean = appInfo(packageName) != null
}

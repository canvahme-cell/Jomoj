package com.jomoj.app.engine

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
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

    fun appLabel(packageName: String): String = runCatching {
        pm.getApplicationInfo(packageName, 0).loadLabel(pm).toString()
    }.getOrDefault(packageName)

    fun appIcon(packageName: String): Drawable? = runCatching { pm.getApplicationIcon(packageName) }.getOrNull()

    fun isOriginalInstalled(packageName: String): Boolean =
        runCatching { pm.getApplicationInfo(packageName, 0); true }.getOrDefault(false)
}

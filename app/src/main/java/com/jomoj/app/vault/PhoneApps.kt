package com.jomoj.app.vault

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle

/** One launchable copy of an app on the phone: the normal app, or the phone's dual-app copy. */
data class AppInstance(
    val pkg: String,
    val userId: Int,
    val label: String,
    val icon: Drawable,
    val component: ComponentName,
    /** True for the phone's own clone / dual-app / work copy. */
    val isSecondCopy: Boolean,
)

/** Lists and opens app instances across the phone's user profiles (main + dual apps). */
object PhoneApps {

    /** UserHandle.getIdentifier() is hidden; hashCode() returns the same id. */
    fun idOf(user: UserHandle): Int = user.hashCode()

    val myUserId: Int get() = idOf(Process.myUserHandle())

    fun instances(ctx: Context): List<AppInstance> {
        val la = ctx.getSystemService(LauncherApps::class.java)
        val me = myUserId
        return runCatching { la.profiles }.getOrDefault(listOf(Process.myUserHandle()))
            .flatMap { user ->
                runCatching { la.getActivityList(null, user) }.getOrDefault(emptyList())
                    .distinctBy { it.applicationInfo.packageName }
                    .filter { it.applicationInfo.packageName != ctx.packageName }
                    .map {
                        AppInstance(
                            pkg = it.applicationInfo.packageName,
                            userId = idOf(user),
                            label = it.label.toString(),
                            icon = runCatching { it.getBadgedIcon(0) }.getOrElse { _ -> it.getIcon(0) },
                            component = it.componentName,
                            isSecondCopy = idOf(user) != me,
                        )
                    }
            }
            .sortedWith(compareBy<AppInstance> { it.label.lowercase() }.thenBy { it.isSecondCopy })
    }

    fun find(ctx: Context, pkg: String, userId: Int): AppInstance? =
        instances(ctx).firstOrNull { it.pkg == pkg && it.userId == userId }

    /** User ids on which [pkg] has a launchable copy (cheap: no labels or icons). */
    fun usersOf(ctx: Context, pkg: String): List<Int> {
        val la = ctx.getSystemService(LauncherApps::class.java)
        return runCatching { la.profiles }.getOrDefault(emptyList()).filter { user ->
            runCatching { la.getActivityList(pkg, user).isNotEmpty() }.getOrDefault(false)
        }.map { idOf(it) }
    }

    fun open(ctx: Context, pkg: String, userId: Int): Boolean {
        val la = ctx.getSystemService(LauncherApps::class.java)
        val inst = find(ctx, pkg, userId) ?: return false
        val user = la.profiles.firstOrNull { idOf(it) == userId } ?: return false
        return runCatching { la.startMainActivity(inst.component, user, null, null) }.isSuccess
    }

    // --- telling copies apart when one comes to the front ---

    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        @Suppress("DEPRECATION")
        val mode = ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Whether the copy of [pkg] in Jomoj's own user is the one in front: its last "resumed" usage
     * event has no later "paused". Usage events only cover this user, so when [pkg] is in front
     * but its copy here isn't resumed, the dual-app copy is the one in front.
     * Null when usage access is missing.
     */
    fun mainCopyInFront(ctx: Context, pkg: String, windowMs: Long = 3 * 3600_000L): Boolean? {
        if (!hasUsageAccess(ctx)) return null
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val events = runCatching { usm.queryEvents(now - windowMs, now + 1000) }.getOrNull() ?: return null
        val e = UsageEvents.Event()
        var lastResumed = 0L
        var lastPaused = 0L
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            if (e.packageName != pkg) continue
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> lastResumed = e.timeStamp
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> lastPaused = e.timeStamp
            }
        }
        return lastResumed > 0 && lastResumed >= lastPaused
    }
}

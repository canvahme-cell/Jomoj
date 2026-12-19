package com.jomoj.app.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** How a clone's notifications are shown. */
enum class NotificationMode { FULL, GENERIC, NONE }

/**
 * One cloned app instance. Each clone is a separate virtual user inside the engine,
 * so two clones of the same package never share accounts or data.
 */
@Entity(tableName = "clones", indices = [Index(value = ["packageName", "engineUserId"], unique = true)])
data class Clone(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    /** Virtual user id inside the engine (unique per clone). */
    val engineUserId: Int,
    val displayName: String,
    /** Per-package sequence number shown on the badge (WhatsApp #1, #2, ...). */
    val number: Int,
    /** ARGB badge colour. */
    val badgeColor: Long,
    val notificationMode: NotificationMode = NotificationMode.FULL,
    val muted: Boolean = false,
    val inVault: Boolean = false,
    /** Ask for PIN/fingerprint before opening, even outside the Vault. */
    val locked: Boolean = false,
    /** Seconds after unlock before asking again; [RELOCK_DEFAULT] = Vault default. */
    @ColumnInfo(defaultValue = "-1") val relockSeconds: Int = RELOCK_DEFAULT,
    /** Show notifications normally while this clone is unlocked. */
    @ColumnInfo(defaultValue = "1") val normalWhileUnlocked: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0,
)

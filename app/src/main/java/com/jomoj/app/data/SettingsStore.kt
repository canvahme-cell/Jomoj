package com.jomoj.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "jomoj_settings")

enum class Palette { NEBULA, AMETHYST, AZURE }

data class Settings(
    val onboardingDone: Boolean = false,
    val pinHash: String? = null,
    val biometricEnabled: Boolean = false,
    /** "system", "en" or "bn". */
    val language: String = "system",
    val palette: Palette = Palette.NEBULA,
    /** Seconds in background before the Vault/app locks again. */
    val autoLockSeconds: Int = 30,
    /** Require unlock when opening Jomoj itself. */
    val lockAppOnOpen: Boolean = false,
)

class SettingsStore(private val context: Context) {
    private object K {
        val onboarding = booleanPreferencesKey("onboarding_done")
        val pin = stringPreferencesKey("pin_hash")
        val bio = booleanPreferencesKey("biometric")
        val lang = stringPreferencesKey("language")
        val palette = stringPreferencesKey("palette")
        val autoLock = intPreferencesKey("auto_lock_seconds")
        val lockApp = booleanPreferencesKey("lock_app_on_open")
        val lockedApps = stringSetPreferencesKey("locked_phone_apps")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            onboardingDone = p[K.onboarding] ?: false,
            pinHash = p[K.pin],
            biometricEnabled = p[K.bio] ?: false,
            language = p[K.lang] ?: "system",
            palette = runCatching { Palette.valueOf(p[K.palette] ?: "NEBULA") }.getOrDefault(Palette.NEBULA),
            autoLockSeconds = p[K.autoLock] ?: 30,
            lockAppOnOpen = p[K.lockApp] ?: false,
        )
    }

    suspend fun current(): Settings = settings.first()

    /** Packages of real (installed) phone apps kept in the Vault: locked + notifications masked. */
    val lockedApps: Flow<Set<String>> = context.dataStore.data.map { it[K.lockedApps] ?: emptySet() }

    suspend fun addLockedApp(pkg: String) = context.dataStore.edit { it[K.lockedApps] = (it[K.lockedApps] ?: emptySet()) + pkg }
    suspend fun removeLockedApp(pkg: String) = context.dataStore.edit { it[K.lockedApps] = (it[K.lockedApps] ?: emptySet()) - pkg }

    suspend fun setPinHash(hash: String) = context.dataStore.edit { it[K.pin] = hash }
    suspend fun setBiometric(enabled: Boolean) = context.dataStore.edit { it[K.bio] = enabled }
    suspend fun setOnboardingDone() = context.dataStore.edit { it[K.onboarding] = true }
    suspend fun setLanguage(lang: String) = context.dataStore.edit { it[K.lang] = lang }
    suspend fun setPalette(p: Palette) = context.dataStore.edit { it[K.palette] = p.name }
    suspend fun setAutoLock(seconds: Int) = context.dataStore.edit { it[K.autoLock] = seconds }
    suspend fun setLockAppOnOpen(v: Boolean) = context.dataStore.edit { it[K.lockApp] = v }

    companion object {
        /** Language is needed synchronously in attachBaseContext, so it is mirrored to plain prefs. */
        fun languageSync(context: Context): String =
            context.getSharedPreferences("jomoj_locale", Context.MODE_PRIVATE).getString("lang", "system") ?: "system"

        fun setLanguageSync(context: Context, lang: String) {
            context.getSharedPreferences("jomoj_locale", Context.MODE_PRIVATE).edit().putString("lang", lang).apply()
        }
    }
}

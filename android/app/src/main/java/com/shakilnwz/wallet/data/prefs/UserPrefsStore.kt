package com.shakilnwz.wallet.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "user_prefs")

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class UserPrefs(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val oledDark: Boolean = true,
    val biometricLock: Boolean = false,
    val hideInRecents: Boolean = false,
    val maskBalances: Boolean = false,
    val excludeTransfersFromInsights: Boolean = true
)

class UserPrefsStore(private val dataStore: DataStore<Preferences>) {
    constructor(context: Context) : this(context.userPrefsDataStore)

    val prefs: Flow<UserPrefs> = dataStore.data.map { p ->
        val mode = p[KEY_THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.SYSTEM
        UserPrefs(
            themeMode = mode,
            dynamicColor = p[KEY_DYNAMIC_COLOR] ?: true,
            oledDark = p[KEY_OLED_DARK] ?: true,
            biometricLock = p[KEY_BIOMETRIC_LOCK] ?: false,
            hideInRecents = p[KEY_HIDE_IN_RECENTS] ?: false,
            maskBalances = p[KEY_MASK_BALANCES] ?: false,
            excludeTransfersFromInsights = p[KEY_EXCLUDE_TRANSFERS] ?: true
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setOledDark(enabled: Boolean) {
        dataStore.edit { it[KEY_OLED_DARK] = enabled }
    }

    suspend fun setBiometricLock(enabled: Boolean) {
        dataStore.edit { it[KEY_BIOMETRIC_LOCK] = enabled }
    }

    suspend fun setHideInRecents(enabled: Boolean) {
        dataStore.edit { it[KEY_HIDE_IN_RECENTS] = enabled }
    }

    suspend fun setMaskBalances(masked: Boolean) {
        dataStore.edit { it[KEY_MASK_BALANCES] = masked }
    }

    suspend fun setExcludeTransfersFromInsights(exclude: Boolean) {
        dataStore.edit { it[KEY_EXCLUDE_TRANSFERS] = exclude }
    }

    private companion object {
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val KEY_OLED_DARK = booleanPreferencesKey("oled_dark")
        val KEY_BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val KEY_HIDE_IN_RECENTS = booleanPreferencesKey("hide_in_recents")
        val KEY_MASK_BALANCES = booleanPreferencesKey("mask_balances")
        val KEY_EXCLUDE_TRANSFERS = booleanPreferencesKey("exclude_transfers_from_insights")
    }
}

package com.personal.standby.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "standby_prefs")

data class StandBySettings(
    val allowWired: Boolean = true,
    val allowWireless: Boolean = true,
    val accentColorArgb: Long = 0xFFFF6B35L
)

class StandByPreferences(private val context: Context) {

    private object Keys {
        val ALLOW_WIRED = booleanPreferencesKey("allow_wired")
        val ALLOW_WIRELESS = booleanPreferencesKey("allow_wireless")
        val ACCENT_COLOR = longPreferencesKey("accent_color_argb")
    }

    val settingsFlow: Flow<StandBySettings> = context.dataStore.data.map { prefs ->
        StandBySettings(
            allowWired = prefs[Keys.ALLOW_WIRED] ?: true,
            allowWireless = prefs[Keys.ALLOW_WIRELESS] ?: true,
            accentColorArgb = prefs[Keys.ACCENT_COLOR] ?: 0xFFFF6B35L
        )
    }

    suspend fun setAllowWired(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALLOW_WIRED] = enabled }
    }

    suspend fun setAllowWireless(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALLOW_WIRELESS] = enabled }
    }

    suspend fun setAccentColor(argb: Long) {
        context.dataStore.edit { it[Keys.ACCENT_COLOR] = argb }
    }
}

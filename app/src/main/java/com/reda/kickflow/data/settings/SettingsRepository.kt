package com.reda.kickflow.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class ThemePreference {
    SYSTEM, DARK, LIGHT
}

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val themeKey = stringPreferencesKey("theme")

    // DataStore's data flow can throw (I/O, corruption) before the map runs;
    // fall back to dark instead of crashing the app at startup.
    val themePreference: Flow<ThemePreference> = context.settingsDataStore.data.map { preferences ->
        runCatching { ThemePreference.valueOf(preferences[themeKey] ?: ThemePreference.DARK.name) }
            .getOrDefault(ThemePreference.DARK)
    }.catch { emit(ThemePreference.DARK) }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.settingsDataStore.edit { it[themeKey] = preference.name }
    }
}

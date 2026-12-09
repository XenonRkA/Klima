package com.kevdev.klima.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.klimaSettings: DataStore<Preferences> by preferencesDataStore(name = "klima_settings")

/**
 * Preferences for the selected city and the user's favorite locations.
 * Favorites are stored as stable location ids so they survive app updates.
 */
class SettingsStore(private val context: Context) {

    val selectedLocationId: Flow<String?> = context.klimaSettings.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .map { preferences -> preferences[KEY_SELECTED_LOCATION] }

    val favoriteLocationIds: Flow<Set<String>> = context.klimaSettings.data
        .catch { throwable ->
            if (throwable is IOException) emit(emptyPreferences()) else throw throwable
        }
        .map { preferences -> preferences[KEY_FAVORITE_LOCATIONS].orEmpty() }

    suspend fun setSelectedLocationId(locationId: String) {
        context.klimaSettings.edit { preferences ->
            preferences[KEY_SELECTED_LOCATION] = locationId
        }
    }

    suspend fun setFavorite(locationId: String, favorite: Boolean) {
        context.klimaSettings.edit { preferences ->
            val current = preferences[KEY_FAVORITE_LOCATIONS].orEmpty()
            preferences[KEY_FAVORITE_LOCATIONS] =
                if (favorite) current + locationId else current - locationId
        }
    }

    suspend fun toggleFavorite(locationId: String) {
        context.klimaSettings.edit { preferences ->
            val current = preferences[KEY_FAVORITE_LOCATIONS].orEmpty()
            preferences[KEY_FAVORITE_LOCATIONS] =
                if (locationId in current) current - locationId else current + locationId
        }
    }

    private companion object {
        val KEY_SELECTED_LOCATION = stringPreferencesKey("selected_location_id")
        val KEY_FAVORITE_LOCATIONS = stringSetPreferencesKey("favorite_location_ids")
    }
}

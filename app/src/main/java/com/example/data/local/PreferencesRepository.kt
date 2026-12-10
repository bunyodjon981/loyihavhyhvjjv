package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "godot_craft_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SKETCHFAB_TOKEN = stringPreferencesKey("sketchfab_api_token")
        val GRID_SNAP = booleanPreferencesKey("grid_snap_enabled")
    }

    val sketchfabToken: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.SKETCHFAB_TOKEN] ?: ""
    }

    val gridSnapEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.GRID_SNAP] ?: true
    }

    suspend fun saveSketchfabToken(token: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SKETCHFAB_TOKEN] = token.trim()
        }
    }

    suspend fun setGridSnap(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GRID_SNAP] = enabled
        }
    }
}

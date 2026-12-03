package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "tetristack_prefs")

class SavedGameStore(private val context: Context) {
    private val savedGameKey = stringPreferencesKey("saved_game_snapshot")
    private val hapticsEnabledKey = booleanPreferencesKey("haptics_enabled")
    private val ghostEnabledKey = booleanPreferencesKey("ghost_enabled")

    val savedGameSnapshot: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[savedGameKey]
    }

    val hapticsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[hapticsEnabledKey] ?: true
    }

    val ghostEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[ghostEnabledKey] ?: true
    }

    suspend fun saveGameSnapshot(serialized: String?) {
        context.dataStore.edit { prefs ->
            if (serialized == null) {
                prefs.remove(savedGameKey)
            } else {
                prefs[savedGameKey] = serialized
            }
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[hapticsEnabledKey] = enabled
        }
    }

    suspend fun setGhostEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[ghostEnabledKey] = enabled
        }
    }
}

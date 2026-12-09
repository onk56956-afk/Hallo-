package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "himanshu_ai_prefs")

class UserPreferencesStore(private val context: Context) {
    companion object {
        private val KEY_RUNTIME_PERMISSIONS_PROMPTED = booleanPreferencesKey("runtime_permissions_prompted")
        private val KEY_META_APP_ID = stringPreferencesKey("meta_app_id")
        private val KEY_IG_ACCESS_TOKEN = stringPreferencesKey("ig_access_token")
        private val KEY_IG_USER_ID = stringPreferencesKey("ig_user_id")
        private val KEY_IG_USERNAME = stringPreferencesKey("ig_username")
    }

    val runtimePermissionsPrompted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_RUNTIME_PERMISSIONS_PROMPTED] ?: false
    }

    val metaAppId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_META_APP_ID] ?: ""
    }

    val igAccessToken: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_IG_ACCESS_TOKEN] ?: ""
    }

    val igUserId: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_IG_USER_ID] ?: ""
    }

    val igUsername: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_IG_USERNAME] ?: ""
    }

    suspend fun markRuntimePermissionsPrompted() {
        context.dataStore.edit { prefs ->
            prefs[KEY_RUNTIME_PERMISSIONS_PROMPTED] = true
        }
    }

    suspend fun saveInstagramCredentials(
        metaAppId: String,
        accessToken: String,
        igUserId: String,
        igUsername: String
    ) {
        context.dataStore.edit { prefs ->
            if (metaAppId.isNotBlank()) prefs[KEY_META_APP_ID] = metaAppId.trim()
            prefs[KEY_IG_ACCESS_TOKEN] = accessToken.trim()
            prefs[KEY_IG_USER_ID] = igUserId.trim()
            prefs[KEY_IG_USERNAME] = igUsername.trim()
        }
    }

    suspend fun saveMetaAppId(metaAppId: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_META_APP_ID] = metaAppId.trim()
        }
    }

    suspend fun clearInstagramCredentials() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_IG_ACCESS_TOKEN)
            prefs.remove(KEY_IG_USER_ID)
            prefs.remove(KEY_IG_USERNAME)
        }
    }
}

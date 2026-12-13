package com.github.cjfwls2639.fastingtracker.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "auth")

internal class StoredSession(
    val id: String?,
    val accessToken: String,
    val refreshToken: String?
)

class TokenManager(context: Context) {
    private val store = context.applicationContext.dataStore

    companion object {
        private val JWT_TOKEN = stringPreferencesKey("jwt_token")
        private val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        private val SESSION_ID = stringPreferencesKey("session_id")
    }

    val token: Flow<String?> = store.data.map { it[JWT_TOKEN] }

    suspend fun saveToken(token: String, refreshToken: String? = null) {
        val sessionId = UUID.randomUUID().toString()
        store.edit { preferences ->
            preferences[SESSION_ID] = sessionId
            preferences[JWT_TOKEN] = token
            if (refreshToken.isNullOrBlank()) {
                preferences.remove(REFRESH_TOKEN)
            } else {
                preferences[REFRESH_TOKEN] = refreshToken
            }
        }
    }

    suspend fun clearToken() {
        store.edit { removeSession(it) }
    }

    internal suspend fun readSession(): StoredSession? {
        val preferences = store.data.first()
        val accessToken = preferences[JWT_TOKEN] ?: return null
        return StoredSession(preferences[SESSION_ID], accessToken, preferences[REFRESH_TOKEN])
    }

    internal suspend fun replaceTokensIfCurrent(
        expected: StoredSession,
        accessToken: String,
        refreshToken: String
    ): Boolean = editSessionIfCurrent(expected) {
        it[JWT_TOKEN] = accessToken
        it[REFRESH_TOKEN] = refreshToken
    }

    internal suspend fun clearTokenIfCurrent(expected: StoredSession) {
        editSessionIfCurrent(expected, ::removeSession)
    }

    internal suspend fun clearLoggedOutSession(expected: StoredSession) {
        store.edit { preferences ->
            val currentId = preferences[SESSION_ID]
            val sameSession = if (expected.id != null) {
                currentId == expected.id
            } else {
                currentId == null && preferences[JWT_TOKEN] == expected.accessToken
            }

            if (sameSession) {
                removeSession(preferences)
            }
        }
    }

    private suspend fun editSessionIfCurrent(
        expected: StoredSession,
        change: (MutablePreferences) -> Unit
    ): Boolean {
        var applied = false
        store.edit { preferences ->
            if (preferences[SESSION_ID] == expected.id &&
                preferences[JWT_TOKEN] == expected.accessToken &&
                preferences[REFRESH_TOKEN] == expected.refreshToken
            ) {
                change(preferences)
                applied = true
            }
        }
        return applied
    }

    private fun removeSession(preferences: MutablePreferences) {
        preferences.remove(SESSION_ID)
        preferences.remove(JWT_TOKEN)
        preferences.remove(REFRESH_TOKEN)
    }
}
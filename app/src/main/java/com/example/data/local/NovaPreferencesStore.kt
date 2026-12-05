package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.novaDataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_client_prefs")

class NovaPreferencesStore(private val context: Context) {

    private object Keys {
        val LAST_WELCOME_SCENE_MS = longPreferencesKey("last_welcome_scene_ms")
        val AI_CALL_DATE = stringPreferencesKey("ai_call_date")
        val AI_CALL_COUNT = intPreferencesKey("ai_call_count")
        val LAST_AI_CRITIQUE_MS = longPreferencesKey("last_ai_critique_ms")
        val CACHED_CRITIQUE_UID = stringPreferencesKey("cached_critique_uid")
        val CACHED_CRITIQUE_JSON = stringPreferencesKey("cached_critique_json")
        val PRE_AUTH_REDUCED_MOTION = booleanPreferencesKey("pre_auth_reduced_motion")
    }

    val preAuthReducedMotion: Flow<Boolean> = context.novaDataStore.data.map { prefs ->
        prefs[Keys.PRE_AUTH_REDUCED_MOTION] ?: false
    }

    suspend fun shouldShowWelcomeScene(cooldownMs: Long = 12L * 60L * 60L * 1000L): Boolean {
        val lastShown = context.novaDataStore.data.first()[Keys.LAST_WELCOME_SCENE_MS] ?: 0L
        return System.currentTimeMillis() - lastShown >= cooldownMs
    }

    suspend fun markWelcomeSceneShown() {
        context.novaDataStore.edit { prefs ->
            prefs[Keys.LAST_WELCOME_SCENE_MS] = System.currentTimeMillis()
        }
    }

    suspend fun canMakeAiCall(maxDailyCalls: Int = 25, minCooldownMs: Long = 10_000L): Pair<Boolean, String?> {
        val prefs = context.novaDataStore.data.first()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val storedDate = prefs[Keys.AI_CALL_DATE]
        val countToday = if (storedDate == today) (prefs[Keys.AI_CALL_COUNT] ?: 0) else 0
        if (countToday >= maxDailyCalls) {
            return false to "Daily AI analysis limit ($maxDailyCalls calls) reached to protect quota."
        }
        val lastCall = prefs[Keys.LAST_AI_CRITIQUE_MS] ?: 0L
        val elapsed = System.currentTimeMillis() - lastCall
        if (lastCall > 0L && elapsed < minCooldownMs) {
            val remainingSec = ((minCooldownMs - elapsed) / 1000L).coerceAtLeast(1L)
            return false to "NOVA is cooling down. Retry in ${remainingSec}s."
        }
        return true to null
    }

    suspend fun recordAiCall() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        context.novaDataStore.edit { prefs ->
            val currentCount = if (prefs[Keys.AI_CALL_DATE] == today) (prefs[Keys.AI_CALL_COUNT] ?: 0) else 0
            prefs[Keys.AI_CALL_DATE] = today
            prefs[Keys.AI_CALL_COUNT] = currentCount + 1
            prefs[Keys.LAST_AI_CRITIQUE_MS] = System.currentTimeMillis()
        }
    }

    suspend fun saveCachedCritique(uid: String, json: String) {
        context.novaDataStore.edit { prefs ->
            prefs[Keys.CACHED_CRITIQUE_UID] = uid
            prefs[Keys.CACHED_CRITIQUE_JSON] = json
        }
    }

    suspend fun getCachedCritique(uid: String): String? {
        val prefs = context.novaDataStore.data.first()
        return if (prefs[Keys.CACHED_CRITIQUE_UID] == uid) prefs[Keys.CACHED_CRITIQUE_JSON] else null
    }
}

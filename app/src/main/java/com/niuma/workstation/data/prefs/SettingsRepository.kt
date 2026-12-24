package com.niuma.workstation.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.dataStore by preferencesDataStore(name = "niuma_settings")

enum class SortMode { MANUAL, FREQUENCY, RECENT, ADDED }

data class AppSettings(
    val openInExternalBrowser: Boolean = false,
    val sortMode: SortMode = SortMode.MANUAL,
    val configUrl: String = "",
    val lastSyncAt: Long? = null,
    val remoteQuotes: List<String> = emptyList(),
    val onlineQuoteEnabled: Boolean = true,
    val onlineQuote: String = "",
    val onlineQuoteAt: Long? = null,
    val appLockEnabled: Boolean = false
)

class SettingsRepository(private val context: Context) {

    private val externalKey = booleanPreferencesKey("open_in_external_browser")
    private val sortKey = stringPreferencesKey("sort_mode")
    private val configUrlKey = stringPreferencesKey("remote_config_url")
    private val lastSyncKey = longPreferencesKey("last_sync_at")
    private val quotesKey = stringPreferencesKey("remote_quotes_json")
    private val onlineEnabledKey = booleanPreferencesKey("online_quote_enabled")
    private val onlineQuoteKey = stringPreferencesKey("online_quote")
    private val onlineQuoteAtKey = longPreferencesKey("online_quote_at")
    private val appLockKey = booleanPreferencesKey("app_lock_enabled")

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            openInExternalBrowser = prefs[externalKey] ?: false,
            sortMode = runCatching {
                SortMode.valueOf(prefs[sortKey] ?: SortMode.MANUAL.name)
            }.getOrDefault(SortMode.MANUAL),
            configUrl = prefs[configUrlKey].orEmpty(),
            lastSyncAt = prefs[lastSyncKey],
            remoteQuotes = parseQuotes(prefs[quotesKey]),
            onlineQuoteEnabled = prefs[onlineEnabledKey] ?: true,
            onlineQuote = prefs[onlineQuoteKey].orEmpty(),
            onlineQuoteAt = prefs[onlineQuoteAtKey],
            appLockEnabled = prefs[appLockKey] ?: false
        )
    }

    suspend fun setExternalBrowser(enabled: Boolean) {
        context.dataStore.edit { it[externalKey] = enabled }
    }

    suspend fun setSortMode(mode: SortMode) {
        context.dataStore.edit { it[sortKey] = mode.name }
    }

    suspend fun setConfigUrl(url: String) {
        context.dataStore.edit { it[configUrlKey] = url.trim() }
    }

    suspend fun cacheSyncResult(time: Long, quotes: List<String>) {
        context.dataStore.edit { prefs ->
            prefs[lastSyncKey] = time
            prefs[quotesKey] = JSONArray(quotes).toString()
        }
    }

    suspend fun setOnlineQuoteEnabled(enabled: Boolean) {
        context.dataStore.edit { it[onlineEnabledKey] = enabled }
    }

    suspend fun cacheOnlineQuote(time: Long, quote: String) {
        context.dataStore.edit { prefs ->
            prefs[onlineQuoteAtKey] = time
            prefs[onlineQuoteKey] = quote
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[appLockKey] = enabled }
    }

    private fun parseQuotes(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { array.getString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }
}

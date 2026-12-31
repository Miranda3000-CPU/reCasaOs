package br.com.jeielmiranda.recasaos.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "recasaos_settings"
)

data class AppPreferences(
    val pollingIntervalSec: Int = 5,
    val confirmBeforeStop: Boolean = true,
    val compactCards: Boolean = false,
    val autoScrollLogs: Boolean = true
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val POLLING_INTERVAL = intPreferencesKey("polling_interval_sec")
        val CONFIRM_BEFORE_STOP = booleanPreferencesKey("confirm_before_stop")
        val COMPACT_CARDS = booleanPreferencesKey("compact_cards")
        val AUTO_SCROLL_LOGS = booleanPreferencesKey("auto_scroll_logs")
    }

    val preferences: Flow<AppPreferences> = context.settingsDataStore.data.map { prefs ->
        AppPreferences(
            pollingIntervalSec = prefs[Keys.POLLING_INTERVAL] ?: 5,
            confirmBeforeStop = prefs[Keys.CONFIRM_BEFORE_STOP] ?: true,
            compactCards = prefs[Keys.COMPACT_CARDS] ?: false,
            autoScrollLogs = prefs[Keys.AUTO_SCROLL_LOGS] ?: true
        )
    }

    suspend fun setPollingInterval(seconds: Int) {
        context.settingsDataStore.edit { it[Keys.POLLING_INTERVAL] = seconds }
    }

    suspend fun setConfirmBeforeStop(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.CONFIRM_BEFORE_STOP] = enabled }
    }

    suspend fun setCompactCards(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.COMPACT_CARDS] = enabled }
    }

    suspend fun setAutoScrollLogs(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SCROLL_LOGS] = enabled }
    }
}

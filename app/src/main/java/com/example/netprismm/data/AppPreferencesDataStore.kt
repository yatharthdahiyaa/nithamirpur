package com.example.netprismm.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "netguard_prefs")

object AppPreferencesDataStore {

    private val MONITORED_APPS_KEY     = stringSetPreferencesKey("monitored_apps")
    private val MONITOR_ALL_KEY        = booleanPreferencesKey("monitor_all")
    private val ALERT_THRESHOLD_KEY    = intPreferencesKey("alert_threshold")   // 40 / 60 / 80
    private val PACKET_BUFFER_KEY      = intPreferencesKey("packet_buffer")     // 50/100/200/500
    private val UPDATE_INTERVAL_KEY    = intPreferencesKey("update_interval")   // ms
    private val LOW_POWER_KEY          = booleanPreferencesKey("low_power_mode")

    // ─── Monitored Apps ───────────────────────────────────────────────
    fun getMonitoredApps(context: Context): Flow<Set<String>> =
        context.appDataStore.data.map { it[MONITORED_APPS_KEY] ?: emptySet() }

    suspend fun setMonitoredApps(context: Context, packages: Set<String>) {
        context.appDataStore.edit { it[MONITORED_APPS_KEY] = packages }
    }

    fun isMonitorAll(context: Context): Flow<Boolean> =
        context.appDataStore.data.map { it[MONITOR_ALL_KEY] ?: true }

    suspend fun setMonitorAll(context: Context, all: Boolean) {
        context.appDataStore.edit { it[MONITOR_ALL_KEY] = all }
    }

    // ─── Alert Threshold ─────────────────────────────────────────────
    fun getAlertThreshold(context: Context): Flow<Int> =
        context.appDataStore.data.map { it[ALERT_THRESHOLD_KEY] ?: 60 }

    suspend fun setAlertThreshold(context: Context, threshold: Int) {
        context.appDataStore.edit { it[ALERT_THRESHOLD_KEY] = threshold }
    }

    // ─── Performance ─────────────────────────────────────────────────
    fun getPacketBuffer(context: Context): Flow<Int> =
        context.appDataStore.data.map { it[PACKET_BUFFER_KEY] ?: 200 }

    suspend fun setPacketBuffer(context: Context, size: Int) {
        context.appDataStore.edit { it[PACKET_BUFFER_KEY] = size }
    }

    fun getUpdateInterval(context: Context): Flow<Int> =
        context.appDataStore.data.map { it[UPDATE_INTERVAL_KEY] ?: 500 }

    suspend fun setUpdateInterval(context: Context, ms: Int) {
        context.appDataStore.edit { it[UPDATE_INTERVAL_KEY] = ms }
    }

    fun isLowPowerMode(context: Context): Flow<Boolean> =
        context.appDataStore.data.map { it[LOW_POWER_KEY] ?: false }

    suspend fun setLowPowerMode(context: Context, enabled: Boolean) {
        context.appDataStore.edit { it[LOW_POWER_KEY] = enabled }
        if (enabled) {
            // Auto-set conservative values in low power mode
            setUpdateInterval(context, 2000)
            setPacketBuffer(context, 50)
        }
    }
}

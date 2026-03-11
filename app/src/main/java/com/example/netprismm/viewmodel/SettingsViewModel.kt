package com.example.netprismm.viewmodel

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.netprismm.data.AppPreferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppMonitorPreference(
    val packageName: String,
    val appName: String,
    val isMonitored: Boolean
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context = application.applicationContext

    // ─── Flows from DataStore ──────────────────────────────────────────
    val monitoredApps = AppPreferencesDataStore.getMonitoredApps(context)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val monitorAll = AppPreferencesDataStore.isMonitorAll(context)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val alertThreshold = AppPreferencesDataStore.getAlertThreshold(context)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 60)

    val packetBuffer = AppPreferencesDataStore.getPacketBuffer(context)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 200)

    val updateInterval = AppPreferencesDataStore.getUpdateInterval(context)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 500)

    val isLowPowerMode = AppPreferencesDataStore.isLowPowerMode(context)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // ─── Installed App List ────────────────────────────────────────────
    val installedApps = MutableStateFlow<List<AppMonitorPreference>>(emptyList())

    init {
        loadInstalledApps()
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                val pm = context.packageManager
                val currentMonitored = AppPreferencesDataStore.getMonitoredApps(context)
                    .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet()).value

                pm.getInstalledApplications(PackageManager.GET_META_DATA)
                    .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 || isSystemAppWithTraffic(it) }
                    .mapNotNull { info ->
                        try {
                            AppMonitorPreference(
                                packageName = info.packageName,
                                appName = pm.getApplicationLabel(info).toString(),
                                isMonitored = currentMonitored.isEmpty() ||
                                              info.packageName in currentMonitored
                            )
                        } catch (_: Exception) { null }
                    }
                    .sortedBy { it.appName.lowercase() }
            }
            installedApps.value = apps
        }
    }

    private fun isSystemAppWithTraffic(info: ApplicationInfo): Boolean {
        return info.packageName in listOf(
            "com.android.chrome", "com.google.android.gms",
            "com.google.android.gsf", "com.android.vending"
        )
    }

    // ─── Setters ──────────────────────────────────────────────────────
    fun toggleAppMonitored(packageName: String, monitored: Boolean) {
        viewModelScope.launch {
            val current = monitoredApps.value.toMutableSet()
            if (monitored) current.add(packageName) else current.remove(packageName)
            AppPreferencesDataStore.setMonitoredApps(context, current)
            // Refresh UI list to reflect change
            installedApps.value = installedApps.value.map {
                if (it.packageName == packageName) it.copy(isMonitored = monitored) else it
            }
        }
    }

    fun setMonitorAll(all: Boolean) {
        viewModelScope.launch {
            AppPreferencesDataStore.setMonitorAll(context, all)
            if (all) {
                // Clear specific selections — monitor all
                AppPreferencesDataStore.setMonitoredApps(context, emptySet())
                installedApps.value = installedApps.value.map { it.copy(isMonitored = true) }
            }
        }
    }

    fun setAlertThreshold(threshold: Int) {
        viewModelScope.launch {
            AppPreferencesDataStore.setAlertThreshold(context, threshold)
        }
    }

    fun setPacketBuffer(size: Int) {
        viewModelScope.launch {
            AppPreferencesDataStore.setPacketBuffer(context, size)
        }
    }

    fun setUpdateInterval(ms: Int) {
        viewModelScope.launch {
            AppPreferencesDataStore.setUpdateInterval(context, ms)
        }
    }

    fun setLowPowerMode(enabled: Boolean) {
        viewModelScope.launch {
            AppPreferencesDataStore.setLowPowerMode(context, enabled)
        }
    }

    fun refreshApps() {
        loadInstalledApps()
    }
}

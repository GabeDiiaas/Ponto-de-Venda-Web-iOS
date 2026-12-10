package com.example.pondovenda.viewmodel

import com.example.pondovenda.shared.platform.preferences
import kotlinx.datetime.Clock
import com.example.pondovenda.shared.platform.formatCacheTimestamp

import com.example.pondovenda.shared.platform.CacheEnvironment as Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow




class SyncViewModel(context: Context) : ViewModel() {
    private val sharedPreferences = context.preferences("SyncPrefs")
    private val _lastSyncTimestamp = MutableStateFlow<String?>(sharedPreferences.getString("last_sync", null))
    val lastSyncTimestamp: StateFlow<String?> = _lastSyncTimestamp.asStateFlow()

    fun updateSyncTimestamp() {
        val timestamp = formatCacheTimestamp(Clock.System.now().toEpochMilliseconds())
        _lastSyncTimestamp.value = timestamp
        sharedPreferences.edit().putString("last_sync", timestamp).apply()
    }

    fun clearSyncTimestamp() {
        _lastSyncTimestamp.value = null
        sharedPreferences.edit().remove("last_sync").apply()
    }
}

package com.example.pondovenda.shared.platform

expect val CacheEnvironment.cacheApplicationContext: CacheEnvironment
expect fun CacheEnvironment.preferences(name: String): PreferenceStore

interface PreferenceStore {
    fun getInt(key: String, default: Int): Int
    fun getLong(key: String, default: Long): Long
    fun getString(key: String, default: String?): String?
    fun applyChanges(changes: Map<String, Any?>)

    fun edit(): PreferenceEditor = PreferenceEditor(this)
}

class PreferenceEditor internal constructor(private val store: PreferenceStore) {
    private val changes = mutableMapOf<String, Any?>()

    fun putLong(key: String, value: Long): PreferenceEditor = apply { changes[key] = value }
    fun putInt(key: String, value: Int): PreferenceEditor = apply { changes[key] = value }
    fun putString(key: String, value: String?): PreferenceEditor = apply { changes[key] = value }
    fun remove(key: String): PreferenceEditor = apply { changes[key] = null }
    fun apply() = store.applyChanges(changes)
}

package com.example.pondovenda.shared.platform

import android.content.Context

actual val CacheEnvironment.cacheApplicationContext: CacheEnvironment
    get() = applicationContext

actual fun CacheEnvironment.preferences(name: String): PreferenceStore {
    val prefs = getSharedPreferences(name, Context.MODE_PRIVATE)
    return object : PreferenceStore {
        override fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
        override fun getLong(key: String, default: Long): Long = prefs.getLong(key, default)
        override fun getString(key: String, default: String?): String? = prefs.getString(key, default)
        override fun applyChanges(changes: Map<String, Any?>) {
            val editor = prefs.edit()
            for ((key, value) in changes) {
                when (value) {
                    null -> editor.remove(key)
                    is Long -> editor.putLong(key, value)
                    is Int -> editor.putInt(key, value)
                    is String -> editor.putString(key, value)
                    else -> error("Tipo de preferência inválido: $key")
                }
            }
            editor.apply()
        }
    }
}

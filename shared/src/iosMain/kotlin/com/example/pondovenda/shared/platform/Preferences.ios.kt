package com.example.pondovenda.shared.platform

import platform.Foundation.NSUserDefaults

actual val CacheEnvironment.cacheApplicationContext: CacheEnvironment
    get() = this

actual fun CacheEnvironment.preferences(name: String): PreferenceStore = object : PreferenceStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    private fun keyOf(key: String) = "$name.$key"

    override fun getInt(key: String, default: Int): Int = getLong(key, default.toLong()).toInt()

    override fun getLong(key: String, default: Long): Long {
        val storedKey = keyOf(key)
        return if (defaults.objectForKey(storedKey) == null) default else defaults.integerForKey(storedKey)
    }

    override fun getString(key: String, default: String?): String? =
        defaults.stringForKey(keyOf(key)) ?: default

    override fun applyChanges(changes: Map<String, Any?>) {
        for ((key, value) in changes) {
            when (value) {
                null -> defaults.removeObjectForKey(keyOf(key))
                is Long -> defaults.setInteger(value, keyOf(key))
                is Int -> defaults.setInteger(value.toLong(), keyOf(key))
                is String -> defaults.setObject(value, keyOf(key))
                else -> error("Tipo de preferência inválido: $key")
            }
        }
    }
}

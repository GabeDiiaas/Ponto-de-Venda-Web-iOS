package com.example.pondovenda.shared.platform

import com.example.pondovenda.AppDatabase.DatabasePontoVenda

expect abstract class CacheEnvironment

expect fun CacheEnvironment.cacheDatabase(): DatabasePontoVenda
expect fun CacheEnvironment.saveCacheLocation(location: String)
expect fun CacheEnvironment.readCacheLocation(): String?
expect fun formatCacheTimestamp(epochMillis: Long): String
expect fun formatCacheCurrency(value: Double): String

expect object CacheLog {
    fun d(tag: String, message: String): Int
    fun w(tag: String, message: String, error: Throwable? = null): Int
    fun e(tag: String, message: String, error: Throwable? = null): Int
}

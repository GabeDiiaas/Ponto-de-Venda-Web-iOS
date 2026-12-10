package com.example.pondovenda.shared.platform

import android.content.Context
import android.util.Log
import com.example.pondovenda.AppDatabase.AndroidDatabaseFactory
import com.example.pondovenda.AppDatabase.DatabasePontoVenda
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

actual typealias CacheEnvironment = Context

actual fun CacheEnvironment.cacheDatabase(): DatabasePontoVenda = AndroidDatabaseFactory.get(this)

actual fun CacheEnvironment.saveCacheLocation(location: String) {
    getSharedPreferences("app_prefs", Context.MODE_PRIVATE).edit().putString("locCodi", location).apply()
}

actual fun CacheEnvironment.readCacheLocation(): String? =
    getSharedPreferences("app_prefs", Context.MODE_PRIVATE).getString("locCodi", null)

actual fun formatCacheTimestamp(epochMillis: Long): String =
    SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(epochMillis))

actual fun formatCacheCurrency(value: Double): String =
    NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(value)

actual object CacheLog {
    actual fun d(tag: String, message: String): Int = Log.d(tag, message)
    actual fun w(tag: String, message: String, error: Throwable?): Int = Log.w(tag, message, error)
    actual fun e(tag: String, message: String, error: Throwable?): Int = Log.e(tag, message, error)
}

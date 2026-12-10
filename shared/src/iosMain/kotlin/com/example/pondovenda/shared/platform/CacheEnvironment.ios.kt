package com.example.pondovenda.shared.platform

import com.example.pondovenda.AppDatabase.DatabasePontoVenda
import com.example.pondovenda.AppDatabase.openLocalDatabase
import kotlinx.datetime.Instant
import kotlinx.datetime.toNSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterCurrencyStyle
import platform.Foundation.NSUserDefaults

actual abstract class CacheEnvironment {
    internal val database by lazy { openLocalDatabase() }
}

actual fun CacheEnvironment.cacheDatabase(): DatabasePontoVenda = database

actual fun CacheEnvironment.saveCacheLocation(location: String) {
    NSUserDefaults.standardUserDefaults.setObject(location, "app_prefs.locCodi")
}

actual fun CacheEnvironment.readCacheLocation(): String? =
    NSUserDefaults.standardUserDefaults.stringForKey("app_prefs.locCodi")

actual fun formatCacheTimestamp(epochMillis: Long): String = NSDateFormatter().apply {
    dateFormat = "dd/MM/yyyy HH:mm"
}.stringFromDate(Instant.fromEpochMilliseconds(epochMillis).toNSDate())

actual fun formatCacheCurrency(value: Double): String = NSNumberFormatter().apply {
    locale = NSLocale(localeIdentifier = "pt_BR")
    numberStyle = NSNumberFormatterCurrencyStyle
}.stringFromNumber(NSNumber(double = value)) ?: value.toString()

actual object CacheLog {
    actual fun d(tag: String, message: String): Int = 0
    actual fun w(tag: String, message: String, error: Throwable?): Int = e(tag, message, error)
    actual fun e(tag: String, message: String, error: Throwable?): Int {
        println("$tag: $message ${error?.message.orEmpty()}")
        return 0
    }
}

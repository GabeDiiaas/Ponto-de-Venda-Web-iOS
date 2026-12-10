package com.example.pondovenda.shared.platform

import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import platform.Foundation.NSLocale
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSNumber
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterDecimalStyle
import platform.Foundation.NSNumberFormatterPercentStyle
import platform.Foundation.NSNumberFormatterRoundHalfUp
import platform.Foundation.NSUUID
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIDevice

actual fun CacheEnvironment.deviceIdentifier(): String? {
    val defaults = NSUserDefaults.standardUserDefaults
    val key = "pdv.instalacao.id"
    defaults.stringForKey(key)?.let { return it }
    return (UIDevice.currentDevice.identifierForVendor?.UUIDString ?: NSUUID().UUIDString)
        .replace("-", "").lowercase().take(16).also { defaults.setObject(it, key) }
}

actual fun orderDate(daysFromToday: Int): String =
    (Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date + DatePeriod(days = daysFromToday)).toString()

actual fun orderTime(): String {
    val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    return listOf(now.hour, now.minute, now.second).joinToString(":") { it.toString().padStart(2, '0') }
}

actual fun formatOrderTimestamp(value: String): String {
    val parser = NSDateFormatter().apply { dateFormat = "yyyy-MM-dd HH:mm:ss.SSS" }
    val date = parser.dateFromString(value) ?: return value
    return NSDateFormatter().apply { dateFormat = "dd/MM/yyyy 'às' HH:mm" }.stringFromDate(date)
}

actual fun formatOrderNumber(value: Double, decimals: Int, portuguese: Boolean): String =
    NSNumberFormatter().apply {
        locale = NSLocale(localeIdentifier = if (portuguese) "pt_BR" else "en_US_POSIX")
        numberStyle = NSNumberFormatterDecimalStyle
        usesGroupingSeparator = false
        roundingMode = NSNumberFormatterRoundHalfUp
        minimumFractionDigits = decimals.toULong()
        maximumFractionDigits = decimals.toULong()
    }.stringFromNumber(NSNumber(double = value)) ?: value.toString()

actual fun formatOrderQuantity(value: Number): String = NSNumberFormatter().apply {
    locale = NSLocale(localeIdentifier = "pt_BR")
    numberStyle = NSNumberFormatterDecimalStyle
    maximumFractionDigits = 3u
}.stringFromNumber(NSNumber(double = value.toDouble())) ?: value.toString()

actual fun formatOrderPercent(ratio: Double): String = NSNumberFormatter().apply {
    locale = NSLocale(localeIdentifier = "pt_BR")
    numberStyle = NSNumberFormatterPercentStyle
    maximumFractionDigits = 0u
}.stringFromNumber(NSNumber(double = ratio)) ?: (ratio * 100).toString() + "%"

actual fun formatOrderInteger(value: Number): String = NSNumberFormatter().apply {
    locale = NSLocale(localeIdentifier = "pt_BR")
    numberStyle = NSNumberFormatterDecimalStyle
    maximumFractionDigits = 0u
}.stringFromNumber(NSNumber(double = value.toDouble())) ?: value.toString()

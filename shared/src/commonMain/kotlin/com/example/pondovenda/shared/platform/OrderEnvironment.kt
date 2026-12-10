package com.example.pondovenda.shared.platform

expect fun CacheEnvironment.deviceIdentifier(): String?
expect fun orderDate(daysFromToday: Int = 0): String
expect fun orderTime(): String
expect fun formatOrderTimestamp(value: String): String
expect fun formatOrderQuantity(value: Number): String
expect fun formatOrderPercent(ratio: Double): String
expect fun formatOrderInteger(value: Number): String

internal fun orderDateBr(daysFromToday: Int = 0): String =
    orderDate(daysFromToday).split('-').asReversed().joinToString("/")
expect fun formatOrderNumber(value: Double, decimals: Int, portuguese: Boolean = false): String

internal fun formatOrderNumber(decimals: Int, value: Double): String =
    formatOrderNumber(value, decimals, portuguese = false)

internal fun formatOrderNumberPt(decimals: Int, value: Double): String =
    formatOrderNumber(value, decimals, portuguese = true)

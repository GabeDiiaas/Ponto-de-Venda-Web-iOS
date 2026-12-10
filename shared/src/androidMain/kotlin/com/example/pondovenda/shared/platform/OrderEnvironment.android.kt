package com.example.pondovenda.shared.platform

import android.provider.Settings
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

actual fun CacheEnvironment.deviceIdentifier(): String? =
    Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID)

actual fun orderDate(daysFromToday: Int): String = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    .format(Calendar.getInstance().apply { add(Calendar.DATE, daysFromToday) }.time)

actual fun orderTime(): String =
    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Calendar.getInstance().time)

actual fun formatOrderTimestamp(value: String): String = runCatching {
    val parser = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
    SimpleDateFormat("dd/MM/yyyy 'às' HH:mm", Locale.getDefault()).format(parser.parse(value) ?: Date())
}.getOrDefault(value)

actual fun formatOrderNumber(value: Double, decimals: Int, portuguese: Boolean): String =
    String.format(if (portuguese) Locale("pt", "BR") else Locale.US, "%.${decimals}f", value)

actual fun formatOrderQuantity(value: Number): String = NumberFormat.getNumberInstance(Locale("pt", "BR")).format(value)
actual fun formatOrderPercent(ratio: Double): String = NumberFormat.getPercentInstance(Locale("pt", "BR")).format(ratio)
actual fun formatOrderInteger(value: Number): String = NumberFormat.getIntegerInstance(Locale("pt", "BR")).format(value)

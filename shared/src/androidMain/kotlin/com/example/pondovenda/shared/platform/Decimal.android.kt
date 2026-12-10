package com.example.pondovenda.shared.platform

import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

actual typealias Decimal = java.math.BigDecimal

actual fun Decimal.halfEven(scale: Int): Decimal = setScale(scale, RoundingMode.HALF_EVEN)

actual fun Decimal.divideHalfEven(value: Decimal, scale: Int): Decimal =
    divide(value, scale, RoundingMode.HALF_EVEN)

actual fun formatDecimalCurrency(value: Decimal): String =
    NumberFormat.getCurrencyInstance(Locale("pt", "BR")).format(value)

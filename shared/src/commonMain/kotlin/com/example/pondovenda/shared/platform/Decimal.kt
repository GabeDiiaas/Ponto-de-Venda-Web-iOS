package com.example.pondovenda.shared.platform

expect open class Decimal(value: String) : Comparable<Decimal> {
    open fun add(value: Decimal): Decimal
    open fun subtract(value: Decimal): Decimal
    open fun multiply(value: Decimal): Decimal
    open fun divide(value: Decimal): Decimal
    open fun abs(): Decimal
    open fun toDouble(): Double
    open fun toFloat(): Float
    open fun toInt(): Int
    open fun toLong(): Long
    open override fun compareTo(other: Decimal): Int
}

expect fun Decimal.halfEven(scale: Int): Decimal
expect fun Decimal.divideHalfEven(value: Decimal, scale: Int): Decimal
expect fun formatDecimalCurrency(value: Decimal): String

val decimalZero = Decimal("0")
fun decimalOf(value: Double) = Decimal(value.toString())
fun String.toDecimalOrNull(): Decimal? = runCatching { Decimal(this) }.getOrNull()

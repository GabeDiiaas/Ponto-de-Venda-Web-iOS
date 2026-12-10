package com.example.pondovenda.shared.platform

import platform.Foundation.NSComparisonResult
import platform.Foundation.NSDecimalNumber
import platform.Foundation.NSDecimalNumberHandler
import platform.Foundation.NSLocale
import platform.Foundation.NSNumberFormatter
import platform.Foundation.NSNumberFormatterCurrencyStyle
import platform.Foundation.NSRoundingMode.NSRoundBankers

actual open class Decimal private constructor(internal val number: NSDecimalNumber) : Comparable<Decimal> {
    actual constructor(value: String) : this(NSDecimalNumber(string = value)) {
        require(!number.doubleValue.isNaN()) { "Valor decimal inválido: $value" }
    }

    actual open fun add(value: Decimal) = Decimal(number.decimalNumberByAdding(value.number))
    actual open fun subtract(value: Decimal) = Decimal(number.decimalNumberBySubtracting(value.number))
    actual open fun multiply(value: Decimal) = Decimal(number.decimalNumberByMultiplyingBy(value.number))
    actual open fun divide(value: Decimal) = Decimal(number.decimalNumberByDividingBy(value.number))
    actual open fun abs(): Decimal = if (compareTo(decimalZero) < 0) decimalZero.subtract(this) else this

    actual override fun compareTo(other: Decimal): Int = number.compare(other.number).toInt()
    actual open fun toInt() = number.intValue
    actual open fun toLong() = number.longLongValue
    actual open fun toFloat() = number.floatValue
    actual open fun toDouble() = number.doubleValue
    override fun toString() = number.stringValue

    internal companion object {
        fun from(number: NSDecimalNumber) = Decimal(number)
    }
}

private fun bankers(scale: Int) = NSDecimalNumberHandler(
    roundingMode = NSRoundBankers,
    scale = scale.toShort(),
    raiseOnExactness = false,
    raiseOnOverflow = true,
    raiseOnUnderflow = false,
    raiseOnDivideByZero = true,
)

actual fun Decimal.halfEven(scale: Int): Decimal =
    Decimal.from(number.decimalNumberByRoundingAccordingToBehavior(bankers(scale)))

actual fun Decimal.divideHalfEven(value: Decimal, scale: Int): Decimal =
    Decimal.from(number.decimalNumberByDividingBy(value.number, withBehavior = bankers(scale)))

actual fun formatDecimalCurrency(value: Decimal): String = NSNumberFormatter().apply {
    locale = NSLocale(localeIdentifier = "pt_BR")
    numberStyle = NSNumberFormatterCurrencyStyle
}.stringFromNumber(value.number) ?: value.toString()

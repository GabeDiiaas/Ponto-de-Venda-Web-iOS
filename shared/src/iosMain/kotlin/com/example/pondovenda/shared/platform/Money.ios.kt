package com.example.pondovenda.shared.platform

import platform.Foundation.NSDecimalNumber
import platform.Foundation.NSDecimalNumberHandler
import platform.Foundation.NSRoundingMode.NSRoundBankers

actual fun roundToCents(value: Double): Long {
    require(value.isFinite())
    val behavior = NSDecimalNumberHandler(
        roundingMode = NSRoundBankers,
        scale = 2,
        raiseOnExactness = false,
        raiseOnOverflow = true,
        raiseOnUnderflow = false,
        raiseOnDivideByZero = true,
    )
    return NSDecimalNumber(string = value.toString())
        .decimalNumberByRoundingAccordingToBehavior(behavior)
        .decimalNumberByMultiplyingByPowerOf10(2)
        .longLongValue
}

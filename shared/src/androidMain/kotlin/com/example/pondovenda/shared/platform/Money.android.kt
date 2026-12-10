package com.example.pondovenda.shared.platform

import java.math.BigDecimal
import java.math.RoundingMode

actual fun roundToCents(value: Double): Long =
    BigDecimal(value.toString()).setScale(2, RoundingMode.HALF_EVEN).movePointRight(2).toLong()

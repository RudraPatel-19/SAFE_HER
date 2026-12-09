package com.safeher.shared.core

import java.util.Locale

actual fun currentEpochMillis(): Long = System.currentTimeMillis()

actual fun formatFixedDecimal(value: Double, decimals: Int): String {
    val places = decimals.coerceIn(0, 6)
    return String.format(Locale.US, "%.${places}f", value)
}

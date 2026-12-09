package com.safeher.shared.core

import platform.Foundation.NSDate
import platform.Foundation.NSString
import platform.Foundation.stringWithFormat
import platform.Foundation.timeIntervalSince1970

actual fun currentEpochMillis(): Long = (NSDate().timeIntervalSince1970 * 1000.0).toLong()

actual fun formatFixedDecimal(value: Double, decimals: Int): String {
    val places = decimals.coerceIn(0, 6)
    return NSString.stringWithFormat("%.${places}f", value)
}

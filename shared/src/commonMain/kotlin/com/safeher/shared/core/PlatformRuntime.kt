package com.safeher.shared.core

/**
 * Platform-specific runtime helpers bridged across JVM/Android and iOS.
 */
expect fun currentEpochMillis(): Long

expect fun formatFixedDecimal(value: Double, decimals: Int): String

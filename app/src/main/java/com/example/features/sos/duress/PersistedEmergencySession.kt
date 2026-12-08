package com.example.features.sos.duress

/**
 * Snapshot of an active emergency incident persisted locally (encrypted via Android Keystore)
 * so SafeHer automatically resumes tracking, BLE relay, and secure termination across app restarts.
 */
data class PersistedEmergencySession(
    val active: Boolean = false,
    val incidentId: String = "",
    val packetId: String = "",
    val emergencyType: String = "NORMAL", // NORMAL | DURESS
    val discreetUiMode: Boolean = false,
    val startedAtMillis: Long = 0L,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationAccuracyMeters: Float = -1f,
    val locationAvailable: Boolean = false,
    val locationLabel: String = ""
) {
    fun serialize(): String {
        if (!active || incidentId.isBlank()) return ""
        val safeLabel = locationLabel.replace("|", " ").replace("\n", " ").take(120)
        return listOf(
            "v1",
            if (active) "1" else "0",
            incidentId,
            packetId,
            emergencyType,
            if (discreetUiMode) "1" else "0",
            startedAtMillis.toString(),
            latitude.toString(),
            longitude.toString(),
            locationAccuracyMeters.toString(),
            if (locationAvailable) "1" else "0",
            safeLabel
        ).joinToString("|")
    }

    companion object {
        fun deserialize(raw: String): PersistedEmergencySession {
            if (raw.isBlank()) return PersistedEmergencySession()
            val parts = raw.split("|")
            if (parts.size < 12 || parts[0] != "v1") return PersistedEmergencySession()
            val isActive = parts[1] == "1"
            if (!isActive || parts[2].isBlank()) return PersistedEmergencySession()
            return PersistedEmergencySession(
                active = true,
                incidentId = parts[2],
                packetId = parts[3],
                emergencyType = if (parts[4] == "DURESS") "DURESS" else "NORMAL",
                discreetUiMode = parts[5] == "1",
                startedAtMillis = parts[6].toLongOrNull() ?: System.currentTimeMillis(),
                latitude = parts[7].toDoubleOrNull() ?: 0.0,
                longitude = parts[8].toDoubleOrNull() ?: 0.0,
                locationAccuracyMeters = parts[9].toFloatOrNull() ?: -1f,
                locationAvailable = parts[10] == "1",
                locationLabel = parts[11]
            )
        }
    }
}

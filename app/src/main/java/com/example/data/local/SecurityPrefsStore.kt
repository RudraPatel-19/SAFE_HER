package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.CredentialHasher
import com.example.core.KeystoreFieldEncryptor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.securityDataStore by preferencesDataStore(name = "safeher_security_prefs")

data class SecurityPreferences(
    val pinHash: String = "",
    val pinLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val language: String = "en", // "en", "hi", "gu"
    val fieldTestMode: Boolean = false,
    val shakeSosEnabled: Boolean = true,
    val silentSosDefault: Boolean = false,
    val autoAudioRecordConsent: Boolean = true,
    val lowBatteryWarningEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val voiceGuardEnabled: Boolean = false,
    val cachedPhone: String = "",
    val darkModeEnabled: Boolean = false,
    val highContrastEnabled: Boolean = false,
    val homeLocation: String = "",
    val workLocation: String = "",
    val favoriteRoutes: Set<String> = emptySet(),
    val confirmedReportIds: Set<String> = emptySet(),
    val offlineMapCached: Boolean = false,
    val nightTravelWarnings: Boolean = true,
    val weatherWarnings: Boolean = true,
    val longStopAlerts: Boolean = true,
    val shareLiveLocationDefault: Boolean = true,
    val onboardingCompleted: Boolean = false,
    val localSessionPhone: String = "",
    // 4-Digit Dual PIN system (stored encrypted via Keystore, never uploaded to Firebase)
    val normalPinHash4: String = "",
    val duressPinHash4: String = "",
    // Opt-in SafeHer-to-SafeHer BLE emergency relay participation
    val bleRelayOptIn: Boolean = false,
    // Persisted active emergency session across app restarts (encrypted via Keystore)
    val activeEmergencySnapshot: String = "",
    // Configurable SOS countdown protection (3, 5, or 10 seconds)
    val sosCountdownSeconds: Int = 3,
    // Offline synchronization telemetry (honest last-synced timestamp & error)
    val lastSuccessfulSyncAtMs: Long = 0L,
    val lastSyncError: String = ""
) {
    val hasPinConfigured: Boolean get() = pinHash.isNotBlank()
    val hasFourDigitDualPinConfigured: Boolean get() = normalPinHash4.isNotBlank() && duressPinHash4.isNotBlank()
    val hasLocalSession: Boolean get() = localSessionPhone.isNotBlank()
}

class SecurityPrefsStore(private val context: Context) {
    private object Keys {
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_LOCK_ENABLED = booleanPreferencesKey("pin_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val LANGUAGE = stringPreferencesKey("language")
        val FIELD_TEST_MODE = booleanPreferencesKey("field_test_mode")
        val SHAKE_SOS_ENABLED = booleanPreferencesKey("shake_sos_enabled")
        val SILENT_SOS_DEFAULT = booleanPreferencesKey("silent_sos_default")
        val AUTO_AUDIO_CONSENT = booleanPreferencesKey("auto_audio_consent")
        val LOW_BATTERY_WARN = booleanPreferencesKey("low_battery_warn")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val VOICE_GUARD_ENABLED = booleanPreferencesKey("voice_guard_enabled")
        val CACHED_PHONE = stringPreferencesKey("cached_phone")
        val DARK_MODE_ENABLED = booleanPreferencesKey("dark_mode_enabled")
        val HIGH_CONTRAST_ENABLED = booleanPreferencesKey("high_contrast_enabled")
        val HOME_LOCATION = stringPreferencesKey("home_location")
        val WORK_LOCATION = stringPreferencesKey("work_location")
        val FAVORITE_ROUTES = stringSetPreferencesKey("favorite_routes")
        val CONFIRMED_REPORTS = stringSetPreferencesKey("confirmed_reports")
        val OFFLINE_MAP_CACHED = booleanPreferencesKey("offline_map_cached")
        val NIGHT_TRAVEL_WARNINGS = booleanPreferencesKey("night_travel_warnings")
        val WEATHER_WARNINGS = booleanPreferencesKey("weather_warnings")
        val LONG_STOP_ALERTS = booleanPreferencesKey("long_stop_alerts")
        val SHARE_LIVE_LOCATION = booleanPreferencesKey("share_live_location")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val LOCAL_SESSION_PHONE = stringPreferencesKey("local_session_phone")
        val NORMAL_PIN_HASH_4 = stringPreferencesKey("normal_pin_hash_4_enc")
        val DURESS_PIN_HASH_4 = stringPreferencesKey("duress_pin_hash_4_enc")
        val BLE_RELAY_OPT_IN = booleanPreferencesKey("ble_relay_opt_in")
        val ACTIVE_EMERGENCY_SNAPSHOT = stringPreferencesKey("active_emergency_snapshot_enc")
        val SOS_COUNTDOWN_SECONDS = intPreferencesKey("sos_countdown_seconds")
        val LAST_SUCCESSFUL_SYNC_AT_MS = longPreferencesKey("last_successful_sync_at_ms")
        val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
    }

    val prefsFlow: Flow<SecurityPreferences> = context.securityDataStore.data.map { p ->
        SecurityPreferences(
            pinHash = KeystoreFieldEncryptor.decryptOrLegacy(
                p[Keys.PIN_HASH].orEmpty(),
                fallback = ""
            ),
            pinLockEnabled = p[Keys.PIN_LOCK_ENABLED] ?: false,
            biometricEnabled = p[Keys.BIOMETRIC_ENABLED] ?: false,
            language = p[Keys.LANGUAGE] ?: "en",
            fieldTestMode = false,
            shakeSosEnabled = p[Keys.SHAKE_SOS_ENABLED] ?: true,
            silentSosDefault = p[Keys.SILENT_SOS_DEFAULT] ?: false,
            autoAudioRecordConsent = p[Keys.AUTO_AUDIO_CONSENT] ?: true,
            lowBatteryWarningEnabled = p[Keys.LOW_BATTERY_WARN] ?: true,
            notificationsEnabled = p[Keys.NOTIFICATIONS_ENABLED] ?: true,
            voiceGuardEnabled = p[Keys.VOICE_GUARD_ENABLED] ?: false,
            cachedPhone = KeystoreFieldEncryptor.decryptOrLegacy(
                p[Keys.CACHED_PHONE].orEmpty(),
                fallback = ""
            ),
            darkModeEnabled = p[Keys.DARK_MODE_ENABLED] ?: false,
            highContrastEnabled = p[Keys.HIGH_CONTRAST_ENABLED] ?: false,
            homeLocation = KeystoreFieldEncryptor.decryptOrLegacy(
                p[Keys.HOME_LOCATION].orEmpty(),
                fallback = ""
            ),
            workLocation = KeystoreFieldEncryptor.decryptOrLegacy(
                p[Keys.WORK_LOCATION].orEmpty(),
                fallback = ""
            ),
            favoriteRoutes = p[Keys.FAVORITE_ROUTES] ?: emptySet(),
            confirmedReportIds = p[Keys.CONFIRMED_REPORTS] ?: emptySet(),
            offlineMapCached = p[Keys.OFFLINE_MAP_CACHED] ?: false,
            nightTravelWarnings = p[Keys.NIGHT_TRAVEL_WARNINGS] ?: true,
            weatherWarnings = p[Keys.WEATHER_WARNINGS] ?: true,
            longStopAlerts = p[Keys.LONG_STOP_ALERTS] ?: true,
            shareLiveLocationDefault = p[Keys.SHARE_LIVE_LOCATION] ?: true,
            onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
            localSessionPhone = KeystoreFieldEncryptor.decryptOrLegacy(
                p[Keys.LOCAL_SESSION_PHONE].orEmpty(),
                fallback = ""
            ),
            normalPinHash4 = KeystoreFieldEncryptor.decryptOrLegacy(
                p[Keys.NORMAL_PIN_HASH_4].orEmpty(),
                fallback = ""
            ),
            duressPinHash4 = KeystoreFieldEncryptor.decryptOrLegacy(
                p[Keys.DURESS_PIN_HASH_4].orEmpty(),
                fallback = ""
            ),
            bleRelayOptIn = p[Keys.BLE_RELAY_OPT_IN] ?: false,
            activeEmergencySnapshot = KeystoreFieldEncryptor.decryptOrLegacy(
                p[Keys.ACTIVE_EMERGENCY_SNAPSHOT].orEmpty(),
                fallback = ""
            ),
            sosCountdownSeconds = (p[Keys.SOS_COUNTDOWN_SECONDS] ?: 3).let {
                if (it in setOf(3, 5, 10)) it else 3
            },
            lastSuccessfulSyncAtMs = p[Keys.LAST_SUCCESSFUL_SYNC_AT_MS] ?: 0L,
            lastSyncError = p[Keys.LAST_SYNC_ERROR].orEmpty()
        )
    }

    suspend fun savePin(pin: String, enableLock: Boolean = true) {
        val hashed = CredentialHasher.hash(pin)
        context.securityDataStore.edit {
            it[Keys.PIN_HASH] = KeystoreFieldEncryptor.encrypt(hashed)
            it[Keys.PIN_LOCK_ENABLED] = enableLock
        }
    }

    fun verifyPin(inputPin: String, storedHash: String): Boolean {
        return CredentialHasher.verify(inputPin, storedHash).valid
    }

    /**
     * Verifies the Safety PIN in constant time and transparently migrates legacy SHA-256 or
     * lower-cost hashes to salted PBKDF2-HMAC-SHA256 (120,000 iterations) encrypted via Keystore.
     */
    suspend fun verifyAndMigratePin(inputPin: String, storedHash: String): Boolean {
        val outcome = CredentialHasher.verify(inputPin, storedHash)
        if (outcome.valid) {
            if (outcome.needsRehash && !outcome.upgradedHash.isNullOrBlank()) {
                context.securityDataStore.edit {
                    it[Keys.PIN_HASH] = KeystoreFieldEncryptor.encrypt(outcome.upgradedHash)
                }
            } else {
                // Also ensure existing plaintext-stored PBKDF2 hash gets wrapped with Keystore AES-GCM
                context.securityDataStore.edit { prefs ->
                    val raw = prefs[Keys.PIN_HASH].orEmpty()
                    if (raw.isNotBlank() && !raw.startsWith("ks_v1:")) {
                        prefs[Keys.PIN_HASH] = KeystoreFieldEncryptor.encrypt(raw)
                    }
                }
            }
        }
        return outcome.valid
    }

    suspend fun setPinLockEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.PIN_LOCK_ENABLED] = enabled }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    suspend fun setLanguage(lang: String) {
        val valid = when (lang) {
            "hi", "gu" -> lang
            else -> "en"
        }
        context.securityDataStore.edit { it[Keys.LANGUAGE] = valid }
    }

    suspend fun setFieldTestMode(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.FIELD_TEST_MODE] = enabled }
    }

    suspend fun setShakeSosEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.SHAKE_SOS_ENABLED] = enabled }
    }

    suspend fun setSilentSosDefault(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.SILENT_SOS_DEFAULT] = enabled }
    }

    suspend fun setAutoAudioConsent(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.AUTO_AUDIO_CONSENT] = enabled }
    }

    suspend fun setLowBatteryWarning(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.LOW_BATTERY_WARN] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setVoiceGuardEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.VOICE_GUARD_ENABLED] = enabled }
    }

    suspend fun setCachedPhone(phone: String) {
        val clean = phone.trim()
        context.securityDataStore.edit {
            it[Keys.CACHED_PHONE] = if (clean.isEmpty()) "" else KeystoreFieldEncryptor.encrypt(clean)
        }
    }

    suspend fun setDarkModeEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.DARK_MODE_ENABLED] = enabled }
    }

    suspend fun setHighContrastEnabled(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.HIGH_CONTRAST_ENABLED] = enabled }
    }

    suspend fun setSavedPlaces(home: String, work: String) {
        val safeHome = home.trim()
        val safeWork = work.trim()
        context.securityDataStore.edit {
            it[Keys.HOME_LOCATION] = if (safeHome.isEmpty()) "" else KeystoreFieldEncryptor.encrypt(safeHome)
            it[Keys.WORK_LOCATION] = if (safeWork.isEmpty()) "" else KeystoreFieldEncryptor.encrypt(safeWork)
        }
    }

    suspend fun toggleFavoriteRoute(destination: String) {
        val clean = destination.trim()
        if (clean.isEmpty()) return
        context.securityDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_ROUTES]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(clean)) current.remove(clean) else current.add(clean)
            prefs[Keys.FAVORITE_ROUTES] = current
        }
    }

    suspend fun markReportConfirmed(reportId: String) {
        if (reportId.isBlank()) return
        context.securityDataStore.edit { prefs ->
            val current = prefs[Keys.CONFIRMED_REPORTS]?.toMutableSet() ?: mutableSetOf()
            current.add(reportId)
            prefs[Keys.CONFIRMED_REPORTS] = current
        }
    }

    suspend fun unmarkReportConfirmed(reportId: String) {
        if (reportId.isBlank()) return
        context.securityDataStore.edit { prefs ->
            val current = prefs[Keys.CONFIRMED_REPORTS]?.toMutableSet() ?: return@edit
            if (current.remove(reportId)) {
                prefs[Keys.CONFIRMED_REPORTS] = current
            }
        }
    }

    suspend fun setOfflineMapCached(cached: Boolean) {
        context.securityDataStore.edit { it[Keys.OFFLINE_MAP_CACHED] = cached }
    }

    suspend fun updateSmartNotificationPrefs(
        nightTravel: Boolean,
        weather: Boolean,
        longStop: Boolean,
        shareLocation: Boolean
    ) {
        context.securityDataStore.edit {
            it[Keys.NIGHT_TRAVEL_WARNINGS] = nightTravel
            it[Keys.WEATHER_WARNINGS] = weather
            it[Keys.LONG_STOP_ALERTS] = longStop
            it[Keys.SHARE_LIVE_LOCATION] = shareLocation
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.securityDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setLocalSessionPhone(phone: String) {
        val clean = phone.trim()
        context.securityDataStore.edit {
            it[Keys.LOCAL_SESSION_PHONE] = if (clean.isEmpty()) "" else KeystoreFieldEncryptor.encrypt(clean)
        }
    }

    /**
     * Persists PBKDF2-HMAC-SHA256 hashes of the 4-digit Normal PIN and Duress PIN wrapped with
     * Android Keystore AES-GCM encryption. Never leaves the device.
     */
    suspend fun saveFourDigitDualPins(normalPinHash: String, duressPinHash: String) {
        context.securityDataStore.edit {
            it[Keys.NORMAL_PIN_HASH_4] = KeystoreFieldEncryptor.encrypt(normalPinHash)
            it[Keys.DURESS_PIN_HASH_4] = KeystoreFieldEncryptor.encrypt(duressPinHash)
            it[Keys.PIN_LOCK_ENABLED] = true
        }
    }

    suspend fun setBleRelayOptIn(enabled: Boolean) {
        context.securityDataStore.edit { it[Keys.BLE_RELAY_OPT_IN] = enabled }
    }

    suspend fun saveActiveEmergencySnapshot(serializedSnapshot: String) {
        context.securityDataStore.edit {
            it[Keys.ACTIVE_EMERGENCY_SNAPSHOT] = if (serializedSnapshot.isBlank()) {
                ""
            } else {
                KeystoreFieldEncryptor.encrypt(serializedSnapshot)
            }
        }
    }

    suspend fun setSosCountdownSeconds(seconds: Int) {
        val safe = if (seconds in setOf(3, 5, 10)) seconds else 3
        context.securityDataStore.edit { it[Keys.SOS_COUNTDOWN_SECONDS] = safe }
    }

    suspend fun recordSyncStatus(successAtMs: Long? = null, errorMessage: String = "") {
        context.securityDataStore.edit {
            if (successAtMs != null && successAtMs > 0L) {
                it[Keys.LAST_SUCCESSFUL_SYNC_AT_MS] = successAtMs
            }
            it[Keys.LAST_SYNC_ERROR] = errorMessage.take(200)
        }
    }

    /**
     * Authenticated PIN recovery reset: clears local 4-digit PIN hashes after user re-authenticates
     * via Google Sign-In / biometric verification so they can configure fresh PINs safely.
     */
    suspend fun clearFourDigitPinsForRecovery() {
        context.securityDataStore.edit {
            it[Keys.NORMAL_PIN_HASH_4] = ""
            it[Keys.DURESS_PIN_HASH_4] = ""
        }
    }

    suspend fun clearAll() {
        context.securityDataStore.edit { it.clear() }
    }
}

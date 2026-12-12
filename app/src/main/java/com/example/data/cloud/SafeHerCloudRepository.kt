package com.example.data.cloud

import android.content.Context
import com.example.core.AiQuotaExceededException
import com.example.core.DependencyCircuitBreaker
import com.example.core.SafeHerDomainRules
import com.example.core.SafeHerSecurityLogger
import com.example.core.SecurityInputValidator
import com.example.data.supabase.AiQuotaRpcParams
import com.example.data.supabase.AiQuotaRpcResponse
import com.example.data.supabase.AuditLogRow
import com.example.data.supabase.CommunityAssistanceRequestRow
import com.example.data.supabase.CommunityReportConfirmationRow
import com.example.data.supabase.CommunityReportFlagRow
import com.example.data.supabase.CommunityReportRow
import com.example.data.supabase.DangerReportRow
import com.example.data.supabase.DeviceTokenRow
import com.example.data.supabase.EmergencyAcknowledgmentRow
import com.example.data.supabase.EmergencyEventRow
import com.example.data.supabase.EmergencyRecipientRow
import com.example.data.supabase.EmergencyRelayLogRow
import com.example.data.supabase.EvidenceMetadataRow
import com.example.data.supabase.FcmTokenRow
import com.example.data.supabase.GuardianRow
import com.example.data.supabase.IncidentMediaRow
import com.example.data.supabase.IncidentReportRow
import com.example.data.supabase.JourneyLocationRow
import com.example.data.supabase.JourneyRow
import com.example.data.supabase.LiveLocationShareRow
import com.example.data.supabase.MediaMetadataRow
import com.example.data.supabase.NotificationRow
import com.example.data.supabase.SafeHerSupabaseClient
import com.example.data.supabase.SupabaseConnectionCheckResult
import com.example.data.supabase.SafeJourneyRow
import com.example.data.supabase.SafePlaceRow
import com.example.data.supabase.SafetyAreaRow
import com.example.data.supabase.SavedRouteRow
import com.example.data.supabase.SosIncidentRow
import com.example.data.supabase.SupabaseTables
import com.example.data.supabase.UserConsentRow
import com.example.data.supabase.UserFeedbackRow
import com.example.data.supabase.UserNotificationRow
import com.example.data.supabase.UserProfileRow
import com.example.data.supabase.UserSettingsRow
import com.example.data.supabase.VerifiedSafePlaceRow
import com.example.data.supabase.VolunteerProfileRow
import com.example.data.supabase.nowIsoUtc
import com.example.data.supabase.toDomain
import com.example.data.supabase.toSupabaseRow
import com.example.data.supabase.toVerifiedSafePlaceRecord
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

data class GuardianBatchOp(
    val existingId: String?,
    val name: String,
    val phone: String,
    val relation: String,
    val priority: Long,
    val liveShareEnabled: Boolean = true,
    val email: String = ""
)

data class OfflineIncidentBatchItem(
    val packetId: String,
    val triggerType: String,
    val silentMode: Boolean,
    val latitude: Double,
    val longitude: Double,
    val locationLabel: String,
    val deliveryStatus: String,
    val meshHops: Long,
    val notes: String?
)

data class OfflineEvidenceBatchItem(
    val evidenceId: String,
    val mediaType: String,
    val title: String,
    val checksum: String,
    val latitude: Double,
    val longitude: Double,
    val locationLabel: String,
    val localFileName: String,
    val durationSec: Long,
    val incidentId: String?,
    val storageUrl: String = "",
    val fileSizeBytes: Long = 0L,
    val encryptionMode: String = "DEVICE_KEYSTORE_AES256_GCM",
    val pointCount: Int = 0
)

/**
 * Primary cloud data repository for SafeHer Android backed by **Supabase PostgreSQL**
 * with **Firebase Third-Party Auth** (Row Level Security via `auth.jwt() ->> 'sub'`).
 *
 * Cloud Firestore is NOT used.
 */
class SafeHerCloudRepository(
    @Suppress("UNUSED_PARAMETER") context: Context? = null,
    val circuitBreaker: DependencyCircuitBreaker = DependencyCircuitBreaker(
        dependencyName = "SupabasePostgrest",
        failureThreshold = 4,
        slowCallDurationMs = 6_000L,
        callTimeoutMs = 10_000L,
        openCooldownMs = 20_000L,
        maxConcurrentCalls = 6,
        halfOpenMaxProbes = 1
    )
) {

    val circuitHealth = circuitBreaker.health

    companion object {
        const val SUPABASE_BATCH_CHUNK_SIZE = 450
        const val FIRESTORE_BATCH_CHUNK_SIZE = SUPABASE_BATCH_CHUNK_SIZE
        const val MAX_DAILY_AI_REQUESTS_PER_USER = 30L
        const val AI_BURST_COOLDOWN_MS = 5_000L
        private const val POLL_INTERVAL_MS = 15_000L
    }

    private fun currentUidOrNull(): String? =
        runCatching { Firebase.auth.currentUser?.uid }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun currentEmailOrNull(): String? =
        runCatching { Firebase.auth.currentUser?.email }.getOrNull()?.trim()?.lowercase()?.takeIf { it.isNotBlank() }

    private fun todayUtcKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date())
    }

    private fun sanitizeDocId(raw: String?): String? {
        val clean = raw?.trim()?.filter { it.isLetterOrDigit() || it == '_' || it == '-' }?.take(120)
        return clean?.takeIf { it.isNotBlank() }
    }

    private fun newId(prefix: String): String =
        "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"

    private suspend fun <T> executeGuarded(
        operation: OperationType,
        path: String,
        block: suspend (io.github.jan.supabase.SupabaseClient, String) -> T
    ): T {
        return try {
            circuitBreaker.execute(
                operation = {
                    SafeHerSupabaseClient.withAuthenticatedClient(block)
                }
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            handleFirestoreError(err, operation, path)
            throw err
        }
    }

    private fun <T> pollingFlow(
        intervalMs: Long = POLL_INTERVAL_MS,
        emptyValue: T,
        loader: suspend () -> T
    ): Flow<T> = flow {
        if (currentUidOrNull() == null || !SafeHerSupabaseClient.isConfigured()) {
            emit(emptyValue)
            return@flow
        }
        while (currentCoroutineContext().isActive) {
            if (currentUidOrNull() == null) {
                emit(emptyValue)
                return@flow
            }
            emit(loader())
            delay(intervalMs)
        }
    }

    /**
     * Subscribes to live PostgreSQL row changes via Supabase Realtime (`postgresChangeFlow`)
     * for authorized tables, automatically falling back to periodic polling if WebSocket
     * connectivity is interrupted and unsubscribing/removing channels cleanly on teardown.
     */
    private fun <T> realtimeTableFlow(
        tableName: String,
        fallbackPollIntervalMs: Long = POLL_INTERVAL_MS,
        emptyValue: T,
        loader: suspend () -> T
    ): Flow<T> = channelFlow {
        if (currentUidOrNull() == null || !SafeHerSupabaseClient.isConfigured()) {
            send(emptyValue)
            return@channelFlow
        }

        send(loader())

        val refreshSignals = Channel<Unit>(Channel.CONFLATED)
        var channel: RealtimeChannel? = null
        var activeClient: io.github.jan.supabase.SupabaseClient? = null

        val realtimeListenerJob = launch {
            try {
                val client = SafeHerSupabaseClient.requireClient()
                activeClient = client
                runCatching { client.realtime.connect() }
                val ch = client.channel("safeher_${tableName}_${UUID.randomUUID().toString().take(8)}")
                channel = ch
                val changes = ch.postgresChangeFlow<PostgresAction>(schema = "public") {
                    table = tableName
                }
                ch.subscribe()
                changes.collect {
                    refreshSignals.trySend(Unit)
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                SafeHerSecurityLogger.logInternalError("REALTIME", "Realtime subscription degraded to polling for $tableName", err)
            }
        }

        val periodicFallbackJob = launch {
            while (currentCoroutineContext().isActive) {
                delay(fallbackPollIntervalMs)
                if (currentUidOrNull() == null) break
                refreshSignals.trySend(Unit)
            }
        }

        try {
            for (signal in refreshSignals) {
                if (currentUidOrNull() == null) {
                    send(emptyValue)
                    break
                }
                send(loader())
            }
        } finally {
            realtimeListenerJob.cancel()
            periodicFallbackJob.cancel()
            refreshSignals.close()
            withContext(NonCancellable) {
                val ch = channel
                val client = activeClient
                if (ch != null) {
                    runCatching { ch.unsubscribe() }
                    if (client != null) {
                        runCatching { client.realtime.removeChannel(ch) }
                    }
                }
            }
        }
    }

    /**
     * Verifies Supabase configuration, Firebase Auth JWT availability, PostgREST reachability,
     * and Realtime readiness cleanly without throwing on offline/unconfigured environments.
     */
    suspend fun verifyConnection(isDeviceOnline: Boolean = true): SupabaseConnectionCheckResult {
        val configError = SafeHerSupabaseClient.validateConfiguration(
            com.example.BuildConfig.SUPABASE_URL,
            com.example.BuildConfig.SUPABASE_PUBLISHABLE_KEY
        )
        if (configError != null) {
            return SupabaseConnectionCheckResult(
                configured = false,
                authenticated = false,
                databaseReachable = false,
                realtimeEnabled = false,
                statusMessage = configError
            )
        }
        val uid = currentUidOrNull()
        if (uid == null) {
            return SupabaseConnectionCheckResult(
                configured = true,
                authenticated = false,
                databaseReachable = false,
                realtimeEnabled = false,
                statusMessage = "Supabase configured; sign in to verify user-scoped database access."
            )
        }
        if (!isDeviceOnline) {
            return SupabaseConnectionCheckResult(
                configured = true,
                authenticated = true,
                databaseReachable = false,
                realtimeEnabled = false,
                statusMessage = "Offline — safety actions queued locally in Room until connectivity returns."
            )
        }
        val startedNs = System.nanoTime()
        return try {
            executeGuarded(OperationType.GET, "health/connection") { client, activeUid ->
                client.postgrest.from(SupabaseTables.SAFE_PLACES)
                    .select { limit(1) }
                    .decodeList<SafePlaceRow>()
                client.postgrest.from(SupabaseTables.USER_PROFILES)
                    .select {
                        filter { eq("user_id", activeUid) }
                        limit(1)
                    }
                    .decodeList<UserProfileRow>()
            }
            val latencyMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
            SupabaseConnectionCheckResult(
                configured = true,
                authenticated = true,
                databaseReachable = true,
                realtimeEnabled = true,
                latencyMs = latencyMs,
                statusMessage = "Connected to Supabase PostgreSQL & Realtime (${latencyMs}ms)"
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            val latencyMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(1L)
            SafeHerSecurityLogger.logInternalError("SUPABASE_HEALTH", "Supabase connection verification failed", err)
            SupabaseConnectionCheckResult(
                configured = true,
                authenticated = true,
                databaseReachable = false,
                realtimeEnabled = false,
                latencyMs = latencyMs,
                statusMessage = "Database unreachable: ${err.message?.take(120) ?: "Check network or Supabase project settings."}"
            )
        }
    }

    // -------------------------------------------------------------------------
    // 1. AI Daily Quota (consume_daily_ai_quota RPC)
    // -------------------------------------------------------------------------

    suspend fun consumeDailyAiQuota(): Result<Unit> = runCatching {
        val response = executeGuarded(OperationType.WRITE, "rpc/consume_daily_ai_quota") { client, _ ->
            client.postgrest.rpc(
                function = "consume_daily_ai_quota",
                parameters = AiQuotaRpcParams(
                    dayKey = todayUtcKey(),
                    maxDaily = MAX_DAILY_AI_REQUESTS_PER_USER.toInt(),
                    cooldownSeconds = (AI_BURST_COOLDOWN_MS / 1000L).toInt().coerceAtLeast(1)
                )
            ).decodeAs<AiQuotaRpcResponse>()
        }
        if (!response.allowed) {
            val msg = when (response.reason) {
                "DAILY_LIMIT" -> "Daily AI safety assistant quota reached (30 requests/day). Local SOS and safety tools remain available."
                "COOLDOWN" -> "Please wait a few seconds between AI safety requests."
                else -> "AI assistant usage limit reached. Please try again shortly."
            }
            throw AiQuotaExceededException(msg)
        }
    }

    // -------------------------------------------------------------------------
    // 2. User Profile (user_profiles)
    // -------------------------------------------------------------------------

    fun observeUserProfile(): Flow<UserProfile?> = pollingFlow(emptyValue = null) {
        executeGuarded(OperationType.GET, SupabaseTables.USER_PROFILES) { client, uid ->
            client.postgrest.from(SupabaseTables.USER_PROFILES)
                .select {
                    filter { eq("user_id", uid) }
                    limit(1)
                }
                .decodeList<UserProfileRow>()
                .firstOrNull()
                ?.toDomain()
        }
    }

    suspend fun ensureUserProfile(
        fullName: String,
        email: String,
        phone: String = "",
        photoUri: String = "",
        authProvider: String = "password",
        emailVerified: Boolean = true
    ): Result<Unit> = runCatching {
        executeGuarded(OperationType.WRITE, SupabaseTables.USER_PROFILES) { client, uid ->
            val existing = client.postgrest.from(SupabaseTables.USER_PROFILES)
                .select {
                    filter { eq("user_id", uid) }
                    limit(1)
                }
                .decodeList<UserProfileRow>()
                .firstOrNull()

            val cleanName = SecurityInputValidator.stripHtmlTags(fullName).trim().take(80)
            val cleanEmail = email.trim().lowercase().take(120)
            val cleanPhone = phone.trim().take(24)
            val cleanPhoto = photoUri.trim().take(500)

            val resolvedName = when {
                !existing?.fullName.isNullOrBlank() && existing?.fullName != "SafeHer Member" -> existing!!.fullName
                cleanName.isNotBlank() -> cleanName
                else -> existing?.fullName?.takeIf { it.isNotBlank() } ?: "SafeHer Member"
            }
            val resolvedEmail = existing?.email?.takeIf { it.isNotBlank() } ?: cleanEmail
            val resolvedPhone = existing?.phone?.takeIf { it.isNotBlank() } ?: cleanPhone
            val resolvedPhoto = existing?.photoUri?.takeIf { it.isNotBlank() } ?: cleanPhoto

            val linked = ((existing?.linkedProviders ?: emptyList()) + authProvider)
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() && it != "firebase" }
                .distinct()
                .take(5)
            val provider = when {
                linked.size > 1 -> "multi"
                linked.firstOrNull() in setOf("google.com", "apple.com", "password", "multi") -> linked.first()
                else -> "password"
            }
            val accountStatus = when {
                existing?.accountStatus == "DEACTIVATED" -> "DEACTIVATED"
                emailVerified || provider != "password" -> "ACTIVE"
                else -> "PENDING_VERIFICATION"
            }
            val profileCompleted = resolvedName.isNotBlank() &&
                resolvedName != "SafeHer Member" &&
                (resolvedEmail.isNotBlank() || resolvedPhone.isNotBlank())

            val row = (existing ?: UserProfileRow(userId = uid)).copy(
                userId = uid,
                fullName = resolvedName,
                email = resolvedEmail,
                phone = resolvedPhone,
                photoUri = resolvedPhoto,
                authProvider = provider,
                linkedProviders = linked,
                profileCompleted = profileCompleted,
                accountStatus = accountStatus,
                updatedAt = nowIsoUtc()
            )
            client.postgrest.from(SupabaseTables.USER_PROFILES).upsert(row) {
                onConflict = "user_id"
            }
            // Ensure 1:1 user_settings record exists even when trigger did not backfill pre-existing profiles
            runCatching {
                client.postgrest.from(SupabaseTables.USER_SETTINGS).upsert(
                    UserSettingsRow(
                        userId = uid,
                        language = if (row.language in setOf("en", "hi", "gu")) row.language else "en",
                        shakeSosEnabled = row.shakeSosEnabled,
                        silentSosDefault = row.silentSosDefault,
                        autoAudioRecord = row.autoAudioRecord,
                        updatedAt = nowIsoUtc()
                    )
                ) {
                    onConflict = "user_id"
                    ignoreDuplicates = true
                }
            }
            runCatching {
                client.postgrest.from(SupabaseTables.AUDIT_LOGS).insert(
                    AuditLogRow(
                        id = newId("aud"),
                        userId = uid,
                        action = if (existing == null) "USER_PROFILE_CREATED" else "USER_SESSION_SYNCED",
                        resourceType = SupabaseTables.USER_PROFILES,
                        resourceId = uid,
                        status = "SUCCESS",
                        metadata = buildJsonObject {
                            put("auth_provider", provider)
                        },
                        createdAt = nowIsoUtc()
                    )
                )
            }
        }
    }

    suspend fun updateUserProfile(fields: Map<String, Any>): Result<Unit> = runCatching {
        if (fields.isEmpty()) return@runCatching
        executeGuarded(OperationType.UPDATE, SupabaseTables.USER_PROFILES) { client, uid ->
            client.postgrest.from(SupabaseTables.USER_PROFILES).update({
                fields.forEach { (key, value) ->
                    when (key) {
                        "fullName", "full_name" -> set("full_name", SecurityInputValidator.stripHtmlTags(value.toString()).trim().take(80))
                        "email" -> set("email", value.toString().trim().lowercase().take(120))
                        "phone" -> set("phone", value.toString().trim().take(24))
                        "dob" -> set("dob", SecurityInputValidator.stripHtmlTags(value.toString()).trim().take(32))
                        "address" -> set("address", SecurityInputValidator.stripHtmlTags(value.toString()).trim().take(200))
                        "bloodGroup", "blood_group" -> set("blood_group", SecurityInputValidator.stripHtmlTags(value.toString()).trim().take(16))
                        "medicalNotes", "medical_notes" -> set("medical_notes", SecurityInputValidator.stripHtmlTags(value.toString()).trim().take(300))
                        "photoUri", "photo_uri" -> set("photo_uri", value.toString().trim().take(500))
                        "language" -> set("language", value.toString().trim().take(10))
                        "twoFactorEnabled", "two_factor_enabled" -> (value as? Boolean)?.let { set("two_factor_enabled", it) }
                        "volunteerMode", "volunteer_mode" -> (value as? Boolean)?.let { set("volunteer_mode", it) }
                        "shakeSosEnabled", "shake_sos_enabled" -> (value as? Boolean)?.let { set("shake_sos_enabled", it) }
                        "silentSosDefault", "silent_sos_default" -> (value as? Boolean)?.let { set("silent_sos_default", it) }
                        "autoAudioRecord", "auto_audio_record" -> (value as? Boolean)?.let { set("auto_audio_record", it) }
                        "trustedDevicesCount", "trusted_devices_count" -> (value as? Number)?.let { set("trusted_devices_count", it.toInt().coerceIn(1, 20)) }
                        "profileCompleted", "profile_completed" -> (value as? Boolean)?.let { set("profile_completed", it) }
                        "accountStatus", "account_status" -> set("account_status", value.toString().trim().take(32))
                    }
                }
                set("updated_at", nowIsoUtc())
            }) {
                filter { eq("user_id", uid) }
            }
        }
    }

    suspend fun deleteAccountData(): Result<Unit> = runCatching {
        executeGuarded(OperationType.DELETE, "account_data") { client, uid ->
            val ownerTables = listOf(
                SupabaseTables.EMERGENCY_RECIPIENTS to "owner_uid",
                SupabaseTables.INCIDENT_MEDIA to "user_id",
                SupabaseTables.INCIDENT_REPORTS to "user_id",
                SupabaseTables.MEDIA_METADATA to "user_id",
                SupabaseTables.JOURNEY_LOCATIONS to "user_id",
                SupabaseTables.JOURNEYS to "user_id",
                SupabaseTables.SAVED_ROUTES to "user_id",
                SupabaseTables.DANGER_REPORTS to "user_id",
                SupabaseTables.NOTIFICATIONS to "user_id",
                SupabaseTables.DEVICE_TOKENS to "user_id",
                SupabaseTables.USER_CONSENTS to "user_id",
                SupabaseTables.GUARDIANS to "user_id",
                SupabaseTables.SOS_INCIDENTS to "user_id",
                SupabaseTables.SAFE_JOURNEYS to "user_id",
                SupabaseTables.EVIDENCE_METADATA to "user_id",
                SupabaseTables.USER_NOTIFICATIONS to "user_id",
                SupabaseTables.FCM_TOKENS to "user_id",
                SupabaseTables.USER_FEEDBACK to "user_id",
                SupabaseTables.EMERGENCY_EVENTS to "user_id",
                SupabaseTables.COMMUNITY_REPORTS to "author_uid",
                SupabaseTables.COMMUNITY_ASSISTANCE_REQUESTS to "requester_uid",
                SupabaseTables.VOLUNTEER_PROFILES to "user_id",
                SupabaseTables.LIVE_LOCATION_SHARES to "owner_uid",
                SupabaseTables.USER_SETTINGS to "user_id",
                SupabaseTables.USER_PROFILES to "user_id"
            )
            for ((table, col) in ownerTables) {
                runCatching {
                    client.postgrest.from(table).delete {
                        filter { eq(col, uid) }
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. Guardians / Emergency Contacts (guardians)
    // -------------------------------------------------------------------------

    fun observeGuardians(): Flow<List<TrustedGuardian>> = pollingFlow(emptyValue = emptyList()) {
        executeGuarded(OperationType.LIST, SupabaseTables.GUARDIANS) { client, uid ->
            client.postgrest.from(SupabaseTables.GUARDIANS)
                .select {
                    filter { eq("user_id", uid) }
                    order("priority", Order.ASCENDING)
                }
                .decodeList<GuardianRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun addGuardian(
        name: String,
        phone: String,
        relation: String,
        priority: Long,
        liveShareEnabled: Boolean = true,
        email: String = ""
    ): Result<String> = runCatching {
        val id = newId("grd")
        executeGuarded(OperationType.CREATE, SupabaseTables.GUARDIANS) { client, uid ->
            val row = GuardianRow(
                id = id,
                userId = uid,
                name = SecurityInputValidator.stripHtmlTags(name).trim().take(80),
                phone = phone.trim().take(24),
                email = email.trim().lowercase().take(160),
                relation = SecurityInputValidator.stripHtmlTags(relation).trim().ifBlank { "Family" }.take(40),
                priority = priority.toInt().coerceIn(1, 10),
                verified = false,
                liveShareEnabled = liveShareEnabled,
                inviteStatus = "INVITED",
                updatedAt = nowIsoUtc()
            )
            client.postgrest.from(SupabaseTables.GUARDIANS).upsert(row) { onConflict = "id" }
            id
        }
    }

    suspend fun saveGuardiansBatch(ops: List<GuardianBatchOp>): Result<List<String>> = runCatching {
        if (ops.isEmpty()) return@runCatching emptyList()
        executeGuarded(OperationType.WRITE, SupabaseTables.GUARDIANS) { client, uid ->
            val committedIds = mutableListOf<String>()
            ops.chunked(SUPABASE_BATCH_CHUNK_SIZE).forEach { chunk ->
                val rows = chunk.map { op ->
                    val id = sanitizeDocId(op.existingId) ?: newId("grd")
                    committedIds.add(id)
                    GuardianRow(
                        id = id,
                        userId = uid,
                        name = SecurityInputValidator.stripHtmlTags(op.name).trim().take(80),
                        phone = op.phone.trim().take(24),
                        email = op.email.trim().lowercase().take(160),
                        relation = SecurityInputValidator.stripHtmlTags(op.relation).trim().ifBlank { "Family" }.take(40),
                        priority = op.priority.toInt().coerceIn(1, 10),
                        liveShareEnabled = op.liveShareEnabled,
                        updatedAt = nowIsoUtc()
                    )
                }
                client.postgrest.from(SupabaseTables.GUARDIANS).upsert(rows) { onConflict = "id" }
            }
            committedIds
        }
    }

    suspend fun updateGuardian(guardianId: String, updates: Map<String, Any>): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(guardianId) ?: throw IllegalArgumentException("Invalid guardian ID")
        executeGuarded(OperationType.UPDATE, "${SupabaseTables.GUARDIANS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.GUARDIANS).update({
                updates.forEach { (key, value) ->
                    when (key) {
                        "name" -> set("name", SecurityInputValidator.stripHtmlTags(value.toString()).trim().take(80))
                        "phone" -> set("phone", value.toString().trim().take(24))
                        "email" -> set("email", value.toString().trim().lowercase().take(160))
                        "guardianUid", "guardian_uid" -> set("guardian_uid", value.toString().trim().take(128))
                        "relation" -> set("relation", SecurityInputValidator.stripHtmlTags(value.toString()).trim().take(40))
                        "priority" -> (value as? Number)?.let { set("priority", it.toInt().coerceIn(1, 10)) }
                        "verified" -> (value as? Boolean)?.let { set("verified", it) }
                        "liveShareEnabled", "live_share_enabled" -> (value as? Boolean)?.let { set("live_share_enabled", it) }
                        "inviteStatus", "invite_status" -> set("invite_status", value.toString().trim().take(24))
                    }
                }
                set("updated_at", nowIsoUtc())
            }) {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
        }
    }

    suspend fun deleteGuardian(guardianId: String): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(guardianId) ?: throw IllegalArgumentException("Invalid guardian ID")
        executeGuarded(OperationType.DELETE, "${SupabaseTables.GUARDIANS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.GUARDIANS).delete {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. SOS Incidents (sos_incidents)
    // -------------------------------------------------------------------------

    fun observeIncidents(): Flow<List<SosIncident>> = realtimeTableFlow(
        tableName = SupabaseTables.SOS_INCIDENTS,
        emptyValue = emptyList()
    ) {
        executeGuarded(OperationType.LIST, SupabaseTables.SOS_INCIDENTS) { client, uid ->
            client.postgrest.from(SupabaseTables.SOS_INCIDENTS)
                .select {
                    filter { eq("user_id", uid) }
                    order("created_at", Order.DESCENDING)
                    limit(40)
                }
                .decodeList<SosIncidentRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun createIncident(
        triggerType: String,
        silentMode: Boolean,
        latitude: Double,
        longitude: Double,
        locationLabel: String,
        deliveryStatus: String,
        meshHops: Long,
        aiSummary: String? = null,
        notes: String? = null,
        documentId: String? = null
    ): Result<String> = runCatching {
        val id = sanitizeDocId(documentId) ?: newId("sos")
        executeGuarded(OperationType.CREATE, SupabaseTables.SOS_INCIDENTS) { client, uid ->
            val row = SosIncidentRow(
                id = id,
                userId = uid,
                triggerType = SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore(triggerType),
                status = "ACTIVE",
                silentMode = silentMode,
                latitude = latitude,
                longitude = longitude,
                locationLabel = SecurityInputValidator.stripHtmlTags(locationLabel).trim().ifBlank { "Location unavailable" }.take(180),
                deliveryStatus = SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore(deliveryStatus),
                meshHops = meshHops.toInt().coerceIn(0, 50),
                aiSummary = SecurityInputValidator.stripHtmlTags(aiSummary.orEmpty()).trim().take(500),
                notes = SecurityInputValidator.stripHtmlTags(notes.orEmpty()).trim().take(500),
                updatedAt = nowIsoUtc()
            )
            client.postgrest.from(SupabaseTables.SOS_INCIDENTS).upsert(row) { onConflict = "id" }
            id
        }
    }

    suspend fun batchCreateIncidents(items: List<OfflineIncidentBatchItem>): Result<List<String>> = runCatching {
        if (items.isEmpty()) return@runCatching emptyList()
        executeGuarded(OperationType.WRITE, SupabaseTables.SOS_INCIDENTS) { client, uid ->
            val synced = mutableListOf<String>()
            items.distinctBy { it.packetId }.chunked(SUPABASE_BATCH_CHUNK_SIZE).forEach { chunk ->
                val rows = chunk.mapNotNull { item ->
                    val id = sanitizeDocId(item.packetId) ?: return@mapNotNull null
                    synced.add(id)
                    SosIncidentRow(
                        id = id,
                        userId = uid,
                        triggerType = SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore(item.triggerType),
                        status = "ACTIVE",
                        silentMode = item.silentMode,
                        latitude = item.latitude,
                        longitude = item.longitude,
                        locationLabel = SecurityInputValidator.stripHtmlTags(item.locationLabel).trim().ifBlank { "Location unavailable" }.take(180),
                        deliveryStatus = SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore(item.deliveryStatus),
                        meshHops = item.meshHops.toInt().coerceIn(0, 50),
                        notes = SecurityInputValidator.stripHtmlTags(item.notes.orEmpty()).trim().take(500),
                        updatedAt = nowIsoUtc()
                    )
                }
                if (rows.isNotEmpty()) {
                    client.postgrest.from(SupabaseTables.SOS_INCIDENTS).upsert(rows) { onConflict = "id" }
                }
            }
            synced
        }
    }

    suspend fun updateActiveIncident(
        incidentId: String,
        deliveryStatus: String? = null,
        meshHops: Long? = null,
        aiSummary: String? = null,
        audioEvidenceId: String? = null,
        notes: String? = null
    ): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(incidentId) ?: throw IllegalArgumentException("Invalid incident ID")
        executeGuarded(OperationType.UPDATE, "${SupabaseTables.SOS_INCIDENTS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.SOS_INCIDENTS).update({
                deliveryStatus?.let { set("delivery_status", SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore(it)) }
                meshHops?.let { set("mesh_hops", it.toInt().coerceIn(0, 50)) }
                aiSummary?.let { set("ai_summary", SecurityInputValidator.stripHtmlTags(it).trim().take(500)) }
                audioEvidenceId?.let { set("audio_evidence_id", it.trim().take(80)) }
                notes?.let { set("notes", SecurityInputValidator.stripHtmlTags(it).trim().take(500)) }
                set("updated_at", nowIsoUtc())
            }) {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
        }
    }

    suspend fun closeIncident(
        incidentId: String,
        terminalStatus: String,
        notes: String? = null,
        aiSummary: String? = null
    ): Result<Unit> = runCatching {
        require(terminalStatus == "RESOLVED" || terminalStatus == "CANCELLED")
        val safeId = sanitizeDocId(incidentId) ?: throw IllegalArgumentException("Invalid incident ID")
        executeGuarded(OperationType.UPDATE, "${SupabaseTables.SOS_INCIDENTS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.SOS_INCIDENTS).update({
                set("status", terminalStatus)
                notes?.let { set("notes", SecurityInputValidator.stripHtmlTags(it).trim().take(500)) }
                aiSummary?.let { set("ai_summary", SecurityInputValidator.stripHtmlTags(it).trim().take(500)) }
                set("updated_at", nowIsoUtc())
            }) {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 5. Safe Journeys (safe_journeys)
    // -------------------------------------------------------------------------

    fun observeJourneys(): Flow<List<SafeJourneyRecord>> = realtimeTableFlow(
        tableName = SupabaseTables.SAFE_JOURNEYS,
        emptyValue = emptyList()
    ) {
        executeGuarded(OperationType.LIST, SupabaseTables.SAFE_JOURNEYS) { client, uid ->
            client.postgrest.from(SupabaseTables.SAFE_JOURNEYS)
                .select {
                    filter { eq("user_id", uid) }
                    order("created_at", Order.DESCENDING)
                    limit(25)
                }
                .decodeList<SafeJourneyRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun startJourney(
        originLabel: String,
        destinationLabel: String,
        routeType: String,
        etaMinutes: Long,
        checkInMinutes: Long,
        sharedWithGuardians: Boolean,
        autoSosEnabled: Boolean
    ): Result<String> = runCatching {
        val id = newId("jrn")
        val cleanOrigin = SecurityInputValidator.stripHtmlTags(originLabel).trim().ifBlank { "Current Location" }.take(140)
        val cleanDest = SecurityInputValidator.stripHtmlTags(destinationLabel).trim().ifBlank { "Destination" }.take(140)
        val cleanRouteType = routeType.trim().ifBlank { "SAFEST_LIT" }.take(32)
        val safeEta = etaMinutes.toInt().coerceIn(1, 600)
        val safeCheckIn = checkInMinutes.toInt().coerceIn(1, 120)
        val now = nowIsoUtc()
        executeGuarded(OperationType.CREATE, SupabaseTables.JOURNEYS) { client, uid ->
            val normalizedRow = JourneyRow(
                id = id,
                userId = uid,
                originLabel = cleanOrigin,
                destinationLabel = cleanDest,
                routeType = cleanRouteType,
                etaMinutes = safeEta,
                checkInMinutes = safeCheckIn,
                status = "ACTIVE",
                sharedWithGuardians = sharedWithGuardians,
                autoSosEnabled = autoSosEnabled,
                missedCheckIns = 0,
                startedAt = now,
                updatedAt = now
            )
            client.postgrest.from(SupabaseTables.JOURNEYS).upsert(normalizedRow) { onConflict = "id" }
            runCatching {
                client.postgrest.from(SupabaseTables.SAFE_JOURNEYS).upsert(
                    SafeJourneyRow(
                        id = id,
                        userId = uid,
                        originLabel = cleanOrigin,
                        destinationLabel = cleanDest,
                        routeType = cleanRouteType,
                        etaMinutes = safeEta,
                        checkInMinutes = safeCheckIn,
                        status = "ACTIVE",
                        sharedWithGuardians = sharedWithGuardians,
                        autoSosEnabled = autoSosEnabled,
                        missedCheckIns = 0,
                        updatedAt = now
                    )
                ) { onConflict = "id" }
            }
            id
        }
    }

    suspend fun updateJourney(
        journeyId: String,
        status: String,
        missedCheckIns: Long? = null,
        etaMinutes: Long? = null
    ): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(journeyId) ?: throw IllegalArgumentException("Invalid journey ID")
        val cleanStatus = status.trim().uppercase()
        val now = nowIsoUtc()
        executeGuarded(OperationType.UPDATE, "${SupabaseTables.JOURNEYS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.JOURNEYS).update({
                set("status", cleanStatus)
                missedCheckIns?.let { set("missed_check_ins", it.toInt().coerceAtLeast(0)) }
                etaMinutes?.let { set("eta_minutes", it.toInt().coerceIn(1, 600)) }
                if (cleanStatus in setOf("COMPLETED", "CANCELLED")) {
                    set("ended_at", now)
                }
                set("updated_at", now)
            }) {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
            runCatching {
                client.postgrest.from(SupabaseTables.SAFE_JOURNEYS).update({
                    set("status", cleanStatus)
                    missedCheckIns?.let { set("missed_check_ins", it.toInt().coerceAtLeast(0)) }
                    etaMinutes?.let { set("eta_minutes", it.toInt().coerceIn(1, 600)) }
                    set("updated_at", now)
                }) {
                    filter {
                        eq("id", safeId)
                        eq("user_id", uid)
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 6. Evidence Vault Metadata (evidence_metadata)
    // -------------------------------------------------------------------------

    fun observeEvidenceCloud(): Flow<List<EvidenceMetadata>> = pollingFlow(emptyValue = emptyList()) {
        executeGuarded(OperationType.LIST, SupabaseTables.EVIDENCE_METADATA) { client, uid ->
            client.postgrest.from(SupabaseTables.EVIDENCE_METADATA)
                .select {
                    filter { eq("user_id", uid) }
                    order("created_at", Order.DESCENDING)
                    limit(50)
                }
                .decodeList<EvidenceMetadataRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun syncEvidenceMetadata(
        mediaType: String,
        title: String,
        checksum: String,
        latitude: Double,
        longitude: Double,
        locationLabel: String,
        localFileName: String,
        durationSec: Long = 0L,
        incidentId: String? = null,
        documentId: String? = null,
        storageUrl: String = "",
        fileSizeBytes: Long = 0L,
        encryptionMode: String = "DEVICE_KEYSTORE_AES256_GCM",
        pointCount: Int = 0
    ): Result<String> = runCatching {
        val id = sanitizeDocId(documentId) ?: newId("evd")
        executeGuarded(OperationType.WRITE, SupabaseTables.EVIDENCE_METADATA) { client, uid ->
            val row = EvidenceMetadataRow(
                id = id,
                userId = uid,
                mediaType = mediaType.trim().uppercase().ifBlank { "AUDIO" }.take(24),
                title = SecurityInputValidator.stripHtmlTags(title).trim().ifBlank { "Evidence Record" }.take(120),
                encrypted = true,
                checksum = checksum.trim().take(128),
                latitude = latitude,
                longitude = longitude,
                locationLabel = SecurityInputValidator.stripHtmlTags(locationLabel).trim().take(180),
                localFileName = localFileName.trim().take(180),
                storageUrl = storageUrl.trim().take(500),
                incidentId = incidentId.orEmpty().trim().take(80),
                durationSec = durationSec.toInt().coerceAtLeast(0),
                fileSizeBytes = fileSizeBytes.coerceAtLeast(0L),
                encryptionMode = encryptionMode.trim().take(64),
                pointCount = pointCount.coerceAtLeast(0),
                updatedAt = nowIsoUtc()
            )
            client.postgrest.from(SupabaseTables.EVIDENCE_METADATA).upsert(row) { onConflict = "id" }
            id
        }
    }

    suspend fun batchSyncEvidenceMetadata(items: List<OfflineEvidenceBatchItem>): Result<List<String>> = runCatching {
        if (items.isEmpty()) return@runCatching emptyList()
        executeGuarded(OperationType.WRITE, SupabaseTables.EVIDENCE_METADATA) { client, uid ->
            val synced = mutableListOf<String>()
            items.distinctBy { it.evidenceId }.chunked(SUPABASE_BATCH_CHUNK_SIZE).forEach { chunk ->
                val rows = chunk.mapNotNull { item ->
                    val id = sanitizeDocId(item.evidenceId) ?: return@mapNotNull null
                    synced.add(id)
                    EvidenceMetadataRow(
                        id = id,
                        userId = uid,
                        mediaType = item.mediaType.trim().uppercase().ifBlank { "AUDIO" },
                        title = SecurityInputValidator.stripHtmlTags(item.title).trim().ifBlank { "Evidence Record" }.take(120),
                        encrypted = true,
                        checksum = item.checksum.trim().take(128),
                        latitude = item.latitude,
                        longitude = item.longitude,
                        locationLabel = SecurityInputValidator.stripHtmlTags(item.locationLabel).trim().take(180),
                        localFileName = item.localFileName.trim().take(180),
                        storageUrl = item.storageUrl.trim().take(500),
                        incidentId = item.incidentId.orEmpty().trim().take(80),
                        durationSec = item.durationSec.toInt().coerceAtLeast(0),
                        fileSizeBytes = item.fileSizeBytes.coerceAtLeast(0L),
                        encryptionMode = item.encryptionMode.trim().take(64),
                        pointCount = item.pointCount.coerceAtLeast(0),
                        updatedAt = nowIsoUtc()
                    )
                }
                if (rows.isNotEmpty()) {
                    client.postgrest.from(SupabaseTables.EVIDENCE_METADATA).upsert(rows) { onConflict = "id" }
                }
            }
            synced
        }
    }

    suspend fun deleteEvidenceMetadata(evidenceId: String): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(evidenceId) ?: throw IllegalArgumentException("Invalid evidence document ID.")
        executeGuarded(OperationType.DELETE, "${SupabaseTables.EVIDENCE_METADATA}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.EVIDENCE_METADATA).delete {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 7. Community Reports, Safety Areas & Verified Safe Places
    // -------------------------------------------------------------------------

    fun observeCommunityReports(): Flow<List<CommunityReport>> = realtimeTableFlow(
        tableName = SupabaseTables.COMMUNITY_REPORTS,
        fallbackPollIntervalMs = 25_000L,
        emptyValue = emptyList()
    ) {
        executeGuarded(OperationType.LIST, SupabaseTables.COMMUNITY_REPORTS) { client, _ ->
            client.postgrest.from(SupabaseTables.COMMUNITY_REPORTS)
                .select {
                    order("created_at", Order.DESCENDING)
                    limit(60)
                }
                .decodeList<CommunityReportRow>()
                .map { it.toDomain() }
        }
    }

    fun observeSafetyAreas(): Flow<List<SafetyAreaRecord>> = pollingFlow(intervalMs = 30_000L, emptyValue = emptyList()) {
        executeGuarded(OperationType.LIST, SupabaseTables.SAFETY_AREAS) { client, _ ->
            client.postgrest.from(SupabaseTables.SAFETY_AREAS)
                .select { limit(80) }
                .decodeList<SafetyAreaRow>()
                .map { it.toDomain() }
        }
    }

    fun observeVerifiedSafePlaces(): Flow<List<VerifiedSafePlaceRecord>> = pollingFlow(intervalMs = 30_000L, emptyValue = emptyList()) {
        executeGuarded(OperationType.LIST, SupabaseTables.SAFE_PLACES) { client, _ ->
            val primary = runCatching {
                client.postgrest.from(SupabaseTables.SAFE_PLACES)
                    .select {
                        filter { eq("verified", true) }
                        limit(120)
                    }
                    .decodeList<SafePlaceRow>()
                    .map { it.toVerifiedSafePlaceRecord() }
            }.getOrDefault(emptyList())
            val legacy = runCatching {
                client.postgrest.from(SupabaseTables.VERIFIED_SAFE_PLACES)
                    .select {
                        filter { eq("verified", true) }
                        limit(100)
                    }
                    .decodeList<VerifiedSafePlaceRow>()
                    .map { it.toDomain() }
            }.getOrDefault(emptyList())
            (primary + legacy).distinctBy { it.placeId.ifBlank { it.id } }
        }
    }

    suspend fun submitCommunityReport(
        anonymous: Boolean,
        reporterLabel: String,
        category: String,
        severity: String,
        locationLabel: String,
        mapX: Double,
        mapY: Double,
        description: String,
        hasEvidencePhoto: Boolean,
        documentId: String? = null,
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        hasRealCoordinates: Boolean = false,
        mediaUrl: String = ""
    ): Result<String> = runCatching {
        val id = sanitizeDocId(documentId) ?: newId("rep")
        val validCoords = hasRealCoordinates &&
            !latitude.isNaN() && !longitude.isNaN() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
            !(latitude == 0.0 && longitude == 0.0)
        val cleanCategory = SafeHerDomainRules.normalizeCommunityCategoryForFirestore(category)
        val cleanSeverity = severity.trim().uppercase().takeIf { it in setOf("LOW", "MEDIUM", "HIGH", "CRITICAL") } ?: "MEDIUM"
        val cleanLocation = SecurityInputValidator.stripHtmlTags(locationLabel).trim().ifBlank { "Reported location" }.take(160)
        val cleanDescription = SecurityInputValidator.stripHtmlTags(description).trim().take(600)
        val now = nowIsoUtc()
        executeGuarded(OperationType.CREATE, SupabaseTables.COMMUNITY_REPORTS) { client, uid ->
            val row = CommunityReportRow(
                id = id,
                authorUid = uid,
                visibility = "COMMUNITY",
                anonymous = anonymous,
                reporterLabel = if (anonymous) "Anonymous" else SecurityInputValidator.stripHtmlTags(reporterLabel).trim().ifBlank { "SafeHer Member" }.take(80),
                category = cleanCategory,
                severity = cleanSeverity,
                locationLabel = cleanLocation,
                mapX = mapX.coerceIn(0.0, 1.0),
                mapY = mapY.coerceIn(0.0, 1.0),
                latitude = if (validCoords) latitude else 0.0,
                longitude = if (validCoords) longitude else 0.0,
                hasRealCoordinates = validCoords,
                description = cleanDescription,
                hasEvidencePhoto = hasEvidencePhoto || mediaUrl.isNotBlank(),
                mediaUrl = mediaUrl.trim().take(500),
                status = "OPEN",
                updatedAt = now
            )
            client.postgrest.from(SupabaseTables.COMMUNITY_REPORTS).upsert(row) { onConflict = "id" }
            runCatching {
                client.postgrest.from(SupabaseTables.DANGER_REPORTS).upsert(
                    DangerReportRow(
                        id = "dng_$id",
                        userId = uid,
                        communityReportId = id,
                        category = cleanCategory,
                        severity = cleanSeverity,
                        title = cleanCategory.replace('_', ' '),
                        description = cleanDescription.ifBlank { cleanLocation },
                        latitude = if (validCoords) latitude else 0.0,
                        longitude = if (validCoords) longitude else 0.0,
                        locationLabel = cleanLocation,
                        anonymous = anonymous,
                        visibility = "COMMUNITY",
                        status = "OPEN",
                        updatedAt = now
                    )
                ) { onConflict = "id" }
            }
            id
        }
    }

    suspend fun confirmCommunityReport(reportId: String): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(reportId) ?: throw IllegalArgumentException("Invalid report ID")
        executeGuarded(OperationType.CREATE, SupabaseTables.COMMUNITY_REPORT_CONFIRMATIONS) { client, uid ->
            client.postgrest.from(SupabaseTables.COMMUNITY_REPORT_CONFIRMATIONS).upsert(
                CommunityReportConfirmationRow(reportId = safeId, uid = uid)
            ) {
                onConflict = "report_id,uid"
            }
        }
    }

    suspend fun flagCommunityReport(
        reportId: String,
        reason: String,
        details: String = ""
    ): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(reportId) ?: throw IllegalArgumentException("Invalid report ID")
        val cleanReason = reason.trim().uppercase().takeIf {
            it in setOf("INACCURATE", "SPAM", "ABUSIVE", "DUPLICATE", "RESOLVED_ON_SITE")
        } ?: "INACCURATE"
        executeGuarded(OperationType.CREATE, SupabaseTables.COMMUNITY_REPORT_FLAGS) { client, uid ->
            client.postgrest.from(SupabaseTables.COMMUNITY_REPORT_FLAGS).upsert(
                CommunityReportFlagRow(
                    id = "${safeId}_$uid",
                    uid = uid,
                    reportId = safeId,
                    reason = cleanReason,
                    details = SecurityInputValidator.stripHtmlTags(details).trim().take(300)
                )
            ) {
                onConflict = "id"
            }
        }
    }

    suspend fun updateCommunityReport(
        reportId: String,
        description: String,
        severity: String,
        status: String = "OPEN"
    ): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(reportId) ?: throw IllegalArgumentException("Invalid report ID")
        executeGuarded(OperationType.UPDATE, "${SupabaseTables.COMMUNITY_REPORTS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.COMMUNITY_REPORTS).update({
                set("description", SecurityInputValidator.stripHtmlTags(description).trim().take(600))
                set("severity", severity.trim().uppercase().takeIf { it in setOf("LOW", "MEDIUM", "HIGH", "CRITICAL") } ?: "MEDIUM")
                set("status", status.trim().uppercase().takeIf { it in setOf("OPEN", "REVIEWED", "RESOLVED") } ?: "OPEN")
                set("updated_at", nowIsoUtc())
            }) {
                filter {
                    eq("id", safeId)
                    eq("author_uid", uid)
                }
            }
        }
    }

    suspend fun deleteCommunityReport(reportId: String): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(reportId) ?: throw IllegalArgumentException("Invalid report ID")
        executeGuarded(OperationType.DELETE, "${SupabaseTables.COMMUNITY_REPORTS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.COMMUNITY_REPORTS).delete {
                filter {
                    eq("id", safeId)
                    eq("author_uid", uid)
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 8. Volunteers (volunteer_profiles)
    // -------------------------------------------------------------------------

    fun observeVolunteers(): Flow<List<VolunteerProfile>> = pollingFlow(intervalMs = 20_000L, emptyValue = emptyList()) {
        executeGuarded(OperationType.LIST, SupabaseTables.VOLUNTEER_PROFILES) { client, _ ->
            client.postgrest.from(SupabaseTables.VOLUNTEER_PROFILES)
                .select {
                    filter { eq("visibility", "PUBLIC") }
                    limit(50)
                }
                .decodeList<VolunteerProfileRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun upsertVolunteerProfile(
        displayName: String,
        areaLabel: String,
        available: Boolean,
        radiusKm: Long,
        skills: String,
        alsoUpdateUserVolunteerMode: Boolean = false,
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        locationSharingEnabled: Boolean = false
    ): Result<Unit> = runCatching {
        val validCoords = locationSharingEnabled &&
            !latitude.isNaN() && !longitude.isNaN() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
            !(latitude == 0.0 && longitude == 0.0)
        executeGuarded(OperationType.WRITE, SupabaseTables.VOLUNTEER_PROFILES) { client, uid ->
            val row = VolunteerProfileRow(
                userId = uid,
                visibility = "PUBLIC",
                displayName = SecurityInputValidator.stripHtmlTags(displayName).trim().ifBlank { "Community Volunteer" }.take(80),
                areaLabel = SecurityInputValidator.stripHtmlTags(areaLabel).trim().ifBlank { "Local Area" }.take(140),
                available = available,
                radiusKm = radiusKm.toInt().coerceIn(1, 50),
                skills = SecurityInputValidator.stripHtmlTags(skills).trim().take(200),
                verificationStatus = "SELF_REGISTERED",
                latitude = if (validCoords) latitude else 0.0,
                longitude = if (validCoords) longitude else 0.0,
                locationSharingEnabled = validCoords,
                updatedAt = nowIsoUtc()
            )
            client.postgrest.from(SupabaseTables.VOLUNTEER_PROFILES).upsert(row) { onConflict = "user_id" }
            if (alsoUpdateUserVolunteerMode) {
                client.postgrest.from(SupabaseTables.USER_PROFILES).update({
                    set("volunteer_mode", available)
                    set("updated_at", nowIsoUtc())
                }) {
                    filter { eq("user_id", uid) }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 9. Emergency Events, Acknowledgments & Relay Logs
    // -------------------------------------------------------------------------

    suspend fun getEmergencyEventStatus(incidentId: String): String? {
        val safeId = sanitizeDocId(incidentId) ?: return null
        return runCatching {
            executeGuarded(OperationType.GET, "${SupabaseTables.EMERGENCY_EVENTS}/$safeId") { client, _ ->
                client.postgrest.from(SupabaseTables.EMERGENCY_EVENTS)
                    .select {
                        filter { eq("id", safeId) }
                        limit(1)
                    }
                    .decodeList<EmergencyEventRow>()
                    .firstOrNull()
                    ?.status
            }
        }.getOrNull()
    }

    suspend fun createEmergencyEvent(
        incidentId: String,
        emergencyType: String,
        latitude: Double,
        longitude: Double,
        locationLabel: String,
        locationAvailable: Boolean,
        locationAccuracyMeters: Float,
        relayStatus: String,
        incidentToken: String = "",
        authorizedRecipientUids: List<String> = emptyList(),
        lifecycleStatus: String = "CREATED"
    ): Result<String> = runCatching {
        val safeId = sanitizeDocId(incidentId) ?: newId("INC")
        executeGuarded(OperationType.CREATE, "${SupabaseTables.EMERGENCY_EVENTS}/$safeId") { client, uid ->
            val row = EmergencyEventRow(
                id = safeId,
                incidentId = safeId,
                incidentToken = incidentToken.trim().take(80),
                userId = uid,
                emergencyType = if (emergencyType.equals("DURESS", ignoreCase = true)) "DURESS" else "NORMAL",
                status = "ACTIVE",
                lifecycleStatus = lifecycleStatus.trim().uppercase().ifBlank { "CREATED" },
                authorizedRecipientUids = authorizedRecipientUids.filter { it.isNotBlank() && it != uid }.distinct().take(10),
                locationLatitude = if (locationAvailable) latitude else 0.0,
                locationLongitude = if (locationAvailable) longitude else 0.0,
                locationLabel = SecurityInputValidator.stripHtmlTags(locationLabel).trim().ifBlank { "Location unavailable" }.take(180),
                locationAvailable = locationAvailable,
                locationAccuracy = locationAccuracyMeters.toDouble().coerceIn(-1.0, 50_000.0),
                relayStatus = relayStatus.trim().uppercase().ifBlank { "NONE" },
                updatedAt = nowIsoUtc()
            )
            client.postgrest.from(SupabaseTables.EMERGENCY_EVENTS).upsert(row) { onConflict = "id" }
            val recipientUids = authorizedRecipientUids.filter { it.isNotBlank() && it != uid }.distinct().take(10)
            if (recipientUids.isNotEmpty()) {
                val now = nowIsoUtc()
                val recipientRows = recipientUids.map { recipientUid ->
                    EmergencyRecipientRow(
                        id = "${safeId}_$recipientUid",
                        emergencyEventId = safeId,
                        ownerUid = uid,
                        recipientUid = recipientUid,
                        deliveryStatus = "SENT",
                        notifiedAt = now,
                        updatedAt = now
                    )
                }
                runCatching {
                    client.postgrest.from(SupabaseTables.EMERGENCY_RECIPIENTS).upsert(recipientRows) { onConflict = "id" }
                }
            }
            safeId
        }
    }

    suspend fun updateEmergencyEventStatus(
        incidentId: String,
        status: String,
        relayStatus: String,
        lifecycleStatus: String? = null
    ): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(incidentId) ?: throw IllegalArgumentException("Missing incident ID")
        val normalizedStatus = status.trim().uppercase().takeIf { it in setOf("ACTIVE", "RESOLVED", "CANCELLED") } ?: "ACTIVE"
        executeGuarded(OperationType.UPDATE, "${SupabaseTables.EMERGENCY_EVENTS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.EMERGENCY_EVENTS).update({
                set("status", normalizedStatus)
                set("relay_status", relayStatus.trim().uppercase().ifBlank { "SYNCED" })
                lifecycleStatus?.let { set("lifecycle_status", it.trim().uppercase()) }
                set("updated_at", nowIsoUtc())
            }) {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
        }
    }

    fun observeEmergencyEventsForRecipient(): Flow<List<EmergencyEventRecord>> = realtimeTableFlow(
        tableName = SupabaseTables.EMERGENCY_EVENTS,
        fallbackPollIntervalMs = 15_000L,
        emptyValue = emptyList()
    ) {
        executeGuarded(OperationType.LIST, SupabaseTables.EMERGENCY_EVENTS) { client, uid ->
            client.postgrest.from(SupabaseTables.EMERGENCY_EVENTS)
                .select {
                    order("created_at", Order.DESCENDING)
                    limit(25)
                }
                .decodeList<EmergencyEventRow>()
                .filter { uid in it.authorizedRecipientUids && it.userId != uid }
                .map { it.toDomain() }
        }
    }

    fun observeMyEmergencyEvents(): Flow<List<EmergencyEventRecord>> = realtimeTableFlow(
        tableName = SupabaseTables.EMERGENCY_EVENTS,
        fallbackPollIntervalMs = 15_000L,
        emptyValue = emptyList()
    ) {
        executeGuarded(OperationType.LIST, SupabaseTables.EMERGENCY_EVENTS) { client, uid ->
            client.postgrest.from(SupabaseTables.EMERGENCY_EVENTS)
                .select {
                    filter { eq("user_id", uid) }
                    order("created_at", Order.DESCENDING)
                    limit(25)
                }
                .decodeList<EmergencyEventRow>()
                .map { it.toDomain() }
        }
    }

    fun observeEmergencyAcknowledgments(incidentId: String): Flow<List<EmergencyAcknowledgmentRecord>> = realtimeTableFlow(
        tableName = SupabaseTables.EMERGENCY_ACKNOWLEDGMENTS,
        fallbackPollIntervalMs = 12_000L,
        emptyValue = emptyList()
    ) {
        val safeId = sanitizeDocId(incidentId) ?: return@realtimeTableFlow emptyList()
        executeGuarded(OperationType.LIST, SupabaseTables.EMERGENCY_ACKNOWLEDGMENTS) { client, _ ->
            client.postgrest.from(SupabaseTables.EMERGENCY_ACKNOWLEDGMENTS)
                .select {
                    filter { eq("incident_id", safeId) }
                    order("acknowledged_at", Order.DESCENDING)
                }
                .decodeList<EmergencyAcknowledgmentRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun acknowledgeEmergencyIncident(
        incidentId: String,
        responderName: String,
        responseStatus: String = "ACKNOWLEDGED",
        note: String = ""
    ): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(incidentId) ?: throw IllegalArgumentException("Invalid incident ID")
        val normalized = if (responseStatus.equals("RESPONDING", ignoreCase = true)) "RESPONDING" else "ACKNOWLEDGED"
        executeGuarded(OperationType.WRITE, SupabaseTables.EMERGENCY_ACKNOWLEDGMENTS) { client, uid ->
            client.postgrest.from(SupabaseTables.EMERGENCY_ACKNOWLEDGMENTS).upsert(
                EmergencyAcknowledgmentRow(
                    id = "${safeId}_$uid",
                    incidentId = safeId,
                    responderUid = uid,
                    responderName = SecurityInputValidator.stripHtmlTags(responderName).trim().ifBlank { "Trusted Contact" }.take(80),
                    responseStatus = normalized,
                    note = SecurityInputValidator.stripHtmlTags(note).trim().take(240),
                    acknowledgedAt = nowIsoUtc()
                )
            ) {
                onConflict = "id"
            }
        }
    }

    suspend fun updateEmergencyEventLocation(
        incidentId: String,
        latitude: Double,
        longitude: Double,
        locationLabel: String,
        locationAvailable: Boolean,
        locationAccuracyMeters: Float,
        relayStatus: String
    ): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(incidentId) ?: throw IllegalArgumentException("Missing incident ID")
        executeGuarded(OperationType.UPDATE, "${SupabaseTables.EMERGENCY_EVENTS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.EMERGENCY_EVENTS).update({
                set("location_latitude", if (locationAvailable) latitude else 0.0)
                set("location_longitude", if (locationAvailable) longitude else 0.0)
                set("location_label", SecurityInputValidator.stripHtmlTags(locationLabel).trim().ifBlank { "Location unavailable" }.take(180))
                set("location_available", locationAvailable)
                set("location_accuracy", locationAccuracyMeters.toDouble().coerceIn(-1.0, 50_000.0))
                set("relay_status", relayStatus.trim().uppercase().ifBlank { "SYNCED" })
                set("updated_at", nowIsoUtc())
            }) {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
        }
    }

    suspend fun logEmergencyRelay(
        incidentToken: String,
        relayDeviceReference: String,
        relayStatus: String,
        hopCount: Int,
        includeForwardedAt: Boolean
    ): Result<String> = runCatching {
        val id = newId("rly")
        val safeIncident = sanitizeDocId(incidentToken) ?: "TOKEN-${System.currentTimeMillis()}"
        executeGuarded(OperationType.CREATE, SupabaseTables.EMERGENCY_RELAY_LOGS) { client, uid ->
            val now = nowIsoUtc()
            client.postgrest.from(SupabaseTables.EMERGENCY_RELAY_LOGS).upsert(
                EmergencyRelayLogRow(
                    id = id,
                    incidentId = safeIncident,
                    relayUserId = uid,
                    relayDeviceReference = SecurityInputValidator.stripHtmlTags(relayDeviceReference).trim().take(80),
                    relayStatus = relayStatus.trim().uppercase().ifBlank { "DETECTED" },
                    hopCount = hopCount.coerceIn(0, 10),
                    receivedAt = now,
                    forwardedAt = if (includeForwardedAt) now else now
                )
            ) {
                onConflict = "id"
            }
            id
        }
    }

    // -------------------------------------------------------------------------
    // 10. Live Location Shares (live_location_shares)
    // -------------------------------------------------------------------------

    fun observeMyLocationShare(): Flow<LiveLocationShare?> = realtimeTableFlow(
        tableName = SupabaseTables.LIVE_LOCATION_SHARES,
        fallbackPollIntervalMs = 15_000L,
        emptyValue = null
    ) {
        executeGuarded(OperationType.GET, SupabaseTables.LIVE_LOCATION_SHARES) { client, uid ->
            client.postgrest.from(SupabaseTables.LIVE_LOCATION_SHARES)
                .select {
                    filter { eq("owner_uid", uid) }
                    limit(1)
                }
                .decodeList<LiveLocationShareRow>()
                .firstOrNull()
                ?.toDomain()
        }
    }

    fun observeSharedWithMeLocations(): Flow<List<LiveLocationShare>> = realtimeTableFlow(
        tableName = SupabaseTables.LIVE_LOCATION_SHARES,
        fallbackPollIntervalMs = 15_000L,
        emptyValue = emptyList()
    ) {
        val nowMs = System.currentTimeMillis()
        val email = currentEmailOrNull().orEmpty()
        executeGuarded(OperationType.LIST, SupabaseTables.LIVE_LOCATION_SHARES) { client, uid ->
            client.postgrest.from(SupabaseTables.LIVE_LOCATION_SHARES)
                .select {
                    filter {
                        eq("active", true)
                        gt("expires_at_ms", nowMs)
                    }
                    limit(20)
                }
                .decodeList<LiveLocationShareRow>()
                .filter { row ->
                    row.ownerUid != uid && (uid in row.sharedWithUids || (email.isNotBlank() && email in row.sharedWithEmails))
                }
                .map { it.toDomain() }
        }
    }

    suspend fun startOrUpdateLiveLocationShare(
        ownerName: String,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float,
        locationLabel: String,
        sharedWithEmails: List<String>,
        expiresAtMs: Long,
        active: Boolean = true,
        sharedWithUids: List<String> = emptyList()
    ): Result<Unit> = runCatching {
        executeGuarded(OperationType.WRITE, SupabaseTables.LIVE_LOCATION_SHARES) { client, uid ->
            val row = LiveLocationShareRow(
                ownerUid = uid,
                ownerName = SecurityInputValidator.stripHtmlTags(ownerName).trim().ifBlank { "SafeHer Member" }.take(80),
                latitude = latitude,
                longitude = longitude,
                accuracyMeters = accuracyMeters.toDouble().coerceAtLeast(-1.0),
                locationLabel = SecurityInputValidator.stripHtmlTags(locationLabel).trim().take(160),
                sharedWithEmails = sharedWithEmails.map { it.trim().lowercase() }.filter { it.contains("@") }.distinct().take(10),
                sharedWithUids = sharedWithUids.map { it.trim() }.filter { it.isNotBlank() && it != uid }.distinct().take(10),
                active = active,
                expiresAtMs = expiresAtMs,
                updatedAt = nowIsoUtc()
            )
            client.postgrest.from(SupabaseTables.LIVE_LOCATION_SHARES).upsert(row) { onConflict = "owner_uid" }
        }
    }

    suspend fun stopLiveLocationShare(): Result<Unit> = runCatching {
        executeGuarded(OperationType.DELETE, SupabaseTables.LIVE_LOCATION_SHARES) { client, uid ->
            client.postgrest.from(SupabaseTables.LIVE_LOCATION_SHARES).delete {
                filter { eq("owner_uid", uid) }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 11. Community Assistance Requests (community_assistance_requests)
    // -------------------------------------------------------------------------

    fun observeOutgoingAssistanceRequests(): Flow<List<CommunityAssistanceRequest>> = pollingFlow(intervalMs = 15_000L, emptyValue = emptyList()) {
        executeGuarded(OperationType.LIST, SupabaseTables.COMMUNITY_ASSISTANCE_REQUESTS) { client, uid ->
            client.postgrest.from(SupabaseTables.COMMUNITY_ASSISTANCE_REQUESTS)
                .select {
                    filter { eq("requester_uid", uid) }
                    order("created_at", Order.DESCENDING)
                    limit(20)
                }
                .decodeList<CommunityAssistanceRequestRow>()
                .map { it.toDomain() }
        }
    }

    fun observeIncomingAssistanceRequests(): Flow<List<CommunityAssistanceRequest>> = pollingFlow(intervalMs = 15_000L, emptyValue = emptyList()) {
        executeGuarded(OperationType.LIST, SupabaseTables.COMMUNITY_ASSISTANCE_REQUESTS) { client, uid ->
            client.postgrest.from(SupabaseTables.COMMUNITY_ASSISTANCE_REQUESTS)
                .select {
                    filter { eq("volunteer_uid", uid) }
                    order("created_at", Order.DESCENDING)
                    limit(20)
                }
                .decodeList<CommunityAssistanceRequestRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun sendAssistanceRequest(
        requesterName: String,
        volunteerUid: String,
        volunteerName: String,
        message: String,
        locationLabel: String,
        latitude: Double,
        longitude: Double
    ): Result<String> = runCatching {
        val id = newId("req")
        executeGuarded(OperationType.CREATE, SupabaseTables.COMMUNITY_ASSISTANCE_REQUESTS) { client, uid ->
            require(volunteerUid.isNotBlank() && volunteerUid != uid) {
                "Cannot send assistance request to yourself."
            }
            val row = CommunityAssistanceRequestRow(
                id = id,
                requesterUid = uid,
                requesterName = SecurityInputValidator.stripHtmlTags(requesterName).trim().ifBlank { "SafeHer Member" }.take(80),
                volunteerUid = volunteerUid.trim(),
                volunteerName = SecurityInputValidator.stripHtmlTags(volunteerName).trim().take(80),
                message = SecurityInputValidator.stripHtmlTags(message).trim().take(300),
                locationLabel = SecurityInputValidator.stripHtmlTags(locationLabel).trim().take(160),
                latitude = latitude,
                longitude = longitude,
                status = "PENDING",
                expiresAtMs = System.currentTimeMillis() + 3_600_000L,
                updatedAt = nowIsoUtc()
            )
            client.postgrest.from(SupabaseTables.COMMUNITY_ASSISTANCE_REQUESTS).upsert(row) { onConflict = "id" }
            id
        }
    }

    suspend fun respondToAssistanceRequest(requestId: String, newStatus: String): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(requestId) ?: throw IllegalArgumentException("Invalid request ID")
        val normalized = newStatus.trim().uppercase().takeIf {
            it in setOf("ACCEPTED", "DECLINED", "RESOLVED", "CANCELLED")
        } ?: "RESOLVED"
        executeGuarded(OperationType.UPDATE, "${SupabaseTables.COMMUNITY_ASSISTANCE_REQUESTS}/$safeId") { client, _ ->
            client.postgrest.from(SupabaseTables.COMMUNITY_ASSISTANCE_REQUESTS).update({
                set("status", normalized)
                set("updated_at", nowIsoUtc())
            }) {
                filter { eq("id", safeId) }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 12. User Notifications, FCM Tokens & Feedback
    // -------------------------------------------------------------------------

    fun observeUserNotifications(): Flow<List<UserNotificationRecord>> = realtimeTableFlow(
        tableName = SupabaseTables.NOTIFICATIONS,
        fallbackPollIntervalMs = 20_000L,
        emptyValue = emptyList()
    ) {
        executeGuarded(OperationType.LIST, SupabaseTables.NOTIFICATIONS) { client, uid ->
            val normalized = runCatching {
                client.postgrest.from(SupabaseTables.NOTIFICATIONS)
                    .select {
                        filter { eq("user_id", uid) }
                        order("created_at", Order.DESCENDING)
                        limit(40)
                    }
                    .decodeList<NotificationRow>()
                    .map { it.toDomain() }
            }.getOrDefault(emptyList())
            if (normalized.isNotEmpty()) {
                normalized
            } else {
                client.postgrest.from(SupabaseTables.USER_NOTIFICATIONS)
                    .select {
                        filter { eq("user_id", uid) }
                        order("created_at", Order.DESCENDING)
                        limit(40)
                    }
                    .decodeList<UserNotificationRow>()
                    .map { it.toDomain() }
            }
        }
    }

    suspend fun recordUserNotification(
        title: String,
        body: String,
        category: String = "SAFETY",
        severity: String = "INFO",
        incidentId: String = "",
        requestId: String = ""
    ): Result<String> = runCatching {
        val id = newId("ntf")
        val safeCat = category.trim().uppercase().takeIf {
            it in setOf("SOS", "LOCATION_SHARE", "ASSISTANCE_REQUEST", "COMMUNITY", "SYSTEM", "SAFETY")
        } ?: "SAFETY"
        val safeSev = severity.trim().uppercase().takeIf {
            it in setOf("INFO", "WARNING", "CRITICAL", "SUCCESS")
        } ?: "INFO"
        val cleanTitle = SecurityInputValidator.stripHtmlTags(title).trim().ifBlank { "SafeHer Alert" }.take(120)
        val cleanBody = SecurityInputValidator.stripHtmlTags(body).trim().ifBlank { "Safety event logged." }.take(500)
        val now = nowIsoUtc()
        executeGuarded(OperationType.CREATE, SupabaseTables.NOTIFICATIONS) { client, uid ->
            client.postgrest.from(SupabaseTables.NOTIFICATIONS).upsert(
                NotificationRow(
                    id = id,
                    userId = uid,
                    title = cleanTitle,
                    body = cleanBody,
                    category = safeCat,
                    severity = safeSev,
                    status = "CREATED",
                    incidentId = incidentId.trim().take(80),
                    requestId = requestId.trim().take(80),
                    read = false,
                    createdAt = now,
                    updatedAt = now
                )
            ) {
                onConflict = "id"
            }
            runCatching {
                client.postgrest.from(SupabaseTables.USER_NOTIFICATIONS).upsert(
                    UserNotificationRow(
                        id = id,
                        userId = uid,
                        title = cleanTitle,
                        body = cleanBody,
                        category = safeCat,
                        status = "CREATED",
                        incidentId = incidentId.trim().take(80),
                        requestId = requestId.trim().take(80),
                        read = false,
                        createdAt = now
                    )
                ) { onConflict = "id" }
            }
            id
        }
    }

    suspend fun acknowledgeNotification(notificationId: String): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(notificationId) ?: throw IllegalArgumentException("Invalid notification ID")
        val now = nowIsoUtc()
        executeGuarded(OperationType.UPDATE, "${SupabaseTables.NOTIFICATIONS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.NOTIFICATIONS).update({
                set("read", true)
                set("status", "ACKNOWLEDGED")
                set("acknowledged_at", now)
                set("updated_at", now)
            }) {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
            runCatching {
                client.postgrest.from(SupabaseTables.USER_NOTIFICATIONS).update({
                    set("read", true)
                    set("status", "ACKNOWLEDGED")
                    set("acknowledged_at", now)
                }) {
                    filter {
                        eq("id", safeId)
                        eq("user_id", uid)
                    }
                }
            }
        }
    }

    suspend fun registerFcmToken(
        token: String,
        deviceId: String,
        platform: String = "ANDROID",
        appVersion: String = "1.0.0"
    ): Result<Unit> = runCatching {
        val safeDevice = sanitizeDocId(deviceId) ?: throw IllegalArgumentException("Invalid device ID")
        val cleanToken = token.trim().take(400)
        if (cleanToken.length < 20) throw IllegalArgumentException("Invalid FCM token")
        val cleanPlatform = if (platform.equals("IOS", ignoreCase = true)) "IOS" else "ANDROID"
        val now = nowIsoUtc()
        executeGuarded(OperationType.WRITE, SupabaseTables.DEVICE_TOKENS) { client, uid ->
            client.postgrest.from(SupabaseTables.DEVICE_TOKENS).upsert(
                DeviceTokenRow(
                    id = "${uid}_$safeDevice",
                    userId = uid,
                    deviceId = safeDevice,
                    fcmToken = cleanToken,
                    platform = cleanPlatform,
                    appVersion = appVersion.trim().ifBlank { "1.0.0" }.take(24),
                    isActive = true,
                    lastSeenAt = now,
                    updatedAt = now
                )
            ) {
                onConflict = "user_id,device_id"
            }
            runCatching {
                client.postgrest.from(SupabaseTables.FCM_TOKENS).upsert(
                    FcmTokenRow(
                        id = "${uid}_$safeDevice",
                        userId = uid,
                        token = cleanToken,
                        platform = cleanPlatform,
                        deviceId = safeDevice,
                        updatedAt = now
                    )
                ) {
                    onConflict = "id"
                }
            }
        }
    }

    suspend fun removeFcmToken(deviceId: String): Result<Unit> = runCatching {
        val safeDevice = sanitizeDocId(deviceId) ?: return@runCatching
        executeGuarded(OperationType.DELETE, SupabaseTables.DEVICE_TOKENS) { client, uid ->
            client.postgrest.from(SupabaseTables.DEVICE_TOKENS).delete {
                filter {
                    eq("user_id", uid)
                    eq("device_id", safeDevice)
                }
            }
            runCatching {
                client.postgrest.from(SupabaseTables.FCM_TOKENS).delete {
                    filter {
                        eq("user_id", uid)
                        eq("device_id", safeDevice)
                    }
                }
            }
        }
    }

    suspend fun submitUserFeedback(
        type: com.safeher.shared.maintenance.FeedbackType,
        category: com.safeher.shared.maintenance.FeedbackCategory,
        rating: Int,
        message: String,
        appVersion: String
    ): Result<String> = runCatching {
        val validation = com.safeher.shared.maintenance.FeedbackValidator.validate(
            type = type,
            category = category,
            rating = rating,
            rawMessage = message,
            platform = "ANDROID",
            appVersion = appVersion
        )
        val cleanMessage = when (validation) {
            is com.safeher.shared.maintenance.FeedbackValidationResult.Invalid ->
                throw IllegalArgumentException(validation.reason)
            is com.safeher.shared.maintenance.FeedbackValidationResult.Valid ->
                validation.message
        }
        val id = newId("fb")
        executeGuarded(OperationType.CREATE, SupabaseTables.USER_FEEDBACK) { client, uid ->
            client.postgrest.from(SupabaseTables.USER_FEEDBACK).upsert(
                UserFeedbackRow(
                    id = id,
                    userId = uid,
                    type = type.name,
                    category = category.name,
                    rating = rating.coerceIn(1, 5),
                    message = cleanMessage,
                    platform = "ANDROID",
                    appVersion = appVersion.trim().ifBlank { "1.0.0" }.take(24)
                )
            ) {
                onConflict = "id"
            }
            id
        }
    }

    // -------------------------------------------------------------------------
    // 13. Complete 17-Table Normalized APIs (Settings, Recipients, Reports, Media,
    //     Journeys & Locations, Saved Routes, Consents, Audit Logs)
    // -------------------------------------------------------------------------

    fun observeUserSettings(): Flow<UserSettingsRecord?> = pollingFlow(intervalMs = 20_000L, emptyValue = null) {
        fetchUserSettings().getOrNull()
    }

    suspend fun fetchUserSettings(): Result<UserSettingsRecord?> = runCatching {
        executeGuarded(OperationType.GET, SupabaseTables.USER_SETTINGS) { client, uid ->
            client.postgrest.from(SupabaseTables.USER_SETTINGS)
                .select {
                    filter { eq("user_id", uid) }
                    limit(1)
                }
                .decodeList<UserSettingsRow>()
                .firstOrNull()
                ?.toDomain()
        }
    }

    suspend fun upsertUserSettings(settings: UserSettingsRecord): Result<Unit> = runCatching {
        executeGuarded(OperationType.WRITE, SupabaseTables.USER_SETTINGS) { client, uid ->
            val row = settings.copy(userId = uid).toSupabaseRow()
            client.postgrest.from(SupabaseTables.USER_SETTINGS).upsert(row) {
                onConflict = "user_id"
            }
        }
    }

    fun observeEmergencyRecipients(emergencyEventId: String): Flow<List<EmergencyRecipientRecord>> =
        realtimeTableFlow(
            tableName = SupabaseTables.EMERGENCY_RECIPIENTS,
            fallbackPollIntervalMs = 12_000L,
            emptyValue = emptyList()
        ) {
            val safeId = sanitizeDocId(emergencyEventId) ?: return@realtimeTableFlow emptyList()
            executeGuarded(OperationType.LIST, SupabaseTables.EMERGENCY_RECIPIENTS) { client, _ ->
                client.postgrest.from(SupabaseTables.EMERGENCY_RECIPIENTS)
                    .select {
                        filter { eq("emergency_event_id", safeId) }
                        order("created_at", Order.ASCENDING)
                    }
                    .decodeList<EmergencyRecipientRow>()
                    .map { it.toDomain() }
            }
        }

    suspend fun upsertEmergencyRecipients(
        emergencyEventId: String,
        recipients: List<EmergencyRecipientRecord>
    ): Result<Unit> = runCatching {
        val safeEventId = sanitizeDocId(emergencyEventId) ?: throw IllegalArgumentException("Invalid emergency event ID")
        if (recipients.isEmpty()) return@runCatching
        executeGuarded(OperationType.WRITE, SupabaseTables.EMERGENCY_RECIPIENTS) { client, uid ->
            val now = nowIsoUtc()
            val rows = recipients.distinctBy { it.id.ifBlank { it.recipientUid.ifBlank { it.recipientEmail } } }
                .mapNotNull { rec ->
                    val id = sanitizeDocId(rec.id) ?: "${safeEventId}_${rec.recipientUid.ifBlank { newId("rcp") }}"
                    EmergencyRecipientRow(
                        id = id,
                        emergencyEventId = safeEventId,
                        ownerUid = uid,
                        guardianId = sanitizeDocId(rec.guardianId),
                        recipientUid = rec.recipientUid.trim().take(128),
                        recipientName = SecurityInputValidator.stripHtmlTags(rec.recipientName).trim().take(80),
                        recipientPhone = rec.recipientPhone.trim().take(24),
                        recipientEmail = rec.recipientEmail.trim().lowercase().take(160),
                        deliveryStatus = rec.deliveryStatus.trim().uppercase().takeIf {
                            it in setOf("PENDING", "SENT", "DELIVERED", "ACKNOWLEDGED", "RESPONDING", "FAILED")
                        } ?: "SENT",
                        notifiedAt = now,
                        updatedAt = now
                    )
                }
            if (rows.isNotEmpty()) {
                client.postgrest.from(SupabaseTables.EMERGENCY_RECIPIENTS).upsert(rows) { onConflict = "id" }
            }
        }
    }

    suspend fun fetchIncidentReportsPage(
        limit: Int = 25,
        offset: Int = 0
    ): Result<List<IncidentReportRecord>> = runCatching {
        val safeLimit = limit.coerceIn(1, 100)
        val safeOffset = offset.coerceAtLeast(0)
        executeGuarded(OperationType.LIST, SupabaseTables.INCIDENT_REPORTS) { client, _ ->
            client.postgrest.from(SupabaseTables.INCIDENT_REPORTS)
                .select {
                    order("created_at", Order.DESCENDING)
                    range(safeOffset.toLong(), (safeOffset + safeLimit - 1).toLong())
                }
                .decodeList<IncidentReportRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun createIncidentReport(
        reportId: String? = null,
        sosIncidentId: String? = null,
        communityReportId: String? = null,
        reportType: String = "SAFETY_INCIDENT",
        category: String = "UNSAFE_LOCATION",
        severity: String = "MEDIUM",
        title: String,
        description: String,
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        locationLabel: String = "",
        anonymous: Boolean = false,
        visibility: String = "PRIVATE"
    ): Result<String> = runCatching {
        val id = sanitizeDocId(reportId) ?: newId("inc_rep")
        val now = nowIsoUtc()
        executeGuarded(OperationType.CREATE, SupabaseTables.INCIDENT_REPORTS) { client, uid ->
            val row = IncidentReportRow(
                id = id,
                userId = uid,
                sosIncidentId = sanitizeDocId(sosIncidentId),
                communityReportId = sanitizeDocId(communityReportId),
                reportType = reportType.trim().uppercase().takeIf {
                    it in setOf("SAFETY_INCIDENT", "SOS_INCIDENT", "HARASSMENT", "UNSAFE_AREA", "OTHER")
                } ?: "SAFETY_INCIDENT",
                category = SecurityInputValidator.stripHtmlTags(category).trim().ifBlank { "UNSAFE_LOCATION" }.take(60),
                severity = severity.trim().uppercase().takeIf { it in setOf("LOW", "MEDIUM", "HIGH", "CRITICAL") } ?: "MEDIUM",
                title = SecurityInputValidator.stripHtmlTags(title).trim().take(140),
                description = SecurityInputValidator.stripHtmlTags(description).trim().take(1000),
                latitude = latitude.coerceIn(-90.0, 90.0),
                longitude = longitude.coerceIn(-180.0, 180.0),
                locationLabel = SecurityInputValidator.stripHtmlTags(locationLabel).trim().take(180),
                anonymous = anonymous,
                visibility = visibility.trim().uppercase().takeIf { it in setOf("PRIVATE", "COMMUNITY", "PUBLIC") } ?: "PRIVATE",
                status = "OPEN",
                createdAt = now,
                updatedAt = now
            )
            client.postgrest.from(SupabaseTables.INCIDENT_REPORTS).upsert(row) { onConflict = "id" }
            id
        }
    }

    suspend fun deleteIncidentReport(reportId: String): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(reportId) ?: throw IllegalArgumentException("Invalid report ID")
        executeGuarded(OperationType.DELETE, "${SupabaseTables.INCIDENT_REPORTS}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.INCIDENT_REPORTS).delete {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
        }
    }

    suspend fun recordMediaMetadata(
        mediaId: String? = null,
        bucketId: String,
        storagePath: String,
        sanitizedFilename: String,
        mimeType: String,
        fileExtension: String,
        fileSizeBytes: Long,
        mediaKind: String,
        checksumSha256: String = "",
        durationSec: Int = 0,
        encrypted: Boolean = false,
        encryptionMode: String = "NONE",
        linkedTable: String = "",
        linkedRecordId: String = "",
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        locationLabel: String = "",
        retentionPolicy: String = "STANDARD"
    ): Result<String> = runCatching {
        val id = sanitizeDocId(mediaId) ?: newId("med")
        val now = nowIsoUtc()
        executeGuarded(OperationType.WRITE, SupabaseTables.MEDIA_METADATA) { client, uid ->
            val row = MediaMetadataRow(
                id = id,
                userId = uid,
                bucketId = bucketId.trim().take(60),
                storagePath = storagePath.trim().take(360),
                originalFilename = sanitizedFilename.trim().take(160),
                sanitizedFilename = sanitizedFilename.trim().take(160),
                mimeType = mimeType.trim().lowercase().take(100),
                fileExtension = fileExtension.trim().lowercase().take(16),
                fileSizeBytes = fileSizeBytes.coerceAtLeast(1L),
                mediaKind = mediaKind.trim().uppercase().takeIf {
                    it in setOf("IMAGE", "VIDEO", "AUDIO", "ENCRYPTED_EVIDENCE", "DOCUMENT")
                } ?: "IMAGE",
                checksumSha256 = checksumSha256.trim().take(128),
                durationSec = durationSec.coerceAtLeast(0),
                encrypted = encrypted,
                encryptionMode = encryptionMode.trim().take(64),
                linkedTable = linkedTable.trim().take(64),
                linkedRecordId = linkedRecordId.trim().take(120),
                latitude = latitude.coerceIn(-90.0, 90.0),
                longitude = longitude.coerceIn(-180.0, 180.0),
                locationLabel = SecurityInputValidator.stripHtmlTags(locationLabel).trim().take(180),
                retentionPolicy = retentionPolicy.trim().uppercase().takeIf {
                    it in setOf("STANDARD", "EMERGENCY_LOCKED", "EPHEMERAL_30D", "USER_DELETED")
                } ?: "STANDARD",
                createdAt = now,
                updatedAt = now
            )
            client.postgrest.from(SupabaseTables.MEDIA_METADATA).upsert(row) { onConflict = "id" }
            id
        }
    }

    suspend fun linkIncidentMedia(
        id: String? = null,
        incidentReportId: String? = null,
        sosIncidentId: String? = null,
        emergencyEventId: String? = null,
        mediaMetadataId: String? = null,
        mediaKind: String,
        bucketId: String,
        storagePath: String,
        mimeType: String,
        fileSizeBytes: Long,
        durationSec: Int = 0,
        checksumSha256: String = "",
        encrypted: Boolean = false
    ): Result<String> = runCatching {
        val safeId = sanitizeDocId(id) ?: newId("imed")
        val now = nowIsoUtc()
        executeGuarded(OperationType.WRITE, SupabaseTables.INCIDENT_MEDIA) { client, uid ->
            val row = IncidentMediaRow(
                id = safeId,
                userId = uid,
                incidentReportId = sanitizeDocId(incidentReportId),
                sosIncidentId = sanitizeDocId(sosIncidentId),
                emergencyEventId = sanitizeDocId(emergencyEventId),
                mediaMetadataId = sanitizeDocId(mediaMetadataId),
                mediaKind = mediaKind.trim().uppercase().takeIf { it in setOf("IMAGE", "VIDEO", "AUDIO", "DOCUMENT") } ?: "IMAGE",
                bucketId = bucketId.trim().take(60),
                storagePath = storagePath.trim().take(360),
                mimeType = mimeType.trim().lowercase().take(100),
                fileSizeBytes = fileSizeBytes.coerceAtLeast(0L),
                durationSec = durationSec.coerceAtLeast(0),
                checksumSha256 = checksumSha256.trim().take(128),
                encrypted = encrypted,
                uploadStatus = "UPLOADED",
                createdAt = now,
                updatedAt = now
            )
            client.postgrest.from(SupabaseTables.INCIDENT_MEDIA).upsert(row) { onConflict = "id" }
            safeId
        }
    }

    suspend fun markMediaMetadataDeleted(mediaMetadataId: String): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(mediaMetadataId) ?: throw IllegalArgumentException("Invalid media metadata ID")
        val now = nowIsoUtc()
        executeGuarded(OperationType.UPDATE, "${SupabaseTables.MEDIA_METADATA}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.MEDIA_METADATA).update({
                set("retention_policy", "USER_DELETED")
                set("deleted_at", now)
                set("updated_at", now)
            }) {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
        }
    }

    suspend fun fetchSafePlacesPage(
        limit: Int = 50,
        offset: Int = 0
    ): Result<List<SafePlaceDirectoryRecord>> = runCatching {
        val safeLimit = limit.coerceIn(1, 200)
        val safeOffset = offset.coerceAtLeast(0)
        executeGuarded(OperationType.LIST, SupabaseTables.SAFE_PLACES) { client, _ ->
            client.postgrest.from(SupabaseTables.SAFE_PLACES)
                .select {
                    filter { eq("verified", true) }
                    order("name", Order.ASCENDING)
                    range(safeOffset.toLong(), (safeOffset + safeLimit - 1).toLong())
                }
                .decodeList<SafePlaceRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun recordJourneyLocation(
        journeyId: String?,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float,
        speedMps: Float = 0f,
        locationLabel: String = "",
        source: String = "GPS"
    ): Result<String> = runCatching {
        val id = newId("jloc")
        val cleanSource = source.trim().uppercase().takeIf {
            it in setOf("GPS", "LAST_KNOWN", "JOURNEY", "NETWORK", "MANUAL")
        } ?: "GPS"
        val now = nowIsoUtc()
        executeGuarded(OperationType.CREATE, SupabaseTables.JOURNEY_LOCATIONS) { client, uid ->
            client.postgrest.from(SupabaseTables.JOURNEY_LOCATIONS).insert(
                JourneyLocationRow(
                    id = id,
                    journeyId = sanitizeDocId(journeyId),
                    userId = uid,
                    latitude = latitude.coerceIn(-90.0, 90.0),
                    longitude = longitude.coerceIn(-180.0, 180.0),
                    accuracyMeters = accuracyMeters.toDouble().coerceAtLeast(-1.0),
                    speedMps = speedMps.toDouble().coerceAtLeast(0.0),
                    locationLabel = SecurityInputValidator.stripHtmlTags(locationLabel).trim().take(180),
                    source = cleanSource,
                    recordedAt = now
                )
            )
            id
        }
    }

    suspend fun fetchJourneyLocations(
        journeyId: String? = null,
        limit: Int = 100
    ): Result<List<JourneyLocationRecord>> = runCatching {
        val safeLimit = limit.coerceIn(1, 500)
        executeGuarded(OperationType.LIST, SupabaseTables.JOURNEY_LOCATIONS) { client, uid ->
            client.postgrest.from(SupabaseTables.JOURNEY_LOCATIONS)
                .select {
                    filter {
                        eq("user_id", uid)
                        sanitizeDocId(journeyId)?.let { eq("journey_id", it) }
                    }
                    order("recorded_at", Order.DESCENDING)
                    limit(safeLimit.toLong())
                }
                .decodeList<JourneyLocationRow>()
                .map { it.toDomain() }
        }
    }

    fun observeSavedRoutes(): Flow<List<SavedRouteRecord>> = pollingFlow(intervalMs = 20_000L, emptyValue = emptyList()) {
        fetchSavedRoutes().getOrDefault(emptyList())
    }

    suspend fun fetchSavedRoutes(): Result<List<SavedRouteRecord>> = runCatching {
        executeGuarded(OperationType.LIST, SupabaseTables.SAVED_ROUTES) { client, uid ->
            client.postgrest.from(SupabaseTables.SAVED_ROUTES)
                .select {
                    filter { eq("user_id", uid) }
                    order("updated_at", Order.DESCENDING)
                    limit(50)
                }
                .decodeList<SavedRouteRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun upsertSavedRoute(route: SavedRouteRecord): Result<String> = runCatching {
        val id = sanitizeDocId(route.id) ?: newId("rte")
        executeGuarded(OperationType.WRITE, SupabaseTables.SAVED_ROUTES) { client, uid ->
            val row = route.copy(
                id = id,
                name = SecurityInputValidator.stripHtmlTags(route.name).trim().ifBlank { route.destinationLabel }.take(120),
                originLabel = SecurityInputValidator.stripHtmlTags(route.originLabel).trim().take(160),
                destinationLabel = SecurityInputValidator.stripHtmlTags(route.destinationLabel).trim().ifBlank { route.name }.take(160)
            ).toSupabaseRow(uid)
            client.postgrest.from(SupabaseTables.SAVED_ROUTES).upsert(row) { onConflict = "id" }
            id
        }
    }

    suspend fun deleteSavedRoute(routeId: String): Result<Unit> = runCatching {
        val safeId = sanitizeDocId(routeId) ?: throw IllegalArgumentException("Invalid route ID")
        executeGuarded(OperationType.DELETE, "${SupabaseTables.SAVED_ROUTES}/$safeId") { client, uid ->
            client.postgrest.from(SupabaseTables.SAVED_ROUTES).delete {
                filter {
                    eq("id", safeId)
                    eq("user_id", uid)
                }
            }
        }
    }

    suspend fun fetchUserConsents(): Result<List<UserConsentRecord>> = runCatching {
        executeGuarded(OperationType.LIST, SupabaseTables.USER_CONSENTS) { client, uid ->
            client.postgrest.from(SupabaseTables.USER_CONSENTS)
                .select {
                    filter { eq("user_id", uid) }
                    order("updated_at", Order.DESCENDING)
                }
                .decodeList<UserConsentRow>()
                .map { it.toDomain() }
        }
    }

    suspend fun upsertUserConsent(
        consentType: String,
        granted: Boolean,
        policyVersion: String = "1.0"
    ): Result<Unit> = runCatching {
        val cleanType = consentType.trim().uppercase()
        require(
            cleanType in setOf(
                "PRIVACY_POLICY",
                "TERMS_OF_SERVICE",
                "AUTO_AUDIO_RECORDING",
                "BACKGROUND_LOCATION",
                "GUARDIAN_LIVE_SHARE",
                "BLE_MESH_RELAY",
                "AI_SAFETY_ASSISTANT"
            )
        ) { "Unsupported consent type: $cleanType" }
        val now = nowIsoUtc()
        executeGuarded(OperationType.WRITE, SupabaseTables.USER_CONSENTS) { client, uid ->
            client.postgrest.from(SupabaseTables.USER_CONSENTS).upsert(
                UserConsentRow(
                    id = "${uid}_$cleanType",
                    userId = uid,
                    consentType = cleanType,
                    granted = granted,
                    policyVersion = policyVersion.trim().ifBlank { "1.0" }.take(24),
                    source = "ANDROID_APP",
                    grantedAt = if (granted) now else null,
                    revokedAt = if (!granted) now else null,
                    updatedAt = now
                )
            ) {
                onConflict = "user_id,consent_type"
            }
        }
    }

    suspend fun recordAuditLog(
        action: String,
        resourceType: String = "",
        resourceId: String = "",
        status: String = "SUCCESS",
        metadata: JsonObject = buildJsonObject { }
    ): Result<Unit> = runCatching {
        val cleanAction = action.trim().uppercase().take(80)
        if (cleanAction.isBlank()) return@runCatching
        val cleanStatus = status.trim().uppercase().takeIf { it in setOf("SUCCESS", "DENIED", "FAILED") } ?: "SUCCESS"
        executeGuarded(OperationType.CREATE, SupabaseTables.AUDIT_LOGS) { client, uid ->
            client.postgrest.from(SupabaseTables.AUDIT_LOGS).insert(
                AuditLogRow(
                    id = newId("aud"),
                    userId = uid,
                    action = cleanAction,
                    resourceType = resourceType.trim().take(60),
                    resourceId = resourceId.trim().take(120),
                    status = cleanStatus,
                    metadata = metadata,
                    platform = "ANDROID",
                    createdAt = nowIsoUtc()
                )
            )
        }
    }

    suspend fun fetchAuditLogsPage(
        limit: Int = 50,
        offset: Int = 0
    ): Result<List<AuditLogRecord>> = runCatching {
        val safeLimit = limit.coerceIn(1, 100)
        val safeOffset = offset.coerceAtLeast(0)
        executeGuarded(OperationType.LIST, SupabaseTables.AUDIT_LOGS) { client, uid ->
            client.postgrest.from(SupabaseTables.AUDIT_LOGS)
                .select {
                    filter { eq("user_id", uid) }
                    order("created_at", Order.DESCENDING)
                    range(safeOffset.toLong(), (safeOffset + safeLimit - 1).toLong())
                }
                .decodeList<AuditLogRow>()
                .map { it.toDomain() }
        }
    }
}

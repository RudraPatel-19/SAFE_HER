package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.core.AiQuotaExceededException
import com.example.core.DependencyCircuitBreaker
import com.example.core.SafeHerDomainRules
import com.example.core.SafeHerSecurityLogger
import com.example.core.SecurityInputValidator
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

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
    val incidentId: String?
)

class SafeHerCloudRepository private constructor(
    private val dbProvider: () -> FirebaseFirestore,
    val circuitBreaker: DependencyCircuitBreaker
) {

    constructor(
        db: FirebaseFirestore,
        circuitBreaker: DependencyCircuitBreaker = DependencyCircuitBreaker(
            dependencyName = "CloudFirestore",
            failureThreshold = 4,
            slowCallDurationMs = 6_000L,
            callTimeoutMs = 10_000L,
            openCooldownMs = 20_000L,
            maxConcurrentCalls = 4,
            halfOpenMaxProbes = 1
        )
    ) : this(
        dbProvider = { db },
        circuitBreaker = circuitBreaker
    )

    constructor(context: Context) : this(
        dbProvider = {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        },
        circuitBreaker = DependencyCircuitBreaker(
            dependencyName = "CloudFirestore",
            failureThreshold = 4,
            slowCallDurationMs = 6_000L,
            callTimeoutMs = 10_000L,
            openCooldownMs = 20_000L,
            maxConcurrentCalls = 4,
            halfOpenMaxProbes = 1
        )
    )

    private val db: FirebaseFirestore by lazy { dbProvider() }
    private val auth by lazy { Firebase.auth }
    val circuitHealth = circuitBreaker.health

    companion object {
        // Safely below Firestore's hard limit of 500 writes per WriteBatch
        const val FIRESTORE_BATCH_CHUNK_SIZE = 450
        const val MAX_DAILY_AI_REQUESTS_PER_USER = 30L
        const val AI_BURST_COOLDOWN_MS = 5_000L
    }

    private fun currentUtcDayKey(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date())
    }

    /**
     * Atomically enforces the server-validated per-user daily AI usage cap (30/day) and 5-second
     * burst cooldown via Firestore rules on `/users/{uid}/usage/{YYYY-MM-DD}`.
     */
    suspend fun consumeDailyAiQuota(): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val dayKey = currentUtcDayKey()
        val usageRef = db.collection("users").document(uid).collection("usage").document(dayKey)
        return try {
            executeGuarded {
                db.runTransaction { tx ->
                    val snap = tx.get(usageRef)
                    val nowMs = System.currentTimeMillis()
                    if (!snap.exists()) {
                        tx.set(
                            usageRef,
                            mapOf(
                                "dayKey" to dayKey,
                                "aiRequestsCount" to 1L,
                                "lastRequestAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        val currentCount = snap.getLong("aiRequestsCount") ?: 0L
                        if (currentCount >= MAX_DAILY_AI_REQUESTS_PER_USER) {
                            throw AiQuotaExceededException(
                                "You have reached your daily limit of $MAX_DAILY_AI_REQUESTS_PER_USER AI safety checks. Offline safety heuristics remain available."
                            )
                        }
                        val lastTs = snap.getTimestamp("lastRequestAt")
                        if (lastTs != null && (nowMs - lastTs.toDate().time) < AI_BURST_COOLDOWN_MS) {
                            throw AiQuotaExceededException(
                                "Please wait a few seconds before running another AI safety check."
                            )
                        }
                        tx.update(
                            usageRef,
                            mapOf(
                                "aiRequestsCount" to (currentCount + 1L),
                                "lastRequestAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    null
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiQuotaExceededException) {
            SafeHerSecurityLogger.logEvent(
                category = "AI_QUOTA",
                message = "Per-user AI request quota enforced",
                severity = "WARN"
            )
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, usageRef.path)
            if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Result.failure(
                    AiQuotaExceededException(
                        "AI safety request limit or cooldown reached. Please wait briefly and try again."
                    )
                )
            } else {
                Result.failure(e)
            }
        }
    }

    private suspend fun <T> executeGuarded(block: suspend () -> T): T {
        return circuitBreaker.execute(
            operation = block,
            countsAsFailure = { err ->
                // Do not trip circuit on validation/permission client errors; only transient/network/timeout failures
                if (err is IllegalArgumentException || err is IllegalStateException) {
                    false
                } else if (err is FirebaseFirestoreException) {
                    err.code != FirebaseFirestoreException.Code.PERMISSION_DENIED &&
                        err.code != FirebaseFirestoreException.Code.INVALID_ARGUMENT &&
                        err.code != FirebaseFirestoreException.Code.NOT_FOUND
                } else {
                    true
                }
            }
        )
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Authentication required before accessing cloud safety data.")
        }
        return uid
    }

    private fun safeFirestoreDocId(rawId: String?): String? {
        if (rawId.isNullOrBlank()) return null
        val cleaned = rawId.trim()
            .filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            .take(128)
        return cleaned.ifBlank { null }
    }

    private fun rejectMarkupOrUnsafeStrings(fields: Map<String, Any>, context: String) {
        fields.forEach { (key, value) ->
            if (value is String) {
                if (SecurityInputValidator.containsHtmlOrScript(value)) {
                    SecurityInputValidator.recordRejectedSubmission(context, key, "html_or_script_blocked_repo")
                    throw IllegalArgumentException("Invalid characters detected in submitted fields.")
                }
                if (key == "photoUri" && value.isNotBlank()) {
                    val res = SecurityInputValidator.validatePhotoUri(value, context)
                    if (res is com.example.core.ValidationResult.Invalid) {
                        throw IllegalArgumentException("Invalid profile photo address.")
                    }
                }
            }
        }
    }

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        op: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- 1. USER PROFILE ---
    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun ensureUserProfile(
        fullName: String,
        email: String,
        phone: String = "",
        photoUri: String = "",
        authProvider: String = "password",
        emailVerified: Boolean = true
    ): Result<Unit> {
        val currentUser = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = currentUser.uid
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = executeGuarded { docRef.get().await() }
            val firebaseProviderIds = currentUser.providerData
                .mapNotNull { it.providerId }
                .filter { it != "firebase" }
            val resolvedProviderType = com.safeher.shared.authentication.AuthProviderType.fromProviderId(
                authProvider.ifBlank { firebaseProviderIds.firstOrNull() ?: "password" }
            )
            if (!snap.exists()) {
                val merged = com.safeher.shared.authentication.UnifiedAuthRules.mergeProfileNonDestructively(
                    existing = null,
                    uid = uid,
                    incomingDisplayName = fullName,
                    incomingEmail = email,
                    incomingPhotoUrl = photoUri,
                    incomingPhoneNumber = phone,
                    provider = resolvedProviderType,
                    emailVerified = emailVerified || currentUser.isEmailVerified
                )
                val providersList = (merged.linkedProviders + firebaseProviderIds).distinct().take(5)
                val effectiveProvider = if (providersList.size > 1) "multi" else merged.authProvider.firebaseProviderId
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to merged.displayName,
                    "email" to merged.email,
                    "phone" to merged.phoneNumber,
                    "dob" to "",
                    "address" to "",
                    "bloodGroup" to "",
                    "medicalNotes" to "",
                    "photoUri" to merged.photoUrl,
                    "language" to "en",
                    "twoFactorEnabled" to false,
                    "volunteerMode" to false,
                    "shakeSosEnabled" to true,
                    "silentSosDefault" to false,
                    "autoAudioRecord" to true,
                    "trustedDevicesCount" to 1L,
                    "authProvider" to effectiveProvider,
                    "linkedProviders" to providersList,
                    "profileCompleted" to merged.profileCompleted,
                    "accountStatus" to merged.accountStatus.wireValue,
                    "isPrivateRelayEmail" to merged.isPrivateRelayEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                rejectMarkupOrUnsafeStrings(payload, "ensure_user_profile")
                executeGuarded { docRef.set(payload).await() }
            } else {
                val existingProviders = (snap.get("linkedProviders") as? List<*>)
                    ?.mapNotNull { it as? String }
                    .orEmpty()
                val existingProfile = com.safeher.shared.authentication.UnifiedUserProfile(
                    uid = uid,
                    displayName = snap.getString("fullName").orEmpty(),
                    email = snap.getString("email").orEmpty(),
                    photoUrl = snap.getString("photoUri").orEmpty(),
                    phoneNumber = snap.getString("phone").orEmpty(),
                    authProvider = com.safeher.shared.authentication.AuthProviderType.fromProviderId(
                        snap.getString("authProvider")
                    ),
                    linkedProviders = existingProviders,
                    profileCompleted = snap.getBoolean("profileCompleted") ?: false,
                    accountStatus = com.safeher.shared.authentication.AccountStatus.fromWire(
                        snap.getString("accountStatus")
                    ),
                    isPrivateRelayEmail = snap.getBoolean("isPrivateRelayEmail") ?: false
                )
                val merged = com.safeher.shared.authentication.UnifiedAuthRules.mergeProfileNonDestructively(
                    existing = existingProfile,
                    uid = uid,
                    incomingDisplayName = fullName,
                    incomingEmail = email,
                    incomingPhotoUrl = photoUri,
                    incomingPhoneNumber = phone,
                    provider = resolvedProviderType,
                    emailVerified = emailVerified || currentUser.isEmailVerified
                )
                val providersList = (merged.linkedProviders + firebaseProviderIds).distinct().take(5)
                val effectiveProvider = if (providersList.size > 1) "multi" else merged.authProvider.firebaseProviderId
                val backfill = mutableMapOf<String, Any>()
                if (merged.displayName != existingProfile.displayName) {
                    backfill["fullName"] = merged.displayName
                }
                if (merged.email != existingProfile.email && merged.email.isNotBlank()) {
                    backfill["email"] = merged.email
                }
                if (merged.phoneNumber != existingProfile.phoneNumber && merged.phoneNumber.isNotBlank()) {
                    backfill["phone"] = merged.phoneNumber
                }
                if (merged.photoUrl != existingProfile.photoUrl && merged.photoUrl.isNotBlank()) {
                    backfill["photoUri"] = merged.photoUrl
                }
                if (snap.getString("authProvider") != effectiveProvider) {
                    backfill["authProvider"] = effectiveProvider
                }
                if (existingProviders != providersList) {
                    backfill["linkedProviders"] = providersList
                }
                if (snap.getBoolean("profileCompleted") != merged.profileCompleted) {
                    backfill["profileCompleted"] = merged.profileCompleted
                }
                if (snap.getString("accountStatus") != merged.accountStatus.wireValue) {
                    backfill["accountStatus"] = merged.accountStatus.wireValue
                }
                if (snap.getBoolean("isPrivateRelayEmail") != merged.isPrivateRelayEmail) {
                    backfill["isPrivateRelayEmail"] = merged.isPrivateRelayEmail
                }
                if (backfill.isNotEmpty()) {
                    backfill["updatedAt"] = FieldValue.serverTimestamp()
                    rejectMarkupOrUnsafeStrings(backfill, "ensure_user_profile_backfill")
                    executeGuarded { docRef.update(backfill).await() }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(fields: Map<String, Any>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val sanitized = fields.toMutableMap().apply {
                remove("userId")
                remove("createdAt")
                remove("id")
            }
            rejectMarkupOrUnsafeStrings(sanitized, "update_user_profile")
            sanitized["updatedAt"] = FieldValue.serverTimestamp()
            executeGuarded {
                db.collection("users").document(uid).update(sanitized).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Deletes all user-owned subcollection documents (`guardians`, `incidents`, `journeys`, `evidence`),
     * top-level user-owned collections (`emergency_events`, `emergency_relay_logs`, `community_reports`),
     * volunteer profile, and root user document using chunked Firestore WriteBatch commits (450 ops/batch).
     */
    suspend fun deleteAccountData(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val userDoc = db.collection("users").document(uid)
            val refsToDelete = mutableListOf<DocumentReference>()

            // Note: `usage` quota ledger is intentionally excluded because firestore.rules forbids client deletion to prevent AI quota resets.
            listOf("guardians", "incidents", "journeys", "evidence", "notifications", "fcm_tokens", "feedback").forEach { sub ->
                val docs = executeGuarded { userDoc.collection(sub).get().await() }
                docs.documents.forEach { refsToDelete.add(it.reference) }
            }

            // Delete owner-scoped top-level emergency events, relay logs, community reports, and outgoing assistance requests
            val topLevelOwnerQueries = listOf(
                db.collection("emergency_events").whereEqualTo("userId", uid),
                db.collection("emergency_relay_logs").whereEqualTo("relayUserId", uid),
                db.collection("community_reports").whereEqualTo("authorUid", uid),
                db.collection("assistance_requests").whereEqualTo("requesterUid", uid)
            )
            topLevelOwnerQueries.forEach { query ->
                val snap = executeGuarded { query.get().await() }
                snap.documents.forEach { refsToDelete.add(it.reference) }
            }

            val locationShareRef = db.collection("location_shares").document(uid)
            if (executeGuarded { locationShareRef.get().await().exists() }) {
                refsToDelete.add(locationShareRef)
            }

            val volunteerRef = db.collection("volunteers").document(uid)
            if (executeGuarded { volunteerRef.get().await().exists() }) {
                refsToDelete.add(volunteerRef)
            }
            refsToDelete.add(userDoc)

            refsToDelete.chunked(FIRESTORE_BATCH_CHUNK_SIZE).forEach { chunk ->
                executeGuarded {
                    val batch = db.batch()
                    chunk.forEach { ref -> batch.delete(ref) }
                    batch.commit().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 2. TRUSTED GUARDIANS ---
    fun observeGuardians(): Flow<List<TrustedGuardian>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/guardians"
        emitAll(
            db.collection("users").document(uid).collection("guardians")
                .orderBy("priority", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TrustedGuardian::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addGuardian(
        name: String,
        phone: String,
        relation: String,
        priority: Long,
        liveShareEnabled: Boolean = true,
        email: String = ""
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/guardians"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            val cleanPhone = phone.trim().take(24)
            val cleanRelation = relation.trim().ifBlank { "Family" }.take(40)
            val cleanEmail = email.trim().lowercase().take(120)
            require(cleanName.isNotEmpty() && cleanPhone.length >= 3) { "Guardian name and valid phone are required." }
            val docRef = db.collection("users").document(uid).collection("guardians").document()
            path = docRef.path
            val payload = mutableMapOf<String, Any>(
                "name" to cleanName,
                "phone" to cleanPhone,
                "relation" to cleanRelation,
                "priority" to priority.coerceIn(1L, 10L),
                "verified" to false,
                "liveShareEnabled" to liveShareEnabled,
                "inviteStatus" to "INVITED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanEmail.contains("@")) {
                payload["email"] = cleanEmail
            }
            rejectMarkupOrUnsafeStrings(payload, "add_guardian")
            executeGuarded { docRef.set(payload).await() }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Atomically creates/updates multiple guardians in chunked Firestore WriteBatch commits
     * instead of firing one network request per guardian card.
     */
    suspend fun saveGuardiansBatch(ops: List<GuardianBatchOp>): Result<List<String>> {
        if (ops.isEmpty()) return Result.success(emptyList())
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/guardians"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("guardians")
            path = col.path
            val committedIds = mutableListOf<String>()

            ops.chunked(FIRESTORE_BATCH_CHUNK_SIZE).forEach { chunk ->
                executeGuarded {
                    val batch = db.batch()
                    chunk.forEach { op ->
                        val cleanName = op.name.trim().take(80)
                        val cleanPhone = op.phone.trim().take(24)
                        val cleanRelation = op.relation.trim().ifBlank { "Family" }.take(40)
                        val cleanEmail = op.email.trim().lowercase().take(120)
                        require(cleanName.isNotEmpty() && cleanPhone.length >= 3) {
                            "Guardian name and valid phone are required."
                        }
                        rejectMarkupOrUnsafeStrings(
                            mapOf(
                                "name" to cleanName,
                                "phone" to cleanPhone,
                                "relation" to cleanRelation,
                                "email" to cleanEmail
                            ),
                            "save_guardians_batch"
                        )
                        if (op.existingId.isNullOrBlank()) {
                            val docRef = col.document()
                            committedIds.add(docRef.id)
                            val payload = mutableMapOf<String, Any>(
                                "name" to cleanName,
                                "phone" to cleanPhone,
                                "relation" to cleanRelation,
                                "priority" to op.priority.coerceIn(1L, 10L),
                                "verified" to false,
                                "liveShareEnabled" to op.liveShareEnabled,
                                "inviteStatus" to "INVITED",
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (cleanEmail.contains("@")) {
                                payload["email"] = cleanEmail
                            }
                            batch.set(docRef, payload)
                        } else {
                            val docRef = col.document(op.existingId)
                            committedIds.add(op.existingId)
                            val updates = mutableMapOf<String, Any>(
                                "name" to cleanName,
                                "phone" to cleanPhone,
                                "relation" to cleanRelation,
                                "priority" to op.priority.coerceIn(1L, 10L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (cleanEmail.isEmpty() || cleanEmail.contains("@")) {
                                updates["email"] = cleanEmail
                            }
                            batch.update(docRef, updates)
                        }
                    }
                    batch.commit().await()
                }
            }
            Result.success(committedIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGuardian(guardianId: String, updates: Map<String, Any>): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/guardians/$guardianId"
        return try {
            val uid = requireUserId()
            require(guardianId.isNotBlank())
            val docRef = db.collection("users").document(uid).collection("guardians").document(guardianId)
            path = docRef.path
            val sanitized = updates.toMutableMap().apply {
                remove("createdAt")
                remove("id")
                put("updatedAt", FieldValue.serverTimestamp())
            }
            rejectMarkupOrUnsafeStrings(sanitized, "update_guardian")
            executeGuarded { docRef.update(sanitized).await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteGuardian(guardianId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/guardians/$guardianId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("guardians").document(guardianId)
            path = docRef.path
            executeGuarded { docRef.delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 3. SOS INCIDENTS ---
    fun observeIncidents(): Flow<List<SosIncident>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/incidents"
        emitAll(
            db.collection("users").document(uid).collection("incidents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SosIncident::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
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
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/incidents"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("incidents")
            val deterministicId = safeFirestoreDocId(documentId)
            val docRef = if (deterministicId != null) col.document(deterministicId) else col.document()
            path = docRef.path
            if (deterministicId != null) {
                val alreadyExists = executeGuarded { docRef.get().await().exists() }
                if (alreadyExists) {
                    return Result.success(docRef.id)
                }
            }
            val safeTrigger = SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore(triggerType)
            val safeDelivery = SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore(deliveryStatus)
            val payload = mutableMapOf<String, Any?>(
                "triggerType" to safeTrigger,
                "status" to "ACTIVE",
                "silentMode" to silentMode,
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "locationLabel" to locationLabel.trim().ifBlank { "Unknown Location" }.take(160),
                "deliveryStatus" to safeDelivery,
                "meshHops" to meshHops.coerceIn(0L, 50L),
                "aiSummary" to aiSummary?.take(1500),
                "notes" to notes?.take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            val cleanPayload = payload.mapValues { it.value!! }
            rejectMarkupOrUnsafeStrings(cleanPayload, "create_incident")
            executeGuarded { docRef.set(cleanPayload).await() }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Batches offline-queued SOS incidents into chunked Firestore WriteBatch commits (450 ops/chunk)
     * using deterministic packetId document IDs with existence checks so retries never create duplicates.
     * Returns the list of [OfflineIncidentBatchItem.packetId]s successfully synced.
     */
    suspend fun batchCreateIncidents(items: List<OfflineIncidentBatchItem>): Result<List<String>> {
        if (items.isEmpty()) return Result.success(emptyList())
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/incidents"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("incidents")
            path = col.path
            val syncedPacketIds = mutableListOf<String>()
            val dedupedItems = items.distinctBy { it.packetId }

            dedupedItems.chunked(FIRESTORE_BATCH_CHUNK_SIZE).forEach { chunk ->
                val toWrite = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                for (item in chunk) {
                    val docId = safeFirestoreDocId(item.packetId)
                    val docRef = if (docId != null) col.document(docId) else col.document()
                    if (docId != null) {
                        val alreadyExists = executeGuarded { docRef.get().await().exists() }
                        if (alreadyExists) {
                            continue
                        }
                    }
                    val safeTrigger = SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore(item.triggerType)
                    val safeDelivery = SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore(item.deliveryStatus)
                    val payload = mutableMapOf<String, Any?>(
                        "triggerType" to safeTrigger,
                        "status" to "ACTIVE",
                        "silentMode" to item.silentMode,
                        "latitude" to item.latitude.coerceIn(-90.0, 90.0),
                        "longitude" to item.longitude.coerceIn(-180.0, 180.0),
                        "locationLabel" to item.locationLabel.trim().ifBlank { "Unknown Location" }.take(160),
                        "deliveryStatus" to safeDelivery,
                        "meshHops" to item.meshHops.coerceIn(0L, 50L),
                        "notes" to item.notes?.take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }.mapValues { it.value!! }
                    rejectMarkupOrUnsafeStrings(payload, "batch_create_incidents")
                    toWrite.add(docRef to payload)
                }
                if (toWrite.isNotEmpty()) {
                    executeGuarded {
                        val batch = db.batch()
                        toWrite.forEach { (docRef, payload) -> batch.set(docRef, payload) }
                        batch.commit().await()
                    }
                }
                syncedPacketIds.addAll(chunk.map { it.packetId })
            }
            Result.success(syncedPacketIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateActiveIncident(
        incidentId: String,
        deliveryStatus: String? = null,
        meshHops: Long? = null,
        aiSummary: String? = null,
        audioEvidenceId: String? = null,
        notes: String? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/incidents/$incidentId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("incidents").document(incidentId)
            path = docRef.path
            val updates = mutableMapOf<String, Any?>(
                "deliveryStatus" to deliveryStatus,
                "meshHops" to meshHops?.coerceIn(0L, 50L),
                "aiSummary" to aiSummary?.take(1500),
                "audioEvidenceId" to audioEvidenceId?.take(128),
                "notes" to notes?.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun closeIncident(
        incidentId: String,
        terminalStatus: String,
        notes: String? = null,
        aiSummary: String? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/incidents/$incidentId"
        return try {
            val uid = requireUserId()
            require(terminalStatus == "RESOLVED" || terminalStatus == "CANCELLED")
            val docRef = db.collection("users").document(uid).collection("incidents").document(incidentId)
            path = docRef.path
            val updates = mutableMapOf<String, Any?>(
                "status" to terminalStatus,
                "notes" to notes?.take(500),
                "aiSummary" to aiSummary?.take(1500),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 4. SAFE JOURNEYS ---
    fun observeJourneys(): Flow<List<SafeJourneyRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/journeys"
        emitAll(
            db.collection("users").document(uid).collection("journeys")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        SafeJourneyRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun startJourney(
        originLabel: String,
        destinationLabel: String,
        routeType: String,
        etaMinutes: Long,
        checkInMinutes: Long,
        sharedWithGuardians: Boolean,
        autoSosEnabled: Boolean
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/journeys"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("journeys").document()
            path = docRef.path
            val payload = mapOf(
                "originLabel" to originLabel.trim().ifBlank { "Current Location" }.take(120),
                "destinationLabel" to destinationLabel.trim().ifBlank { "Destination" }.take(120),
                "routeType" to routeType,
                "etaMinutes" to etaMinutes.coerceIn(1L, 600L),
                "checkInMinutes" to checkInMinutes.coerceIn(1L, 120L),
                "status" to "ACTIVE",
                "sharedWithGuardians" to sharedWithGuardians,
                "autoSosEnabled" to autoSosEnabled,
                "missedCheckIns" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            rejectMarkupOrUnsafeStrings(payload, "start_journey")
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateJourney(
        journeyId: String,
        status: String,
        missedCheckIns: Long? = null,
        etaMinutes: Long? = null
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/journeys/$journeyId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("journeys").document(journeyId)
            path = docRef.path
            val updates = mutableMapOf<String, Any?>(
                "status" to status,
                "missedCheckIns" to missedCheckIns?.coerceIn(0L, 50L),
                "etaMinutes" to etaMinutes?.coerceIn(1L, 600L),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 5. EVIDENCE METADATA BACKUP ---
    fun observeEvidenceCloud(): Flow<List<EvidenceMetadata>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/evidence"
        emitAll(
            db.collection("users").document(uid).collection("evidence")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        EvidenceMetadata::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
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
        documentId: String? = null
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/evidence"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("evidence")
            val deterministicId = safeFirestoreDocId(documentId)
            val docRef = if (deterministicId != null) col.document(deterministicId) else col.document()
            path = docRef.path
            if (deterministicId != null) {
                val alreadyExists = executeGuarded { docRef.get().await().exists() }
                if (alreadyExists) {
                    return Result.success(docRef.id)
                }
            }
            val payload = mutableMapOf<String, Any?>(
                "mediaType" to mediaType,
                "title" to title.trim().ifBlank { "Captured Evidence" }.take(120),
                "encrypted" to true,
                "checksum" to checksum.take(128),
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "locationLabel" to locationLabel.trim().ifBlank { "Recorded Location" }.take(160),
                "localFileName" to localFileName.take(160),
                "durationSec" to durationSec.coerceIn(0L, 86400L),
                "incidentId" to incidentId?.take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            executeGuarded { docRef.set(payload).await() }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 6. COMMUNITY SAFETY REPORTS (Query-Enforced Visibility) ---
    fun observeCommunityReports(): Flow<List<CommunityReport>> = flow {
        val uid = requireUserId()
        val path = "community_reports"
        emitAll(
            db.collection("community_reports")
                .whereEqualTo("visibility", "COMMUNITY")
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CommunityReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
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
    ): Result<String> {
        var path = "community_reports"
        return try {
            val uid = requireUserId()
            val cleanDesc = description.trim().take(600)
            require(cleanDesc.length >= 3 && !SecurityInputValidator.containsHtmlOrScript(cleanDesc)) {
                "Please provide a valid plain-text description."
            }
            val cleanLoc = locationLabel.trim().ifBlank { "Marked Map Spot" }.take(140)
            require(!SecurityInputValidator.containsHtmlOrScript(cleanLoc)) {
                "Invalid characters in location label."
            }
            val safeCategory = SafeHerDomainRules.normalizeCommunityCategoryForFirestore(category)
            val safeSeverity = SafeHerDomainRules.normalizeSeverity(severity)
            val col = db.collection("community_reports")
            val deterministicId = safeFirestoreDocId(documentId)
            val docRef = if (deterministicId != null) col.document(deterministicId) else col.document()
            path = docRef.path
            if (deterministicId != null) {
                val alreadyExists = executeGuarded { docRef.get().await().exists() }
                if (alreadyExists) {
                    return Result.success(docRef.id)
                }
            }
            val validCoords = hasRealCoordinates &&
                !latitude.isNaN() && !longitude.isNaN() &&
                latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
                !(latitude == 0.0 && longitude == 0.0)
            val safeMediaUrl = mediaUrl.trim().take(500)
            val payload = mutableMapOf<String, Any>(
                "authorUid" to uid,
                "visibility" to "COMMUNITY",
                "anonymous" to anonymous,
                "reporterLabel" to if (anonymous) "Anonymous Member" else SecurityInputValidator.stripHtmlTags(reporterLabel).ifBlank { "SafeHer Member" }.take(60),
                "category" to safeCategory,
                "severity" to safeSeverity,
                "locationLabel" to cleanLoc,
                "mapX" to mapX.coerceIn(0.0, 1.0),
                "mapY" to mapY.coerceIn(0.0, 1.0),
                "latitude" to if (validCoords) latitude else 0.0,
                "longitude" to if (validCoords) longitude else 0.0,
                "hasRealCoordinates" to validCoords,
                "description" to cleanDesc,
                "hasEvidencePhoto" to (hasEvidencePhoto || safeMediaUrl.isNotBlank()),
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeMediaUrl.startsWith("https://")) {
                payload["mediaUrl"] = safeMediaUrl
            }
            executeGuarded { docRef.set(payload).await() }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun confirmCommunityReport(reportId: String): Result<Unit> {
        val safeId = safeFirestoreDocId(reportId)
            ?: return Result.failure(IllegalArgumentException("Invalid report ID"))
        var path = "community_reports/$safeId/confirmations"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("community_reports")
                .document(safeId)
                .collection("confirmations")
                .document(uid)
            path = docRef.path
            executeGuarded {
                docRef.set(
                    mapOf(
                        "uid" to uid,
                        "reportId" to safeId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun flagCommunityReport(
        reportId: String,
        reason: String,
        details: String = ""
    ): Result<Unit> {
        val safeId = safeFirestoreDocId(reportId)
            ?: return Result.failure(IllegalArgumentException("Invalid report ID"))
        var path = "community_reports/$safeId/flags"
        return try {
            val uid = requireUserId()
            val normalizedReason = when (reason.trim().uppercase()) {
                "INACCURATE", "SPAM", "ABUSIVE", "DUPLICATE", "RESOLVED_ON_SITE" -> reason.trim().uppercase()
                else -> "INACCURATE"
            }
            val cleanDetails = details.trim().take(300)
            require(!SecurityInputValidator.containsHtmlOrScript(cleanDetails)) {
                "Invalid characters in flag details."
            }
            val docRef = db.collection("community_reports")
                .document(safeId)
                .collection("flags")
                .document(uid)
            path = docRef.path
            executeGuarded {
                docRef.set(
                    mapOf(
                        "flaggerUid" to uid,
                        "reportId" to safeId,
                        "reason" to normalizedReason,
                        "details" to cleanDetails,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCommunityReport(
        reportId: String,
        description: String,
        severity: String,
        status: String = "OPEN"
    ): Result<Unit> {
        val safeId = safeFirestoreDocId(reportId) ?: return Result.failure(IllegalArgumentException("Invalid report ID"))
        val path = "community_reports/$safeId"
        return try {
            requireUserId()
            val cleanDesc = description.trim().take(600)
            require(cleanDesc.length >= 3 && !SecurityInputValidator.containsHtmlOrScript(cleanDesc)) {
                "Please provide a valid plain-text description."
            }
            val safeSeverity = SafeHerDomainRules.normalizeSeverity(severity)
            val safeStatus = when (status.uppercase()) {
                "OPEN", "REVIEWED", "RESOLVED" -> status.uppercase()
                else -> "OPEN"
            }
            executeGuarded {
                db.collection("community_reports").document(safeId).update(
                    mapOf(
                        "description" to cleanDesc,
                        "severity" to safeSeverity,
                        "status" to safeStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCommunityReport(reportId: String): Result<Unit> {
        val safeId = safeFirestoreDocId(reportId) ?: return Result.failure(IllegalArgumentException("Invalid report ID"))
        val path = "community_reports/$safeId"
        return try {
            requireUserId()
            executeGuarded { db.collection("community_reports").document(safeId).delete().await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Batches offline-queued evidence metadata uploads into chunked Firestore WriteBatch commits
     * using deterministic evidenceId document IDs with existence checks so retries never duplicate.
     * Returns the list of [OfflineEvidenceBatchItem.evidenceId]s successfully synced.
     */
    suspend fun batchSyncEvidenceMetadata(items: List<OfflineEvidenceBatchItem>): Result<List<String>> {
        if (items.isEmpty()) return Result.success(emptyList())
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/evidence"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("evidence")
            path = col.path
            val syncedIds = mutableListOf<String>()
            val dedupedItems = items.distinctBy { it.evidenceId }

            dedupedItems.chunked(FIRESTORE_BATCH_CHUNK_SIZE).forEach { chunk ->
                val toWrite = mutableListOf<Pair<DocumentReference, Map<String, Any>>>()
                for (ev in chunk) {
                    val docId = safeFirestoreDocId(ev.evidenceId)
                    val docRef = if (docId != null) col.document(docId) else col.document()
                    if (docId != null) {
                        val alreadyExists = executeGuarded { docRef.get().await().exists() }
                        if (alreadyExists) {
                            continue
                        }
                    }
                    val payload = mutableMapOf<String, Any?>(
                        "mediaType" to ev.mediaType,
                        "title" to ev.title.trim().ifBlank { "Encrypted Evidence" }.take(120),
                        "encrypted" to true,
                        "checksum" to ev.checksum.take(128),
                        "latitude" to ev.latitude.coerceIn(-90.0, 90.0),
                        "longitude" to ev.longitude.coerceIn(-180.0, 180.0),
                        "locationLabel" to ev.locationLabel.trim().ifBlank { "Captured Location" }.take(160),
                        "localFileName" to ev.localFileName.take(160),
                        "durationSec" to ev.durationSec.coerceIn(0L, 86400L),
                        "incidentId" to ev.incidentId?.take(128),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }.mapValues { it.value!! }
                    toWrite.add(docRef to payload)
                }
                if (toWrite.isNotEmpty()) {
                    executeGuarded {
                        val batch = db.batch()
                        toWrite.forEach { (docRef, payload) -> batch.set(docRef, payload) }
                        batch.commit().await()
                    }
                }
                syncedIds.addAll(chunk.map { it.evidenceId })
            }
            Result.success(syncedIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 7. COMMUNITY VOLUNTEERS (Query-Enforced Visibility) ---
    fun observeVolunteers(): Flow<List<VolunteerProfile>> = flow {
        val uid = requireUserId()
        val path = "volunteers"
        emitAll(
            db.collection("volunteers")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(40)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VolunteerProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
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
    ): Result<Unit> {
        var path = "volunteers/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("volunteers").document(uid)
            val userRef = db.collection("users").document(uid)
            path = docRef.path
            val exists = executeGuarded { docRef.get().await().exists() }
            val cleanName = displayName.trim().ifBlank { "SafeHer Helper" }.take(80)
            val cleanArea = areaLabel.trim().ifBlank { "Local Community" }.take(120)
            val cleanSkills = skills.trim().ifBlank { "First Response & Safe Escort" }.take(160)
            val validCoords = locationSharingEnabled &&
                !latitude.isNaN() && !longitude.isNaN() &&
                latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
                !(latitude == 0.0 && longitude == 0.0)
            rejectMarkupOrUnsafeStrings(
                mapOf("displayName" to cleanName, "areaLabel" to cleanArea, "skills" to cleanSkills),
                "upsert_volunteer"
            )
            executeGuarded {
                val batch = db.batch()
                if (exists) {
                    batch.update(
                        docRef,
                        mapOf(
                            "displayName" to cleanName,
                            "areaLabel" to cleanArea,
                            "available" to available,
                            "radiusKm" to radiusKm.coerceIn(1L, 25L),
                            "skills" to cleanSkills,
                            "latitude" to if (validCoords) latitude else 0.0,
                            "longitude" to if (validCoords) longitude else 0.0,
                            "locationSharingEnabled" to validCoords,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "visibility" to "PUBLIC",
                            "displayName" to cleanName,
                            "areaLabel" to cleanArea,
                            "available" to available,
                            "radiusKm" to radiusKm.coerceIn(1L, 25L),
                            "skills" to cleanSkills,
                            "verificationStatus" to "SELF_REGISTERED",
                            "latitude" to if (validCoords) latitude else 0.0,
                            "longitude" to if (validCoords) longitude else 0.0,
                            "locationSharingEnabled" to validCoords,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                if (alsoUpdateUserVolunteerMode) {
                    batch.update(
                        userRef,
                        mapOf(
                            "volunteerMode" to available,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 8. EMERGENCY EVENTS (Normal & Duress SOS Sync — Never Stores PINs) ---
    suspend fun getEmergencyEventStatus(incidentId: String): String? {
        val safeIncidentId = safeFirestoreDocId(incidentId) ?: return null
        return try {
            requireUserId()
            val snap = executeGuarded {
                db.collection("emergency_events").document(safeIncidentId).get().await()
            }
            if (snap.exists()) snap.getString("status") else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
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
    ): Result<String> {
        val safeIncidentId = incidentId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            .ifBlank { "INC-${System.currentTimeMillis()}" }
            .take(128)
        var path = "emergency_events/$safeIncidentId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("emergency_events").document(safeIncidentId)
            path = docRef.path
            val safeLabel = locationLabel.trim().ifBlank { "Location unavailable" }.take(160)
            rejectMarkupOrUnsafeStrings(mapOf("locationLabel" to safeLabel), "create_emergency_event")

            val normalizedType = if (emergencyType.equals("DURESS", ignoreCase = true)) "DURESS" else "NORMAL"
            val normalizedRelay = when (relayStatus.uppercase()) {
                "NONE", "QUEUED_OFFLINE", "ADVERTISING_BLE", "RELAYED", "SYNCED" -> relayStatus.uppercase()
                else -> "SYNCED"
            }
            val normalizedLifecycle = when (lifecycleStatus.uppercase()) {
                "CREATED", "PROCESSING", "NOTIFICATION_SENT", "ACKNOWLEDGED", "RESPONDING", "RESOLVED", "CANCELLED", "FAILED" ->
                    lifecycleStatus.uppercase()
                else -> "CREATED"
            }
            val safeLat = if (latitude.isNaN() || latitude.isInfinite()) 0.0 else latitude.coerceIn(-90.0, 90.0)
            val safeLng = if (longitude.isNaN() || longitude.isInfinite()) 0.0 else longitude.coerceIn(-180.0, 180.0)
            val safeAccuracy = if (locationAccuracyMeters.isNaN() || locationAccuracyMeters.isInfinite()) {
                -1.0
            } else {
                locationAccuracyMeters.toDouble().coerceIn(-1.0, 50000.0)
            }
            val safeToken = incidentToken.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(64)
            val cleanRecipientUids = authorizedRecipientUids
                .map { it.trim() }
                .filter { it.isNotBlank() && it != uid && it.length <= 128 }
                .distinct()
                .take(10)

            val payload = mutableMapOf<String, Any>(
                "incidentId" to safeIncidentId,
                "userId" to uid,
                "emergencyType" to normalizedType,
                "status" to "ACTIVE",
                "lifecycleStatus" to normalizedLifecycle,
                "authorizedRecipientUids" to cleanRecipientUids,
                "location" to mapOf(
                    "latitude" to safeLat,
                    "longitude" to safeLng,
                    "label" to safeLabel,
                    "available" to locationAvailable
                ),
                "locationAccuracy" to safeAccuracy,
                "relayStatus" to normalizedRelay,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeToken.isNotBlank()) {
                payload["incidentToken"] = safeToken
            }
            executeGuarded { docRef.set(payload).await() }
            Result.success(safeIncidentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEmergencyEventStatus(
        incidentId: String,
        status: String,
        relayStatus: String,
        lifecycleStatus: String? = null
    ): Result<Unit> {
        val safeIncidentId = incidentId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(128)
        if (safeIncidentId.isBlank()) return Result.failure(IllegalArgumentException("Missing incident ID"))
        val path = "emergency_events/$safeIncidentId"
        return try {
            requireUserId()
            val normalizedStatus = when (status.uppercase()) {
                "ACTIVE", "RESOLVED", "CANCELLED" -> status.uppercase()
                else -> "RESOLVED"
            }
            val normalizedRelay = when (relayStatus.uppercase()) {
                "NONE", "QUEUED_OFFLINE", "ADVERTISING_BLE", "RELAYED", "SYNCED" -> relayStatus.uppercase()
                else -> "SYNCED"
            }
            val resolvedLifecycle = lifecycleStatus?.uppercase()?.takeIf {
                it in setOf("CREATED", "PROCESSING", "NOTIFICATION_SENT", "ACKNOWLEDGED", "RESPONDING", "RESOLVED", "CANCELLED", "FAILED")
            } ?: when (normalizedStatus) {
                "RESOLVED" -> "RESOLVED"
                "CANCELLED" -> "CANCELLED"
                else -> "PROCESSING"
            }
            executeGuarded {
                db.collection("emergency_events").document(safeIncidentId).update(
                    mapOf(
                        "status" to normalizedStatus,
                        "lifecycleStatus" to resolvedLifecycle,
                        "relayStatus" to normalizedRelay,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeEmergencyEventsForRecipient(): Flow<List<EmergencyEventRecord>> = flow {
        val uid = requireUserId()
        val path = "emergency_events"
        emitAll(
            db.collection("emergency_events")
                .whereEqualTo("status", "ACTIVE")
                .whereArrayContains("authorizedRecipientUids", uid)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        EmergencyEventRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.userId != uid }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeEmergencyAcknowledgments(incidentId: String): Flow<List<EmergencyAcknowledgmentRecord>> = flow {
        val uid = requireUserId()
        val safeId = safeFirestoreDocId(incidentId) ?: run {
            emit(emptyList())
            return@flow
        }
        val path = "emergency_events/$safeId/acknowledgments"
        emitAll(
            db.collection("emergency_events")
                .document(safeId)
                .collection("acknowledgments")
                .orderBy("acknowledgedAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        EmergencyAcknowledgmentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun acknowledgeEmergencyIncident(
        incidentId: String,
        responderName: String,
        responseStatus: String = "ACKNOWLEDGED",
        note: String = ""
    ): Result<Unit> {
        val safeId = safeFirestoreDocId(incidentId)
            ?: return Result.failure(IllegalArgumentException("Invalid incident ID"))
        var path = "emergency_events/$safeId/acknowledgments"
        return try {
            val uid = requireUserId()
            val cleanName = responderName.trim().ifBlank { "Trusted Contact" }.take(80)
            val cleanNote = note.trim().take(240)
            rejectMarkupOrUnsafeStrings(
                mapOf("responderName" to cleanName, "note" to cleanNote),
                "acknowledge_emergency"
            )
            val normalizedStatus = if (responseStatus.equals("RESPONDING", ignoreCase = true)) {
                "RESPONDING"
            } else {
                "ACKNOWLEDGED"
            }
            val docRef = db.collection("emergency_events")
                .document(safeId)
                .collection("acknowledgments")
                .document(uid)
            path = docRef.path
            executeGuarded {
                docRef.set(
                    mapOf(
                        "incidentId" to safeId,
                        "responderUid" to uid,
                        "responderName" to cleanName,
                        "responseStatus" to normalizedStatus,
                        "note" to cleanNote,
                        "acknowledgedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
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
    ): Result<Unit> {
        val safeIncidentId = incidentId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(128)
        if (safeIncidentId.isBlank()) return Result.failure(IllegalArgumentException("Missing incident ID"))
        val path = "emergency_events/$safeIncidentId"
        return try {
            requireUserId()
            val safeLabel = locationLabel.trim().ifBlank { "Location unavailable" }.take(160)
            rejectMarkupOrUnsafeStrings(mapOf("locationLabel" to safeLabel), "update_emergency_event_loc")
            val safeLat = if (latitude.isNaN() || latitude.isInfinite()) 0.0 else latitude.coerceIn(-90.0, 90.0)
            val safeLng = if (longitude.isNaN() || longitude.isInfinite()) 0.0 else longitude.coerceIn(-180.0, 180.0)
            val safeAccuracy = if (locationAccuracyMeters.isNaN() || locationAccuracyMeters.isInfinite()) {
                -1.0
            } else {
                locationAccuracyMeters.toDouble().coerceIn(-1.0, 50000.0)
            }
            val normalizedRelay = when (relayStatus.uppercase()) {
                "NONE", "QUEUED_OFFLINE", "ADVERTISING_BLE", "RELAYED", "SYNCED" -> relayStatus.uppercase()
                else -> "SYNCED"
            }
            executeGuarded {
                db.collection("emergency_events").document(safeIncidentId).update(
                    mapOf(
                        "location" to mapOf(
                            "latitude" to safeLat,
                            "longitude" to safeLng,
                            "label" to safeLabel,
                            "available" to locationAvailable
                        ),
                        "locationAccuracy" to safeAccuracy,
                        "relayStatus" to normalizedRelay,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 9. EMERGENCY RELAY LOGS (Authenticated BLE Relay Participation Audit) ---
    suspend fun logEmergencyRelay(
        incidentToken: String,
        relayDeviceReference: String,
        relayStatus: String,
        hopCount: Int,
        includeForwardedAt: Boolean
    ): Result<String> {
        val safeIncident = incidentToken.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            .ifBlank { "TOKEN-${System.currentTimeMillis()}" }
            .take(64)
        var path = "emergency_relay_logs"
        return try {
            val uid = requireUserId()
            val docId = "${safeIncident}_${uid.take(12)}"
            val docRef = db.collection("emergency_relay_logs").document(docId)
            path = docRef.path

            val safeDeviceRef = relayDeviceReference.trim().ifBlank { "BLE-NODE" }.take(64)
            rejectMarkupOrUnsafeStrings(mapOf("relayDeviceReference" to safeDeviceRef), "log_emergency_relay")

            val normalizedStatus = when (relayStatus.uppercase()) {
                "DETECTED", "ACCEPTED", "FORWARDED", "SYNCED_CLOUD" -> relayStatus.uppercase()
                else -> "DETECTED"
            }

            val payload = mutableMapOf<String, Any>(
                "incidentId" to safeIncident,
                "relayUserId" to uid,
                "relayDeviceReference" to safeDeviceRef,
                "receivedAt" to FieldValue.serverTimestamp(),
                "relayStatus" to normalizedStatus,
                "hopCount" to hopCount.coerceIn(0, 10).toLong()
            )
            if (includeForwardedAt) {
                payload["forwardedAt"] = FieldValue.serverTimestamp()
            }
            executeGuarded { docRef.set(payload).await() }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 10. REAL-TIME LOCATION SHARING (Authorized Contacts Only) ---
    fun observeMyEmergencyEvents(): Flow<List<EmergencyEventRecord>> = flow {
        val uid = requireUserId()
        val path = "emergency_events"
        emitAll(
            db.collection("emergency_events")
                .whereEqualTo("userId", uid)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        EmergencyEventRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMyLocationShare(): Flow<LiveLocationShare?> = flow {
        val uid = requireUserId()
        val path = "location_shares/$uid"
        emitAll(
            db.collection("location_shares")
                .document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(LiveLocationShare::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observeSharedWithMeLocations(): Flow<List<LiveLocationShare>> = flow {
        val uid = requireUserId()
        val myEmail = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
        val emailVerified = auth.currentUser?.isEmailVerified == true
        val path = "location_shares"
        val nowMs = System.currentTimeMillis()
        if (myEmail.isNotBlank() && emailVerified) {
            val uidFlow = db.collection("location_shares")
                .whereEqualTo("active", true)
                .whereArrayContains("sharedWithUids", uid)
                .whereGreaterThan("expiresAtMs", nowMs)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveLocationShare::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { emit(emptyList()) }

            val emailFlow = db.collection("location_shares")
                .whereEqualTo("active", true)
                .whereArrayContains("sharedWithEmails", myEmail)
                .whereGreaterThan("expiresAtMs", nowMs)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(LiveLocationShare::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { emit(emptyList()) }

            emitAll(
                kotlinx.coroutines.flow.combine(uidFlow, emailFlow) { byUid, byEmail ->
                    val currentNow = System.currentTimeMillis()
                    (byUid + byEmail)
                        .distinctBy { it.ownerUid }
                        .filter { it.ownerUid != uid && it.expiresAtMs > currentNow }
                }.logFirestoreErrors(uid, OperationType.LIST, path)
            )
        } else {
            emitAll(
                db.collection("location_shares")
                    .whereEqualTo("active", true)
                    .whereArrayContains("sharedWithUids", uid)
                    .whereGreaterThan("expiresAtMs", nowMs)
                    .limit(20)
                    .snapshots()
                    .map { snap ->
                        val currentNow = System.currentTimeMillis()
                        snap.toObjects(
                            LiveLocationShare::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).filter { it.ownerUid != uid && it.expiresAtMs > currentNow }
                    }
                    .logFirestoreErrors(uid, OperationType.LIST, path)
            )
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
    ): Result<Unit> {
        var path = "location_shares"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("location_shares").document(uid)
            path = docRef.path
            val cleanName = ownerName.trim().ifBlank { "SafeHer Member" }.take(80)
            val cleanLabel = locationLabel.trim().ifBlank { "Live GPS Location" }.take(160)
            val cleanEmails = sharedWithEmails
                .map { it.trim().lowercase() }
                .filter { it.isNotBlank() && it.contains("@") && it.length <= 120 }
                .distinct()
                .take(10)
            val cleanUids = sharedWithUids
                .map { it.trim() }
                .filter { it.isNotBlank() && it != uid && it.length <= 128 }
                .distinct()
                .take(10)
            rejectMarkupOrUnsafeStrings(mapOf("ownerName" to cleanName, "locationLabel" to cleanLabel), "live_share")
            val safeLat = if (latitude.isNaN() || latitude.isInfinite()) 0.0 else latitude.coerceIn(-90.0, 90.0)
            val safeLng = if (longitude.isNaN() || longitude.isInfinite()) 0.0 else longitude.coerceIn(-180.0, 180.0)
            val safeAcc = if (accuracyMeters.isNaN() || accuracyMeters.isInfinite()) -1.0 else accuracyMeters.toDouble().coerceIn(-1.0, 50000.0)
            val safeExpiresAt = expiresAtMs.coerceAtLeast(System.currentTimeMillis() + 60_000L)
            val exists = executeGuarded { docRef.get().await().exists() }
            if (exists) {
                executeGuarded {
                    docRef.update(
                        mapOf(
                            "ownerName" to cleanName,
                            "latitude" to safeLat,
                            "longitude" to safeLng,
                            "accuracyMeters" to safeAcc,
                            "locationLabel" to cleanLabel,
                            "sharedWithEmails" to cleanEmails,
                            "sharedWithUids" to cleanUids,
                            "active" to active,
                            "expiresAtMs" to safeExpiresAt,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                executeGuarded {
                    docRef.set(
                        mapOf(
                            "ownerUid" to uid,
                            "ownerName" to cleanName,
                            "latitude" to safeLat,
                            "longitude" to safeLng,
                            "accuracyMeters" to safeAcc,
                            "locationLabel" to cleanLabel,
                            "sharedWithEmails" to cleanEmails,
                            "sharedWithUids" to cleanUids,
                            "active" to active,
                            "expiresAtMs" to safeExpiresAt,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun stopLiveLocationShare(): Result<Unit> {
        var path = "location_shares"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("location_shares").document(uid)
            path = docRef.path
            val snap = executeGuarded { docRef.get().await() }
            if (snap.exists()) {
                executeGuarded { docRef.delete().await() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 11. COMMUNITY ASSISTANCE REQUESTS (Requester <-> Opted-In Volunteer) ---
    fun observeOutgoingAssistanceRequests(): Flow<List<CommunityAssistanceRequest>> = flow {
        val uid = requireUserId()
        val path = "assistance_requests"
        emitAll(
            db.collection("assistance_requests")
                .whereEqualTo("requesterUid", uid)
                .limit(25)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CommunityAssistanceRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeIncomingAssistanceRequests(): Flow<List<CommunityAssistanceRequest>> = flow {
        val uid = requireUserId()
        val path = "assistance_requests"
        emitAll(
            db.collection("assistance_requests")
                .whereEqualTo("volunteerUid", uid)
                .limit(25)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CommunityAssistanceRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun sendAssistanceRequest(
        requesterName: String,
        volunteerUid: String,
        volunteerName: String,
        message: String,
        locationLabel: String,
        latitude: Double,
        longitude: Double
    ): Result<String> {
        var path = "assistance_requests"
        return try {
            val uid = requireUserId()
            require(volunteerUid.isNotBlank() && volunteerUid != uid) {
                "Cannot send an assistance request to yourself."
            }
            val cleanMsg = message.trim().take(300)
            require(cleanMsg.length >= 3 && !SecurityInputValidator.containsHtmlOrScript(cleanMsg)) {
                "Please enter a brief plain-text assistance message."
            }
            val cleanReqName = requesterName.trim().ifBlank { "SafeHer Member" }.take(80)
            val cleanVolName = volunteerName.trim().ifBlank { "Community Helper" }.take(80)
            val cleanLoc = locationLabel.trim().ifBlank { "Location unavailable" }.take(160)
            rejectMarkupOrUnsafeStrings(
                mapOf("requesterName" to cleanReqName, "volunteerName" to cleanVolName, "locationLabel" to cleanLoc),
                "send_assistance_request"
            )
            val nowMs = System.currentTimeMillis()
            // Guard against duplicate active PENDING requests to the same volunteer
            val existingPending = executeGuarded {
                db.collection("assistance_requests")
                    .whereEqualTo("requesterUid", uid)
                    .limit(25)
                    .get()
                    .await()
            }
            val duplicate = existingPending.documents.any { doc ->
                doc.getString("volunteerUid") == volunteerUid &&
                    doc.getString("status") == "PENDING" &&
                    ((doc.getLong("expiresAtMs") ?: Long.MAX_VALUE) > nowMs)
            }
            if (duplicate) {
                return Result.failure(
                    IllegalStateException("You already have an active assistance request pending with $cleanVolName.")
                )
            }

            val docRef = db.collection("assistance_requests").document()
            path = docRef.path
            val payload = mapOf(
                "requesterUid" to uid,
                "requesterName" to cleanReqName,
                "volunteerUid" to volunteerUid,
                "volunteerName" to cleanVolName,
                "message" to cleanMsg,
                "locationLabel" to cleanLoc,
                "latitude" to latitude.coerceIn(-90.0, 90.0),
                "longitude" to longitude.coerceIn(-180.0, 180.0),
                "status" to "PENDING",
                "expiresAtMs" to (nowMs + 60L * 60L * 1000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            executeGuarded { docRef.set(payload).await() }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToAssistanceRequest(requestId: String, newStatus: String): Result<Unit> {
        val safeId = safeFirestoreDocId(requestId) ?: return Result.failure(IllegalArgumentException("Invalid request ID"))
        val path = "assistance_requests/$safeId"
        return try {
            requireUserId()
            val normalized = when (newStatus.uppercase()) {
                "ACCEPTED", "DECLINED", "RESOLVED", "CANCELLED" -> newStatus.uppercase()
                else -> "RESOLVED"
            }
            executeGuarded {
                db.collection("assistance_requests").document(safeId).update(
                    mapOf(
                        "status" to normalized,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 12. OWNER-PRIVATE SAFETY NOTIFICATION HISTORY ---
    fun observeUserNotifications(): Flow<List<UserNotificationRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        UserNotificationRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun recordUserNotification(
        title: String,
        body: String,
        category: String = "SAFETY"
    ): Result<String> {
        var path = "users/notifications"
        return try {
            val uid = requireUserId()
            val cleanTitle = SecurityInputValidator.stripHtmlTags(title).trim().ifBlank { "SafeHer Alert" }.take(120)
            val cleanBody = SecurityInputValidator.stripHtmlTags(body).trim().ifBlank { "Safety event logged." }.take(500)
            val safeCat = when (category.uppercase()) {
                "SOS", "LOCATION_SHARE", "ASSISTANCE_REQUEST", "COMMUNITY", "SYSTEM", "SAFETY" -> category.uppercase()
                else -> "SAFETY"
            }
            val docRef = db.collection("users").document(uid).collection("notifications").document()
            path = docRef.path
            executeGuarded {
                docRef.set(
                    mapOf(
                        "title" to cleanTitle,
                        "body" to cleanBody,
                        "category" to safeCat,
                        "status" to "CREATED",
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeNotification(notificationId: String): Result<Unit> {
        val safeId = safeFirestoreDocId(notificationId)
            ?: return Result.failure(IllegalArgumentException("Invalid notification ID"))
        var path = "users/notifications/$safeId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("notifications").document(safeId)
            path = docRef.path
            executeGuarded {
                docRef.update(
                    mapOf(
                        "read" to true,
                        "status" to "ACKNOWLEDGED",
                        "acknowledgedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 13. FCM PUSH NOTIFICATION TOKEN LIFECYCLE ---
    suspend fun registerFcmToken(
        token: String,
        deviceId: String,
        platform: String = "ANDROID"
    ): Result<Unit> {
        val safeDeviceId = safeFirestoreDocId(deviceId)
            ?: return Result.failure(IllegalArgumentException("Invalid device ID"))
        val cleanToken = token.trim().take(400)
        if (cleanToken.length < 20) {
            return Result.failure(IllegalArgumentException("Invalid FCM token"))
        }
        var path = "users/fcm_tokens/$safeDeviceId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("fcm_tokens").document(safeDeviceId)
            path = docRef.path
            val safePlatform = if (platform.equals("IOS", ignoreCase = true)) "IOS" else "ANDROID"
            val exists = executeGuarded { docRef.get().await().exists() }
            executeGuarded {
                if (exists) {
                    docRef.update(
                        mapOf(
                            "token" to cleanToken,
                            "platform" to safePlatform,
                            "deviceId" to safeDeviceId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.set(
                        mapOf(
                            "token" to cleanToken,
                            "platform" to safePlatform,
                            "deviceId" to safeDeviceId,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFcmToken(deviceId: String): Result<Unit> {
        val safeDeviceId = safeFirestoreDocId(deviceId) ?: return Result.success(Unit)
        var path = "users/fcm_tokens/$safeDeviceId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("fcm_tokens").document(safeDeviceId)
            path = docRef.path
            val exists = executeGuarded { docRef.get().await().exists() }
            if (exists) {
                executeGuarded { docRef.delete().await() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 14. USER FEEDBACK, BUG REPORT & FEATURE SUGGESTION (users/{uid}/feedback/{feedbackId}) ---
    suspend fun submitUserFeedback(
        type: com.safeher.shared.maintenance.FeedbackType,
        category: com.safeher.shared.maintenance.FeedbackCategory,
        rating: Int,
        message: String,
        appVersion: String
    ): Result<String> {
        val validation = com.safeher.shared.maintenance.FeedbackValidator.validate(
            type = type,
            category = category,
            rating = rating,
            rawMessage = message,
            platform = "ANDROID",
            appVersion = appVersion
        )
        if (validation is com.safeher.shared.maintenance.FeedbackValidationResult.Invalid) {
            return Result.failure(IllegalArgumentException(validation.reason))
        }
        val valid = validation as com.safeher.shared.maintenance.FeedbackValidationResult.Valid
        var path = "users/feedback"
        return try {
            val uid = requireUserId()
            val feedbackId = "fb_${System.currentTimeMillis()}_${java.util.UUID.randomUUID().toString().take(8)}"
            val docRef = db.collection("users").document(uid).collection("feedback").document(feedbackId)
            path = docRef.path
            executeGuarded {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "type" to valid.type.wireValue,
                        "category" to valid.category.wireValue,
                        "rating" to valid.rating,
                        "message" to valid.message,
                        "platform" to valid.platform,
                        "appVersion" to valid.appVersion,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(feedbackId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}

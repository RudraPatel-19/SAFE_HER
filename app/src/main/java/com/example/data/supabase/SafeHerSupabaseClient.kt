package com.example.data.supabase

import com.example.BuildConfig
import com.google.firebase.auth.FirebaseAuth
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.seconds

class SupabaseConfigurationException(message: String) : IllegalStateException(message)
class SupabaseAuthRequiredException(message: String = "Please sign in with Firebase to access SafeHer cloud records.") : SecurityException(message)
class SupabaseSessionExpiredException(message: String = "Your session expired. Please sign in again to sync your data.", cause: Throwable? = null) : SecurityException(message, cause)
class SupabasePermissionException(message: String = "You don't have permission to access this data.", cause: Throwable? = null) : SecurityException(message, cause)

data class SupabaseConnectionCheckResult(
    val configured: Boolean,
    val authenticated: Boolean,
    val databaseReachable: Boolean,
    val realtimeEnabled: Boolean,
    val latencyMs: Long = 0L,
    val statusMessage: String,
    val checkedAtMs: Long = System.currentTimeMillis()
)

/**
 * Central Firebase-authenticated Supabase client for SafeHer Android.
 *
 * Architecture guarantees:
 * - Firebase Auth is the sole identity provider. Native Supabase Auth (`install(Auth)`) is NOT installed.
 * - Every Supabase PostgREST and Storage call attaches the active Firebase Auth ID token via `accessToken`.
 * - Unauthenticated requests are blocked locally before reaching Supabase.
 * - Client-side configuration validation rejects `sb_secret_` / `service_role` keys immediately.
 * - HTTP 401 / JWT-expired responses trigger one forced Firebase ID token refresh (`getIdToken(true)`) and retry.
 */
object SafeHerSupabaseClient {

    private val forceNextTokenRefresh = AtomicBoolean(false)

    @Volatile
    private var cachedClient: SupabaseClient? = null

    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        isLenient = true
    }

    fun currentFirebaseUidOrNull(): String? =
        runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()?.takeIf { it.isNotBlank() }

    /**
     * Canonical private object storage path `{firebase_uid}/{record_id}/{unique_filename}`
     * aligned with Supabase Storage RLS `(storage.foldername(name))[1] = public.firebase_uid()`.
     */
    fun buildOwnerStoragePath(
        uid: String,
        recordId: String,
        uniqueFileName: String
    ): String {
        val cleanUid = uid.trim()
        require(cleanUid.isNotBlank() && !cleanUid.contains('/') && !cleanUid.contains("..")) {
            "Invalid Firebase UID for storage path."
        }
        val cleanRecordId = recordId.trim().filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(80)
        require(cleanRecordId.isNotBlank()) { "Invalid record ID for storage path." }
        val cleanFile = uniqueFileName.trim().filter { it.isLetterOrDigit() || it == '.' || it == '_' || it == '-' }.take(120)
        require(cleanFile.isNotBlank() && !cleanFile.contains("..")) { "Invalid filename for storage path." }
        return "$cleanUid/$cleanRecordId/$cleanFile"
    }

    /**
     * Validates Supabase URL and publishable key. Returns `null` when valid, or an error description.
     */
    fun validateConfiguration(url: String, publishableKey: String): String? {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanKey = publishableKey.trim()
        if (cleanUrl.isEmpty()) {
            return "Supabase project URL (SUPABASE_URL) is not configured in Secrets. Local safety features remain active."
        }
        if (!cleanUrl.startsWith("https://")) {
            return "SUPABASE_URL must use HTTPS (https://<project-ref>.supabase.co)."
        }
        if (cleanKey.isEmpty()) {
            return "Supabase publishable key (SUPABASE_PUBLISHABLE_KEY) is not configured in Secrets."
        }
        val lowerKey = cleanKey.lowercase()
        if (lowerKey.startsWith("sb_secret_") || lowerKey.contains("service_role")) {
            return "Supabase secret/service-role keys are strictly forbidden in mobile apps. Configure SUPABASE_PUBLISHABLE_KEY only."
        }
        return null
    }

    fun isConfigured(): Boolean =
        validateConfiguration(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY) == null

    fun requireClient(): SupabaseClient {
        val validationError = validateConfiguration(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_PUBLISHABLE_KEY)
        if (validationError != null) {
            throw SupabaseConfigurationException(validationError)
        }
        cachedClient?.let { return it }
        return synchronized(this) {
            cachedClient?.let { return it }
            val created = createSupabaseClient(
                supabaseUrl = BuildConfig.SUPABASE_URL.trim().trimEnd('/'),
                supabaseKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()
            ) {
                defaultSerializer = KotlinXSerializer(json)
                accessToken = {
                    val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
                        ?: throw SupabaseAuthRequiredException()
                    val force = forceNextTokenRefresh.getAndSet(false)
                    val token = user.getIdToken(force).await().token
                    if (token.isNullOrBlank()) {
                        throw SupabaseSessionExpiredException()
                    }
                    token
                }
                install(Postgrest)
                install(Realtime) {
                    reconnectDelay = 5.seconds
                }
                install(Storage) {
                    transferTimeout = 120.seconds
                    resumable {
                        retryTimeout = 30.seconds
                        defaultChunkSize = 2L * 1024L * 1024L
                    }
                }
            }
            cachedClient = created
            created
        }
    }

    /**
     * Unsubscribes all active Realtime channels and closes the WebSocket cleanly
     * when a user signs out or leaves authenticated state.
     */
    suspend fun disconnectRealtime() {
        val client = cachedClient ?: return
        runCatching { client.realtime.removeAllChannels() }
        runCatching { client.realtime.disconnect() }
    }

    /**
     * Runs a Supabase operation strictly gated behind an active Firebase Auth user,
     * retrying exactly once with a forced Firebase ID token refresh on 401/JWT-expired errors.
     */
    suspend fun <T> withAuthenticatedClient(block: suspend (SupabaseClient, String) -> T): T {
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            ?: throw SupabaseAuthRequiredException()
        val uid = user.uid
        if (uid.isBlank()) throw SupabaseAuthRequiredException()
        val client = requireClient()
        return executeAuthenticatedWithTokenRetry(
            tokenProvider = { forceRefresh ->
                forceNextTokenRefresh.set(forceRefresh)
                runCatching { user.getIdToken(forceRefresh).await().token }.getOrNull()
            },
            block = { block(client, uid) }
        )
    }

    /**
     * Pure testable retry/auth-gate engine for Firebase-to-Supabase requests.
     */
    suspend fun <T> executeAuthenticatedWithTokenRetry(
        tokenProvider: suspend (forceRefresh: Boolean) -> String?,
        block: suspend () -> T
    ): T {
        val initialToken = tokenProvider(false)
        if (initialToken.isNullOrBlank()) {
            throw SupabaseAuthRequiredException()
        }
        return try {
            block()
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            when {
                isPermissionDenied(err) -> throw SupabasePermissionException(cause = err)
                isJwtExpiredOrUnauthorized(err) -> {
                    val refreshed = tokenProvider(true)
                    if (refreshed.isNullOrBlank()) {
                        throw SupabaseSessionExpiredException(cause = err)
                    }
                    try {
                        block()
                    } catch (retryCe: CancellationException) {
                        throw retryCe
                    } catch (retryErr: Throwable) {
                        when {
                            isPermissionDenied(retryErr) -> throw SupabasePermissionException(cause = retryErr)
                            isJwtExpiredOrUnauthorized(retryErr) -> throw SupabaseSessionExpiredException(cause = retryErr)
                            else -> throw retryErr
                        }
                    }
                }
                else -> throw err
            }
        }
    }

    fun isJwtExpiredOrUnauthorized(error: Throwable?): Boolean {
        if (error == null) return false
        return generateSequence(error) { it.cause }.any { cause ->
            if (cause is SupabaseSessionExpiredException || cause is SupabaseAuthRequiredException) return@any true
            if (cause is RestException && cause.statusCode == 401) return@any true
            val msg = cause.message.orEmpty()
            msg.contains("401") ||
                msg.contains("PGRST301", ignoreCase = true) ||
                msg.contains("PGRST303", ignoreCase = true) ||
                msg.contains("JWT expired", ignoreCase = true) ||
                msg.contains("invalid JWT", ignoreCase = true) ||
                msg.contains("user-token-expired", ignoreCase = true)
        }
    }

    fun isPermissionDenied(error: Throwable?): Boolean {
        if (error == null) return false
        return generateSequence(error) { it.cause }.any { cause ->
            if (cause is SupabasePermissionException) return@any true
            if (cause is RestException && cause.statusCode == 403) return@any true
            val msg = cause.message.orEmpty()
            msg.contains("42501") ||
                msg.contains("row-level security", ignoreCase = true) ||
                msg.contains("permission denied", ignoreCase = true) ||
                msg.contains("PERMISSION_DENIED", ignoreCase = true)
        }
    }
}

package com.example.data.cloud

import android.util.Log
import com.example.BuildConfig
import com.example.core.SafeHerSecurityLogger
import com.example.data.supabase.SupabasePermissionException
import com.google.firebase.auth.FirebaseAuth
import io.github.jan.supabase.exceptions.RestException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is RestException || it is SupabasePermissionException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("emailMasked", SafeHerSecurityLogger.maskEmail(provider.email))
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("hasUid", !currentUser?.uid.isNullOrBlank())
        put("emailMasked", SafeHerSecurityLogger.maskEmail(currentUser?.email))
        put("emailVerified", currentUser?.isEmailVerified)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val safeErrorMsg = SafeHerSecurityLogger.redactSecrets(rootError.message ?: rootError::class.java.simpleName)
    val safePath = redactUserIdInPath(SafeHerSecurityLogger.redactSecrets(path.orEmpty()))
    val errorInfoJson = JSONObject().apply {
        put("error", safeErrorMsg)
        put("operationType", operationType.value)
        put("path", safePath)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    SafeHerSecurityLogger.logEvent(
        category = "SUPABASE_ERROR",
        message = "Cloud operation ${operationType.value} failed: $safeErrorMsg",
        severity = "ERROR"
    )
    if (BuildConfig.DEBUG) {
        Log.e("SupabaseError", "Supabase Error: $jsonString")
    }
    return jsonString
}

internal fun redactUserIdInPath(path: String): String {
    if (path.isBlank()) return ""
    return path.replace(Regex("(users|volunteers)/[^/\\s]+"), "$1/[redacted]")
}

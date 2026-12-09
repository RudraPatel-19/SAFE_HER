package com.safeher.shared.core

/**
 * Standardized typed error hierarchy shared across SafeHer repositories, services, and ViewModels.
 * Prevents silent exception swallowing and distinguishes permission, GPS, network, auth, and backend errors.
 */
sealed class AppError(open val userMessage: String, open val code: String) {
    data class NetworkUnavailable(
        override val userMessage: String = "No internet connection. Check connectivity and try again."
    ) : AppError(userMessage, "NETWORK_UNAVAILABLE")

    data class PermissionDenied(
        val permissionName: String,
        override val userMessage: String = "$permissionName permission is required for this feature."
    ) : AppError(userMessage, "PERMISSION_DENIED")

    data class GpsDisabled(
        override val userMessage: String = "Device GPS / Location Services are turned off. Enable Location Services to get live coordinates."
    ) : AppError(userMessage, "GPS_DISABLED")

    data class LocationUnavailable(
        override val userMessage: String = "Current GPS coordinates are unavailable right now."
    ) : AppError(userMessage, "LOCATION_UNAVAILABLE")

    data class LocationTimeout(
        override val userMessage: String = "Timed out waiting for a fresh GPS fix."
    ) : AppError(userMessage, "LOCATION_TIMEOUT")

    data class AuthenticationRequired(
        override val userMessage: String = "Sign in to your SafeHer account to continue."
    ) : AppError(userMessage, "AUTH_REQUIRED")

    data class SessionExpired(
        override val userMessage: String = "Your session has expired. Please sign in again."
    ) : AppError(userMessage, "SESSION_EXPIRED")

    data class ValidationFailed(
        override val userMessage: String
    ) : AppError(userMessage, "VALIDATION_FAILED")

    data class RateLimited(
        override val userMessage: String = "Service is temporarily rate-limited. Please wait a moment and try again."
    ) : AppError(userMessage, "RATE_LIMITED")

    data class BackendUnavailable(
        override val userMessage: String = "SafeHer cloud service is temporarily unavailable."
    ) : AppError(userMessage, "BACKEND_UNAVAILABLE")

    data class Unauthorized(
        override val userMessage: String = "You do not have permission to access this record."
    ) : AppError(userMessage, "UNAUTHORIZED")

    data class NotFound(
        override val userMessage: String = "Requested record or location was not found."
    ) : AppError(userMessage, "NOT_FOUND")

    data class Unexpected(
        override val userMessage: String,
        val causeMessage: String? = null
    ) : AppError(userMessage, "UNEXPECTED")
}

/**
 * Typed result wrapper for SafeHer data and service operations.
 */
sealed class AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>()
    data class Failure(val error: AppError) : AppResult<Nothing>()

    val isSuccess: Boolean get() = this is Success
    val isFailure: Boolean get() = this is Failure

    fun getOrNull(): T? = (this as? Success)?.value
    fun errorOrNull(): AppError? = (this as? Failure)?.error

    inline fun <R> map(transform: (T) -> R): AppResult<R> = when (this) {
        is Success -> Success(transform(value))
        is Failure -> this
    }

    inline fun onSuccess(action: (T) -> Unit): AppResult<T> {
        if (this is Success) action(value)
        return this
    }

    inline fun onFailure(action: (AppError) -> Unit): AppResult<T> {
        if (this is Failure) action(error)
        return this
    }
}

/**
 * Standardized presentation UI state for async screens and panels.
 */
sealed class AppUiState<out T> {
    data object Idle : AppUiState<Nothing>()
    data class Loading(val message: String = "Loading...") : AppUiState<Nothing>()
    data class Success<T>(val data: T) : AppUiState<T>()
    data class Error(val error: AppError) : AppUiState<Nothing>()
}

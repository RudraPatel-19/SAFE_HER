package com.example.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withTimeout

enum class CircuitState {
    CLOSED,
    OPEN,
    HALF_OPEN
}

data class CircuitHealthSnapshot(
    val dependencyName: String,
    val state: CircuitState = CircuitState.CLOSED,
    val consecutiveFailures: Int = 0,
    val totalTrips: Int = 0,
    val totalFastFails: Int = 0,
    val totalSuccesses: Int = 0,
    val lastOpenedAtMs: Long = 0L,
    val lastFailureReason: String? = null
)

class CircuitOpenException(
    val dependencyName: String,
    val retryAfterMs: Long
) : RuntimeException("Circuit breaker OPEN for $dependencyName (retry in ${retryAfterMs}ms)")

class ConcurrencyLimitExceededException(
    val dependencyName: String,
    val maxConcurrent: Int
) : RuntimeException("Concurrency limit ($maxConcurrent) reached for $dependencyName")

/**
 * Thread-safe, coroutine-native circuit breaker with bounded concurrency and per-call timeout.
 *
 * Prevents slow or failing external dependencies (Firebase AI Logic / Gemini, Cloud Firestore)
 * from exhausting coroutine workers or stalling unrelated UI flows:
 * - CLOSED: Normal operation; consecutive failures or slow calls increment failure count.
 * - OPEN: Fast-fails immediately without calling the dependency until [openCooldownMs] elapses.
 * - HALF_OPEN: Allows up to [halfOpenMaxProbes] probe call(s); success closes the circuit,
 *   failure or timeout immediately re-opens it.
 */
class DependencyCircuitBreaker(
    private val dependencyName: String,
    private val failureThreshold: Int = 3,
    private val slowCallDurationMs: Long = 10_000L,
    private val callTimeoutMs: Long = 15_000L,
    private val openCooldownMs: Long = 30_000L,
    private val maxConcurrentCalls: Int = 3,
    private val halfOpenMaxProbes: Int = 1,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val stateLock = Any()
    private val concurrencySemaphore = Semaphore(maxConcurrentCalls)

    private var state: CircuitState = CircuitState.CLOSED
    private var consecutiveFailures: Int = 0
    private var openedAtMs: Long = 0L
    private var halfOpenInFlight: Int = 0
    private var totalTrips: Int = 0
    private var totalFastFails: Int = 0
    private var totalSuccesses: Int = 0
    private var lastFailureReason: String? = null

    private val _health = MutableStateFlow(CircuitHealthSnapshot(dependencyName = dependencyName))
    val health: StateFlow<CircuitHealthSnapshot> = _health.asStateFlow()

    /**
     * Executes [operation] guarded by timeout, concurrency semaphore, and circuit state.
     * When the circuit is OPEN, concurrency is saturated, or the call fails/times out,
     * [fallback] is invoked immediately if provided; otherwise the failure is rethrown.
     */
    suspend fun <T> execute(
        operation: suspend () -> T,
        fallback: (suspend (Throwable) -> T)? = null,
        countsAsFailure: (Throwable) -> Boolean = { true }
    ): T {
        val probeToken = tryAcquireCallPermission()
        if (probeToken is CallPermission.Denied) {
            return if (fallback != null) {
                fallback(probeToken.cause)
            } else {
                throw probeToken.cause
            }
        }

        if (!concurrencySemaphore.tryAcquire()) {
            releaseHalfOpenSlotIfNeeded(probeToken == CallPermission.HalfOpenProbe)
            val err = recordFastFail(
                ConcurrencyLimitExceededException(dependencyName, maxConcurrentCalls)
            )
            return if (fallback != null) fallback(err) else throw err
        }

        val isHalfOpenProbe = probeToken == CallPermission.HalfOpenProbe
        val startMs = clockMs()
        return try {
            val result = withTimeout(callTimeoutMs) {
                operation()
            }
            val elapsedMs = clockMs() - startMs
            if (elapsedMs > slowCallDurationMs) {
                recordFailure("Slow response (${elapsedMs}ms > ${slowCallDurationMs}ms)", isHalfOpenProbe)
            } else {
                recordSuccess(isHalfOpenProbe)
            }
            result
        } catch (timeout: TimeoutCancellationException) {
            // Ensure parent coroutine itself wasn't cancelled before treating as dependency timeout
            currentCoroutineContext().ensureActive()
            recordFailure("Timed out after ${callTimeoutMs}ms", isHalfOpenProbe)
            if (fallback != null) fallback(timeout) else throw timeout
        } catch (cancel: CancellationException) {
            releaseHalfOpenSlotIfNeeded(isHalfOpenProbe)
            throw cancel
        } catch (err: Throwable) {
            if (countsAsFailure(err)) {
                recordFailure(err.message ?: err::class.java.simpleName, isHalfOpenProbe)
            } else {
                releaseHalfOpenSlotIfNeeded(isHalfOpenProbe)
            }
            if (fallback != null) fallback(err) else throw err
        } finally {
            concurrencySemaphore.release()
        }
    }

    fun currentState(): CircuitState = synchronized(stateLock) {
        maybeAdvanceOpenToHalfOpen(clockMs())
        state
    }

    fun reset() {
        synchronized(stateLock) {
            state = CircuitState.CLOSED
            consecutiveFailures = 0
            openedAtMs = 0L
            halfOpenInFlight = 0
            lastFailureReason = null
            publishSnapshotLocked()
        }
    }

    private sealed interface CallPermission {
        data object Allowed : CallPermission
        data object HalfOpenProbe : CallPermission
        data class Denied(val cause: Throwable) : CallPermission
    }

    private fun tryAcquireCallPermission(): CallPermission = synchronized(stateLock) {
        val now = clockMs()
        maybeAdvanceOpenToHalfOpen(now)
        when (state) {
            CircuitState.CLOSED -> CallPermission.Allowed
            CircuitState.OPEN -> {
                totalFastFails++
                val remaining = (openCooldownMs - (now - openedAtMs)).coerceAtLeast(0L)
                publishSnapshotLocked()
                CallPermission.Denied(CircuitOpenException(dependencyName, remaining))
            }
            CircuitState.HALF_OPEN -> {
                if (halfOpenInFlight < halfOpenMaxProbes) {
                    halfOpenInFlight++
                    CallPermission.HalfOpenProbe
                } else {
                    totalFastFails++
                    publishSnapshotLocked()
                    CallPermission.Denied(CircuitOpenException(dependencyName, 500L))
                }
            }
        }
    }

    private fun maybeAdvanceOpenToHalfOpen(nowMs: Long) {
        if (state == CircuitState.OPEN && (nowMs - openedAtMs) >= openCooldownMs) {
            state = CircuitState.HALF_OPEN
            halfOpenInFlight = 0
            publishSnapshotLocked()
        }
    }

    private fun recordSuccess(wasHalfOpenProbe: Boolean) = synchronized(stateLock) {
        if (wasHalfOpenProbe) {
            halfOpenInFlight = (halfOpenInFlight - 1).coerceAtLeast(0)
        }
        state = CircuitState.CLOSED
        consecutiveFailures = 0
        totalSuccesses++
        lastFailureReason = null
        publishSnapshotLocked()
    }

    private fun recordFailure(reason: String, wasHalfOpenProbe: Boolean) {
        synchronized(stateLock) {
            if (wasHalfOpenProbe) {
                halfOpenInFlight = (halfOpenInFlight - 1).coerceAtLeast(0)
                // Failed probe immediately re-opens circuit
                tripOpenLocked(reason)
                return
            }
            consecutiveFailures++
            lastFailureReason = reason
            if (consecutiveFailures >= failureThreshold) {
                tripOpenLocked(reason)
            } else {
                publishSnapshotLocked()
            }
        }
    }

    private fun tripOpenLocked(reason: String) {
        state = CircuitState.OPEN
        openedAtMs = clockMs()
        totalTrips++
        lastFailureReason = reason
        publishSnapshotLocked()
    }

    private fun releaseHalfOpenSlotIfNeeded(wasHalfOpenProbe: Boolean) {
        if (!wasHalfOpenProbe) return
        synchronized(stateLock) {
            halfOpenInFlight = (halfOpenInFlight - 1).coerceAtLeast(0)
        }
    }

    private fun recordFastFail(err: Throwable): Throwable = synchronized(stateLock) {
        totalFastFails++
        lastFailureReason = err.message
        publishSnapshotLocked()
        err
    }

    private fun publishSnapshotLocked() {
        _health.value = CircuitHealthSnapshot(
            dependencyName = dependencyName,
            state = state,
            consecutiveFailures = consecutiveFailures,
            totalTrips = totalTrips,
            totalFastFails = totalFastFails,
            totalSuccesses = totalSuccesses,
            lastOpenedAtMs = openedAtMs,
            lastFailureReason = lastFailureReason
        )
    }
}

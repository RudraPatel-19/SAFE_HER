package com.safeher.shared

import com.safeher.shared.core.AppError
import com.safeher.shared.core.AppResult
import com.safeher.shared.core.AppUiState
import com.safeher.shared.domain.HeatmapSourceType
import com.safeher.shared.domain.LocationFixState
import com.safeher.shared.domain.SharedLocationFix
import com.safeher.shared.domain.SharedPlaceCategory
import com.safeher.shared.domain.SharedRouteMode
import com.safeher.shared.firebase.FirebaseSchemaContract
import com.safeher.shared.notifications.NotificationCategory
import com.safeher.shared.notifications.NotificationDeliveryStatus
import com.safeher.shared.tracking.SharedOfflineMapMath
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Phase2To4SharedContractTest {

    @Test
    fun appResult_mapsSuccessAndPreservesError() {
        val ok: AppResult<Int> = AppResult.Success(21)
        val mapped = ok.map { it * 2 }
        assertTrue(mapped is AppResult.Success)
        assertEquals(42, mapped.value)

        val err: AppResult<Int> = AppResult.Failure(AppError.NetworkUnavailable("Offline"))
        val mappedErr = err.map { it * 2 }
        assertTrue(mappedErr is AppResult.Failure)
        assertEquals("Offline", mappedErr.error.userMessage)
    }

    @Test
    fun appUiState_representsLoadingSuccessAndError() {
        val loading: AppUiState<String> = AppUiState.Loading("Fetching...")
        val content: AppUiState<String> = AppUiState.Success("ready")
        val failed: AppUiState<String> = AppUiState.Error(AppError.PermissionDenied("Location"))
        assertTrue(loading is AppUiState.Loading)
        assertEquals("ready", (content as AppUiState.Success).data)
        assertTrue((failed as AppUiState.Error).error is AppError.PermissionDenied)
    }

    @Test
    fun notificationDeliveryStatus_coversAllSevenHonestStates() {
        val names = NotificationDeliveryStatus.entries.map { it.name }.toSet()
        assertEquals(FirebaseSchemaContract.ALLOWED_NOTIFICATION_STATUSES, names)
        assertTrue(NotificationCategory.entries.map { it.name }.contains("ASSISTANCE_REQUEST"))
    }

    @Test
    fun firebaseSchemaContract_includesPhase4CollectionsAndCancelledJourney() {
        assertEquals("fcm_tokens", FirebaseSchemaContract.SUBCOLLECTION_FCM_TOKENS)
        assertEquals("notifications", FirebaseSchemaContract.SUBCOLLECTION_NOTIFICATIONS)
        assertEquals("confirmations", FirebaseSchemaContract.SUBCOLLECTION_CONFIRMATIONS)
        assertEquals("location_shares", FirebaseSchemaContract.COLLECTION_LOCATION_SHARES)
        assertEquals("assistance_requests", FirebaseSchemaContract.COLLECTION_ASSISTANCE_REQUESTS)
        assertTrue(FirebaseSchemaContract.ALLOWED_JOURNEY_STATUSES.contains("CANCELLED"))
    }

    @Test
    fun haversineAndRouteProgress_computeRealMetersAndDeviation() {
        val start = 19.0760 to 72.8777
        val mid = 19.0805 to 72.8777
        val end = 19.0850 to 72.8777

        val total = SharedOfflineMapMath.haversineMeters(start.first, start.second, end.first, end.second)
        assertTrue(total in 950.0..1050.0, "Expected ~1000m, got $total")

        val (progress, devMeters) = SharedOfflineMapMath.routeProgressAndDeviation(
            currentLat = mid.first,
            currentLng = mid.second,
            polyline = listOf(start, mid, end)
        )
        assertTrue(abs(progress - 0.5) < 0.05)
        assertTrue(devMeters < 15.0)

        // Point shifted ~500m east of route midpoint should report real deviation
        val (_, deviatedMeters) = SharedOfflineMapMath.routeProgressAndDeviation(
            currentLat = 19.0805,
            currentLng = 72.8825,
            polyline = listOf(start, mid, end)
        )
        assertTrue(deviatedMeters > 400.0, "Expected >400m deviation, got $deviatedMeters")
    }

    @Test
    fun sharedLocationFix_distinguishesAvailableAndUnavailableFixes() {
        val unavailable = SharedLocationFix.unavailable(LocationFixState.GPS_DISABLED)
        assertFalse(unavailable.isValid)

        val current = SharedLocationFix(
            latitude = 19.1136,
            longitude = 72.8697,
            accuracyMeters = 8.0,
            timestampMs = 1_700_000_000_000L,
            fixState = LocationFixState.CURRENT
        )
        assertTrue(current.isValid)
        assertTrue(SharedPlaceCategory.entries.contains(SharedPlaceCategory.EMERGENCY_MEDICAL))
        assertTrue(SharedRouteMode.entries.contains(SharedRouteMode.WALKING))
        assertTrue(HeatmapSourceType.entries.contains(HeatmapSourceType.COMMUNITY_UNVERIFIED))
        assertTrue(HeatmapSourceType.entries.contains(HeatmapSourceType.SAFE_HAVEN))
    }
}

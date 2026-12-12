package com.example.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import com.example.data.cloud.SafeHerStorageRepository
import com.example.services.SafeHerFirebaseMessagingService
import com.google.firebase.messaging.FirebaseMessaging
import com.safeher.shared.core.AppResult
import com.safeher.shared.tracking.SharedOfflineMapMath
import com.example.core.AiAssessmentState
import com.example.core.AiSafetyEngine
import com.example.core.AllowedMediaKind
import com.example.core.AuthBruteForceProtector
import com.example.core.CircuitHealthSnapshot
import com.example.core.DecryptedEvidencePreview
import com.example.core.EvidenceEncryptionMode
import com.example.core.EvidenceLocationTrailCodec
import com.example.core.EvidenceVaultCrypto
import com.example.core.EvidenceVaultItem
import com.example.core.EvidenceVaultUiState
import com.example.core.FirebaseErrorCategory
import com.example.core.FirebaseErrorMapper
import com.example.core.HardwareStatus
import com.example.core.LocationValidator
import com.example.core.VaultEncryptResult
import com.example.core.VaultIntegrityResult
import com.example.core.MediaUploadValidator
import com.example.core.MediaValidationResult
import com.example.core.MeshEngineState
import com.example.core.MeshPeerDevice
import com.example.core.OfflineMeshController
import com.example.core.OfflineQueueDiagnosticRunner
import com.example.core.OfflineSosMeshProtocol
import com.example.core.OfflineSyncDiagnosticState
import com.example.core.RenderedFragmentCache
import com.example.core.SafeHerDomainRules
import com.example.core.SafeHerNotificationHelper
import com.example.core.SafeHerSecurityLogger
import com.example.core.SafetyHardwareMonitor
import com.example.core.SecurityInputValidator
import com.example.core.ThrottleDecision
import com.example.core.ValidationResult
import com.example.core.VoiceAndTtsAssistant
import com.example.data.cloud.CommunityAssistanceRequest
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.EmergencyAcknowledgmentRecord
import com.example.data.cloud.EmergencyEventRecord
import com.example.data.cloud.EvidenceMetadata
import com.example.data.cloud.GuardianBatchOp
import com.example.data.cloud.LiveLocationShare
import com.example.data.cloud.MediaUploadProgress
import com.example.data.cloud.OfflineEvidenceBatchItem
import com.example.data.cloud.OfflineIncidentBatchItem
import com.example.data.cloud.SafeHerCloudRepository
import com.example.data.cloud.SafeJourneyRecord
import com.example.data.cloud.SafetyAreaRecord
import com.example.data.cloud.SavedRouteRecord
import com.example.data.cloud.SosIncident
import com.example.data.cloud.TrustedGuardian
import com.example.data.cloud.UserProfile
import com.example.data.cloud.UserSettingsRecord
import com.example.data.cloud.VerifiedSafePlaceRecord
import com.example.data.cloud.VolunteerProfile
import com.example.data.local.CachedCommunityReportEntity
import com.example.data.local.CachedGuardianEntity
import com.example.data.local.CachedSafePlaceEntity
import com.example.data.local.CachedSafetyAreaEntity
import com.example.data.local.LocalEvidenceEntity
import com.example.data.local.LocationBreadcrumbEntity
import com.example.data.local.OfflineCommunityReportEntity
import com.example.data.local.OfflineMapRegionEntity
import com.example.data.local.OfflineSosPacketEntity
import com.example.data.local.PendingSyncOperationEntity
import com.example.data.local.SafeHerDatabase
import com.example.data.local.SafetyAlertEntity
import com.example.data.local.SecurityPreferences
import com.example.data.local.SecurityPrefsStore
import com.example.data.supabase.JourneyLocationRow
import com.example.data.supabase.SafeHerSupabaseClient
import com.example.data.supabase.SavedRouteRow
import com.example.data.supabase.SupabaseConnectionCheckResult
import com.example.data.supabase.UserConsentRow
import com.example.data.supabase.UserSettingsRow
import com.example.data.supabase.toSupabaseRow
import com.example.features.maps.ActiveDownloadProgress
import com.example.features.maps.CrimeHeatPoint
import com.example.features.maps.OfflineMapCandidate
import com.example.features.maps.OfflineMapManager
import com.example.features.maps.RealGeoPoint
import com.example.features.maps.RealMapDataService
import com.example.features.maps.RealMapEngine
import com.example.features.maps.RealPlaceItem
import com.example.features.maps.RealRouteResult
import com.example.features.maps.RealSearchResult
import com.example.features.maps.RouteComparisonSummary
import com.example.features.maps.SafetyZoneArea
import com.example.features.maps.SafetyZoneEngine
import com.example.features.maps.StorageStats
import com.example.features.sos.duress.EmergencyBackgroundService
import com.example.features.sos.duress.PersistedEmergencySession
import com.example.features.sos.pin.DualPinConfigValidation
import com.example.features.sos.pin.DualPinManager
import com.example.features.sos.pin.DualPinVerifyResult
import com.example.workers.OfflineSyncCoordinator
import com.example.workers.OfflineSyncScheduler
import com.safeher.shared.emergency.EmergencyDeliveryEvent
import com.safeher.shared.emergency.EmergencyDeliveryLifecycle
import com.safeher.shared.emergency.EmergencyDeliveryState
import com.safeher.shared.sync.ConflictResolutionOutcome
import com.safeher.shared.sync.OfflineSyncConflictPolicy
import com.safeher.shared.sync.SyncConnectivityState
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.Calendar
import java.util.UUID

private const val VM_TAG = "SafeHerVM"

data class ActiveSosState(
    val active: Boolean = false,
    val incidentId: String? = null,
    val eventId: String = "",
    val packetId: String = "",
    val triggerType: String = "BUTTON",
    val emergencyType: String = "NORMAL", // NORMAL | DURESS
    val discreetMode: Boolean = false,
    val silentMode: Boolean = false,
    val elapsedSeconds: Int = 0,
    val deliveryStatus: String = "QUEUED_OFFLINE",
    val deliveryLifecycleState: EmergencyDeliveryState = EmergencyDeliveryState.CREATED,
    val deliveryFailureReason: String? = null,
    val manualAlertHandoffCompleted: Boolean = false,
    val locationAvailable: Boolean = false,
    val locationAccuracyMeters: Float = -1f,
    val meshHops: Int = 0,
    val relayedPeers: List<String> = emptyList(),
    val aiEmergencySummary: String = "",
    val generatingSummary: Boolean = false,
    val audioRecordingActive: Boolean = false
)

data class ActiveJourneyUiState(
    val active: Boolean = false,
    val paused: Boolean = false,
    val journeyId: String? = null,
    val originLabel: String = "Location unavailable",
    val destinationLabel: String = "",
    val selectedRoute: RealRouteResult? = null,
    val etaRemainingMin: Int = 0,
    val checkInCountdownSec: Int = 120,
    val checkInDue: Boolean = false,
    val missedCheckIns: Int = 0,
    val routeDeviated: Boolean = false,
    val delayedWarning: Boolean = false,
    val longStopDetected: Boolean = false,
    val sharedWithGuardians: Boolean = true,
    val autoSosEnabled: Boolean = true,
    val progressFraction: Float = 0.0f,
    val currentStepIndex: Int = 0,
    val startedAtMillis: Long = 0L
)

enum class CloudSyncMode {
    SYNCED,
    SYNCING,
    OFFLINE_LOCAL_ONLY,
    PERMISSION_ERROR,
    AUTH_REQUIRED,
    TRANSIENT_ERROR
}

data class CloudSyncStatus(
    val mode: CloudSyncMode = CloudSyncMode.SYNCED,
    val message: String? = null,
    val canRetry: Boolean = false
)

/**
 * Resolves a real, human-readable display name from profile/auth metadata:
 * 1. Explicit non-blank profile or Firebase display name (ignoring generic placeholders when email is available).
 * 2. Formatted email local-part (e.g., "don.sharma@gmail.com" -> "Don Sharma").
 * 3. SafeHer Member fallback (never "Friend" for signed-in users).
 */
fun resolveDisplayName(
    explicitName: String,
    email: String,
    isCloudSignedIn: Boolean
): String {
    val cleanExplicit = explicitName.trim()
    val isPlaceholder = cleanExplicit.equals("Friend", ignoreCase = true) ||
        cleanExplicit.equals("SafeHer Member", ignoreCase = true)
    if (cleanExplicit.isNotBlank() && (!isPlaceholder || email.isBlank())) {
        return cleanExplicit
    }
    val localPart = email.trim().substringBefore("@").trim()
    if (localPart.isNotBlank()) {
        val formatted = localPart
            .split('.', '_', '-', '+')
            .filter { it.isNotBlank() }
            .joinToString(" ") { token ->
                token.lowercase(Locale.ROOT).replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                }
            }
            .trim()
        if (formatted.isNotBlank()) {
            return formatted.take(80)
        }
    }
    return if (isCloudSignedIn) "SafeHer Member" else "Offline Safety Mode"
}

data class AiAssistantMessage(
    val id: String = UUID.randomUUID().toString(),
    val fromUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val offlineGenerated: Boolean = false
)

class SafeHerViewModel(
    private val appContext: Context,
    private val currentUserId: String
) : ViewModel() {

    private val cloudRepo = SafeHerCloudRepository(appContext)
    private val dao = SafeHerDatabase.getInstance(appContext).safeHerDao()
    private val prefsStore = SecurityPrefsStore(appContext)
    private val aiEngine = AiSafetyEngine()
    private val notificationHelper = SafeHerNotificationHelper(appContext)
    private val meshController = OfflineMeshController(
        context = appContext,
        onEmergencyRelayDetected = { detected ->
            viewModelScope.launch {
                val title = "Nearby SafeHer Emergency Relay Detected"
                val detail = "SafeHer beacon #${detected.incidentToken.take(6)} (${detected.distanceEstimate}, hop ${detected.hopCount}). Open Offline Emergency Mode to accept & forward."
                notificationHelper.postSafetyAlert(
                    category = "MESH",
                    title = title,
                    message = detail,
                    severity = "CRITICAL",
                    silent = false
                )
                logAlert(
                    category = "MESH",
                    title = title,
                    message = detail,
                    severity = "CRITICAL"
                )
            }
        }
    )
    private val meshProtocol = OfflineSosMeshProtocol()
    private val hardwareMonitor = SafetyHardwareMonitor(appContext)
    private val voiceAssistant = VoiceAndTtsAssistant(appContext)
    private val dualPinManager = DualPinManager(
        bruteForceProtector = AuthBruteForceProtector(
            layer2LockoutThreshold = 5,
            layer2LockoutDurationMs = 15L * 60L * 1000L,
            publicFailureMessage = "Incorrect 4-digit PIN. Please try again.",
            persistenceStore = com.example.core.EncryptedFileThrottleStore(appContext, "pin_4digit_throttle.enc")
        )
    )
    private val offlineMapManager = OfflineMapManager(appContext, dao)
    private val realMapService = RealMapDataService(appContext)
    private val storageRepo = SafeHerStorageRepository(appContext)
    val mediaUploadProgress: StateFlow<Map<String, MediaUploadProgress>> = storageRepo.uploadProgress
    private var lastPlacesQueryLat = 0.0
    private var lastPlacesQueryLng = 0.0
    private var lastReverseGeoLat = 0.0
    private var lastReverseGeoLng = 0.0
    private var lastLiveSharePushMs = 0L
    private var lastJourneyLocationPushMs = 0L
    private var activeJourneyCheckInMinutes = 5

    private val isCloudSignedIn: Boolean
        get() = currentUserId != "local_offline_user" &&
            runCatching { Firebase.auth.currentUser?.uid }.getOrNull() == currentUserId

    fun cancelMediaUpload(uploadId: String) {
        viewModelScope.launch { storageRepo.cancelUpload(uploadId) }
    }
    private val pinBruteForceProtector = AuthBruteForceProtector(
        publicFailureMessage = ValidationResult.GENERIC_PIN_ERROR,
        onAccountLocked = { _, _ ->
            viewModelScope.launch {
                logAlert(
                    category = "SECURITY",
                    title = "Safety PIN Temporarily Locked",
                    message = "5 consecutive failed PIN attempts detected. Verification locked for 15 minutes to protect your vault and SOS controls.",
                    severity = "WARNING"
                )
            }
        },
        persistenceStore = com.example.core.EncryptedFileThrottleStore(appContext, "pin_6digit_throttle.enc")
    )

    private val _cloudError = MutableStateFlow<String?>(null)
    val cloudError: StateFlow<String?> = _cloudError.asStateFlow()

    private val _cloudSyncStatus = MutableStateFlow(
        if (isCloudSignedIn) CloudSyncStatus(CloudSyncMode.SYNCED)
        else CloudSyncStatus(CloudSyncMode.OFFLINE_LOCAL_ONLY)
    )
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = _cloudSyncStatus.asStateFlow()

    private val _cloudConnectionCheck = MutableStateFlow<SupabaseConnectionCheckResult?>(null)
    val cloudConnectionCheck: StateFlow<SupabaseConnectionCheckResult?> = _cloudConnectionCheck.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _aiState = MutableStateFlow<AiAssessmentState>(AiAssessmentState.Idle)
    val aiState: StateFlow<AiAssessmentState> = _aiState.asStateFlow()

    private val _aiAssistantMessages = MutableStateFlow(
        listOf(
            AiAssistantMessage(
                fromUser = false,
                text = "Hi, I am your SafeHer AI Safety Assistant. Ask me anything about safe late-night travel, cab deviation steps, nearby safe havens, or women's legal rights (Zero FIR, 181, 112).",
                offlineGenerated = false
            )
        )
    )
    val aiAssistantMessages: StateFlow<List<AiAssistantMessage>> = _aiAssistantMessages.asStateFlow()

    private val _aiAssistantLoading = MutableStateFlow(false)
    val aiAssistantLoading: StateFlow<Boolean> = _aiAssistantLoading.asStateFlow()

    private val _activeSos = MutableStateFlow(ActiveSosState())
    val activeSos: StateFlow<ActiveSosState> = _activeSos.asStateFlow()
    private val sosActivationInFlight = AtomicBoolean(false)
    private val duressActivationInFlight = AtomicBoolean(false)

    private val _activeJourney = MutableStateFlow(ActiveJourneyUiState())
    val activeJourney: StateFlow<ActiveJourneyUiState> = _activeJourney.asStateFlow()

    private val _simulatedOffline = MutableStateFlow(false)
    val simulatedOffline: StateFlow<Boolean> = _simulatedOffline.asStateFlow()

    private val _offlineSyncDiagnosticState = MutableStateFlow<OfflineSyncDiagnosticState>(OfflineSyncDiagnosticState.Idle)
    val offlineSyncDiagnosticState: StateFlow<OfflineSyncDiagnosticState> = _offlineSyncDiagnosticState.asStateFlow()
    private val diagnosticRunner = OfflineQueueDiagnosticRunner(dao = dao, hardwareMonitor = hardwareMonitor)

    private val _voiceDistressHeard = MutableStateFlow<String?>(null)
    val voiceDistressHeard: StateFlow<String?> = _voiceDistressHeard.asStateFlow()

    val hardwareStatus: StateFlow<HardwareStatus> = hardwareMonitor.status
    val meshState: StateFlow<MeshEngineState> = meshController.state
    val aiCircuitHealth: StateFlow<CircuitHealthSnapshot> = aiEngine.circuitHealth
    val cloudCircuitHealth: StateFlow<CircuitHealthSnapshot> = cloudRepo.circuitHealth

    // Real GIS / Places / Routing StateFlows (zero static/predefined locations)
    private val _nearbyPlaces = MutableStateFlow<List<RealPlaceItem>>(emptyList())
    val nearbyPlaces: StateFlow<List<RealPlaceItem>> = _nearbyPlaces.asStateFlow()
    private val _placesLastUpdatedMs = MutableStateFlow<Long?>(null)
    val placesLastUpdatedMs: StateFlow<Long?> = _placesLastUpdatedMs.asStateFlow()
    private val _placesLoading = MutableStateFlow(false)
    val placesLoading: StateFlow<Boolean> = _placesLoading.asStateFlow()
    private val _placesError = MutableStateFlow<String?>(null)
    val placesError: StateFlow<String?> = _placesError.asStateFlow()

    private val _mapSearchResults = MutableStateFlow<List<RealSearchResult>>(emptyList())
    val mapSearchResults: StateFlow<List<RealSearchResult>> = _mapSearchResults.asStateFlow()
    private val _mapSearchLoading = MutableStateFlow(false)
    val mapSearchLoading: StateFlow<Boolean> = _mapSearchLoading.asStateFlow()
    private val _mapSearchError = MutableStateFlow<String?>(null)
    val mapSearchError: StateFlow<String?> = _mapSearchError.asStateFlow()

    private val _calculatedRoutes = MutableStateFlow<List<RealRouteResult>>(emptyList())
    val calculatedRoutes: StateFlow<List<RealRouteResult>> = _calculatedRoutes.asStateFlow()
    private val _selectedMapRoute = MutableStateFlow<RealRouteResult?>(null)
    val selectedMapRoute: StateFlow<RealRouteResult?> = _selectedMapRoute.asStateFlow()
    private val _routeLoading = MutableStateFlow(false)
    val routeLoading: StateFlow<Boolean> = _routeLoading.asStateFlow()
    private val _routeError = MutableStateFlow<String?>(null)
    val routeError: StateFlow<String?> = _routeError.asStateFlow()

    private val _selectedDestination = MutableStateFlow<RealGeoPoint?>(null)
    val selectedDestination: StateFlow<RealGeoPoint?> = _selectedDestination.asStateFlow()
    private val _selectedDestinationLabel = MutableStateFlow("")
    val selectedDestinationLabel: StateFlow<String> = _selectedDestinationLabel.asStateFlow()

    // Optimistic UI overlays merged on top of live Firestore streams with instant rollback on failure
    private val _optimisticProfile = MutableStateFlow(OptimisticProfileOverlay())
    private val _optimisticGuardians = MutableStateFlow(OptimisticGuardiansOverlay())
    private val _optimisticReports = MutableStateFlow(OptimisticReportsOverlay())
    private val _optimisticVolunteers = MutableStateFlow(OptimisticVolunteersOverlay())

    val securityPrefs: StateFlow<SecurityPreferences> = prefsStore.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SecurityPreferences())

    val offlinePackets: StateFlow<List<OfflineSosPacketEntity>> = dao.observeSosPackets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val localEvidence: StateFlow<List<LocalEvidenceEntity>> = dao.observeLocalEvidence()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val breadcrumbs: StateFlow<List<LocationBreadcrumbEntity>> = dao.observeBreadcrumbs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val alerts: StateFlow<List<SafetyAlertEntity>> = dao.observeAlerts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val offlineMapRegions: StateFlow<List<OfflineMapRegionEntity>> = offlineMapManager.regionsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val offlineMapStorageStats: StateFlow<StorageStats> = offlineMapManager.storageStats
    val activeOfflineMapDownload: StateFlow<ActiveDownloadProgress?> = offlineMapManager.activeDownload

    val offlineCommunityReports: StateFlow<List<OfflineCommunityReportEntity>> = dao.observeOfflineCommunityReports()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private fun buildFallbackAuthProfile(): UserProfile {
        val fbUser = if (isCloudSignedIn) runCatching { Firebase.auth.currentUser }.getOrNull() else null
        val email = fbUser?.email.orEmpty().trim()
        val derivedName = resolveDisplayName(
            explicitName = fbUser?.displayName.orEmpty(),
            email = email,
            isCloudSignedIn = isCloudSignedIn
        )
        return UserProfile(
            id = currentUserId,
            userId = currentUserId,
            fullName = derivedName,
            email = email,
            photoUri = fbUser?.photoUrl?.toString().orEmpty()
        )
    }

    val userProfile: StateFlow<UserProfile?> = combine(
        if (isCloudSignedIn) {
            cloudRepo.observeUserProfile()
                .onEach { profile ->
                    if (profile != null && _cloudSyncStatus.value.mode != CloudSyncMode.SYNCING) {
                        _cloudSyncStatus.value = CloudSyncStatus(CloudSyncMode.SYNCED)
                    }
                }
                .safeCloudFlow("Failed to sync user profile")
        } else {
            flowOf(buildFallbackAuthProfile())
        },
        _optimisticProfile
    ) { server, overlay ->
        val fallback = buildFallbackAuthProfile()
        val effectiveServer = if (server == null) {
            fallback
        } else {
            server.copy(
                fullName = server.fullName.trim().ifBlank { fallback.fullName },
                email = server.email.trim().ifBlank { fallback.email },
                photoUri = server.photoUri.trim().ifBlank { fallback.photoUri }
            )
        }
        overlay.merge(effectiveServer)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), buildFallbackAuthProfile())

    val guardians: StateFlow<List<TrustedGuardian>> = combine(
        if (isCloudSignedIn) {
            cloudRepo.observeGuardians()
                .onEach { list ->
                    if (list.isNotEmpty()) {
                        val now = System.currentTimeMillis()
                        dao.replaceCachedGuardians(
                            list.map { g ->
                                CachedGuardianEntity(
                                    guardianId = g.id,
                                    name = g.name,
                                    phone = g.phone,
                                    email = g.email,
                                    relation = g.relation,
                                    priority = g.priority,
                                    verified = g.verified,
                                    liveShareEnabled = g.liveShareEnabled,
                                    inviteStatus = g.inviteStatus,
                                    cachedAtMs = now
                                )
                            }
                        )
                    }
                }
                .safeCloudFlow("Failed to sync guardians")
        } else {
            flowOf(emptyList())
        },
        dao.observeCachedGuardians(),
        _optimisticGuardians
    ) { server, cached, overlay ->
        val base = if (server.isNotEmpty()) {
            server
        } else {
            cached.map { c ->
                TrustedGuardian(
                    id = c.guardianId,
                    name = c.name,
                    phone = c.phone,
                    email = c.email,
                    relation = c.relation,
                    priority = c.priority,
                    verified = c.verified,
                    liveShareEnabled = c.liveShareEnabled,
                    inviteStatus = c.inviteStatus
                )
            }
        }
        overlay.merge(base)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incidents: StateFlow<List<SosIncident>> = (
        if (isCloudSignedIn) {
            cloudRepo.observeIncidents().safeCloudFlow("Failed to sync incident history")
        } else {
            flowOf(emptyList())
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val journeys: StateFlow<List<SafeJourneyRecord>> = (
        if (isCloudSignedIn) {
            cloudRepo.observeJourneys().safeCloudFlow("Failed to sync journeys")
        } else {
            flowOf(emptyList())
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cloudEvidence: StateFlow<List<EvidenceMetadata>> = (
        if (isCloudSignedIn) {
            cloudRepo.observeEvidenceCloud().safeCloudFlow("Failed to sync evidence backups")
        } else {
            flowOf(emptyList())
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val unifiedEvidenceItems: StateFlow<List<EvidenceVaultItem>> = combine(
        localEvidence,
        cloudEvidence
    ) { local, cloud ->
        EvidenceVaultItem.mergeLocalAndCloud(local, cloud)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _evidenceVaultUiState = MutableStateFlow(EvidenceVaultUiState())
    val evidenceVaultUiState: StateFlow<EvidenceVaultUiState> = _evidenceVaultUiState.asStateFlow()

    private val _decryptedEvidencePreview = MutableStateFlow<DecryptedEvidencePreview?>(null)
    val decryptedEvidencePreview: StateFlow<DecryptedEvidencePreview?> = _decryptedEvidencePreview.asStateFlow()

    // Strictly in-memory session passphrase for portable PBKDF2 + AES-256-GCM cloud backups (never persisted to disk)
    @Volatile
    private var sessionVaultPassphrase: CharArray? = null

    val communityReports: StateFlow<List<CommunityReport>> = combine(
        if (isCloudSignedIn) {
            cloudRepo.observeCommunityReports()
                .onEach { list ->
                    if (list.isNotEmpty()) {
                        val now = System.currentTimeMillis()
                        dao.replaceCachedCommunityReports(
                            list.map { rep ->
                                CachedCommunityReportEntity(
                                    reportId = rep.id,
                                    authorUid = rep.authorUid,
                                    anonymous = rep.anonymous,
                                    reporterLabel = rep.reporterLabel,
                                    category = rep.category,
                                    severity = rep.severity,
                                    locationLabel = rep.locationLabel,
                                    latitude = rep.latitude,
                                    longitude = rep.longitude,
                                    hasRealCoordinates = rep.hasRealCoordinates,
                                    mapX = rep.mapX,
                                    mapY = rep.mapY,
                                    description = rep.description,
                                    hasEvidencePhoto = rep.hasEvidencePhoto,
                                    mediaUrl = rep.mediaUrl,
                                    status = rep.status,
                                    createdAtMs = (rep.createdAt?.seconds ?: 0L) * 1000L,
                                    cachedAtMs = now
                                )
                            }
                        )
                    }
                }
                .safeCloudFlow("Failed to sync community reports")
        } else {
            flowOf(emptyList())
        },
        dao.observeCachedCommunityReports(),
        _optimisticReports,
        offlineCommunityReports
    ) { server, cached, overlay, localPending ->
        val base = if (server.isNotEmpty()) {
            server
        } else {
            cached.map { c ->
                CommunityReport(
                    id = c.reportId,
                    authorUid = c.authorUid,
                    visibility = "COMMUNITY",
                    anonymous = c.anonymous,
                    reporterLabel = c.reporterLabel,
                    category = c.category,
                    severity = c.severity,
                    locationLabel = c.locationLabel,
                    mapX = c.mapX,
                    mapY = c.mapY,
                    latitude = c.latitude,
                    longitude = c.longitude,
                    hasRealCoordinates = c.hasRealCoordinates,
                    description = c.description,
                    hasEvidencePhoto = c.hasEvidencePhoto,
                    mediaUrl = c.mediaUrl,
                    status = c.status,
                    createdAt = if (c.createdAtMs > 0L) Timestamp(c.createdAtMs / 1000L, 0) else null
                )
            }
        }
        val merged = overlay.merge(base).toMutableList()
        val existingLocs = merged.map { "${it.category}:${it.locationLabel.lowercase()}" }.toSet()
        localPending.filter { !it.syncedToCloud }.forEach { offline ->
            val key = "${offline.category}:${offline.locationLabel.lowercase()}"
            if (key !in existingLocs) {
                val hasValidCoords = RealMapEngine.isUsableRealCoordinate(offline.latitude, offline.longitude)
                merged.add(
                    0,
                    CommunityReport(
                        id = offline.reportId,
                        authorUid = currentUserId,
                        visibility = "COMMUNITY",
                        anonymous = offline.anonymous,
                        reporterLabel = "${offline.reporterLabel} (Queued Offline)",
                        category = offline.category,
                        severity = offline.severity,
                        locationLabel = offline.locationLabel,
                        mapX = offline.mapX,
                        mapY = offline.mapY,
                        latitude = if (hasValidCoords) offline.latitude else 0.0,
                        longitude = if (hasValidCoords) offline.longitude else 0.0,
                        hasRealCoordinates = hasValidCoords,
                        description = offline.description,
                        hasEvidencePhoto = offline.hasEvidencePhoto,
                        status = "OPEN",
                        createdAt = Timestamp(offline.createdAtMs / 1000L, 0)
                    )
                )
            }
        }
        merged
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val volunteers: StateFlow<List<VolunteerProfile>> = combine(
        if (isCloudSignedIn) {
            cloudRepo.observeVolunteers().safeCloudFlow("Failed to sync nearby volunteers")
        } else {
            flowOf(emptyList())
        },
        _optimisticVolunteers
    ) { server, overlay -> overlay.merge(server) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myEmergencyEvents: StateFlow<List<EmergencyEventRecord>> = (
        if (isCloudSignedIn) {
            cloudRepo.observeMyEmergencyEvents().safeCloudFlow("Failed to sync emergency events")
        } else {
            flowOf(emptyList())
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val myLocationShare: StateFlow<LiveLocationShare?> = (
        if (isCloudSignedIn) {
            cloudRepo.observeMyLocationShare().safeCloudFlow("Failed to sync live location share")
        } else {
            flowOf(null)
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val incomingLocationShares: StateFlow<List<LiveLocationShare>> = (
        if (isCloudSignedIn) {
            cloudRepo.observeSharedWithMeLocations().safeCloudFlow("Failed to sync incoming location shares")
        } else {
            flowOf(emptyList())
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val assistanceRequests: StateFlow<List<CommunityAssistanceRequest>> = combine(
        if (isCloudSignedIn) {
            cloudRepo.observeOutgoingAssistanceRequests().safeCloudFlow("Failed to sync outgoing assistance requests")
        } else {
            flowOf(emptyList())
        },
        if (isCloudSignedIn) {
            cloudRepo.observeIncomingAssistanceRequests().safeCloudFlow("Failed to sync incoming assistance requests")
        } else {
            flowOf(emptyList())
        }
    ) { outgoing, incoming ->
        (outgoing + incoming)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val incomingEmergencyAlerts: StateFlow<List<EmergencyEventRecord>> = (
        if (isCloudSignedIn) {
            cloudRepo.observeEmergencyEventsForRecipient()
                .safeCloudFlow("Failed to sync incoming emergency alerts")
        } else {
            flowOf(emptyList())
        }
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val crimeHeatmapPoints: StateFlow<List<CrimeHeatPoint>> = combine(
        communityReports,
        myEmergencyEvents,
        incomingEmergencyAlerts
    ) { reports, events, incoming ->
        RealMapEngine.computeCrimeHeatmapPoints(reports, (events + incoming).distinctBy { it.id })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val safetyAreas: StateFlow<List<SafetyAreaRecord>> = combine(
        if (isCloudSignedIn) {
            cloudRepo.observeSafetyAreas()
                .onEach { list ->
                    if (list.isNotEmpty()) {
                        val now = System.currentTimeMillis()
                        dao.replaceCachedSafetyAreas(
                            list.map { area ->
                                CachedSafetyAreaEntity(
                                    areaId = area.areaId.ifBlank { area.id },
                                    name = area.name,
                                    centerLat = area.centerLat,
                                    centerLng = area.centerLng,
                                    radiusMeters = area.radiusMeters,
                                    baselineScore = area.baselineScore,
                                    riskClassification = area.source,
                                    confidenceLevel = area.confidenceLevel,
                                    verifiedSafePlacesCount = area.verifiedSafePlacesCount,
                                    emergencyServicesCount = area.emergencyServicesCount,
                                    recentReportsCount = area.recentReportsCount,
                                    highSeverityReportsCount = area.highSeverityReportsCount,
                                    dataSampleCount = area.dataSampleCount,
                                    verified = area.verified,
                                    updatedAtMs = area.updatedAt?.toDate()?.time ?: now,
                                    cachedAtMs = now
                                )
                            }
                        )
                    }
                }
                .safeCloudFlow("Failed to sync safety areas")
        } else {
            flowOf(emptyList())
        },
        dao.observeCachedSafetyAreas()
    ) { server, cached ->
        if (server.isNotEmpty()) {
            server
        } else {
            cached.map { c ->
                SafetyAreaRecord(
                    id = c.areaId,
                    areaId = c.areaId,
                    visibility = "COMMUNITY",
                    name = c.name,
                    centerLat = c.centerLat,
                    centerLng = c.centerLng,
                    radiusMeters = c.radiusMeters,
                    baselineScore = c.baselineScore,
                    source = c.riskClassification.ifBlank { "FIRESTORE_AGGREGATE" },
                    confidenceLevel = c.confidenceLevel,
                    verifiedSafePlacesCount = c.verifiedSafePlacesCount,
                    emergencyServicesCount = c.emergencyServicesCount,
                    recentReportsCount = c.recentReportsCount,
                    highSeverityReportsCount = c.highSeverityReportsCount,
                    dataSampleCount = c.dataSampleCount,
                    verified = c.verified,
                    updatedAt = if (c.updatedAtMs > 0L) Timestamp(c.updatedAtMs / 1000L, 0) else null
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val verifiedSafePlaces: StateFlow<List<VerifiedSafePlaceRecord>> = combine(
        if (isCloudSignedIn) {
            cloudRepo.observeVerifiedSafePlaces()
                .onEach { list ->
                    if (list.isNotEmpty()) {
                        val now = System.currentTimeMillis()
                        dao.replaceCachedSafePlacesBySource(
                            source = "FIRESTORE",
                            places = list.map { p ->
                                CachedSafePlaceEntity(
                                    placeId = "fs_${p.placeId.ifBlank { p.id }}",
                                    name = p.name,
                                    type = p.category.ifBlank { "VERIFIED_SAFE_PLACE" },
                                    phone = p.phone,
                                    address = p.address,
                                    latitude = p.latitude,
                                    longitude = p.longitude,
                                    open24x7 = p.open24x7,
                                    verifiedSource = p.verified,
                                    source = "FIRESTORE",
                                    cachedAtMs = now
                                )
                            }
                        )
                    }
                }
                .safeCloudFlow("Failed to sync verified safe places")
        } else {
            flowOf(emptyList())
        },
        dao.observeCachedSafePlaces()
    ) { server, cached ->
        if (server.isNotEmpty()) {
            server
        } else {
            cached.filter { it.source == "FIRESTORE" && it.verifiedSource }.map { c ->
                VerifiedSafePlaceRecord(
                    id = c.placeId.removePrefix("fs_"),
                    placeId = c.placeId.removePrefix("fs_"),
                    visibility = "PUBLIC",
                    name = c.name,
                    category = c.type,
                    phone = c.phone,
                    address = c.address,
                    latitude = c.latitude,
                    longitude = c.longitude,
                    open24x7 = c.open24x7,
                    verified = c.verifiedSource
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val mergedNearbySafePlaces: StateFlow<List<RealPlaceItem>> = combine(
        hardwareStatus,
        breadcrumbs,
        nearbyPlaces,
        verifiedSafePlaces,
        communityReports
    ) { hw, crumbs, osmPlaces, cloudVerified, reports ->
        val anchorLat = if (hw.locationAvailable && RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)) {
            hw.latitude
        } else {
            crumbs.firstOrNull { RealMapEngine.isUsableRealCoordinate(it.latitude, it.longitude) }?.latitude ?: 0.0
        }
        val anchorLng = if (hw.locationAvailable && RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)) {
            hw.longitude
        } else {
            crumbs.firstOrNull { RealMapEngine.isUsableRealCoordinate(it.latitude, it.longitude) }?.longitude ?: 0.0
        }
        SafetyZoneEngine.mergeNearbySafeLocations(
            originLat = anchorLat,
            originLng = anchorLng,
            osmPlaces = osmPlaces,
            verifiedCloudPlaces = cloudVerified,
            communityReports = reports
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val defaultSafetyZones: StateFlow<List<SafetyZoneArea>> = combine(
        combine(hardwareStatus, breadcrumbs, placesLastUpdatedMs) { hw, crumbs, updatedMs ->
            Triple(hw, crumbs, updatedMs)
        },
        combine(safetyAreas, communityReports, myEmergencyEvents, incomingEmergencyAlerts, mergedNearbySafePlaces) { areas, reports, myEv, incEv, places ->
            SafetyZoneInputs(
                areas = areas,
                reports = reports,
                activeEvents = (myEv + incEv).distinctBy { it.id },
                safePlaces = places
            )
        }
    ) { (hw, crumbs, placesUpdatedMs), inputs ->
        val anchorLat = if (hw.locationAvailable && RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)) {
            hw.latitude
        } else {
            crumbs.firstOrNull { RealMapEngine.isUsableRealCoordinate(it.latitude, it.longitude) }?.latitude ?: Double.NaN
        }
        val anchorLng = if (hw.locationAvailable && RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)) {
            hw.longitude
        } else {
            crumbs.firstOrNull { RealMapEngine.isUsableRealCoordinate(it.latitude, it.longitude) }?.longitude ?: Double.NaN
        }
        if (anchorLat.isNaN() || anchorLng.isNaN()) {
            emptyList()
        } else {
            SafetyZoneEngine.computeSafetyZonesAround(
                anchorLat = anchorLat,
                anchorLng = anchorLng,
                safetyAreas = inputs.areas,
                reports = inputs.reports,
                activeEvents = inputs.activeEvents,
                safePlaces = inputs.safePlaces,
                placesLastUpdatedMs = placesUpdatedMs,
                isOfflineMode = !hw.online
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val routeComparison: StateFlow<RouteComparisonSummary?> = calculatedRoutes
        .map { routes -> SafetyZoneEngine.buildRouteComparison(routes) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private data class SafetyZoneInputs(
        val areas: List<SafetyAreaRecord>,
        val reports: List<CommunityReport>,
        val activeEvents: List<EmergencyEventRecord>,
        val safePlaces: List<RealPlaceItem>
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeIncidentAcknowledgments: StateFlow<List<EmergencyAcknowledgmentRecord>> = _activeSos
        .flatMapLatest { sos ->
            val targetId = sos.eventId.ifBlank { sos.incidentId.orEmpty() }
            if (isCloudSignedIn && sos.active && targetId.isNotBlank()) {
                cloudRepo.observeEmergencyAcknowledgments(targetId)
                    .safeCloudFlow("Failed to sync emergency acknowledgments")
            } else {
                flowOf(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingOfflineSosCount: StateFlow<Int> = offlinePackets
        .map { pkts ->
            pkts.count { !it.syncedToCloud && it.triggerType != OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val pendingOfflineSyncCount: StateFlow<Int> = combine(
        offlinePackets,
        localEvidence,
        offlineCommunityReports,
        dao.observePendingSyncOperationsCount(currentUserId)
    ) { pkts, evs, reps, pendingOps ->
        pkts.count { !it.syncedToCloud && it.triggerType != OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE } +
            evs.count { !it.syncedToCloud } +
            reps.count { !it.syncedToCloud } +
            pendingOps
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val syncConnectivityState: StateFlow<SyncConnectivityState> = combine(
        hardwareStatus,
        pendingOfflineSyncCount,
        securityPrefs
    ) { hw, pending, prefs ->
        when {
            !hw.online -> SyncConnectivityState.OFFLINE
            prefs.lastSyncError.isNotBlank() && pending > 0 -> SyncConnectivityState.SYNC_FAILED
            pending > 0 -> SyncConnectivityState.SYNCHRONIZING
            else -> SyncConnectivityState.ONLINE
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SyncConnectivityState.ONLINE)

    private var sosTimerJob: Job? = null
    private var journeyTimerJob: Job? = null

    init {
        bootstrapSession()
        viewModelScope.launch {
            offlineMapManager.statusBanner.collect { msg ->
                if (!msg.isNullOrBlank()) {
                    _bannerMessage.value = msg
                    offlineMapManager.clearStatusBanner()
                }
            }
        }
    }

    // --- OFFLINE MAPS MANAGEMENT ---
    suspend fun searchOfflineMapLocations(query: String, radiusKm: Double): List<OfflineMapCandidate> {
        return offlineMapManager.searchLocations(
            query = query,
            isOnline = hardwareStatus.value.online,
            radiusKm = radiusKm
        )
    }

    fun startOfflineMapDownload(candidate: OfflineMapCandidate) {
        offlineMapManager.startOrResumeDownload(candidate, isOnline = hardwareStatus.value.online)
    }

    fun resumeOfflineMapRegion(region: OfflineMapRegionEntity) {
        offlineMapManager.resumeSavedRegion(region, isOnline = hardwareStatus.value.online)
    }

    fun pauseOfflineMapDownload() {
        offlineMapManager.pauseDownload()
    }

    fun cancelOfflineMapDownload() {
        offlineMapManager.cancelDownload()
    }

    fun setActiveOfflineMapRegion(regionId: String) {
        offlineMapManager.setActiveRegion(regionId)
    }

    fun deleteOfflineMapRegion(regionId: String) {
        offlineMapManager.deleteRegion(regionId)
    }

    fun resolveOfflineMapTileFile(regionId: String, z: Int, x: Int, y: Int): File? {
        return offlineMapManager.resolveLocalTileFile(regionId, z, x, y)
    }

    fun clearCachedAppData() {
        offlineMapManager.clearTemporaryCache()
        RenderedFragmentCache.shared.invalidateAll()
        showMessage("Cleared temporary cache and refreshed available storage.")
    }

    private fun <T> Flow<T>.safeCloudFlow(fallbackMessage: String): Flow<T> = catch { error ->
        if (error is CancellationException) throw error
        if (!isCloudSignedIn) return@catch
        val isOnline = hardwareStatus.value.online && !OfflineSyncCoordinator.simulatedOfflineMode
        val mapped = FirebaseErrorMapper.mapCloudError(
            error = error,
            isDeviceOnline = isOnline,
            fallback = fallbackMessage
        )
        SafeHerSecurityLogger.logInternalError("CLOUD_SYNC", fallbackMessage, error)
        when (mapped.category) {
            FirebaseErrorCategory.NETWORK_OFFLINE -> {
                // Offline or transient connectivity issue: never show permission errors or spam snackbars.
                _cloudSyncStatus.value = CloudSyncStatus(
                    mode = CloudSyncMode.OFFLINE_LOCAL_ONLY,
                    message = mapped.userMessage,
                    canRetry = true
                )
            }
            FirebaseErrorCategory.FAILED_PRECONDITION -> {
                // Secondary index still building or query precondition; keep local features quiet and usable.
                if (_cloudSyncStatus.value.mode == CloudSyncMode.SYNCED) {
                    _cloudSyncStatus.value = CloudSyncStatus(
                        mode = CloudSyncMode.TRANSIENT_ERROR,
                        message = mapped.userMessage,
                        canRetry = true
                    )
                }
            }
            FirebaseErrorCategory.PERMISSION_DENIED -> {
                _cloudSyncStatus.value = CloudSyncStatus(
                    mode = CloudSyncMode.PERMISSION_ERROR,
                    message = mapped.userMessage,
                    canRetry = true
                )
            }
            FirebaseErrorCategory.UNAUTHENTICATED -> {
                _cloudSyncStatus.value = CloudSyncStatus(
                    mode = CloudSyncMode.AUTH_REQUIRED,
                    message = mapped.userMessage,
                    canRetry = false
                )
            }
            else -> {
                _cloudSyncStatus.value = CloudSyncStatus(
                    mode = CloudSyncMode.TRANSIENT_ERROR,
                    message = mapped.userMessage,
                    canRetry = true
                )
            }
        }
    }

    private fun bootstrapSession() {
        viewModelScope.launch {
            val prefs = prefsStore.prefsFlow.first()

            // 1. Load local offline state & start real continuous GPS + hardware monitoring
            val lastLoc = dao.getLastKnownLocation()
            // Hydrate cached Overpass emergency locations from Room immediately for offline/instant Safe Areas
            val cachedOverpass = dao.getCachedSafePlacesBySource("OVERPASS")
            if (cachedOverpass.isNotEmpty() && _nearbyPlaces.value.isEmpty()) {
                val originLat = lastLoc?.latitude ?: 0.0
                val originLng = lastLoc?.longitude ?: 0.0
                val hasOrigin = RealMapEngine.isUsableRealCoordinate(originLat, originLng)
                _nearbyPlaces.value = cachedOverpass.map { c ->
                    val dist = if (hasOrigin) RealMapEngine.haversineMeters(originLat, originLng, c.latitude, c.longitude) else 0.0
                    RealPlaceItem(
                        id = c.placeId,
                        name = c.name,
                        type = c.type,
                        phone = c.phone,
                        address = c.address,
                        latitude = c.latitude,
                        longitude = c.longitude,
                        distanceMeters = dist,
                        etaMinutes = RealMapEngine.estimateWalkingEtaMinutes(dist),
                        open24x7 = c.open24x7,
                        verifiedSource = c.verifiedSource
                    )
                }.sortedBy { it.distanceMeters }
                _placesLastUpdatedMs.value = cachedOverpass.maxOfOrNull { it.cachedAtMs }
            }
            hardwareMonitor.refreshLocation(
                fallbackLat = lastLoc?.latitude,
                fallbackLng = lastLoc?.longitude,
                fallbackLabel = lastLoc?.locationLabel
            )
            startContinuousRealGpsTracking()
            val initialHw = hardwareMonitor.status.value
            if (initialHw.locationAvailable && RealMapEngine.isUsableRealCoordinate(initialHw.latitude, initialHw.longitude)) {
                handleRealGpsUpdate(initialHw.latitude, initialHw.longitude, initialHw.locationAccuracyMeters)
            }

            // Sync BLE relay opt-in preference with native controller
            meshController.setRelayOptIn(prefs.bleRelayOptIn)

            // Restore any persisted active emergency session (Normal or Discreet Duress) across restarts
            val persisted = PersistedEmergencySession.deserialize(prefs.activeEmergencySnapshot)
            if (persisted.active) {
                val elapsedSec = ((System.currentTimeMillis() - persisted.startedAtMillis) / 1000L)
                    .toInt().coerceAtLeast(0)
                val isDuress = persisted.emergencyType == "DURESS"
                val (hops, peers) = meshController.broadcastSosBeacon(
                    packetId = persisted.packetId,
                    fieldTestMode = prefs.fieldTestMode,
                    isDuress = isDuress
                )
                val unsyncedIds = dao.getUnsyncedSosPackets().map { it.packetId }.toSet()
                val restoredSynced = persisted.packetId !in unsyncedIds && hardwareMonitor.status.value.online && isCloudSignedIn
                val restoredDeliveryStatus = when {
                    restoredSynced -> "SYNCED_CLOUD"
                    hops > 0 -> "RELAYED_MESH"
                    else -> "QUEUED_OFFLINE"
                }
                val restoredLifecycleState = when {
                    restoredSynced -> EmergencyDeliveryState.SUBMITTED_TO_BACKEND
                    else -> EmergencyDeliveryState.PENDING_SYNC
                }
                _activeSos.value = ActiveSosState(
                    active = true,
                    // `users/{uid}/incidents/{docId}` uses `packetId` as its deterministic document ID,
                    // whereas `emergency_events/{eventId}` uses `persisted.incidentId`.
                    incidentId = persisted.packetId.ifBlank { persisted.incidentId },
                    eventId = persisted.incidentId,
                    packetId = persisted.packetId,
                    triggerType = if (isDuress) "DURESS_PIN" else "BUTTON",
                    emergencyType = persisted.emergencyType,
                    discreetMode = persisted.discreetUiMode,
                    silentMode = isDuress || prefs.silentSosDefault,
                    elapsedSeconds = elapsedSec,
                    deliveryStatus = restoredDeliveryStatus,
                    deliveryLifecycleState = restoredLifecycleState,
                    locationAvailable = persisted.locationAvailable,
                    locationAccuracyMeters = persisted.locationAccuracyMeters,
                    meshHops = hops,
                    relayedPeers = peers
                )
                startActiveEmergencyMonitorLoop(
                    eventId = persisted.incidentId,
                    discreetMode = persisted.discreetUiMode
                )
            }

            hardwareMonitor.startMonitoring(
                shakeEnabled = prefs.shakeSosEnabled,
                onShakeDetected = {
                    if (!_activeSos.value.active) {
                        triggerSos(triggerType = "SHAKE", silentMode = prefs.silentSosDefault)
                    }
                },
                onOnlineRestored = {
                    if (isCloudSignedIn) {
                        retryCloudSync(userInitiated = false)
                    } else {
                        syncPendingOfflineData()
                    }
                }
            )

            // Check low battery alert
            val battery = hardwareMonitor.refreshBattery()
            if (battery <= 15 && prefs.lowBatteryWarningEnabled) {
                logAlert(
                    category = "BATTERY",
                    title = "Low Battery Safety Warning ($battery%)",
                    message = "Last known location cached offline. Enable Offline Mesh & inform Priority-1 guardian.",
                    severity = "WARNING"
                )
            }

            // Record initial breadcrumb if none exists
            if (lastLoc == null) {
                val hw = hardwareMonitor.status.value
                dao.insertBreadcrumb(
                    LocationBreadcrumbEntity(
                        latitude = hw.latitude,
                        longitude = hw.longitude,
                        accuracyMeters = 18f,
                        locationLabel = hw.locationLabel,
                        source = hw.gpsSource
                    )
                )
            }

            // 2. Run cloud profile bootstrap, FCM token sync, & offline queue sync asynchronously when online
            val user = runCatching { Firebase.auth.currentUser }.getOrNull()
            if (user != null && user.uid == currentUserId && hardwareMonitor.status.value.online) {
                viewModelScope.launch {
                    val ensuredName = resolveDisplayName(
                        explicitName = user.displayName.orEmpty(),
                        email = user.email.orEmpty(),
                        isCloudSignedIn = true
                    )
                    val res = cloudRepo.ensureUserProfile(
                        fullName = ensuredName,
                        email = user.email.orEmpty(),
                        phone = prefs.cachedPhone,
                        photoUri = user.photoUrl?.toString().orEmpty()
                    )
                    if (res.isSuccess) {
                        _cloudSyncStatus.value = CloudSyncStatus(CloudSyncMode.SYNCED)
                    } else {
                        val mapped = FirebaseErrorMapper.mapFirestoreError(
                            error = res.exceptionOrNull(),
                            isDeviceOnline = hardwareMonitor.status.value.online
                        )
                        if (mapped.category == FirebaseErrorCategory.PERMISSION_DENIED) {
                            _cloudSyncStatus.value = CloudSyncStatus(
                                mode = CloudSyncMode.PERMISSION_ERROR,
                                message = mapped.userMessage,
                                canRetry = true
                            )
                        }
                    }
                    syncCurrentFcmToken()
                    verifyCloudConnectionNow(userInitiated = false)
                }
            }
            syncPendingOfflineData()
        }
    }

    fun verifyCloudConnectionNow(userInitiated: Boolean = true) {
        viewModelScope.launch {
            val isOnline = hardwareMonitor.status.value.online && !OfflineSyncCoordinator.simulatedOfflineMode
            val check = cloudRepo.verifyConnection(isDeviceOnline = isOnline)
            _cloudConnectionCheck.value = check
            if (userInitiated) {
                showMessage(check.statusMessage)
            }
        }
    }

    fun retryCloudSync(userInitiated: Boolean = true) {
        if (!isCloudSignedIn) {
            _cloudSyncStatus.value = CloudSyncStatus(CloudSyncMode.OFFLINE_LOCAL_ONLY)
            return
        }
        val isOnline = hardwareMonitor.status.value.online && !OfflineSyncCoordinator.simulatedOfflineMode
        if (!isOnline) {
            _cloudSyncStatus.value = CloudSyncStatus(
                mode = CloudSyncMode.OFFLINE_LOCAL_ONLY,
                message = FirebaseErrorMapper.MSG_NETWORK_OFFLINE,
                canRetry = true
            )
            if (userInitiated) {
                showMessage(FirebaseErrorMapper.MSG_NETWORK_OFFLINE)
            }
            return
        }
        viewModelScope.launch {
            _cloudSyncStatus.value = CloudSyncStatus(
                mode = CloudSyncMode.SYNCING,
                message = "Syncing your safety data...",
                canRetry = false
            )
            val user = runCatching { Firebase.auth.currentUser }.getOrNull()
            if (user == null || user.uid != currentUserId) {
                _cloudSyncStatus.value = CloudSyncStatus(
                    mode = CloudSyncMode.AUTH_REQUIRED,
                    message = FirebaseErrorMapper.MSG_UNAUTHENTICATED,
                    canRetry = false
                )
                return@launch
            }
            val prefs = prefsStore.prefsFlow.first()
            val ensuredName = resolveDisplayName(
                explicitName = user.displayName.orEmpty(),
                email = user.email.orEmpty(),
                isCloudSignedIn = true
            )
            val profileRes = cloudRepo.ensureUserProfile(
                fullName = ensuredName,
                email = user.email.orEmpty(),
                phone = prefs.cachedPhone,
                photoUri = user.photoUrl?.toString().orEmpty()
            )
            syncCurrentFcmToken()
            syncPendingOfflineDataNow()
            if (profileRes.isSuccess) {
                _cloudError.value = null
                _cloudSyncStatus.value = CloudSyncStatus(CloudSyncMode.SYNCED)
                if (userInitiated) {
                    showMessage("Cloud sync is up to date.")
                }
            } else {
                val mapped = FirebaseErrorMapper.mapFirestoreError(
                    error = profileRes.exceptionOrNull(),
                    isDeviceOnline = hardwareMonitor.status.value.online
                )
                val nextMode = when (mapped.category) {
                    FirebaseErrorCategory.NETWORK_OFFLINE -> CloudSyncMode.OFFLINE_LOCAL_ONLY
                    FirebaseErrorCategory.PERMISSION_DENIED -> CloudSyncMode.PERMISSION_ERROR
                    FirebaseErrorCategory.UNAUTHENTICATED -> CloudSyncMode.AUTH_REQUIRED
                    else -> CloudSyncMode.TRANSIENT_ERROR
                }
                _cloudSyncStatus.value = CloudSyncStatus(
                    mode = nextMode,
                    message = mapped.userMessage,
                    canRetry = nextMode != CloudSyncMode.AUTH_REQUIRED
                )
            }
        }
    }

    fun syncCurrentFcmToken() {
        if (!isCloudSignedIn) return
        viewModelScope.launch {
            runCatching {
                SafeHerFirebaseMessagingService.ensureChannels(appContext)
                val token = FirebaseMessaging.getInstance().token.await()
                if (token.isNotBlank()) {
                    val deviceId = SafeHerFirebaseMessagingService.stableDeviceId(appContext)
                    cloudRepo.registerFcmToken(
                        token = token,
                        deviceId = deviceId,
                        platform = "ANDROID"
                    )
                }
            }
        }
    }

    suspend fun clearFcmTokenBeforeSignOut() {
        runCatching { SafeHerSupabaseClient.disconnectRealtime() }
        if (!isCloudSignedIn) return
        runCatching {
            val deviceId = SafeHerFirebaseMessagingService.stableDeviceId(appContext)
            cloudRepo.removeFcmToken(deviceId)
        }
    }

    fun acknowledgeCloudNotification(notificationId: String) {
        if (!isCloudSignedIn || notificationId.isBlank()) return
        viewModelScope.launch {
            cloudRepo.acknowledgeNotification(notificationId)
        }
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun clearCloudError() {
        _cloudError.value = null
    }

    fun showMessage(msg: String) {
        _bannerMessage.value = msg
    }

    // --- CONNECTIVITY & FIELD TEST CONTROLS ---
    fun toggleSimulatedOffline(offline: Boolean) {
        _simulatedOffline.value = offline
        OfflineSyncCoordinator.simulatedOfflineMode = offline
        hardwareMonitor.simulateOfflineToggle(offline)
        viewModelScope.launch {
            logAlert(
                category = "MESH",
                title = if (offline) "Diagnostic: Simulated Offline Active" else "Diagnostic: Network Restored",
                message = if (offline) {
                    "Simulated offline mode active. Cloud sync is paused so emergency events queue locally in Room."
                } else {
                    "Simulated offline cleared. Flushing any queued offline emergency packets & evidence metadata."
                },
                severity = if (offline) "WARNING" else "SUCCESS"
            )
            if (!offline) {
                syncPendingOfflineData()
                if (isCloudSignedIn && pendingOfflineSyncCount.value > 0) {
                    OfflineSyncScheduler.enqueueWhenConnected(appContext)
                }
            }
        }
    }

    fun runOfflineQueueSyncDiagnostic() {
        if (_offlineSyncDiagnosticState.value is OfflineSyncDiagnosticState.Running) return
        viewModelScope.launch {
            _offlineSyncDiagnosticState.value = OfflineSyncDiagnosticState.Running("Starting offline queue diagnostic...")
            val result = diagnosticRunner.runDiagnostic(
                isCloudSignedIn = isCloudSignedIn,
                onSimulatedOfflineChanged = { simOffline -> _simulatedOffline.value = simOffline },
                onFlushRealPendingQueue = { syncPendingOfflineDataNow() },
                onProgress = { step ->
                    _offlineSyncDiagnosticState.value = OfflineSyncDiagnosticState.Running(step)
                }
            )
            _offlineSyncDiagnosticState.value = result
            logAlert(
                category = "MESH",
                title = if (result.passed) "Offline Queue Diagnostic Passed" else "Offline Queue Diagnostic Warning",
                message = result.summary,
                severity = if (result.passed) "SUCCESS" else "WARNING"
            )
            showMessage(result.summary)
        }
    }

    fun resetOfflineSyncDiagnostic() {
        _offlineSyncDiagnosticState.value = OfflineSyncDiagnosticState.Idle
    }

    fun setFieldTestMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setFieldTestMode(enabled)
            meshController.setFieldTestMode(enabled)
            showMessage(
                if (enabled) "Field Test / Relay Simulator enabled" else "Hardware-only BLE & Wi-Fi Direct mode"
            )
        }
    }

    fun scanOfflineMeshPeers() {
        val testMode = securityPrefs.value.fieldTestMode
        meshController.startNearbyDiscovery(fieldTestMode = testMode)
        viewModelScope.launch {
            logAlert(
                category = "MESH",
                title = "Offline Peer Discovery Started",
                message = "Scanning Bluetooth LE & Wi-Fi Direct for nearby SafeHer relays and helpers.",
                severity = "INFO"
            )
        }
    }

    fun stopOfflineMesh() {
        meshController.stopMeshOperations()
    }

    fun connectToMeshPeer(peer: MeshPeerDevice) {
        val newlyConnected = meshController.connectToPeer(peer)
        viewModelScope.launch {
            if (newlyConnected) {
                logAlert(
                    category = "MESH",
                    title = "Nearby Mesh Relay Paired",
                    message = "Connected to ${peer.name} (${peer.transport}, ${peer.distanceEstimate}) for offline SOS forwarding.",
                    severity = "SUCCESS"
                )
            }
            showMessage("Relay linked with ${peer.name} [${peer.transport}].")
        }
    }

    fun disconnectMeshPeer(peer: MeshPeerDevice) {
        meshController.disconnectFromPeer(peer)
        showMessage("Disconnected from ${peer.name}.")
    }

    fun refreshBleCapabilities() {
        meshController.refreshRadioCapabilities()
    }

    fun setBleRelayOptIn(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setBleRelayOptIn(enabled)
            meshController.setRelayOptIn(enabled)
            if (enabled) {
                meshController.startNearbyDiscovery(fieldTestMode = securityPrefs.value.fieldTestMode)
            }
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
            persistUserConsentToCloudOrQueue(consentType = "BLE_MESH_RELAY", granted = enabled)
            showMessage(
                if (enabled) {
                    "Bluetooth emergency relay enabled. SafeHer will alert you to verified nearby beacons."
                } else {
                    "Bluetooth emergency relay opt-in disabled."
                }
            )
        }
    }

    fun acceptAndForwardBleRelay(incidentToken: String) {
        val forwarded = meshController.acceptAndForwardRelay(incidentToken)
        if (forwarded == null) {
            showMessage("Relay beacon expired or reached max hop limit.")
            return
        }
        viewModelScope.launch {
            val deviceRef = "BLE-${forwarded.sourceAddressHash.take(8)}"
            if (hardwareMonitor.status.value.online && isCloudSignedIn) {
                val synced = cloudRepo.logEmergencyRelay(
                    incidentToken = forwarded.incidentToken,
                    relayDeviceReference = deviceRef,
                    relayStatus = "SYNCED_CLOUD",
                    hopCount = forwarded.hopCount,
                    includeForwardedAt = true
                )
                if (synced.isSuccess) {
                    meshController.markRelaySynced(forwarded.incidentToken)
                }
            }
            logAlert(
                category = "MESH",
                title = "Emergency Relay Accepted & Forwarded",
                message = "Re-broadcasting beacon #${forwarded.incidentToken.take(6)} at hop ${forwarded.hopCount}.",
                severity = "SUCCESS"
            )
            showMessage("Relay #${forwarded.incidentToken.take(6)} accepted & forwarded (hop ${forwarded.hopCount}).")
        }
    }

    fun dismissBleRelay(incidentToken: String) {
        meshController.dismissDetectedRelay(incidentToken)
    }

    // --- 4-DIGIT NORMAL & DURESS PIN SYSTEM ---
    fun configureFourDigitDualPins(
        currentNormalPin: String,
        newNormalPin: String,
        newDuressPin: String,
        confirmDuressPin: String
    ): String? {
        val prefs = securityPrefs.value
        if (prefs.hasFourDigitDualPinConfigured) {
            val authResult = dualPinManager.evaluatePin(
                enteredPin = currentNormalPin,
                storedNormalHash = prefs.normalPinHash4,
                storedDuressHash = ""
            )
            when (authResult) {
                DualPinVerifyResult.NormalPinMatched -> Unit
                is DualPinVerifyResult.LockedOut -> return authResult.message
                else -> return "Current Normal PIN is incorrect."
            }
        }

        val validation = dualPinManager.validatePinPair(newNormalPin, newDuressPin, confirmDuressPin)
        if (validation is DualPinConfigValidation.Invalid) {
            return validation.message
        }

        val normalHash = dualPinManager.hashPin(newNormalPin)
        val duressHash = dualPinManager.hashPin(newDuressPin)
        viewModelScope.launch {
            prefsStore.saveFourDigitDualPins(normalHash, duressHash)
            dualPinManager.resetThrottle()
            logAlert(
                category = "SECURITY",
                title = "4-Digit Normal & Duress PINs Saved",
                message = "Encrypted locally with Android Keystore. Plaintext PINs are never uploaded to Firebase.",
                severity = "SUCCESS"
            )
            showMessage("4-digit Normal & Duress PINs configured securely on-device.")
        }
        return null
    }

    fun setSosCountdownSeconds(seconds: Int) {
        viewModelScope.launch {
            prefsStore.setSosCountdownSeconds(seconds)
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
            val normalized = when (seconds) { 3, 5, 10 -> seconds; else -> 3 }
            showMessage("SOS accidental-activation countdown set to ${normalized}s.")
        }
    }

    /**
     * Authenticated 4-digit PIN recovery reset.
     * Requires an active authenticated account session; clears local PBKDF2 PIN hashes and
     * rate-limit state so the user can configure fresh PINs. Never silently terminates an
     * active SOS incident.
     */
    fun recoverFourDigitPinsAfterReauth(reauthenticated: Boolean = false): String? {
        val user = Firebase.auth.currentUser
        if (!isCloudSignedIn || user == null) {
            return "Sign in to your verified SafeHer account to recover and reset your 4-digit PINs."
        }
        val lastSignInMs = user.metadata?.lastSignInTimestamp ?: 0L
        val isRecentSignIn = lastSignInMs > 0L && (System.currentTimeMillis() - lastSignInMs) <= 5 * 60 * 1000L
        if (!reauthenticated && !isRecentSignIn) {
            return "Confirm your identity using biometrics/device lock or sign in again before resetting your 4-digit PINs."
        }
        viewModelScope.launch {
            prefsStore.clearFourDigitPinsForRecovery()
            dualPinManager.resetThrottle()
            logAlert(
                category = "SECURITY",
                title = "4-Digit PIN Recovery Reset",
                message = "Previous 4-digit PIN hashes were cleared via authenticated account recovery. Configure new PINs immediately.",
                severity = "WARNING"
            )
            showMessage("4-digit PINs cleared via authenticated recovery. Set new PINs now.")
        }
        return null
    }

    fun acknowledgeIncomingEmergency(
        incidentId: String,
        responseStatus: String = "ACKNOWLEDGED",
        note: String = ""
    ) {
        if (!isCloudSignedIn) {
            showMessage("Sign in to acknowledge emergency alerts.")
            return
        }
        viewModelScope.launch {
            val responderName = userProfile.value?.fullName?.ifBlank { "Trusted Contact" } ?: "Trusted Contact"
            cloudRepo.acknowledgeEmergencyIncident(
                incidentId = incidentId,
                responderName = responderName,
                responseStatus = responseStatus,
                note = note
            ).onSuccess {
                showMessage("Emergency status marked $responseStatus.")
            }.onFailure { err ->
                showMessage("Could not send acknowledgment: ${err.localizedMessage ?: "Error"}")
            }
        }
    }

    fun verifyFourDigitEmergencyPin(enteredPin: String): DualPinVerifyResult {
        val prefs = securityPrefs.value
        if (!prefs.hasFourDigitDualPinConfigured) {
            return DualPinVerifyResult.NotConfigured
        }
        val eval = dualPinManager.evaluatePinWithMigration(
            enteredPin = enteredPin,
            storedNormalHash = prefs.normalPinHash4,
            storedDuressHash = prefs.duressPinHash4
        )
        if (!eval.upgradedNormalHash.isNullOrBlank() || !eval.upgradedDuressHash.isNullOrBlank()) {
            viewModelScope.launch {
                prefsStore.saveFourDigitDualPins(
                    normalPinHash = eval.upgradedNormalHash ?: prefs.normalPinHash4,
                    duressPinHash = eval.upgradedDuressHash ?: prefs.duressPinHash4
                )
            }
        }
        val result = eval.result
        when (result) {
            DualPinVerifyResult.NormalPinMatched -> {
                if (_activeSos.value.active) {
                    cancelOrResolveActiveSos(resolvedSafely = true)
                } else {
                    showMessage("Verified with Normal PIN. Status confirmed safe.")
                }
            }
            DualPinVerifyResult.DuressPinMatched -> {
                triggerDuressSos()
            }
            is DualPinVerifyResult.Incorrect,
            is DualPinVerifyResult.LockedOut,
            DualPinVerifyResult.NotConfigured -> {
                // Never auto-trigger or silently stop an active SOS on incorrect PIN or lockout
            }
        }
        return result
    }

    fun triggerDuressSos() {
        val current = _activeSos.value
        if ((current.active && current.emergencyType == "DURESS") ||
            !duressActivationInFlight.compareAndSet(false, true)
        ) {
            return
        }
        viewModelScope.launch {
            try {
                val existing = _activeSos.value
                val hw = hardwareMonitor.status.value
                val prefs = securityPrefs.value
                val packetId = meshProtocol.generateUniquePacketId()
                // Always allocate a dedicated duress event ID so Firestore performs a clean CREATE
                // with emergencyType="DURESS" rather than colliding with an immutable "NORMAL" doc.
                val incidentKey = "DUR-${System.currentTimeMillis()}-${packetId.takeLast(4)}"
                val sender = userProfile.value?.fullName?.ifBlank { "SafeHer Member" } ?: "SafeHer Member"

                // Silent background BLE broadcast (zero vibration, zero alarming banner)
                val (hops, relayedPeers) = meshController.broadcastSosBeacon(
                    packetId = packetId,
                    fieldTestMode = prefs.fieldTestMode,
                    isDuress = true
                )
                val initialDelivery = if (hops > 0) "RELAYED_MESH" else "QUEUED_OFFLINE"

                // Persist encrypted local emergency session so it survives navigation & app restarts
                val persisted = PersistedEmergencySession(
                    active = true,
                    incidentId = incidentKey,
                    packetId = packetId,
                    emergencyType = "DURESS",
                    discreetUiMode = true,
                    startedAtMillis = System.currentTimeMillis(),
                    latitude = hw.latitude,
                    longitude = hw.longitude,
                    locationAccuracyMeters = hw.locationAccuracyMeters,
                    locationAvailable = hw.locationAvailable,
                    locationLabel = if (hw.locationAvailable) hw.locationLabel else "Location unavailable"
                )
                prefsStore.saveActiveEmergencySnapshot(persisted.serialize())

                // Queue locally in Room so it syncs when internet returns
                val offlinePacket = meshProtocol.createOfflinePacket(
                    senderLabel = sender,
                    triggerType = "DURESS_PIN",
                    silentMode = true,
                    latitude = hw.latitude,
                    longitude = hw.longitude,
                    locationLabel = persisted.locationLabel,
                    batteryPercent = hw.batteryPercent,
                    hops = hops,
                    relayedPeers = relayedPeers,
                    initialDeliveryStatus = initialDelivery,
                    packetId = packetId
                ).copy(ownerUid = if (isCloudSignedIn) currentUserId else "")
                dao.upsertSosPacket(offlinePacket)
                val initialLifecycle = if (!hw.online || !isCloudSignedIn) {
                    EmergencyDeliveryState.PENDING_SYNC
                } else {
                    EmergencyDeliveryState.STORED_LOCALLY
                }

                _activeSos.value = ActiveSosState(
                    active = true,
                    incidentId = existing.incidentId,
                    eventId = incidentKey,
                    packetId = packetId,
                    triggerType = "DURESS_PIN",
                    emergencyType = "DURESS",
                    discreetMode = true,
                    silentMode = true,
                    elapsedSeconds = existing.elapsedSeconds,
                    deliveryStatus = initialDelivery,
                    deliveryLifecycleState = initialLifecycle,
                    locationAvailable = hw.locationAvailable,
                    locationAccuracyMeters = hw.locationAccuracyMeters,
                    meshHops = hops,
                    relayedPeers = relayedPeers,
                    generatingSummary = false,
                    audioRecordingActive = existing.audioRecordingActive
                )

                startActiveEmergencyMonitorLoop(eventId = incidentKey, discreetMode = true)

                if (hw.online && isCloudSignedIn) {
                    val relayStatus = if (hops > 0) "RELAYED" else "SYNCED"
                    cloudRepo.createEmergencyEvent(
                        incidentId = incidentKey,
                        emergencyType = "DURESS",
                        latitude = hw.latitude,
                        longitude = hw.longitude,
                        locationLabel = persisted.locationLabel,
                        locationAvailable = hw.locationAvailable,
                        locationAccuracyMeters = hw.locationAccuracyMeters,
                        relayStatus = relayStatus
                    )
                    val created = cloudRepo.createIncident(
                        triggerType = "DURESS_PIN",
                        silentMode = true,
                        latitude = offlinePacket.latitude,
                        longitude = offlinePacket.longitude,
                        locationLabel = persisted.locationLabel,
                        deliveryStatus = "SYNCED_CLOUD",
                        meshHops = hops.toLong(),
                        aiSummary = "Discreet Duress PIN incident logged. Location available: ${hw.locationAvailable}.",
                        documentId = packetId
                    )
                    created.onSuccess { docId ->
                        dao.markPacketSynced(packetId)
                        _activeSos.update { cur ->
                            cur.copy(
                                incidentId = docId,
                                deliveryStatus = "SYNCED_CLOUD",
                                deliveryLifecycleState = EmergencyDeliveryLifecycle.transition(
                                    cur.deliveryLifecycleState,
                                    EmergencyDeliveryEvent.BackendAccepted
                                ),
                                deliveryFailureReason = null
                            )
                        }
                    }.onFailure { err ->
                        OfflineSyncScheduler.enqueueWhenConnected(appContext)
                        val reason = SafeHerSecurityLogger.toPublicErrorMessage(err, "Cloud sync failed; queued for retry.")
                        _activeSos.update { cur ->
                            cur.copy(
                                deliveryLifecycleState = EmergencyDeliveryLifecycle.transition(
                                    cur.deliveryLifecycleState,
                                    EmergencyDeliveryEvent.Failed(reason)
                                ),
                                deliveryFailureReason = reason
                            )
                        }
                    }
                } else {
                    OfflineSyncScheduler.enqueueWhenConnected(appContext)
                }
            } finally {
                duressActivationInFlight.set(false)
            }
        }
    }

    /**
     * Promotes the Play-policy compliant EmergencyBackgroundService and runs periodic 30-second
     * live GPS refresh, Room breadcrumb logging, encrypted snapshot updates, and Firestore sync
     * while a Normal or Discreet Duress emergency remains active.
     */
    private fun startActiveEmergencyMonitorLoop(eventId: String, discreetMode: Boolean) {
        EmergencyBackgroundService.start(appContext, eventId, discreetMode)
        sosTimerJob?.cancel()
        sosTimerJob = viewModelScope.launch {
            var tick = 0
            while (_activeSos.value.active) {
                delay(1000L)
                tick++
                _activeSos.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }

                if (tick % 30 == 0) {
                    val lastLoc = dao.getLastKnownLocation()
                    hardwareMonitor.refreshLocation(
                        fallbackLat = lastLoc?.latitude,
                        fallbackLng = lastLoc?.longitude,
                        fallbackLabel = lastLoc?.locationLabel
                    )
                    val hw = hardwareMonitor.status.value
                    val current = _activeSos.value
                    if (!current.active) break

                    _activeSos.update {
                        it.copy(
                            locationAvailable = hw.locationAvailable,
                            locationAccuracyMeters = hw.locationAccuracyMeters
                        )
                    }

                    if (hw.locationAvailable) {
                        dao.insertBreadcrumb(
                            LocationBreadcrumbEntity(
                                latitude = hw.latitude,
                                longitude = hw.longitude,
                                accuracyMeters = hw.locationAccuracyMeters.takeIf { it >= 0f } ?: 25f,
                                locationLabel = hw.locationLabel,
                                source = hw.gpsSource
                            )
                        )
                    }

                    val updatedSnapshot = PersistedEmergencySession(
                        active = true,
                        incidentId = eventId,
                        packetId = current.packetId,
                        emergencyType = current.emergencyType,
                        discreetUiMode = current.discreetMode,
                        startedAtMillis = System.currentTimeMillis() - (current.elapsedSeconds * 1000L),
                        latitude = hw.latitude,
                        longitude = hw.longitude,
                        locationAccuracyMeters = hw.locationAccuracyMeters,
                        locationAvailable = hw.locationAvailable,
                        locationLabel = if (hw.locationAvailable) hw.locationLabel else "Location unavailable"
                    )
                    prefsStore.saveActiveEmergencySnapshot(updatedSnapshot.serialize())

                    if (hw.online && isCloudSignedIn && eventId.isNotBlank()) {
                        cloudRepo.updateEmergencyEventLocation(
                            incidentId = eventId,
                            latitude = hw.latitude,
                            longitude = hw.longitude,
                            locationLabel = updatedSnapshot.locationLabel,
                            locationAvailable = hw.locationAvailable,
                            locationAccuracyMeters = hw.locationAccuracyMeters,
                            relayStatus = if (current.meshHops > 0) "RELAYED" else "SYNCED"
                        )
                        syncPendingOfflineData()
                    }
                }
            }
        }
    }

    // --- MODULE 2 & 3: EMERGENCY SOS + OFFLINE MESH RELAY ---
    fun triggerSos(
        triggerType: String = "BUTTON",
        silentMode: Boolean = securityPrefs.value.silentSosDefault
    ) {
        if (_activeSos.value.active || !sosActivationInFlight.compareAndSet(false, true)) return
        val safeTriggerType = SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore(triggerType)
        viewModelScope.launch {
            try {
                val hw = hardwareMonitor.status.value
                val prefs = securityPrefs.value
                val packetId = meshProtocol.generateUniquePacketId()
                val sender = userProfile.value?.fullName?.ifBlank { "SafeHer Member" } ?: "SafeHer Member"

                if (!silentMode) {
                    hardwareMonitor.vibrateAlert(400L)
                }

                // 1. Broadcast via Bluetooth LE + Wi-Fi Direct mesh (plus Field Test relays if enabled)
                val (hops, relayedPeers) = meshController.broadcastSosBeacon(packetId, prefs.fieldTestMode)
                // Never claim SYNCED_CLOUD until Firestore actually confirms the write.
                val initialDelivery = if (hops > 0) "RELAYED_MESH" else "QUEUED_OFFLINE"

                // 2. Always persist durably to local Room store-and-forward queue first (works at 0% signal!)
                val offlinePacket = meshProtocol.createOfflinePacket(
                    senderLabel = sender,
                    triggerType = safeTriggerType,
                    silentMode = silentMode,
                    latitude = hw.latitude,
                    longitude = hw.longitude,
                    locationLabel = hw.locationLabel,
                    batteryPercent = hw.batteryPercent,
                    hops = hops,
                    relayedPeers = relayedPeers,
                    initialDeliveryStatus = initialDelivery,
                    packetId = packetId
                ).copy(ownerUid = if (isCloudSignedIn) currentUserId else "")
                dao.upsertSosPacket(offlinePacket)
            if (hw.locationAvailable && RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)) {
                dao.insertBreadcrumb(
                    LocationBreadcrumbEntity(
                        latitude = hw.latitude,
                        longitude = hw.longitude,
                        accuracyMeters = hw.locationAccuracyMeters.takeIf { it >= 0f } ?: 25f,
                        locationLabel = hw.locationLabel,
                        source = "SOS_START"
                    )
                )
            }
            if (!hw.online || !isCloudSignedIn) {
                OfflineSyncScheduler.enqueueWhenConnected(appContext)
            }

            // 3. Consent-based automatic audio recording
            val audioStarted = if (prefs.autoAudioRecordConsent) {
                hardwareMonitor.startAudioRecording()
            } else false

            val incidentKey = "INC-${System.currentTimeMillis()}"
            val persisted = PersistedEmergencySession(
                active = true,
                incidentId = incidentKey,
                packetId = packetId,
                emergencyType = "NORMAL",
                discreetUiMode = false,
                startedAtMillis = System.currentTimeMillis(),
                latitude = hw.latitude,
                longitude = hw.longitude,
                locationAccuracyMeters = hw.locationAccuracyMeters,
                locationAvailable = hw.locationAvailable,
                locationLabel = if (hw.locationAvailable) hw.locationLabel else "Location unavailable"
            )
            prefsStore.saveActiveEmergencySnapshot(persisted.serialize())

            val initialLifecycle = if (!hw.online || !isCloudSignedIn) {
                EmergencyDeliveryState.PENDING_SYNC
            } else {
                EmergencyDeliveryState.STORED_LOCALLY
            }
            _activeSos.value = ActiveSosState(
                active = true,
                incidentId = null,
                eventId = incidentKey,
                packetId = packetId,
                triggerType = triggerType,
                emergencyType = "NORMAL",
                discreetMode = false,
                silentMode = silentMode,
                elapsedSeconds = 0,
                deliveryStatus = initialDelivery,
                deliveryLifecycleState = initialLifecycle,
                locationAvailable = hw.locationAvailable,
                locationAccuracyMeters = hw.locationAccuracyMeters,
                meshHops = hops,
                relayedPeers = relayedPeers,
                generatingSummary = true,
                audioRecordingActive = audioStarted
            )

            logAlert(
                category = "SOS",
                title = if (silentMode) "Silent SOS Activated ($packetId)" else "Emergency SOS Activated ($packetId)",
                message = "Trigger: $triggerType • Location: ${hw.locationLabel} • Mesh hops: $hops • Status: $initialDelivery",
                severity = "CRITICAL"
            )

            // 4. Start background service & periodic location/sync monitor loop
            startActiveEmergencyMonitorLoop(eventId = incidentKey, discreetMode = false)

            // 5. Generate AI Emergency Summary (Firebase AI Logic online or structured offline brief)
            val summaryResult = aiEngine.generateEmergencySummary(
                isOnline = hw.online,
                userName = sender,
                triggerType = triggerType,
                locationLabel = hw.locationLabel,
                latitude = offlinePacket.latitude,
                longitude = offlinePacket.longitude,
                batteryPercent = hw.batteryPercent,
                meshHops = hops,
                silentMode = silentMode,
                enforcePerUserQuota = {
                    if (isCloudSignedIn) cloudRepo.consumeDailyAiQuota() else Result.success(Unit)
                }
            )
            val summaryText = summaryResult.getOrElse {
                "SOS $packetId triggered via $triggerType at ${hw.locationLabel}. Battery ${hw.batteryPercent}%. Mesh hops: $hops."
            }
            _activeSos.update { it.copy(aiEmergencySummary = summaryText, generatingSummary = false) }

            // 6. If online and authenticated to Firebase, sync immediately to Firestore
            if (hw.online && isCloudSignedIn) {
                val currentIncidentKey = _activeSos.value.eventId.ifBlank { "INC-${System.currentTimeMillis()}" }
                cloudRepo.createEmergencyEvent(
                    incidentId = currentIncidentKey,
                    emergencyType = "NORMAL",
                    latitude = offlinePacket.latitude,
                    longitude = offlinePacket.longitude,
                    locationLabel = if (hw.locationAvailable) hw.locationLabel else "Location unavailable",
                    locationAvailable = hw.locationAvailable,
                    locationAccuracyMeters = hw.locationAccuracyMeters,
                    relayStatus = if (hops > 0) "RELAYED" else "SYNCED"
                )
                val created = cloudRepo.createIncident(
                    triggerType = safeTriggerType,
                    silentMode = silentMode,
                    latitude = offlinePacket.latitude,
                    longitude = offlinePacket.longitude,
                    locationLabel = hw.locationLabel,
                    deliveryStatus = "SYNCED_CLOUD",
                    meshHops = hops.toLong(),
                    aiSummary = summaryText,
                    documentId = packetId
                )
                created.onSuccess { docId ->
                    dao.markPacketSynced(packetId)
                    _activeSos.update { cur ->
                        cur.copy(
                            incidentId = docId,
                            deliveryStatus = "SYNCED_CLOUD",
                            deliveryLifecycleState = EmergencyDeliveryLifecycle.transition(
                                cur.deliveryLifecycleState,
                                EmergencyDeliveryEvent.BackendAccepted
                            ),
                            deliveryFailureReason = null
                        )
                    }
                    logAlert(
                        category = "DELIVERY",
                        title = "SOS Submitted to Cloud Backup",
                        message = "Incident $packetId accepted by SafeHer Cloud (does not confirm SMS/112 receipt). Use SOS SMS or Call 112 to alert contacts directly.",
                        severity = "SUCCESS"
                    )
                }.onFailure { err ->
                    OfflineSyncScheduler.enqueueWhenConnected(appContext)
                    val reason = SafeHerSecurityLogger.toPublicErrorMessage(err, "Cloud sync failed; queued locally for retry.")
                    _activeSos.update { cur ->
                        cur.copy(
                            deliveryLifecycleState = EmergencyDeliveryLifecycle.transition(
                                cur.deliveryLifecycleState,
                                EmergencyDeliveryEvent.Failed(reason)
                            ),
                            deliveryFailureReason = reason
                        )
                    }
                    logAlert(
                        category = "DELIVERY",
                        title = "Cloud Sync Failed — Stored Locally",
                        message = "Incident $packetId remains queued locally ($initialDelivery) and will retry when cloud access is available.",
                        severity = "WARNING"
                    )
                }
            }
            } finally {
                sosActivationInFlight.set(false)
            }
        }
    }

    fun cancelOrResolveActiveSos(resolvedSafely: Boolean = true) {
        val current = _activeSos.value
        if (!current.active) return

        viewModelScope.launch {
            sosTimerJob?.cancel()
            EmergencyBackgroundService.stop(appContext)
            meshController.stopMeshOperations()

            // Stop & AES-GCM encrypt SOS audio recording if active
            val activeIncidentRef = current.incidentId ?: current.eventId.takeIf { it.isNotBlank() }
            if (current.audioRecordingActive || hardwareMonitor.status.value.recordingAudio) {
                val fileName = "sos_audio_${System.currentTimeMillis()}.enc"
                val encrypted = hardwareMonitor.stopAndEncryptAudioRecordingWithMode(
                    targetFileName = fileName,
                    cloudPassphrase = sessionVaultPassphrase?.copyOf()
                )
                if (encrypted != null) {
                    val (encRes, duration) = encrypted
                    saveEncryptedEvidenceRecord(
                        mediaType = "AUDIO",
                        title = "SOS Audio (${current.packetId})",
                        encryptResult = encRes,
                        durationSec = duration,
                        incidentId = activeIncidentRef
                    )
                }
            }

            // Automatically seal an encrypted emergency Location History trail into Evidence Vault
            val sosStartWindowMs = System.currentTimeMillis() - (current.elapsedSeconds.coerceAtLeast(1) * 1000L) - 60_000L
            sealLocationHistoryInternal(
                customTitle = "SOS Location Trail (${current.packetId.ifBlank { "Emergency" }})",
                sinceMs = sosStartWindowMs,
                incidentId = activeIncidentRef,
                notifyUser = false
            )

            val terminal = if (resolvedSafely) "RESOLVED" else "CANCELLED"
            prefsStore.saveActiveEmergencySnapshot("")
            if (isCloudSignedIn) {
                val targetEventId = current.eventId.ifBlank { current.incidentId.orEmpty() }
                if (targetEventId.isNotBlank()) {
                    cloudRepo.updateEmergencyEventStatus(
                        incidentId = targetEventId,
                        status = terminal,
                        relayStatus = "SYNCED"
                    )
                }
                current.incidentId?.let { id ->
                    cloudRepo.closeIncident(
                        incidentId = id,
                        terminalStatus = terminal,
                        notes = "Closed after verified PIN/user confirmation.",
                        aiSummary = current.aiEmergencySummary.takeIf { it.isNotBlank() }
                    )
                }
            }

            _activeSos.value = ActiveSosState(
                active = false,
                deliveryLifecycleState = EmergencyDeliveryState.CANCELLED
            )
            logAlert(
                category = "SOS",
                title = "SOS $terminal (Verified)",
                message = "Emergency mode safely deactivated and incident logged to history.",
                severity = "SUCCESS"
            )
            showMessage("SOS deactivated after verification.")
        }
    }

    fun dialEmergency(number: String = "112") {
        val opened = hardwareMonitor.launchEmergencyDial(number)
        if (opened) {
            if (_activeSos.value.active) {
                _activeSos.update { cur ->
                    cur.copy(
                        manualAlertHandoffCompleted = true,
                        deliveryLifecycleState = EmergencyDeliveryLifecycle.transition(
                            cur.deliveryLifecycleState,
                            EmergencyDeliveryEvent.ExternalAlertHandoffConfirmed
                        ),
                        deliveryFailureReason = null
                    )
                }
            }
        } else {
            if (_activeSos.value.active) {
                val reason = "No dialer app available on this device. Call $number manually."
                _activeSos.update { cur ->
                    cur.copy(
                        deliveryLifecycleState = EmergencyDeliveryLifecycle.transition(
                            cur.deliveryLifecycleState,
                            EmergencyDeliveryEvent.Failed(reason)
                        ),
                        deliveryFailureReason = reason
                    )
                }
            }
            showMessage("No dialer app available on this device. Call $number manually.")
        }
    }

    fun sendEmergencySmsToGuardians() {
        val hw = hardwareMonitor.status.value
        val phones = guardians.value.map { it.phone.trim() }.filter { it.isNotBlank() }
        if (phones.isEmpty()) {
            showMessage("Add at least one Trusted Guardian phone number before sending emergency SMS.")
            return
        }
        val userName = userProfile.value?.fullName?.ifBlank { "SafeHer User" } ?: "SafeHer User"
        val hasRealGps = hw.locationAvailable && RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)
        val locationPart = if (hasRealGps) {
            val mapLink = "https://maps.google.com/?q=${hw.latitude},${hw.longitude}"
            "Location: ${hw.locationLabel} ($mapLink)"
        } else {
            "Location: GPS unavailable (${hw.locationLabel})"
        }
        val smsBody = "SAFEHER EMERGENCY SOS! $userName needs urgent help. " +
            "$locationPart. Battery: ${hw.batteryPercent}%. " +
            "Please call immediately or contact local emergency services."
        val opened = hardwareMonitor.launchEmergencySms(phones, smsBody)
        if (opened) {
            if (_activeSos.value.active) {
                _activeSos.update { cur ->
                    cur.copy(
                        manualAlertHandoffCompleted = true,
                        deliveryLifecycleState = EmergencyDeliveryLifecycle.transition(
                            cur.deliveryLifecycleState,
                            EmergencyDeliveryEvent.ExternalAlertHandoffConfirmed
                        ),
                        deliveryFailureReason = null
                    )
                }
            }
        } else {
            if (_activeSos.value.active) {
                val reason = "No SMS app available on this device. Alert remains queued locally."
                _activeSos.update { cur ->
                    cur.copy(
                        deliveryLifecycleState = EmergencyDeliveryLifecycle.transition(
                            cur.deliveryLifecycleState,
                            EmergencyDeliveryEvent.Failed(reason)
                        ),
                        deliveryFailureReason = reason
                    )
                }
            }
            showMessage("No SMS app available on this device. Alert remains queued locally.")
        }
    }

    fun buildLiveLocationShareIntent(): Intent {
        val hw = hardwareMonitor.status.value
        val userName = userProfile.value?.fullName?.ifBlank { "SafeHer Member" } ?: "SafeHer Member"
        val hasRealGps = hw.locationAvailable && RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)
        val body = if (hasRealGps) {
            val mapLink = "https://maps.google.com/?q=${hw.latitude},${hw.longitude}"
            "SafeHer Live Location • $userName is currently near ${hw.locationLabel}. " +
                "GPS: ${String.format(Locale.US, "%.5f", hw.latitude)}, ${String.format(Locale.US, "%.5f", hw.longitude)} ($mapLink). " +
                "Battery: ${hw.batteryPercent}%."
        } else {
            "SafeHer Safety Update • $userName tried to share location, but live GPS coordinates are currently unavailable (${hw.locationLabel}). " +
                "Battery: ${hw.batteryPercent}%."
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "SafeHer Live Location")
            putExtra(Intent.EXTRA_TEXT, body)
        }
    }

    fun buildIncidentSummaryShareIntent(incident: SosIncident): Intent {
        val mapLink = "https://maps.google.com/?q=${incident.latitude},${incident.longitude}"
        val body = buildString {
            appendLine("SafeHer SOS Incident Summary")
            appendLine("Trigger: ${incident.triggerType}${if (incident.silentMode) " (Silent Mode)" else ""}")
            appendLine("Status: ${incident.status} • Delivery: ${incident.deliveryStatus}")
            appendLine("Location: ${incident.locationLabel} ($mapLink)")
            if (incident.aiSummary.isNotBlank()) {
                appendLine("AI Responder Brief: ${incident.aiSummary}")
            }
        }.trim()
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "SafeHer Incident Summary")
            putExtra(Intent.EXTRA_TEXT, body)
        }
    }

    fun syncPendingOfflineData() {
        if (OfflineSyncCoordinator.simulatedOfflineMode || !hardwareMonitor.status.value.online || !isCloudSignedIn) return
        viewModelScope.launch {
            syncPendingOfflineDataNow()
        }
    }

    private suspend fun syncPendingOfflineDataNow() {
        if (OfflineSyncCoordinator.simulatedOfflineMode || !hardwareMonitor.status.value.online || !isCloudSignedIn) return
        OfflineSyncCoordinator.syncMutex.withLock {
                val allUnsynced = dao.getUnsyncedSosPackets()
                val diagnosticIds = allUnsynced
                    .filter { it.triggerType == OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE }
                    .map { it.packetId }
                if (diagnosticIds.isNotEmpty()) {
                    dao.deleteSosPacketsBatch(diagnosticIds)
                }
                val unsyncedPackets = meshProtocol.selectPacketsForCloudSync(
                    allUnsynced.filter {
                        it.triggerType != OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE &&
                            OfflineSyncCoordinator.belongsToActiveUser(it.ownerUid, currentUserId)
                    }
                )
                val unsyncedEvidence = dao.getUnsyncedEvidence()
                    .filter { OfflineSyncCoordinator.belongsToActiveUser(it.ownerUid, currentUserId) }
                val unsyncedReports = dao.getUnsyncedCommunityReports()
                    .filter { OfflineSyncCoordinator.belongsToActiveUser(it.ownerUid, currentUserId) }
                val pendingOps = dao.getPendingSyncOperationsForUser(currentUserId)
                val pendingRelays = meshController.relayEngine.pendingSyncRelays()
                if (unsyncedPackets.isEmpty() && unsyncedEvidence.isEmpty() && unsyncedReports.isEmpty() && pendingRelays.isEmpty() && pendingOps.isEmpty()) {
                    return@withLock
                }

                val activeIncidentBatch = mutableListOf<OfflineIncidentBatchItem>()
                val alreadyClosedPacketIds = mutableListOf<String>()
                val packetsNeedingEvent = mutableListOf<OfflineSosPacketEntity>()

                for (pkt in unsyncedPackets) {
                    val remoteStatus = cloudRepo.getEmergencyEventStatus(pkt.packetId)
                    val decision = OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                        serverStatus = remoteStatus,
                        localProposedStatus = "ACTIVE"
                    )
                    if (decision == ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE) {
                        alreadyClosedPacketIds.add(pkt.packetId)
                    } else {
                        activeIncidentBatch.add(
                            OfflineIncidentBatchItem(
                                packetId = pkt.packetId,
                                triggerType = pkt.triggerType,
                                silentMode = pkt.silentMode,
                                latitude = pkt.latitude,
                                longitude = pkt.longitude,
                                locationLabel = pkt.locationLabel,
                                deliveryStatus = "SYNCED_CLOUD",
                                meshHops = pkt.hopCount.toLong(),
                                notes = "Auto-synced from offline mesh packet ${pkt.packetId}"
                            )
                        )
                        if (remoteStatus == null) {
                            packetsNeedingEvent.add(pkt)
                        }
                    }
                }
                if (alreadyClosedPacketIds.isNotEmpty()) {
                    dao.markSyncedBatch(packetIds = alreadyClosedPacketIds, evidenceIds = emptyList())
                }
                val syncedPacketIds = if (activeIncidentBatch.isNotEmpty()) {
                    cloudRepo.batchCreateIncidents(activeIncidentBatch).getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                packetsNeedingEvent.forEach { pkt ->
                    if (pkt.packetId in syncedPacketIds) {
                        val hasCoords = RealMapEngine.isUsableRealCoordinate(pkt.latitude, pkt.longitude)
                        cloudRepo.createEmergencyEvent(
                            incidentId = pkt.packetId,
                            emergencyType = if (pkt.triggerType.contains("DURESS", ignoreCase = true)) "DURESS" else "NORMAL",
                            latitude = if (hasCoords) pkt.latitude else 0.0,
                            longitude = if (hasCoords) pkt.longitude else 0.0,
                            locationLabel = pkt.locationLabel,
                            locationAvailable = hasCoords,
                            locationAccuracyMeters = -1f,
                            relayStatus = "SYNCED",
                            lifecycleStatus = "CREATED"
                        )
                    }
                }

                val uploadedEvidenceUrls = mutableMapOf<String, String>()
                val evidenceBatch = unsyncedEvidence.map { ev ->
                    var storageUrl = ev.storageUrl
                    if (storageUrl.isBlank()) {
                        val encFile = File(ev.filePath)
                        if (encFile.exists() && encFile.length() in 13L..SafeHerStorageRepository.MAX_EVIDENCE_BLOB_BYTES.toLong()) {
                            when (val up = storageRepo.uploadSosEvidenceFile(ev.evidenceId, encFile, ev.fileName)) {
                                is AppResult.Success -> {
                                    val uploaded = up.value
                                    storageUrl = uploaded.storageRef
                                    uploadedEvidenceUrls[ev.evidenceId] = storageUrl
                                    val medId = cloudRepo.recordMediaMetadata(
                                        mediaId = "med_${ev.evidenceId}",
                                        bucketId = uploaded.bucketId,
                                        storagePath = uploaded.storagePath,
                                        sanitizedFilename = ev.fileName,
                                        mimeType = uploaded.mimeType,
                                        fileExtension = uploaded.fileExtension,
                                        fileSizeBytes = uploaded.fileSizeBytes,
                                        mediaKind = "ENCRYPTED_EVIDENCE",
                                        checksumSha256 = ev.checksumSha256.ifBlank { uploaded.sha256Hex },
                                        durationSec = ev.durationSec.toInt(),
                                        encrypted = ev.encrypted,
                                        encryptionMode = ev.encryptionMode,
                                        linkedTable = "evidence_metadata",
                                        linkedRecordId = ev.evidenceId,
                                        latitude = ev.latitude,
                                        longitude = ev.longitude,
                                        locationLabel = ev.locationLabel,
                                        retentionPolicy = "EMERGENCY_LOCKED"
                                    ).getOrNull()
                                    if (!ev.incidentId.isNullOrBlank()) {
                                        cloudRepo.linkIncidentMedia(
                                            id = "imed_${ev.evidenceId}",
                                            sosIncidentId = ev.incidentId,
                                            mediaMetadataId = medId,
                                            mediaKind = when (ev.mediaType.uppercase()) {
                                                "VIDEO" -> "VIDEO"
                                                "AUDIO" -> "AUDIO"
                                                "PHOTO", "IMAGE" -> "IMAGE"
                                                else -> "DOCUMENT"
                                            },
                                            bucketId = uploaded.bucketId,
                                            storagePath = uploaded.storagePath,
                                            mimeType = uploaded.mimeType,
                                            fileSizeBytes = uploaded.fileSizeBytes,
                                            durationSec = ev.durationSec.toInt(),
                                            checksumSha256 = ev.checksumSha256,
                                            encrypted = ev.encrypted
                                        )
                                    }
                                }
                                is AppResult.Failure -> Unit
                            }
                        }
                    } else {
                        uploadedEvidenceUrls[ev.evidenceId] = storageUrl
                    }
                    OfflineEvidenceBatchItem(
                        evidenceId = ev.evidenceId,
                        mediaType = ev.mediaType,
                        title = ev.title,
                        checksum = ev.checksumSha256,
                        latitude = ev.latitude,
                        longitude = ev.longitude,
                        locationLabel = ev.locationLabel,
                        localFileName = ev.fileName,
                        durationSec = ev.durationSec,
                        incidentId = ev.incidentId,
                        storageUrl = storageUrl,
                        fileSizeBytes = ev.fileSizeBytes,
                        encryptionMode = ev.encryptionMode,
                        pointCount = ev.pointCount
                    )
                }
                val syncedEvidenceIds = if (evidenceBatch.isNotEmpty()) {
                    cloudRepo.batchSyncEvidenceMetadata(evidenceBatch).getOrDefault(emptyList())
                } else {
                    emptyList()
                }
                syncedEvidenceIds.forEach { evId ->
                    val url = uploadedEvidenceUrls[evId].orEmpty()
                    if (url.isNotBlank()) {
                        dao.markEvidenceSyncedWithStorage(evId, url)
                    }
                }

                var syncedReportCount = 0
                var anySyncFailure = false
                unsyncedReports.forEach { rep ->
                    val hasRealCoords = RealMapEngine.isUsableRealCoordinate(rep.latitude, rep.longitude)
                    var uploadedMediaUrl = ""
                    var uploadedMediaResult: com.example.data.cloud.UploadedMediaResult? = null
                    if (rep.localMediaUri.isNotBlank()) {
                        val parsed = runCatching { Uri.parse(rep.localMediaUri) }.getOrNull()
                        if (parsed != null) {
                            val up = if (rep.mediaIsVideo) {
                                storageRepo.uploadIncidentVideo(rep.reportId, parsed)
                            } else {
                                storageRepo.uploadIncidentImage(rep.reportId, parsed)
                            }
                            when (up) {
                                is AppResult.Success -> {
                                    uploadedMediaResult = up.value
                                    uploadedMediaUrl = up.value.signedUrl ?: up.value.storageRef
                                }
                                is AppResult.Failure -> {
                                    dao.markCommunityReportSyncError(rep.reportId, up.error.userMessage.take(120))
                                    anySyncFailure = true
                                }
                            }
                        }
                    }
                    val result = cloudRepo.submitCommunityReport(
                        anonymous = rep.anonymous,
                        reporterLabel = rep.reporterLabel,
                        category = rep.category,
                        severity = rep.severity,
                        locationLabel = rep.locationLabel,
                        mapX = rep.mapX,
                        mapY = rep.mapY,
                        description = rep.description,
                        hasEvidencePhoto = rep.hasEvidencePhoto || uploadedMediaUrl.isNotBlank(),
                        documentId = rep.reportId,
                        latitude = if (hasRealCoords) rep.latitude else 0.0,
                        longitude = if (hasRealCoords) rep.longitude else 0.0,
                        hasRealCoordinates = hasRealCoords,
                        mediaUrl = uploadedMediaUrl
                    )
                    if (result.isSuccess) {
                        dao.markCommunityReportSynced(rep.reportId)
                        syncedReportCount++
                        val uploaded = uploadedMediaResult
                        if (uploaded != null) {
                            val incReportId = cloudRepo.createIncidentReport(
                                reportId = "inc_${rep.reportId}",
                                communityReportId = rep.reportId,
                                reportType = "UNSAFE_AREA",
                                category = rep.category,
                                severity = rep.severity,
                                title = rep.category.replace('_', ' '),
                                description = rep.description,
                                latitude = if (hasRealCoords) rep.latitude else 0.0,
                                longitude = if (hasRealCoords) rep.longitude else 0.0,
                                locationLabel = rep.locationLabel,
                                anonymous = rep.anonymous,
                                visibility = "COMMUNITY"
                            ).getOrNull()
                            val medId = cloudRepo.recordMediaMetadata(
                                mediaId = "med_${rep.reportId}",
                                bucketId = uploaded.bucketId,
                                storagePath = uploaded.storagePath,
                                sanitizedFilename = File(uploaded.storagePath).name,
                                mimeType = uploaded.mimeType,
                                fileExtension = uploaded.fileExtension,
                                fileSizeBytes = uploaded.fileSizeBytes,
                                mediaKind = if (rep.mediaIsVideo) "VIDEO" else "IMAGE",
                                checksumSha256 = uploaded.sha256Hex,
                                linkedTable = "incident_reports",
                                linkedRecordId = incReportId ?: rep.reportId,
                                latitude = if (hasRealCoords) rep.latitude else 0.0,
                                longitude = if (hasRealCoords) rep.longitude else 0.0,
                                locationLabel = rep.locationLabel
                            ).getOrNull()
                            cloudRepo.linkIncidentMedia(
                                id = "imed_${rep.reportId}",
                                incidentReportId = incReportId,
                                mediaMetadataId = medId,
                                mediaKind = if (rep.mediaIsVideo) "VIDEO" else "IMAGE",
                                bucketId = uploaded.bucketId,
                                storagePath = uploaded.storagePath,
                                mimeType = uploaded.mimeType,
                                fileSizeBytes = uploaded.fileSizeBytes,
                                checksumSha256 = uploaded.sha256Hex
                            )
                        }
                    } else {
                        anySyncFailure = true
                        dao.markCommunityReportSyncError(rep.reportId, "Pending network retry")
                    }
                }

                var syncedRelayCount = 0
                pendingRelays.forEach { relay ->
                    val result = cloudRepo.logEmergencyRelay(
                        incidentToken = relay.incidentToken,
                        relayDeviceReference = "BLE-${relay.sourceAddressHash.take(8)}",
                        relayStatus = "SYNCED_CLOUD",
                        hopCount = relay.hopCount,
                        includeForwardedAt = relay.acceptedByUser
                    )
                    if (result.isSuccess) {
                        meshController.markRelaySynced(relay.incidentToken)
                        syncedRelayCount++
                    }
                }

                val queueDrain = OfflineSyncCoordinator.drainPendingSyncOperations(dao, cloudRepo, currentUserId)
                if (queueDrain.anyTransientFailure || queueDrain.anyPermanentAuthFailure) {
                    anySyncFailure = true
                }

                if (syncedPacketIds.isNotEmpty() || syncedEvidenceIds.isNotEmpty() || syncedReportCount > 0 || syncedRelayCount > 0 || queueDrain.syncedCount > 0) {
                    dao.markSyncedBatch(
                        packetIds = syncedPacketIds,
                        evidenceIds = syncedEvidenceIds
                    )
                    if (_activeSos.value.active && _activeSos.value.packetId in syncedPacketIds) {
                        _activeSos.update { cur ->
                            cur.copy(
                                incidentId = cur.incidentId ?: cur.packetId,
                                deliveryStatus = "SYNCED_CLOUD",
                                deliveryLifecycleState = EmergencyDeliveryLifecycle.transition(
                                    cur.deliveryLifecycleState,
                                    EmergencyDeliveryEvent.BackendAccepted
                                ),
                                deliveryFailureReason = null
                            )
                        }
                    }
                    val syncedCount = syncedPacketIds.size + syncedEvidenceIds.size + syncedReportCount + syncedRelayCount + queueDrain.syncedCount
                    prefsStore.recordSyncStatus(System.currentTimeMillis(), if (anySyncFailure) "Some items still pending retry." else "")
                    logAlert(
                        category = "DELIVERY",
                        title = "Offline Queue Synchronized",
                        message = "$syncedCount offline item(s) synced to cloud backup.",
                        severity = "SUCCESS"
                    )
                } else if (anySyncFailure) {
                    prefsStore.recordSyncStatus(0L, queueDrain.lastErrorMessage.ifBlank { "Some offline items could not sync yet." })
                }
        }
    }

    // --- MODULE 5: AI SAFETY MONITORING (Firebase AI Logic + Offline Heuristic) ---
    fun runAiSafetyAssessment(distressKeyword: String? = null) {
        viewModelScope.launch {
            if (!distressKeyword.isNullOrBlank()) {
                _voiceDistressHeard.value = distressKeyword
            }
            _aiState.value = AiAssessmentState.Loading
            val hw = hardwareMonitor.status.value
            val journey = _activeJourney.value
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val result = aiEngine.assessSafetyContext(
                isOnline = hw.online,
                locationLabel = hw.locationLabel,
                hourOfDay = hour,
                batteryPercent = hw.batteryPercent,
                activeJourneyDestination = if (journey.active) journey.destinationLabel else null,
                routeDeviated = journey.routeDeviated,
                stationaryMinutes = if (journey.delayedWarning) 6 else 0,
                distressKeywordHeard = distressKeyword ?: _voiceDistressHeard.value,
                nearbyReportCount = communityReports.value.size,
                language = securityPrefs.value.language,
                enforcePerUserQuota = {
                    if (isCloudSignedIn) cloudRepo.consumeDailyAiQuota() else Result.success(Unit)
                }
            )
            result.onSuccess { assessment ->
                _aiState.value = AiAssessmentState.Success(assessment)
                if (assessment.riskLevel == "ELEVATED") {
                    logAlert(
                        category = "JOURNEY",
                        title = "AI Safety Advisory: Elevated Risk",
                        message = assessment.advisorySummary,
                        severity = "WARNING"
                    )
                }
            }.onFailure { err ->
                SafeHerSecurityLogger.logInternalError("AI_ENGINE", "AI safety assessment failed", err)
                _aiState.value = AiAssessmentState.Error(
                    SafeHerSecurityLogger.toPublicErrorMessage(
                        err,
                        "AI Safety Monitor is temporarily unavailable. Offline safety heuristics remain active."
                    )
                )
            }
        }
    }

    fun confirmFalseAlarmClear() {
        _voiceDistressHeard.value = null
        showMessage("Marked safe — false alarm dismissed.")
    }

    fun askAiSafetyAssistant(rawQuestion: String) {
        val check = SecurityInputValidator.validateFreeText(
            raw = rawQuestion,
            fieldName = "aiQuestion",
            minLen = 2,
            maxLen = 280,
            context = "ai_safety_assistant"
        )
        if (check is ValidationResult.Invalid) {
            showMessage(check.publicMessage)
            return
        }
        val cleanQuestion = (check as ValidationResult.Valid).sanitizedValue
        _aiAssistantMessages.update { list ->
            list + AiAssistantMessage(fromUser = true, text = cleanQuestion)
        }
        _aiAssistantLoading.value = true

        viewModelScope.launch {
            val hw = hardwareMonitor.status.value
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val result = aiEngine.askSafetyAssistant(
                isOnline = hw.online,
                userQuestion = cleanQuestion,
                locationLabel = hw.locationLabel,
                hourOfDay = hour,
                batteryPercent = hw.batteryPercent,
                language = securityPrefs.value.language,
                enforcePerUserQuota = {
                    if (isCloudSignedIn) cloudRepo.consumeDailyAiQuota() else Result.success(Unit)
                }
            )
            result.onSuccess { (reply, isOffline) ->
                _aiAssistantMessages.update { list ->
                    list + AiAssistantMessage(
                        fromUser = false,
                        text = reply,
                        offlineGenerated = isOffline
                    )
                }
            }.onFailure { err ->
                SafeHerSecurityLogger.logInternalError("AI_ASSISTANT", "AI assistant query failed", err)
                val msg = SafeHerSecurityLogger.toPublicErrorMessage(
                    err,
                    "AI Safety Assistant is temporarily unavailable. Please try again or dial 112 in an emergency."
                )
                _aiAssistantMessages.update { list ->
                    list + AiAssistantMessage(fromUser = false, text = msg, offlineGenerated = true)
                }
            }
            _aiAssistantLoading.value = false
        }
    }

    fun clearAiAssistantHistory() {
        _aiAssistantMessages.value = listOf(
            AiAssistantMessage(
                fromUser = false,
                text = "Conversation cleared. Ask me anything about safe routes, cab precautions, nearby help, or emergency legal rights.",
                offlineGenerated = false
            )
        )
    }

    fun setOnboardingCompleted(completed: Boolean) {
        viewModelScope.launch {
            prefsStore.setOnboardingCompleted(completed)
        }
    }

    // --- MODULE 6 & 7: REAL LIVE MAP, CRIME HEATMAP, PLACES, OSRM ROUTING & SAFE JOURNEY ---
    fun startContinuousRealGpsTracking() {
        hardwareMonitor.startLocationUpdates { lat, lng, accuracy ->
            viewModelScope.launch {
                handleRealGpsUpdate(lat, lng, accuracy)
            }
        }
    }

    private suspend fun handleRealGpsUpdate(lat: Double, lng: Double, accuracy: Float) {
        if (!RealMapEngine.isUsableRealCoordinate(lat, lng)) return

        // Reverse-geocode street address when moved > 120m or first fix
        val movedGeo = RealMapEngine.haversineMeters(lastReverseGeoLat, lastReverseGeoLng, lat, lng)
        if (lastReverseGeoLat == 0.0 || movedGeo > 120.0) {
            lastReverseGeoLat = lat
            lastReverseGeoLng = lng
            val resolved = realMapService.reverseGeocode(lat, lng)
            if (!resolved.isNullOrBlank()) {
                hardwareMonitor.updateResolvedAddress(resolved)
            }
        }

        // Refresh real nearby emergency facilities when moved > 400m or not yet loaded
        val movedPlaces = RealMapEngine.haversineMeters(lastPlacesQueryLat, lastPlacesQueryLng, lat, lng)
        if (_nearbyPlaces.value.isEmpty() || movedPlaces > 400.0) {
            loadNearbyEmergencyPlaces(lat, lng)
        }

        // Update real Safe Journey progress, remaining ETA, and route deviation (> 120m off polyline)
        val curJourney = _activeJourney.value
        val route = curJourney.selectedRoute
        if (curJourney.active && !curJourney.paused && route != null && route.polyline.size >= 2) {
            val coords = route.polyline.map { it.latitude to it.longitude }
            val (progress, deviationMeters) = SharedOfflineMapMath.routeProgressAndDeviation(
                currentLat = lat,
                currentLng = lng,
                polyline = coords
            )
            val deviated = deviationMeters > 120.0
            val remainingMeters = (route.distanceKm * 1000.0 * (1.0 - progress)).coerceAtLeast(0.0)
            val remainingEta = RealMapEngine.estimateWalkingEtaMinutes(remainingMeters)
            val stepIdx = if (route.steps.isNotEmpty()) {
                ((progress * route.steps.lastIndex).toInt()).coerceIn(0, route.steps.lastIndex)
            } else 0
            val wasDeviated = curJourney.routeDeviated
            _activeJourney.update {
                it.copy(
                    progressFraction = progress.toFloat().coerceIn(0f, 1f),
                    etaRemainingMin = if (progress >= 0.98) 0 else remainingEta,
                    routeDeviated = deviated,
                    currentStepIndex = stepIdx
                )
            }
            if (deviated && !wasDeviated) {
                logAlert(
                    category = "JOURNEY",
                    title = "Route Deviation Detected",
                    message = "You are ${deviationMeters.toInt()}m off your selected route to ${curJourney.destinationLabel}.",
                    severity = "WARNING"
                )
            }
        }

        // Stream live coordinate update to active Supabase live_location_shares & journey_locations
        val activeShare = myLocationShare.value
        val now = System.currentTimeMillis()
        if (curJourney.active && !curJourney.paused && now - lastJourneyLocationPushMs >= 15_000L) {
            lastJourneyLocationPushMs = now
            val locLabel = hardwareMonitor.status.value.locationLabel
            val canSyncOnline = isCloudSignedIn && hardwareMonitor.status.value.online && !OfflineSyncCoordinator.simulatedOfflineMode
            val journeyId = curJourney.journeyId
            if (canSyncOnline && !journeyId.isNullOrBlank()) {
                val res = cloudRepo.recordJourneyLocation(
                    journeyId = journeyId,
                    latitude = lat,
                    longitude = lng,
                    accuracyMeters = accuracy,
                    locationLabel = locLabel,
                    source = "JOURNEY"
                )
                if (res.isFailure) {
                    enqueuePendingOperation(
                        operationType = OfflineSyncCoordinator.OP_JOURNEY_LOCATION,
                        targetRecordId = "jloc_${journeyId}_${now}",
                        payloadJson = SafeHerSupabaseClient.json.encodeToString(
                            JourneyLocationRow.serializer(),
                            JourneyLocationRow(
                                journeyId = journeyId,
                                userId = currentUserId,
                                latitude = lat,
                                longitude = lng,
                                accuracyMeters = accuracy.toDouble(),
                                locationLabel = locLabel,
                                source = "JOURNEY"
                            )
                        )
                    )
                }
            } else if (isCloudSignedIn && !journeyId.isNullOrBlank()) {
                enqueuePendingOperation(
                    operationType = OfflineSyncCoordinator.OP_JOURNEY_LOCATION,
                    targetRecordId = "jloc_${journeyId}_${now}",
                    payloadJson = SafeHerSupabaseClient.json.encodeToString(
                        JourneyLocationRow.serializer(),
                        JourneyLocationRow(
                            journeyId = journeyId,
                            userId = currentUserId,
                            latitude = lat,
                            longitude = lng,
                            accuracyMeters = accuracy.toDouble(),
                            locationLabel = locLabel,
                            source = "JOURNEY"
                        )
                    )
                )
            }
        }
        if (isCloudSignedIn &&
            activeShare != null &&
            activeShare.active &&
            (activeShare.expiresAtMs == 0L || activeShare.expiresAtMs > now) &&
            now - lastLiveSharePushMs >= 10_000L
        ) {
            lastLiveSharePushMs = now
            cloudRepo.startOrUpdateLiveLocationShare(
                ownerName = userProfile.value?.fullName?.ifBlank { activeShare.ownerName } ?: activeShare.ownerName,
                latitude = lat,
                longitude = lng,
                accuracyMeters = accuracy,
                locationLabel = hardwareMonitor.status.value.locationLabel,
                sharedWithEmails = activeShare.sharedWithEmails,
                sharedWithUids = activeShare.sharedWithUids,
                expiresAtMs = activeShare.expiresAtMs,
                active = true
            )
        }
    }

    fun loadNearbyEmergencyPlaces(lat: Double? = null, lng: Double? = null) {
        val hw = hardwareMonitor.status.value
        val fallbackCrumb = breadcrumbs.value.firstOrNull { RealMapEngine.isUsableRealCoordinate(it.latitude, it.longitude) }
        val targetLat = lat ?: if (hw.locationAvailable) hw.latitude else (fallbackCrumb?.latitude ?: 0.0)
        val targetLng = lng ?: if (hw.locationAvailable) hw.longitude else (fallbackCrumb?.longitude ?: 0.0)
        if (!RealMapEngine.isUsableRealCoordinate(targetLat, targetLng)) {
            _placesError.value = "Waiting for valid GPS coordinates to find nearby emergency places."
            return
        }
        viewModelScope.launch {
            _placesLoading.value = true
            _placesError.value = null
            lastPlacesQueryLat = targetLat
            lastPlacesQueryLng = targetLng
            realMapService.fetchNearbyEmergencyPlaces(targetLat, targetLng, radiusMeters = 5000)
                .onSuccess { list ->
                    val now = System.currentTimeMillis()
                    _nearbyPlaces.value = list
                    _placesLastUpdatedMs.value = now
                    _placesLoading.value = false
                    if (list.isNotEmpty()) {
                        dao.replaceCachedSafePlacesBySource(
                            source = "OVERPASS",
                            places = list.map { p ->
                                CachedSafePlaceEntity(
                                    placeId = p.id,
                                    name = p.name,
                                    type = p.type,
                                    phone = p.phone,
                                    address = p.address,
                                    latitude = p.latitude,
                                    longitude = p.longitude,
                                    open24x7 = p.open24x7,
                                    verifiedSource = p.verifiedSource,
                                    source = "OVERPASS",
                                    cachedAtMs = now
                                )
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _placesLoading.value = false
                    _placesError.value = if (_nearbyPlaces.value.isNotEmpty()) {
                        "Offline or network unavailable — showing cached nearby safe places."
                    } else {
                        err.message ?: "Unable to fetch nearby emergency services."
                    }
                }
        }
    }

    fun inspectSafetyAreaAt(lat: Double, lng: Double): SafetyZoneArea {
        val hw = hardwareMonitor.status.value
        val allActiveEvents = (myEmergencyEvents.value + incomingEmergencyAlerts.value).distinctBy { it.id }
        return SafetyZoneEngine.inspectAreaAt(
            lat = lat,
            lng = lng,
            existingZones = defaultSafetyZones.value,
            safetyAreas = safetyAreas.value,
            reports = communityReports.value,
            activeEvents = allActiveEvents,
            safePlaces = mergedNearbySafePlaces.value,
            placesLastUpdatedMs = _placesLastUpdatedMs.value,
            isOfflineMode = !hw.online
        )
    }

    fun searchMapArea(query: String) {
        val clean = query.trim()
        if (clean.length < 2) {
            _mapSearchResults.value = emptyList()
            _mapSearchError.value = null
            return
        }
        viewModelScope.launch {
            _mapSearchLoading.value = true
            _mapSearchError.value = null
            val hw = hardwareMonitor.status.value
            val biasLat = if (hw.locationAvailable) hw.latitude else null
            val biasLng = if (hw.locationAvailable) hw.longitude else null
            realMapService.searchPlaces(clean, biasLat, biasLng)
                .onSuccess { results ->
                    _mapSearchResults.value = results
                    _mapSearchLoading.value = false
                }
                .onFailure { err ->
                    _mapSearchResults.value = emptyList()
                    _mapSearchLoading.value = false
                    _mapSearchError.value = err.message ?: "Search failed."
                }
        }
    }

    fun clearMapSearch() {
        _mapSearchResults.value = emptyList()
        _mapSearchError.value = null
    }

    fun selectMapSearchResult(result: RealSearchResult) {
        _selectedDestination.value = RealGeoPoint(result.latitude, result.longitude)
        _selectedDestinationLabel.value = result.shortName
        _mapSearchResults.value = emptyList()
        _mapSearchError.value = null
    }

    fun calculateRealRouteTo(destLat: Double, destLng: Double, destName: String) {
        val hw = hardwareMonitor.status.value
        _selectedDestination.value = RealGeoPoint(destLat, destLng)
        _selectedDestinationLabel.value = destName
        if (!hw.locationAvailable || !RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)) {
            _routeError.value = "Enable GPS location to calculate a real route from your position."
            return
        }
        viewModelScope.launch {
            _routeLoading.value = true
            _routeError.value = null
            val allActiveEvents = (myEmergencyEvents.value + incomingEmergencyAlerts.value).distinctBy { it.id }
            realMapService.calculateRoutes(
                originLat = hw.latitude,
                originLng = hw.longitude,
                destLat = destLat,
                destLng = destLng,
                destinationName = destName,
                reports = communityReports.value,
                activeEvents = allActiveEvents,
                nearbyPlaces = mergedNearbySafePlaces.value,
                safetyZones = defaultSafetyZones.value
            ).onSuccess { routes ->
                _calculatedRoutes.value = routes
                _selectedMapRoute.value = routes.firstOrNull()
                _routeLoading.value = false
                routes.firstOrNull()?.let { best ->
                    _activeJourney.update {
                        it.copy(
                            originLabel = hw.locationLabel,
                            destinationLabel = destName,
                            selectedRoute = best,
                            etaRemainingMin = best.etaMinutes
                        )
                    }
                }
            }.onFailure { err ->
                _routeLoading.value = false
                _routeError.value = err.message ?: "Could not calculate live route."
            }
        }
    }

    fun selectRealRouteOption(route: RealRouteResult) {
        _selectedMapRoute.value = route
        _activeJourney.update {
            it.copy(selectedRoute = route, etaRemainingMin = route.etaMinutes)
        }
    }

    fun clearCalculatedRoute() {
        _calculatedRoutes.value = emptyList()
        _selectedMapRoute.value = null
        _routeError.value = null
        _selectedDestination.value = null
        _selectedDestinationLabel.value = ""
    }

    fun startSafeJourneyFromRealRoute(
        route: RealRouteResult,
        destination: String,
        checkInMinutes: Int = 5,
        sharedWithGuardians: Boolean = true,
        autoSosEnabled: Boolean = true
    ) {
        val destCheck = SecurityInputValidator.validateFreeText(
            raw = destination,
            fieldName = "destination",
            minLen = 2,
            maxLen = 120,
            context = "safe_journey"
        )
        if (destCheck is ValidationResult.Invalid) {
            showMessage("Please select a valid destination before starting your journey.")
            return
        }
        val cleanDestination = (destCheck as ValidationResult.Valid).sanitizedValue
        val safeCheckInMinutes = checkInMinutes.coerceIn(1, 120)

        viewModelScope.launch {
            val hw = hardwareMonitor.status.value
            val origin = hw.locationLabel
            var journeyId: String? = null
            if (hw.online && isCloudSignedIn) {
                cloudRepo.startJourney(
                    originLabel = origin,
                    destinationLabel = cleanDestination,
                    routeType = route.routeType,
                    etaMinutes = route.etaMinutes.toLong(),
                    checkInMinutes = safeCheckInMinutes.toLong(),
                    sharedWithGuardians = sharedWithGuardians,
                    autoSosEnabled = autoSosEnabled
                ).onSuccess { journeyId = it }
            }

            activeJourneyCheckInMinutes = safeCheckInMinutes
            _activeJourney.value = ActiveJourneyUiState(
                active = true,
                paused = false,
                journeyId = journeyId,
                originLabel = origin,
                destinationLabel = cleanDestination,
                selectedRoute = route,
                etaRemainingMin = route.etaMinutes,
                checkInCountdownSec = safeCheckInMinutes * 60,
                checkInDue = false,
                missedCheckIns = 0,
                routeDeviated = false,
                delayedWarning = false,
                longStopDetected = false,
                sharedWithGuardians = sharedWithGuardians,
                autoSosEnabled = autoSosEnabled,
                progressFraction = 0.0f,
                currentStepIndex = 0,
                startedAtMillis = System.currentTimeMillis()
            )

            // If guardian sharing is requested and guardians have linked emails/UIDs, start a real Firestore live share
            if (sharedWithGuardians && isCloudSignedIn) {
                val guardianEmails = guardians.value
                    .filter { it.liveShareEnabled && it.email.contains("@") }
                    .map { it.email }
                val guardianUids = guardians.value
                    .filter { it.liveShareEnabled && it.guardianUid.isNotBlank() }
                    .map { it.guardianUid }
                if (guardianEmails.isNotEmpty() || guardianUids.isNotEmpty()) {
                    startLiveCloudLocationShare(
                        recipientEmails = guardianEmails,
                        durationMinutes = (route.etaMinutes.toLong() + 30L).coerceIn(15L, 480L),
                        recipientUids = guardianUids
                    )
                }
            }

            val firstStep = route.steps.firstOrNull().orEmpty()
            if (firstStep.isNotBlank()) {
                voiceAssistant.speak("Safe journey started to $cleanDestination. $firstStep", securityPrefs.value.language)
            }

            logAlert(
                category = "JOURNEY",
                title = "Safe Journey Started",
                message = "Tracking real route to $cleanDestination (${route.distanceKm} km, ETA ${route.etaMinutes} min).",
                severity = "INFO"
            )

            journeyTimerJob?.cancel()
            journeyTimerJob = viewModelScope.launch {
                while (_activeJourney.value.active) {
                    delay(1000L)
                    val cur = _activeJourney.value
                    if (cur.paused) continue
                    val nextCountdown = (cur.checkInCountdownSec - 1).coerceAtLeast(0)
                    if (nextCountdown == 0 && !cur.checkInDue) {
                        val missed = cur.missedCheckIns + 1
                        _activeJourney.update {
                            it.copy(
                                checkInCountdownSec = 0,
                                checkInDue = true,
                                missedCheckIns = missed
                            )
                        }
                        logAlert(
                            category = "JOURNEY",
                            title = "Safety Check-In Due",
                            message = "Please confirm you are safe on your route to ${cur.destinationLabel}.",
                            severity = "WARNING"
                        )
                        if (missed >= 2 && cur.autoSosEnabled && !_activeSos.value.active) {
                            triggerSos(triggerType = "JOURNEY_ESCALATION", silentMode = false)
                        }
                    } else {
                        _activeJourney.update { it.copy(checkInCountdownSec = nextCountdown) }
                    }
                }
            }
        }
    }

    fun confirmJourneyCheckIn() {
        _activeJourney.update {
            it.copy(
                checkInDue = false,
                checkInCountdownSec = (activeJourneyCheckInMinutes.coerceAtLeast(1) * 60),
                routeDeviated = false,
                delayedWarning = false
            )
        }
        showMessage("Check-in confirmed!")
    }

    fun completeSafeJourneyArrived() {
        val cur = _activeJourney.value
        if (!cur.active) return
        viewModelScope.launch {
            journeyTimerJob?.cancel()
            if (isCloudSignedIn) {
                cur.journeyId?.let { id ->
                    cloudRepo.updateJourney(journeyId = id, status = "COMPLETED")
                }
            }
            _activeJourney.value = ActiveJourneyUiState(active = false)
            logAlert(
                category = "JOURNEY",
                title = "Safe Arrival Confirmed",
                message = "Arrived safely at ${cur.destinationLabel}. Journey marked completed.",
                severity = "SUCCESS"
            )
            showMessage("Safe arrival logged.")
        }
    }

    fun cancelSafeJourney() {
        val cur = _activeJourney.value
        if (!cur.active) return
        viewModelScope.launch {
            journeyTimerJob?.cancel()
            if (isCloudSignedIn) {
                cur.journeyId?.let { id ->
                    cloudRepo.updateJourney(journeyId = id, status = "CANCELLED")
                }
            }
            _activeJourney.value = ActiveJourneyUiState(active = false)
            logAlert(
                category = "JOURNEY",
                title = "Safe Journey Cancelled",
                message = "Tracking to ${cur.destinationLabel} was cancelled by the user.",
                severity = "INFO"
            )
            showMessage("Journey cancelled. Live tracking stopped.")
        }
    }

    // --- MODULE 8: TRUSTED GUARDIANS (Optimistic UI + Batched Writes) ---
    fun addGuardian(name: String, phone: String, relation: String, priority: Long) {
        val nameCheck = SecurityInputValidator.validateName(name, "guardianName", "add_guardian")
        val phoneCheck = SecurityInputValidator.validateRequiredPhone(phone, "guardianPhone", "add_guardian")
        val relCheck = SecurityInputValidator.validateFreeText(
            raw = relation.ifBlank { "Family" },
            fieldName = "relation",
            minLen = 1,
            maxLen = 40,
            context = "add_guardian"
        )
        if (nameCheck is ValidationResult.Invalid || phoneCheck is ValidationResult.Invalid || relCheck is ValidationResult.Invalid) {
            showMessage("Enter a valid guardian name and phone number.")
            return
        }
        val cleanName = (nameCheck as ValidationResult.Valid).sanitizedValue
        val cleanPhone = (phoneCheck as ValidationResult.Valid).sanitizedValue
        val cleanRelation = (relCheck as ValidationResult.Valid).sanitizedValue
        val clampedPriority = priority.coerceIn(1L, 10L)

        val currentGuardians = guardians.value
        if (currentGuardians.size >= SafeHerDomainRules.MAX_TRUSTED_GUARDIANS) {
            showMessage("Maximum of ${SafeHerDomainRules.MAX_TRUSTED_GUARDIANS} trusted guardians reached.")
            return
        }
        if (SafeHerDomainRules.isDuplicateGuardianPhone(cleanPhone, currentGuardians.map { it.phone })) {
            showMessage("This mobile number is already in your Trusted Guardians.")
            return
        }

        val opId = "op_g_add_${UUID.randomUUID()}"
        val optimisticGuardian = TrustedGuardian(
            id = "pending_$opId",
            name = cleanName,
            phone = cleanPhone,
            relation = cleanRelation,
            priority = clampedPriority,
            verified = false,
            liveShareEnabled = true,
            inviteStatus = "INVITED"
        )
        _optimisticGuardians.update { it.addOptimistic(opId, optimisticGuardian) }

        viewModelScope.launch {
            if (!isCloudSignedIn) {
                logAlert(
                    category = "GUARDIAN",
                    title = "Guardian Added (Local Mode)",
                    message = "$cleanName ($cleanRelation) added at Priority $clampedPriority.",
                    severity = "INFO"
                )
                showMessage("Added $cleanName to Trusted Guardians.")
                return@launch
            }
            cloudRepo.addGuardian(cleanName, cleanPhone, cleanRelation, clampedPriority)
                .onSuccess { serverId ->
                    _optimisticGuardians.update { it.confirmAdd(opId, serverId) }
                    logAlert(
                        category = "GUARDIAN",
                        title = "Guardian Invited",
                        message = "$cleanName ($cleanRelation) added at Priority $clampedPriority.",
                        severity = "INFO"
                    )
                    showMessage("Added $cleanName to Trusted Guardians.")
                    delay(450L)
                    _optimisticGuardians.update { it.clearOperation(opId) }
                }
                .onFailure { err ->
                    // Instant rollback of optimistic guardian on failure
                    _optimisticGuardians.update { it.clearOperation(opId) }
                    SafeHerSecurityLogger.logInternalError("GUARDIANS", "Add guardian failed", err)
                    showMessage(SafeHerSecurityLogger.toPublicErrorMessage(err, "Could not add guardian. Changes were reverted."))
                }
        }
    }

    fun saveGuardiansBatch(ops: List<GuardianBatchOp>) {
        if (ops.isEmpty()) return
        val opId = "op_g_batch_${UUID.randomUUID()}"
        val seenPhones = mutableListOf<String>()
        val validOps = ops.filter { op ->
            val okName = SecurityInputValidator.validateName(op.name, "guardianName", "batch_guardian") is ValidationResult.Valid
            val okPhone = SecurityInputValidator.validateRequiredPhone(op.phone, "guardianPhone", "batch_guardian") is ValidationResult.Valid
            val okRel = !SecurityInputValidator.containsHtmlOrScript(op.relation)
            val isDup = SafeHerDomainRules.isDuplicateGuardianPhone(op.phone, seenPhones)
            if (okName && okPhone && okRel && !isDup) {
                seenPhones.add(op.phone)
                true
            } else {
                false
            }
        }.take(SafeHerDomainRules.MAX_TRUSTED_GUARDIANS)
        if (validOps.isEmpty()) {
            showMessage("Please enter at least one valid, non-duplicate guardian contact.")
            return
        }

        // Apply all guardian additions & edits optimistically in one UI frame
        _optimisticGuardians.update { current ->
            var next = current
            validOps.forEachIndexed { idx, op ->
                val cleanName = op.name.trim().take(80)
                val cleanPhone = op.phone.trim().take(24)
                val cleanRelation = op.relation.trim().ifBlank { "Family" }.take(40)
                val clampedPriority = op.priority.coerceIn(1L, 10L)
                if (op.existingId.isNullOrBlank()) {
                    next = next.addOptimistic(
                        opId = opId,
                        guardian = TrustedGuardian(
                            id = "pending_${opId}_$idx",
                            name = cleanName,
                            phone = cleanPhone,
                            relation = cleanRelation,
                            priority = clampedPriority,
                            verified = false,
                            liveShareEnabled = op.liveShareEnabled,
                            inviteStatus = "INVITED"
                        )
                    )
                } else {
                    next = next.addUpdate(
                        OptimisticGuardianUpdate(
                            opId = opId,
                            guardianId = op.existingId,
                            name = cleanName,
                            phone = cleanPhone,
                            relation = cleanRelation,
                            priority = clampedPriority
                        )
                    )
                }
            }
            next
        }

        viewModelScope.launch {
            if (!isCloudSignedIn) {
                showMessage("Saved ${validOps.size} trusted guardian(s) locally.")
                return@launch
            }
            cloudRepo.saveGuardiansBatch(validOps)
                .onSuccess {
                    showMessage("Saved ${validOps.size} trusted guardian(s) in batch.")
                    delay(450L)
                    _optimisticGuardians.update { it.clearOperation(opId) }
                }
                .onFailure { err ->
                    _optimisticGuardians.update { it.clearOperation(opId) }
                    SafeHerSecurityLogger.logInternalError("GUARDIANS", "Batch save guardians failed", err)
                    showMessage(SafeHerSecurityLogger.toPublicErrorMessage(err, "Could not save guardian changes."))
                }
        }
    }

    fun toggleGuardianVerified(guardian: TrustedGuardian) {
        val nextVerified = !guardian.verified
        val nextStatus = if (nextVerified) "VERIFIED" else "INVITED"
        val opId = "op_g_ver_${UUID.randomUUID()}"
        _optimisticGuardians.update {
            it.addUpdate(
                OptimisticGuardianUpdate(
                    opId = opId,
                    guardianId = guardian.id,
                    verified = nextVerified,
                    inviteStatus = nextStatus
                )
            )
        }
        viewModelScope.launch {
            if (!isCloudSignedIn) {
                showMessage(if (nextVerified) "${guardian.name} marked Verified." else "Verification reset.")
                return@launch
            }
            cloudRepo.updateGuardian(
                guardian.id,
                mapOf(
                    "verified" to nextVerified,
                    "inviteStatus" to nextStatus
                )
            ).onSuccess {
                showMessage(if (nextVerified) "${guardian.name} marked Verified." else "Verification reset.")
                delay(350L)
                _optimisticGuardians.update { it.clearOperation(opId) }
            }.onFailure { err ->
                _optimisticGuardians.update { it.clearOperation(opId) }
                SafeHerSecurityLogger.logInternalError("GUARDIANS", "Toggle verification failed", err)
                showMessage(SafeHerSecurityLogger.toPublicErrorMessage(err, "Could not update guardian verification."))
            }
        }
    }

    fun toggleGuardianLiveShare(guardian: TrustedGuardian) {
        val nextShare = !guardian.liveShareEnabled
        val opId = "op_g_share_${UUID.randomUUID()}"
        _optimisticGuardians.update {
            it.addUpdate(
                OptimisticGuardianUpdate(
                    opId = opId,
                    guardianId = guardian.id,
                    liveShareEnabled = nextShare
                )
            )
        }
        viewModelScope.launch {
            if (!isCloudSignedIn) return@launch
            cloudRepo.updateGuardian(
                guardian.id,
                mapOf("liveShareEnabled" to nextShare)
            ).onSuccess {
                delay(350L)
                _optimisticGuardians.update { it.clearOperation(opId) }
            }.onFailure { err ->
                _optimisticGuardians.update { it.clearOperation(opId) }
                showMessage("Reverted live share toggle: ${err.localizedMessage ?: "Update failed."}")
            }
        }
    }

    fun updateGuardianDetails(
        guardianId: String,
        name: String,
        phone: String,
        relation: String,
        priority: Long
    ) {
        val nameCheck = SecurityInputValidator.validateName(name, "guardianName", "edit_guardian")
        val phoneCheck = SecurityInputValidator.validateRequiredPhone(phone, "guardianPhone", "edit_guardian")
        if (nameCheck is ValidationResult.Invalid || phoneCheck is ValidationResult.Invalid) {
            showMessage("Enter a valid guardian name and phone number.")
            return
        }
        val cleanName = (nameCheck as ValidationResult.Valid).sanitizedValue
        val cleanPhone = (phoneCheck as ValidationResult.Valid).sanitizedValue
        val cleanRelation = SecurityInputValidator.stripHtmlTags(relation).ifBlank { "Family" }.take(40)
        val clampedPriority = priority.coerceIn(1L, 10L)
        val otherPhones = guardians.value.filter { it.id != guardianId }.map { it.phone }
        if (SafeHerDomainRules.isDuplicateGuardianPhone(cleanPhone, otherPhones)) {
            showMessage("Another guardian already uses this mobile number.")
            return
        }
        val opId = "op_g_edit_${UUID.randomUUID()}"

        _optimisticGuardians.update {
            it.addUpdate(
                OptimisticGuardianUpdate(
                    opId = opId,
                    guardianId = guardianId,
                    name = cleanName,
                    phone = cleanPhone,
                    relation = cleanRelation,
                    priority = clampedPriority
                )
            )
        }
        viewModelScope.launch {
            if (!isCloudSignedIn) {
                showMessage("Updated $cleanName in Trusted Guardians.")
                return@launch
            }
            cloudRepo.updateGuardian(
                guardianId,
                mapOf(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "relation" to cleanRelation,
                    "priority" to clampedPriority
                )
            ).onSuccess {
                showMessage("Updated $cleanName in Trusted Guardians.")
                delay(350L)
                _optimisticGuardians.update { it.clearOperation(opId) }
            }.onFailure { err ->
                _optimisticGuardians.update { it.clearOperation(opId) }
                showMessage("Reverted edit: ${err.localizedMessage ?: "Update failed."}")
            }
        }
    }

    fun removeGuardian(guardianId: String) {
        val opId = "op_g_del_${UUID.randomUUID()}"
        _optimisticGuardians.update { it.addDelete(opId, guardianId) }
        viewModelScope.launch {
            if (!isCloudSignedIn) {
                showMessage("Guardian removed.")
                return@launch
            }
            cloudRepo.deleteGuardian(guardianId)
                .onSuccess {
                    showMessage("Guardian removed.")
                    delay(350L)
                    _optimisticGuardians.update { it.clearOperation(opId) }
                }
                .onFailure { err ->
                    _optimisticGuardians.update { it.clearOperation(opId) }
                    showMessage("Restored guardian: ${err.localizedMessage ?: "Delete failed."}")
                }
        }
    }

    // --- MODULE 9 & 12: COMMUNITY SAFETY & REPORTING (Optimistic UI + Cache Invalidation) ---
    fun submitCommunityReport(
        category: String,
        severity: String,
        locationLabel: String,
        description: String,
        anonymous: Boolean,
        mapX: Double,
        mapY: Double,
        hasEvidencePhoto: Boolean,
        mediaUri: Uri? = null,
        mediaIsVideo: Boolean = false
    ) {
        viewModelScope.launch {
            val safeCategory = SafeHerDomainRules.normalizeCommunityCategoryForFirestore(category)
            val safeSeverity = SafeHerDomainRules.normalizeSeverity(severity)

            // Duplicate report detection against existing nearby reports
            val cleanLoc = locationLabel.trim().lowercase()
            val duplicate = communityReports.value.firstOrNull { existing ->
                existing.category.equals(safeCategory, ignoreCase = true) &&
                    (existing.locationLabel.trim().lowercase() == cleanLoc ||
                        (kotlin.math.abs(existing.mapX - mapX) < 0.04 && kotlin.math.abs(existing.mapY - mapY) < 0.04))
            }
            if (duplicate != null) {
                confirmCommunityReport(duplicate)
                return@launch
            }

            val descCheck = SecurityInputValidator.validateFreeText(
                raw = description,
                fieldName = "reportDescription",
                minLen = 3,
                maxLen = 600,
                context = "community_report"
            )
            val locCheck = SecurityInputValidator.validateFreeText(
                raw = locationLabel.ifBlank { "Marked Map Spot" },
                fieldName = "reportLocation",
                minLen = 1,
                maxLen = 140,
                context = "community_report"
            )
            if (descCheck is ValidationResult.Invalid || locCheck is ValidationResult.Invalid) {
                showMessage("Please provide a valid plain-text description and location.")
                return@launch
            }
            val cleanDesc = (descCheck as ValidationResult.Valid).sanitizedValue
            val cleanLocLabel = (locCheck as ValidationResult.Valid).sanitizedValue

            val reporter = userProfile.value?.fullName ?: "SafeHer Member"
            val reportDocId = "REP-${UUID.randomUUID().toString().take(10).uppercase()}"
            val opId = "op_rep_${UUID.randomUUID()}"
            val hw = hardwareStatus.value
            val hasCoords = hw.locationAvailable && RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)
            val optimisticReport = CommunityReport(
                id = "pending_$opId",
                authorUid = currentUserId,
                visibility = "COMMUNITY",
                anonymous = anonymous,
                reporterLabel = if (anonymous) "Anonymous Member" else reporter.trim().ifBlank { "SafeHer Member" }.take(60),
                category = safeCategory,
                severity = safeSeverity,
                locationLabel = cleanLocLabel,
                mapX = mapX.coerceIn(0.0, 1.0),
                mapY = mapY.coerceIn(0.0, 1.0),
                latitude = if (hasCoords) hw.latitude else 0.0,
                longitude = if (hasCoords) hw.longitude else 0.0,
                hasRealCoordinates = hasCoords,
                description = cleanDesc,
                hasEvidencePhoto = hasEvidencePhoto || mediaUri != null,
                status = "OPEN",
                createdAt = Timestamp.now()
            )
            _optimisticReports.update { it.addOptimistic(opId, optimisticReport) }

            val cleanReporterLabel = if (anonymous) {
                "Anonymous Member"
            } else {
                reporter.trim().ifBlank { "SafeHer Member" }.take(60)
            }

            if (!isCloudSignedIn || !hw.online) {
                val localReportId = "OFFREP-${UUID.randomUUID().toString().take(8).uppercase()}"
                dao.upsertOfflineCommunityReport(
                    OfflineCommunityReportEntity(
                        reportId = localReportId,
                        anonymous = anonymous,
                        reporterLabel = cleanReporterLabel,
                        category = safeCategory,
                        severity = safeSeverity,
                        locationLabel = cleanLocLabel,
                        latitude = if (hasCoords) hw.latitude else 0.0,
                        longitude = if (hasCoords) hw.longitude else 0.0,
                        mapX = mapX.coerceIn(0.0, 1.0),
                        mapY = mapY.coerceIn(0.0, 1.0),
                        description = cleanDesc,
                        hasEvidencePhoto = hasEvidencePhoto || mediaUri != null,
                        localMediaUri = mediaUri?.toString().orEmpty(),
                        mediaIsVideo = mediaIsVideo,
                        syncedToCloud = false,
                        ownerUid = if (isCloudSignedIn) currentUserId else ""
                    )
                )
                _optimisticReports.update { it.clearOperation(opId) }
                if (isCloudSignedIn) {
                    OfflineSyncScheduler.enqueueWhenConnected(appContext)
                }
                logAlert(
                    category = "COMMUNITY",
                    title = "Incident Report Saved Offline",
                    message = "Stored $cleanLocLabel ($safeCategory) locally. Will auto-sync when internet returns.",
                    severity = "INFO"
                )
                showMessage("Saved offline — will auto-sync to cloud when internet returns.")
                return@launch
            }

            // Upload real photo/video media to private Supabase Storage buckets when selected
            var uploadedMediaUrl = ""
            var uploadedMediaResult: com.example.data.cloud.UploadedMediaResult? = null
            if (mediaUri != null) {
                val uploadRes = if (mediaIsVideo) {
                    storageRepo.uploadIncidentVideo(reportDocId, mediaUri)
                } else {
                    storageRepo.uploadIncidentImage(reportDocId, mediaUri)
                }
                when (uploadRes) {
                    is AppResult.Success -> {
                        uploadedMediaResult = uploadRes.value
                        uploadedMediaUrl = uploadRes.value.signedUrl ?: uploadRes.value.storageRef
                    }
                    is AppResult.Failure -> {
                        showMessage("Media upload failed (${uploadRes.error.userMessage}). Submitting report text without cloud media.")
                    }
                }
            }

            cloudRepo.submitCommunityReport(
                anonymous = anonymous,
                reporterLabel = reporter,
                category = safeCategory,
                severity = safeSeverity,
                locationLabel = cleanLocLabel,
                mapX = mapX,
                mapY = mapY,
                description = cleanDesc,
                hasEvidencePhoto = uploadedMediaUrl.isNotBlank() || hasEvidencePhoto,
                documentId = reportDocId,
                latitude = if (hasCoords) hw.latitude else 0.0,
                longitude = if (hasCoords) hw.longitude else 0.0,
                hasRealCoordinates = hasCoords,
                mediaUrl = uploadedMediaUrl
            ).onSuccess { serverId ->
                val uploaded = uploadedMediaResult
                if (uploaded != null) {
                    val incReportId = cloudRepo.createIncidentReport(
                        reportId = "inc_$serverId",
                        communityReportId = serverId,
                        reportType = "UNSAFE_AREA",
                        category = safeCategory,
                        severity = safeSeverity,
                        title = safeCategory.replace('_', ' '),
                        description = cleanDesc,
                        latitude = if (hasCoords) hw.latitude else 0.0,
                        longitude = if (hasCoords) hw.longitude else 0.0,
                        locationLabel = cleanLocLabel,
                        anonymous = anonymous,
                        visibility = "COMMUNITY"
                    ).getOrNull()
                    val medId = cloudRepo.recordMediaMetadata(
                        mediaId = "med_$serverId",
                        bucketId = uploaded.bucketId,
                        storagePath = uploaded.storagePath,
                        sanitizedFilename = File(uploaded.storagePath).name,
                        mimeType = uploaded.mimeType,
                        fileExtension = uploaded.fileExtension,
                        fileSizeBytes = uploaded.fileSizeBytes,
                        mediaKind = if (mediaIsVideo) "VIDEO" else "IMAGE",
                        checksumSha256 = uploaded.sha256Hex,
                        linkedTable = "incident_reports",
                        linkedRecordId = incReportId ?: serverId,
                        latitude = if (hasCoords) hw.latitude else 0.0,
                        longitude = if (hasCoords) hw.longitude else 0.0,
                        locationLabel = cleanLocLabel
                    ).getOrNull()
                    cloudRepo.linkIncidentMedia(
                        id = "imed_$serverId",
                        incidentReportId = incReportId,
                        mediaMetadataId = medId,
                        mediaKind = if (mediaIsVideo) "VIDEO" else "IMAGE",
                        bucketId = uploaded.bucketId,
                        storagePath = uploaded.storagePath,
                        mimeType = uploaded.mimeType,
                        fileSizeBytes = uploaded.fileSizeBytes,
                        checksumSha256 = uploaded.sha256Hex
                    )
                }
                _optimisticReports.update { it.confirmAdd(opId, serverId) }
                RenderedFragmentCache.shared.invalidateFragment(RenderedFragmentCache.FRAGMENT_AI_REGIONAL_BRIEF)
                logAlert(
                    category = "COMMUNITY",
                    title = "Safety Report Published",
                    message = "Marked $cleanLocLabel ($safeCategory) on the Community Safety Heatmap.",
                    severity = "INFO"
                )
                showMessage("Community report submitted.")
                delay(450L)
                _optimisticReports.update { it.clearOperation(opId) }
            }.onFailure { err ->
                val localReportId = "OFFREP-${UUID.randomUUID().toString().take(8).uppercase()}"
                dao.upsertOfflineCommunityReport(
                    OfflineCommunityReportEntity(
                        reportId = localReportId,
                        anonymous = anonymous,
                        reporterLabel = cleanReporterLabel,
                        category = safeCategory,
                        severity = safeSeverity,
                        locationLabel = cleanLocLabel,
                        latitude = if (hasCoords) hw.latitude else 0.0,
                        longitude = if (hasCoords) hw.longitude else 0.0,
                        mapX = mapX.coerceIn(0.0, 1.0),
                        mapY = mapY.coerceIn(0.0, 1.0),
                        description = cleanDesc,
                        hasEvidencePhoto = hasEvidencePhoto,
                        localMediaUri = mediaUri?.toString().orEmpty(),
                        mediaIsVideo = mediaIsVideo,
                        syncedToCloud = false,
                        syncError = err.localizedMessage?.take(120),
                        ownerUid = if (isCloudSignedIn) currentUserId else ""
                    )
                )
                _optimisticReports.update { it.clearOperation(opId) }
                OfflineSyncScheduler.enqueueWhenConnected(appContext)
                showMessage("Cloud unreachable — saved offline and queued for auto-sync.")
            }
        }
    }

    fun submitGeoIncidentReport(
        category: String,
        severity: String,
        locationLabel: String,
        description: String,
        anonymous: Boolean,
        latitude: Double,
        longitude: Double
    ) {
        val descCheck = SecurityInputValidator.validateFreeText(description, "description", 3, 600, "geo_report")
        if (descCheck is ValidationResult.Invalid) {
            showMessage(descCheck.publicMessage)
            return
        }
        if (!RealMapEngine.isUsableRealCoordinate(latitude, longitude)) {
            showMessage("Valid map coordinates are required to place an incident on the crime heatmap.")
            return
        }
        val cleanDesc = (descCheck as ValidationResult.Valid).sanitizedValue
        val cleanLoc = SecurityInputValidator.stripHtmlTags(locationLabel).trim().ifBlank {
            String.format(Locale.US, "Pin %.5f, %.5f", latitude, longitude)
        }.take(140)
        val safeCategory = SafeHerDomainRules.normalizeCommunityCategoryForFirestore(category)
        val safeSeverity = SafeHerDomainRules.normalizeSeverity(severity)
        val reporter = userProfile.value?.fullName ?: "SafeHer Member"

        viewModelScope.launch {
            if (!isCloudSignedIn || !hardwareStatus.value.online) {
                val localReportId = "OFFREP-${UUID.randomUUID().toString().take(8).uppercase()}"
                dao.upsertOfflineCommunityReport(
                    OfflineCommunityReportEntity(
                        reportId = localReportId,
                        anonymous = anonymous,
                        reporterLabel = if (anonymous) "Anonymous Member" else reporter.take(60),
                        category = safeCategory,
                        severity = safeSeverity,
                        locationLabel = cleanLoc,
                        latitude = latitude,
                        longitude = longitude,
                        mapX = 0.5,
                        mapY = 0.5,
                        description = cleanDesc,
                        hasEvidencePhoto = false,
                        syncedToCloud = false,
                        ownerUid = if (isCloudSignedIn) currentUserId else ""
                    )
                )
                if (isCloudSignedIn) OfflineSyncScheduler.enqueueWhenConnected(appContext)
                showMessage("Geo-tagged incident saved offline — will sync & update heatmap when online.")
                return@launch
            }
            val opId = "rep_${UUID.randomUUID().toString().take(8)}"
            val pendingGeoReport = CommunityReport(
                id = "pending_$opId",
                authorUid = currentUserId,
                visibility = "COMMUNITY",
                anonymous = anonymous,
                reporterLabel = if (anonymous) "Anonymous Member" else reporter.take(60),
                category = safeCategory,
                severity = safeSeverity,
                locationLabel = cleanLoc,
                mapX = 0.5,
                mapY = 0.5,
                latitude = latitude,
                longitude = longitude,
                hasRealCoordinates = true,
                description = cleanDesc,
                hasEvidencePhoto = false,
                status = "OPEN",
                createdAt = Timestamp.now()
            )
            _optimisticReports.update { it.addOptimistic(opId, pendingGeoReport) }
            cloudRepo.submitCommunityReport(
                anonymous = anonymous,
                reporterLabel = reporter,
                category = safeCategory,
                severity = safeSeverity,
                locationLabel = cleanLoc,
                mapX = 0.5,
                mapY = 0.5,
                description = cleanDesc,
                hasEvidencePhoto = false,
                latitude = latitude,
                longitude = longitude,
                hasRealCoordinates = true
            ).onSuccess { serverId ->
                _optimisticReports.update { it.confirmAdd(opId, serverId) }
                cloudRepo.recordUserNotification(
                    title = "Incident Added to Crime Heatmap",
                    body = "$safeCategory ($safeSeverity) reported at $cleanLoc.",
                    category = "COMMUNITY"
                )
                showMessage("Incident published to live Crime Heatmap!")
            }.onFailure { err ->
                _optimisticReports.update { it.clearOperation(opId) }
                showMessage("Could not publish report — reverted: ${err.localizedMessage ?: "Permission or network error"}")
            }
        }
    }

    fun resolveOwnCommunityReport(report: CommunityReport) {
        if (!isCloudSignedIn) {
            showMessage("Sign in to update cloud reports.")
            return
        }
        val opId = "res_${UUID.randomUUID().toString().take(8)}"
        _optimisticReports.update { it.addStatusUpdate(opId, report.id, "RESOLVED") }
        viewModelScope.launch {
            cloudRepo.updateCommunityReport(
                reportId = report.id,
                description = report.description,
                severity = report.severity,
                status = "RESOLVED"
            ).onSuccess {
                _optimisticReports.update { it.clearOperation(opId) }
                showMessage("Report marked resolved and removed from active heatmap.")
            }.onFailure { err ->
                _optimisticReports.update { it.clearOperation(opId) }
                showMessage("Unable to update report — changes reverted: ${err.localizedMessage ?: "Error"}")
            }
        }
    }

    fun deleteOwnCommunityReport(reportId: String) {
        if (!isCloudSignedIn) {
            showMessage("Sign in to withdraw cloud reports.")
            return
        }
        val opId = "del_${UUID.randomUUID().toString().take(8)}"
        _optimisticReports.update { it.addDelete(opId, reportId) }
        viewModelScope.launch {
            cloudRepo.deleteCommunityReport(reportId)
                .onSuccess {
                    _optimisticReports.update { it.clearOperation(opId) }
                    showMessage("Report withdrawn.")
                }
                .onFailure { err ->
                    _optimisticReports.update { it.clearOperation(opId) }
                    showMessage("Unable to withdraw report — restored: ${err.localizedMessage ?: "Error"}")
                }
        }
    }

    fun startLiveCloudLocationShare(
        recipientEmails: List<String>,
        durationMinutes: Long,
        recipientUids: List<String> = emptyList()
    ) {
        val hw = hardwareMonitor.status.value
        if (!hw.locationAvailable || !RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)) {
            showMessage("Live GPS fix is required before starting live location sharing.")
            return
        }
        if (!isCloudSignedIn) {
            showMessage("Sign in with a cloud account to broadcast real-time Supabase location sharing.")
            return
        }
        val expiresAtMs = System.currentTimeMillis() + (durationMinutes.coerceIn(5L, 720L) * 60_000L)
        viewModelScope.launch {
            cloudRepo.startOrUpdateLiveLocationShare(
                ownerName = userProfile.value?.fullName?.ifBlank { "SafeHer Member" } ?: "SafeHer Member",
                latitude = hw.latitude,
                longitude = hw.longitude,
                accuracyMeters = hw.locationAccuracyMeters,
                locationLabel = hw.locationLabel,
                sharedWithEmails = recipientEmails,
                sharedWithUids = recipientUids,
                expiresAtMs = expiresAtMs,
                active = true
            ).onSuccess {
                lastLiveSharePushMs = System.currentTimeMillis()
                val recipientCount = (recipientEmails.size + recipientUids.size).coerceAtLeast(1)
                if (!_activeSos.value.active) {
                    EmergencyBackgroundService.startForLiveLocationShare(appContext, recipientCount)
                }
                cloudRepo.recordUserNotification(
                    title = "Live Location Sharing Started",
                    body = "Sharing live GPS with $recipientCount authorized contact(s) for $durationMinutes min.",
                    category = "LOCATION_SHARE"
                )
                showMessage("Live location sharing active for $durationMinutes min.")
            }.onFailure { err ->
                showMessage("Could not start live sharing: ${err.localizedMessage ?: "Check connection"}")
            }
        }
    }

    fun revokeLiveShareRecipient(emailToRemove: String) {
        val current = myLocationShare.value ?: return
        val normalized = emailToRemove.trim().lowercase()
        val remainingEmails = current.sharedWithEmails.filterNot { it.equals(normalized, ignoreCase = true) }
        if (remainingEmails.isEmpty() && current.sharedWithUids.isEmpty()) {
            stopLiveCloudLocationShare()
            return
        }
        val hw = hardwareMonitor.status.value
        viewModelScope.launch {
            cloudRepo.startOrUpdateLiveLocationShare(
                ownerName = current.ownerName,
                latitude = if (hw.locationAvailable) hw.latitude else current.latitude,
                longitude = if (hw.locationAvailable) hw.longitude else current.longitude,
                accuracyMeters = if (hw.locationAvailable) hw.locationAccuracyMeters else current.accuracyMeters.toFloat(),
                locationLabel = if (hw.locationAvailable) hw.locationLabel else current.locationLabel,
                sharedWithEmails = remainingEmails,
                sharedWithUids = current.sharedWithUids,
                expiresAtMs = current.expiresAtMs,
                active = true
            ).onSuccess {
                showMessage("Revoked live location access for $normalized.")
            }.onFailure { err ->
                showMessage("Could not update recipients: ${err.localizedMessage ?: "Error"}")
            }
        }
    }

    fun stopLiveCloudLocationShare() {
        viewModelScope.launch {
            if (!isCloudSignedIn) return@launch
            cloudRepo.stopLiveLocationShare()
                .onSuccess {
                    if (!_activeSos.value.active) {
                        EmergencyBackgroundService.stop(appContext)
                    }
                    showMessage("Live location sharing stopped.")
                }
                .onFailure { err -> showMessage("Unable to stop sharing: ${err.localizedMessage ?: "Error"}") }
        }
    }

    fun sendAssistanceRequest(volunteer: VolunteerProfile, message: String) {
        if (!isCloudSignedIn) {
            showMessage("Sign in to send community assistance requests.")
            return
        }
        val hw = hardwareMonitor.status.value
        viewModelScope.launch {
            cloudRepo.sendAssistanceRequest(
                requesterName = userProfile.value?.fullName?.ifBlank { "SafeHer Member" } ?: "SafeHer Member",
                volunteerUid = volunteer.userId,
                volunteerName = volunteer.displayName,
                message = message,
                locationLabel = hw.locationLabel,
                latitude = if (hw.locationAvailable) hw.latitude else 0.0,
                longitude = if (hw.locationAvailable) hw.longitude else 0.0
            ).onSuccess {
                cloudRepo.recordUserNotification(
                    title = "Assistance Request Sent",
                    body = "Sent request to ${volunteer.displayName}: ${message.take(100)}",
                    category = "ASSISTANCE_REQUEST"
                )
                showMessage("Assistance request sent to ${volunteer.displayName}.")
            }.onFailure { err ->
                showMessage("Unable to send request: ${err.localizedMessage ?: "Error"}")
            }
        }
    }

    fun respondToAssistanceRequest(requestId: String, newStatus: String) {
        if (!isCloudSignedIn) return
        viewModelScope.launch {
            cloudRepo.respondToAssistanceRequest(requestId, newStatus)
                .onSuccess { showMessage("Request marked $newStatus.") }
                .onFailure { err -> showMessage("Could not update request: ${err.localizedMessage ?: "Error"}") }
        }
    }

    fun confirmCommunityReport(report: CommunityReport) {
        viewModelScope.launch {
            prefsStore.markReportConfirmed(report.id)
            if (isCloudSignedIn && hardwareMonitor.status.value.online && !report.id.startsWith("OFFREP-") && !report.id.startsWith("pending_")) {
                val res = cloudRepo.confirmCommunityReport(report.id)
                if (res.isFailure) {
                    prefsStore.unmarkReportConfirmed(report.id)
                    showMessage("Unable to record confirmation — reverted: ${res.exceptionOrNull()?.localizedMessage ?: "Check connection"}")
                    return@launch
                }
            }
            logAlert(
                category = "COMMUNITY",
                title = "Report Confirmed",
                message = "You confirmed ${report.category} near ${report.locationLabel}.",
                severity = "INFO"
            )
            showMessage("Confirmed report at ${report.locationLabel}.")
        }
    }

    fun flagCommunityReport(reportId: String, reason: String, details: String = "") {
        if (!isCloudSignedIn) {
            showMessage("Sign in to flag community reports for moderation.")
            return
        }
        if (reportId.startsWith("OFFREP-") || reportId.startsWith("pending_")) {
            showMessage("Wait for this report to finish syncing before flagging.")
            return
        }
        viewModelScope.launch {
            cloudRepo.flagCommunityReport(reportId, reason, details)
                .onSuccess {
                    showMessage("Report flagged for review ($reason).")
                }
                .onFailure { err ->
                    showMessage("Unable to flag report: ${err.localizedMessage ?: "Check connection"}")
                }
        }
    }

    fun registerAsVolunteer(
        areaLabel: String,
        radiusKm: Long,
        skills: String,
        available: Boolean,
        shareRealGps: Boolean = false
    ) {
        val hw = hardwareMonitor.status.value
        val name = userProfile.value?.fullName?.ifBlank { "SafeHer Helper" } ?: "SafeHer Helper"
        val cleanArea = areaLabel.trim().ifBlank {
            if (hw.locationAvailable && hw.reverseGeocodedAddress.isNotBlank()) hw.reverseGeocodedAddress
            else "Local Community"
        }.take(120)
        val cleanSkills = skills.trim().ifBlank { "First Response & Safe Escort" }.take(160)
        val clampedRadius = radiusKm.coerceIn(1L, 25L)
        val useGps = shareRealGps && hw.locationAvailable && RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)
        val opId = "op_vol_${UUID.randomUUID()}"

        _optimisticVolunteers.update {
            it.addUpsert(
                opId,
                VolunteerProfile(
                    id = currentUserId,
                    userId = currentUserId,
                    visibility = "PUBLIC",
                    displayName = name,
                    areaLabel = cleanArea,
                    available = available,
                    radiusKm = clampedRadius,
                    skills = cleanSkills,
                    verificationStatus = "SELF_REGISTERED",
                    latitude = if (useGps) hw.latitude else 0.0,
                    longitude = if (useGps) hw.longitude else 0.0,
                    locationSharingEnabled = useGps
                )
            )
        }
        _optimisticProfile.update {
            it.addPatch(OptimisticProfilePatch(opId = opId, volunteerMode = available))
        }

        viewModelScope.launch {
            if (!isCloudSignedIn) {
                showMessage("Volunteer helper profile saved locally!")
                return@launch
            }
            cloudRepo.upsertVolunteerProfile(
                displayName = name,
                areaLabel = cleanArea,
                available = available,
                radiusKm = clampedRadius,
                skills = cleanSkills,
                alsoUpdateUserVolunteerMode = true,
                latitude = if (useGps) hw.latitude else 0.0,
                longitude = if (useGps) hw.longitude else 0.0,
                locationSharingEnabled = useGps
            ).onSuccess {
                showMessage("Volunteer helper profile saved!")
                delay(450L)
                _optimisticVolunteers.update { it.clearOperation(opId) }
                _optimisticProfile.update { it.clearPatch(opId) }
            }.onFailure { err ->
                _optimisticVolunteers.update { it.clearOperation(opId) }
                _optimisticProfile.update { it.clearPatch(opId) }
                showMessage("Reverted volunteer update: ${err.localizedMessage ?: "Could not save volunteer profile."}")
            }
        }
    }

    // --- MODULE 10: ENCRYPTED LOCAL & CLOUD EVIDENCE VAULT ---
    fun setVaultRecoveryPassphrase(passphrase: String) {
        val trimmed = passphrase.trim()
        if (trimmed.length < 8) {
            showMessage("Vault Recovery Passphrase must be at least 8 characters.")
            return
        }
        sessionVaultPassphrase?.fill('\u0000')
        sessionVaultPassphrase = trimmed.toCharArray()
        _evidenceVaultUiState.update { it.copy(passphraseModeActive = true) }
        showMessage("Portable Passphrase E2EE enabled for this session (never stored on disk).")
    }

    fun clearVaultRecoveryPassphrase() {
        sessionVaultPassphrase?.fill('\u0000')
        sessionVaultPassphrase = null
        _evidenceVaultUiState.update { it.copy(passphraseModeActive = false) }
        showMessage("Switched back to Hardware Keystore E2EE.")
    }

    fun toggleManualAudioCapture() {
        viewModelScope.launch {
            if (hardwareMonitor.status.value.recordingAudio) {
                val fileName = "vault_audio_${System.currentTimeMillis()}.enc"
                val rec = hardwareMonitor.stopAndEncryptAudioRecordingWithMode(
                    targetFileName = fileName,
                    cloudPassphrase = sessionVaultPassphrase?.copyOf()
                )
                if (rec != null) {
                    val activeIncidentRef = _activeSos.value.incidentId ?: _activeSos.value.eventId.takeIf { it.isNotBlank() }
                    saveEncryptedEvidenceRecord(
                        mediaType = "AUDIO",
                        title = if (_activeSos.value.active) "Emergency Voice Evidence" else "Encrypted Voice Evidence",
                        encryptResult = rec.first,
                        durationSec = rec.second,
                        incidentId = activeIncidentRef
                    )
                    showMessage("Audio encrypted (AES-256-GCM) & vaulted.")
                }
            } else {
                val started = hardwareMonitor.startAudioRecording()
                showMessage(
                    if (started) "Recording encrypted audio..." else "Grant Microphone permission to record audio."
                )
            }
        }
    }

    fun captureEncryptedCameraPhoto(tempPhotoFile: File) {
        viewModelScope.launch {
            val validation = withContext(Dispatchers.IO) {
                try {
                    if (!tempPhotoFile.exists() || tempPhotoFile.length() <= 0L) {
                        MediaValidationResult.Rejected("Camera photo capture was empty.")
                    } else {
                        tempPhotoFile.inputStream().use { stream ->
                            MediaUploadValidator.readAndValidateStream(stream, AllowedMediaKind.PHOTO)
                        }
                    }
                } catch (_: Exception) {
                    MediaValidationResult.Rejected("Unable to process captured camera photo.")
                } finally {
                    // Always erase plaintext temporary camera capture from cache immediately
                    runCatching { tempPhotoFile.delete() }
                }
            }
            when (validation) {
                is MediaValidationResult.Rejected -> showMessage(validation.reason)
                is MediaValidationResult.Accepted -> {
                    val title = if (_activeSos.value.active) {
                        "Emergency Camera Photo"
                    } else {
                        "Encrypted Camera Photo"
                    }
                    saveEncryptedMediaEvidence("PHOTO", title, validation.bytes)
                }
            }
        }
    }

    fun saveEncryptedMediaEvidence(
        mediaType: String,
        title: String,
        payloadBytes: ByteArray,
        durationSec: Long = 0L
    ) {
        val kind = when (mediaType.uppercase()) {
            "VIDEO" -> AllowedMediaKind.VIDEO
            "AUDIO" -> AllowedMediaKind.AUDIO
            else -> AllowedMediaKind.PHOTO
        }
        when (val validation = MediaUploadValidator.validateBytes(payloadBytes, kind)) {
            is MediaValidationResult.Rejected -> {
                showMessage(validation.reason)
                return
            }
            is MediaValidationResult.Accepted -> Unit
        }
        viewModelScope.launch {
            val ext = mediaType.lowercase()
            val fileName = "vault_${ext}_${System.currentTimeMillis()}.enc"
            val encResult = withContext(Dispatchers.IO) {
                EvidenceVaultCrypto.encryptBytesToVaultWithMode(
                    context = appContext,
                    fileName = fileName,
                    plainBytes = payloadBytes,
                    cloudPassphrase = sessionVaultPassphrase?.copyOf()
                )
            }
            val activeIncidentRef = _activeSos.value.incidentId ?: _activeSos.value.eventId.takeIf { it.isNotBlank() }
            saveEncryptedEvidenceRecord(
                mediaType = mediaType,
                title = SecurityInputValidator.stripHtmlTags(title).ifBlank { "Encrypted Evidence" },
                encryptResult = encResult,
                durationSec = durationSec,
                incidentId = activeIncidentRef
            )
            showMessage("$mediaType evidence encrypted & vaulted.")
        }
    }

    fun sealLocationHistorySnapshot(customTitle: String? = null) {
        viewModelScope.launch {
            val activeIncidentRef = _activeSos.value.incidentId ?: _activeSos.value.eventId.takeIf { it.isNotBlank() }
            sealLocationHistoryInternal(
                customTitle = customTitle,
                sinceMs = null,
                incidentId = activeIncidentRef,
                notifyUser = true
            )
        }
    }

    private suspend fun sealLocationHistoryInternal(
        customTitle: String?,
        sinceMs: Long?,
        incidentId: String?,
        notifyUser: Boolean
    ) {
        val hw = hardwareMonitor.status.value
        val existingBreadcrumbs = if (sinceMs != null) {
            dao.getBreadcrumbsSince(sinceMs)
        } else {
            dao.getRecentBreadcrumbs(100).sortedBy { it.timestampMs }
        }.toMutableList()

        if (hw.locationAvailable && RealMapEngine.isUsableRealCoordinate(hw.latitude, hw.longitude)) {
            val latest = existingBreadcrumbs.lastOrNull()
            val shouldAppendCurrent = latest == null ||
                (System.currentTimeMillis() - latest.timestampMs > 5_000L) ||
                kotlin.math.abs(latest.latitude - hw.latitude) > 0.00005 ||
                kotlin.math.abs(latest.longitude - hw.longitude) > 0.00005
            if (shouldAppendCurrent) {
                val livePoint = LocationBreadcrumbEntity(
                    latitude = hw.latitude,
                    longitude = hw.longitude,
                    accuracyMeters = hw.locationAccuracyMeters.takeIf { it >= 0f } ?: 25f,
                    locationLabel = hw.locationLabel,
                    source = if (_activeSos.value.active) "SOS_LIVE" else hw.gpsSource
                )
                dao.insertBreadcrumb(livePoint)
                existingBreadcrumbs.add(livePoint)
            }
        }

        val snapshot = EvidenceLocationTrailCodec.fromBreadcrumbs(
            breadcrumbs = existingBreadcrumbs,
            incidentId = incidentId,
            fallbackLabel = hw.locationLabel
        )
        if (snapshot.points.isEmpty()) {
            if (notifyUser) {
                showMessage("No GPS location points available yet. Enable Location Services first.")
            }
            return
        }

        val jsonBytes = EvidenceLocationTrailCodec.encodeToUtf8Bytes(snapshot)
        val fileName = "vault_loc_${System.currentTimeMillis()}.enc"
        val encResult = withContext(Dispatchers.IO) {
            EvidenceVaultCrypto.encryptBytesToVaultWithMode(
                context = appContext,
                fileName = fileName,
                plainBytes = jsonBytes,
                cloudPassphrase = sessionVaultPassphrase?.copyOf()
            )
        }
        val durationSec = if (snapshot.points.size >= 2) {
            ((snapshot.points.last().timestampMs - snapshot.points.first().timestampMs) / 1000L).coerceAtLeast(1L)
        } else {
            0L
        }
        val resolvedTitle = SecurityInputValidator.stripHtmlTags(
            customTitle ?: "Location History (${snapshot.points.size} pts)"
        ).ifBlank { "Encrypted Location Trail" }

        val anchor = snapshot.points.last()
        saveEncryptedEvidenceRecord(
            mediaType = "LOCATION_HISTORY",
            title = resolvedTitle,
            encryptResult = encResult,
            durationSec = durationSec,
            incidentId = incidentId,
            overrideLat = anchor.latitude,
            overrideLng = anchor.longitude,
            overrideLocationLabel = anchor.locationLabel,
            pointCount = snapshot.points.size
        )
        if (notifyUser) {
            showMessage("Encrypted Location History (${snapshot.points.size} GPS points) vaulted.")
        }
    }

    private suspend fun saveEncryptedEvidenceRecord(
        mediaType: String,
        title: String,
        encryptResult: VaultEncryptResult,
        durationSec: Long,
        incidentId: String?,
        overrideLat: Double? = null,
        overrideLng: Double? = null,
        overrideLocationLabel: String? = null,
        pointCount: Int = 0
    ) {
        val hw = hardwareMonitor.status.value
        val lat = overrideLat ?: hw.latitude
        val lng = overrideLng ?: hw.longitude
        val locLabel = (overrideLocationLabel ?: hw.locationLabel).ifBlank { "Recorded Location" }
        val evidenceId = "EV-${UUID.randomUUID().toString().take(8).uppercase()}"

        dao.upsertEvidence(
            LocalEvidenceEntity(
                evidenceId = evidenceId,
                mediaType = mediaType,
                title = title,
                filePath = encryptResult.file.absolutePath,
                fileName = encryptResult.file.name,
                checksumSha256 = encryptResult.checksumSha256,
                encrypted = true,
                latitude = lat,
                longitude = lng,
                locationLabel = locLabel,
                durationSec = durationSec,
                incidentId = incidentId,
                syncedToCloud = false,
                storageUrl = "",
                fileSizeBytes = encryptResult.fileSizeBytes,
                encryptionMode = encryptResult.encryptionMode,
                pointCount = pointCount,
                ownerUid = if (isCloudSignedIn) currentUserId else ""
            )
        )

        if (hw.online && isCloudSignedIn && !OfflineSyncCoordinator.simulatedOfflineMode) {
            uploadAndSyncSingleEvidence(
                evidenceId = evidenceId,
                mediaType = mediaType,
                title = title,
                fileName = encryptResult.file.name,
                encryptedFile = encryptResult.file,
                checksum = encryptResult.checksumSha256,
                latitude = lat,
                longitude = lng,
                locationLabel = locLabel,
                durationSec = durationSec,
                incidentId = incidentId,
                fileSizeBytes = encryptResult.fileSizeBytes,
                encryptionMode = encryptResult.encryptionMode,
                pointCount = pointCount
            )
        } else {
            OfflineSyncScheduler.enqueueWhenConnected(appContext)
        }
    }

    private suspend fun uploadAndSyncSingleEvidence(
        evidenceId: String,
        mediaType: String,
        title: String,
        fileName: String,
        encryptedFile: File,
        checksum: String,
        latitude: Double,
        longitude: Double,
        locationLabel: String,
        durationSec: Long,
        incidentId: String?,
        fileSizeBytes: Long,
        encryptionMode: String,
        pointCount: Int
    ): Boolean {
        var uploadedUrl = ""
        when (val uploadRes = storageRepo.uploadSosEvidenceFile(evidenceId, encryptedFile, fileName)) {
            is AppResult.Success -> {
                val uploaded = uploadRes.value
                uploadedUrl = uploaded.storageRef
                val medId = cloudRepo.recordMediaMetadata(
                    mediaId = "med_$evidenceId",
                    bucketId = uploaded.bucketId,
                    storagePath = uploaded.storagePath,
                    sanitizedFilename = fileName,
                    mimeType = uploaded.mimeType,
                    fileExtension = uploaded.fileExtension,
                    fileSizeBytes = uploaded.fileSizeBytes,
                    mediaKind = "ENCRYPTED_EVIDENCE",
                    checksumSha256 = checksum.ifBlank { uploaded.sha256Hex },
                    durationSec = durationSec.toInt(),
                    encrypted = true,
                    encryptionMode = encryptionMode,
                    linkedTable = "evidence_metadata",
                    linkedRecordId = evidenceId,
                    latitude = latitude,
                    longitude = longitude,
                    locationLabel = locationLabel,
                    retentionPolicy = "EMERGENCY_LOCKED"
                ).getOrNull()
                if (!incidentId.isNullOrBlank()) {
                    cloudRepo.linkIncidentMedia(
                        id = "imed_$evidenceId",
                        sosIncidentId = incidentId,
                        mediaMetadataId = medId,
                        mediaKind = when (mediaType.uppercase()) {
                            "VIDEO" -> "VIDEO"
                            "AUDIO" -> "AUDIO"
                            "PHOTO", "IMAGE" -> "IMAGE"
                            else -> "DOCUMENT"
                        },
                        bucketId = uploaded.bucketId,
                        storagePath = uploaded.storagePath,
                        mimeType = uploaded.mimeType,
                        fileSizeBytes = uploaded.fileSizeBytes,
                        durationSec = durationSec.toInt(),
                        checksumSha256 = checksum,
                        encrypted = true
                    )
                }
            }
            is AppResult.Failure -> Unit // Still sync metadata and retry blob upload on next sync
        }
        val metaRes = cloudRepo.syncEvidenceMetadata(
            mediaType = mediaType,
            title = title,
            checksum = checksum,
            latitude = latitude,
            longitude = longitude,
            locationLabel = locationLabel,
            localFileName = fileName,
            durationSec = durationSec,
            incidentId = incidentId,
            documentId = evidenceId,
            storageUrl = uploadedUrl,
            fileSizeBytes = fileSizeBytes,
            encryptionMode = encryptionMode,
            pointCount = pointCount
        )
        return if (metaRes.isSuccess) {
            if (uploadedUrl.isNotBlank()) {
                dao.markEvidenceSyncedWithStorage(evidenceId, uploadedUrl)
            } else {
                // Keep syncedToCloud=false if blob upload didn't finish so retry uploads ciphertext too
                OfflineSyncScheduler.enqueueWhenConnected(appContext)
            }
            uploadedUrl.isNotBlank()
        } else {
            OfflineSyncScheduler.enqueueWhenConnected(appContext)
            false
        }
    }

    fun syncVaultToCloudNow() {
        if (!isCloudSignedIn) {
            showMessage("Sign in with Google to back up encrypted evidence to the cloud.")
            return
        }
        if (!hardwareMonitor.status.value.online || OfflineSyncCoordinator.simulatedOfflineMode) {
            showMessage("Offline — encrypted evidence stays safe on device and will sync when online.")
            return
        }
        viewModelScope.launch {
            _evidenceVaultUiState.update { it.copy(isSyncing = true) }
            try {
                val allLocal = localEvidence.value
                val needingSync = allLocal.filter {
                    (!it.syncedToCloud || it.storageUrl.isBlank()) &&
                        OfflineSyncCoordinator.belongsToActiveUser(it.ownerUid, currentUserId)
                }
                if (needingSync.isEmpty()) {
                    showMessage("All encrypted evidence items are already backed up to the cloud.")
                    return@launch
                }
                var uploadedCount = 0
                for (ev in needingSync) {
                    val file = File(ev.filePath)
                    if (file.exists() && file.length() > 12L) {
                        val ok = uploadAndSyncSingleEvidence(
                            evidenceId = ev.evidenceId,
                            mediaType = ev.mediaType,
                            title = ev.title,
                            fileName = ev.fileName,
                            encryptedFile = file,
                            checksum = ev.checksumSha256,
                            latitude = ev.latitude,
                            longitude = ev.longitude,
                            locationLabel = ev.locationLabel,
                            durationSec = ev.durationSec,
                            incidentId = ev.incidentId,
                            fileSizeBytes = ev.fileSizeBytes.takeIf { it > 0L } ?: file.length(),
                            encryptionMode = ev.encryptionMode,
                            pointCount = ev.pointCount
                        )
                        if (ok) uploadedCount++
                    }
                }
                if (uploadedCount == needingSync.size) {
                    showMessage("Synced $uploadedCount encrypted item(s) to cloud Evidence Vault.")
                } else {
                    showMessage("Backed up $uploadedCount of ${needingSync.size} items. Remaining queued for retry.")
                }
            } finally {
                _evidenceVaultUiState.update { it.copy(isSyncing = false) }
            }
        }
    }

    fun restoreCloudEvidenceItem(item: EvidenceVaultItem) {
        if (!isCloudSignedIn) {
            showMessage("Sign in to restore encrypted cloud evidence.")
            return
        }
        if (item.storageUrl.isBlank()) {
            showMessage("This cloud record has metadata only; no encrypted file blob is uploaded yet.")
            return
        }
        viewModelScope.launch {
            _evidenceVaultUiState.update { it.copy(restoringEvidenceId = item.evidenceId) }
            try {
                when (val dl = storageRepo.downloadEncryptedEvidenceBlob(item.storageUrl)) {
                    is AppResult.Failure -> showMessage(dl.error.userMessage)
                    is AppResult.Success -> {
                        val safeName = item.localFileName.ifBlank { "restored_${item.evidenceId.lowercase()}.enc" }
                        val restoredFile = withContext(Dispatchers.IO) {
                            EvidenceVaultCrypto.writeCiphertextToVault(appContext, safeName, dl.value)
                        }
                        dao.upsertEvidence(
                            LocalEvidenceEntity(
                                evidenceId = item.evidenceId,
                                mediaType = item.mediaType,
                                title = item.title,
                                filePath = restoredFile.absolutePath,
                                fileName = restoredFile.name,
                                checksumSha256 = item.checksumSha256,
                                encrypted = true,
                                latitude = item.latitude,
                                longitude = item.longitude,
                                locationLabel = item.locationLabel,
                                durationSec = item.durationSec,
                                incidentId = item.incidentId,
                                syncedToCloud = true,
                                createdAtMs = item.createdAtMs,
                                storageUrl = item.storageUrl,
                                fileSizeBytes = dl.value.size.toLong(),
                                encryptionMode = item.encryptionMode,
                                pointCount = item.pointCount,
                                ownerUid = if (isCloudSignedIn) currentUserId else ""
                            )
                        )
                        showMessage("Restored encrypted blob to device vault. Tap Verify or Open to inspect.")
                    }
                }
            } finally {
                _evidenceVaultUiState.update { it.copy(restoringEvidenceId = null) }
            }
        }
    }

    fun verifyEvidenceIntegrity(item: EvidenceVaultItem, passphraseOverride: String? = null) {
        if (!item.localFileExists) {
            showMessage("Restore the encrypted blob from cloud first to verify its integrity.")
            return
        }
        viewModelScope.launch {
            _evidenceVaultUiState.update { it.copy(verifyingEvidenceId = item.evidenceId) }
            val passChars = passphraseOverride?.trim()?.takeIf { it.isNotEmpty() }?.toCharArray()
                ?: sessionVaultPassphrase?.copyOf()
            val result = withContext(Dispatchers.IO) {
                try {
                    EvidenceVaultCrypto.verifyVaultFileIntegrity(
                        context = appContext,
                        encryptedFile = File(item.localFilePath),
                        expectedChecksum = item.checksumSha256,
                        passphrase = passChars
                    )
                } finally {
                    passChars?.fill('\u0000')
                }
            }
            _evidenceVaultUiState.update { cur ->
                cur.copy(
                    verifyingEvidenceId = null,
                    integrityResults = cur.integrityResults + (item.evidenceId to result)
                )
            }
            when (result) {
                is VaultIntegrityResult.Verified ->
                    showMessage("Integrity verified: AES-256-GCM tag & SHA-256 digest match (${result.decryptedByteCount} bytes).")
                is VaultIntegrityResult.PassphraseRequired ->
                    showMessage(result.message)
                is VaultIntegrityResult.Failed ->
                    showMessage("Integrity check failed: ${result.reason}")
            }
        }
    }

    fun openDecryptedEvidencePreview(item: EvidenceVaultItem, passphraseOverride: String? = null) {
        if (!item.localFileExists) {
            showMessage("Encrypted file is only in cloud backup. Tap Restore first.")
            return
        }
        viewModelScope.launch {
            val passChars = passphraseOverride?.trim()?.takeIf { it.isNotEmpty() }?.toCharArray()
                ?: sessionVaultPassphrase?.copyOf()
            val preview = withContext(Dispatchers.IO) {
                try {
                    val encFile = File(item.localFilePath)
                    val rawBytes = encFile.readBytes()
                    if (EvidenceVaultCrypto.isPassphraseEncryptedPayload(rawBytes) && (passChars == null || passChars.isEmpty())) {
                        return@withContext DecryptedEvidencePreview.PassphraseRequired(item.evidenceId, item.title)
                    }
                    val plainBytes = EvidenceVaultCrypto.decryptVaultFileSmart(appContext, encFile, passChars)
                    when (item.mediaType.uppercase()) {
                        "AUDIO" -> DecryptedEvidencePreview.Audio(
                            evidenceId = item.evidenceId,
                            title = item.title,
                            audioBytes = plainBytes,
                            durationSec = item.durationSec
                        )
                        "PHOTO" -> DecryptedEvidencePreview.Photo(
                            evidenceId = item.evidenceId,
                            title = item.title,
                            imageBytes = plainBytes
                        )
                        "LOCATION_HISTORY" -> {
                            val trail = EvidenceLocationTrailCodec.decodeFromUtf8Bytes(plainBytes)
                            if (trail != null) {
                                DecryptedEvidencePreview.LocationHistory(
                                    evidenceId = item.evidenceId,
                                    title = item.title,
                                    snapshot = trail
                                )
                            } else {
                                DecryptedEvidencePreview.Error(
                                    item.evidenceId,
                                    item.title,
                                    "Decrypted location trail payload could not be parsed."
                                )
                            }
                        }
                        else -> DecryptedEvidencePreview.Error(
                            item.evidenceId,
                            item.title,
                            "In-app preview is available for Audio, Photos, and Location History. Use Authorized Export for video clips."
                        )
                    }
                } catch (e: Exception) {
                    val reason = if (e.javaClass.simpleName.contains("AEADBadTag", ignoreCase = true)) {
                        "Decryption failed — wrong recovery passphrase or encrypted with another device's Hardware Keystore."
                    } else {
                        e.localizedMessage ?: "Unable to decrypt evidence item."
                    }
                    DecryptedEvidencePreview.Error(item.evidenceId, item.title, reason)
                } finally {
                    passChars?.fill('\u0000')
                }
            }
            _decryptedEvidencePreview.value = preview
        }
    }

    fun closeDecryptedEvidencePreview() {
        _decryptedEvidencePreview.value = null
    }

    fun buildEvidenceShareIntent(item: EvidenceVaultItem): Intent? {
        if (!item.localFileExists) return null
        val file = File(item.localFilePath)
        if (!file.exists()) return null
        return EvidenceVaultCrypto.createAuthorizedShareIntent(appContext, file, item.title)
    }

    fun buildEvidenceShareIntent(item: LocalEvidenceEntity): Intent? {
        val file = File(item.filePath)
        if (!file.exists()) return null
        return EvidenceVaultCrypto.createAuthorizedShareIntent(appContext, file, item.title)
    }

    fun deleteEvidenceItem(item: EvidenceVaultItem) {
        viewModelScope.launch {
            if (item.localFilePath.isNotBlank()) {
                withContext(Dispatchers.IO) { runCatching { File(item.localFilePath).delete() } }
            }
            dao.deleteEvidence(item.evidenceId)
            _evidenceVaultUiState.update { cur ->
                cur.copy(integrityResults = cur.integrityResults - item.evidenceId)
            }
            if (isCloudSignedIn) {
                if (item.storageUrl.isNotBlank()) {
                    storageRepo.deleteByStorageUrl(item.storageUrl)
                }
                cloudRepo.markMediaMetadataDeleted("med_${item.evidenceId}")
                cloudRepo.deleteEvidenceMetadata(item.evidenceId)
            }
            showMessage("Encrypted evidence permanently deleted from device and cloud vault.")
        }
    }

    fun deleteLocalEvidence(item: LocalEvidenceEntity) {
        deleteEvidenceItem(
            EvidenceVaultItem.mergeLocalAndCloud(listOf(item), emptyList()).first()
        )
    }

    // --- MODULE 1 & 15: PROFILE, SECURITY PIN & SETTINGS (Optimistic UI + Security Validation) ---
    fun updateProfileFields(
        fullName: String,
        phone: String,
        dob: String,
        address: String,
        bloodGroup: String,
        medicalNotes: String
    ) {
        val nameCheck = SecurityInputValidator.validateName(fullName, "fullName", "profile_update")
        val phoneCheck = SecurityInputValidator.validatePhone(phone, "phone", "profile_update")
        val dobCheck = SecurityInputValidator.validateFreeText(dob, "dob", 0, 32, "profile_update")
        val addrCheck = SecurityInputValidator.validateFreeText(address, "address", 0, 200, "profile_update")
        val bloodCheck = SecurityInputValidator.validateFreeText(bloodGroup, "bloodGroup", 0, 16, "profile_update")
        val notesCheck = SecurityInputValidator.validateFreeText(medicalNotes, "medicalNotes", 0, 300, "profile_update")

        val invalid = listOf(nameCheck, phoneCheck, dobCheck, addrCheck, bloodCheck, notesCheck)
            .filterIsInstance<ValidationResult.Invalid>()
            .firstOrNull()
        if (invalid != null) {
            showMessage(invalid.publicMessage)
            return
        }

        val cleanName = (nameCheck as ValidationResult.Valid).sanitizedValue
        val cleanPhone = (phoneCheck as ValidationResult.Valid).sanitizedValue
        val cleanDob = (dobCheck as ValidationResult.Valid).sanitizedValue
        val cleanAddress = (addrCheck as ValidationResult.Valid).sanitizedValue
        val cleanBlood = (bloodCheck as ValidationResult.Valid).sanitizedValue
        val cleanNotes = (notesCheck as ValidationResult.Valid).sanitizedValue
        val previousPhone = securityPrefs.value.cachedPhone
        val opId = "op_prof_${UUID.randomUUID()}"

        _optimisticProfile.update {
            it.addPatch(
                OptimisticProfilePatch(
                    opId = opId,
                    fullName = cleanName,
                    phone = cleanPhone,
                    dob = cleanDob,
                    address = cleanAddress,
                    bloodGroup = cleanBlood,
                    medicalNotes = cleanNotes
                )
            )
        }

        viewModelScope.launch {
            prefsStore.setCachedPhone(cleanPhone)
            if (!isCloudSignedIn) {
                showMessage("Profile saved locally.")
                return@launch
            }
            cloudRepo.updateUserProfile(
                mapOf(
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "dob" to cleanDob,
                    "address" to cleanAddress,
                    "bloodGroup" to cleanBlood,
                    "medicalNotes" to cleanNotes
                )
            ).onSuccess {
                showMessage("Profile updated & synced.")
                delay(400L)
                _optimisticProfile.update { it.clearPatch(opId) }
            }.onFailure { err ->
                _optimisticProfile.update { it.clearPatch(opId) }
                prefsStore.setCachedPhone(previousPhone)
                SafeHerSecurityLogger.logInternalError("PROFILE", "Profile update failed", err)
                showMessage(SafeHerSecurityLogger.toPublicErrorMessage(err, "Could not save profile changes."))
            }
        }
    }

    fun updateProfilePhoto(uriString: String) {
        val uriCheck = SecurityInputValidator.validatePhotoUri(uriString, "profile_photo")
        if (uriCheck is ValidationResult.Invalid) {
            showMessage("Selected photo could not be verified.")
            return
        }
        val cleanUri = (uriCheck as ValidationResult.Valid).sanitizedValue
        val opId = "op_photo_${UUID.randomUUID()}"
        _optimisticProfile.update {
            it.addPatch(OptimisticProfilePatch(opId = opId, photoUri = cleanUri))
        }
        viewModelScope.launch {
            if (!isCloudSignedIn) {
                showMessage("Profile photo updated locally.")
                return@launch
            }
            // Upload content:// URIs to private profile-photos Supabase Storage bucket
            val finalPhotoUrl = if (cleanUri.startsWith("content://")) {
                when (val uploadRes = storageRepo.uploadProfilePhoto(Uri.parse(cleanUri))) {
                    is AppResult.Success -> {
                        val uploaded = uploadRes.value
                        cloudRepo.recordMediaMetadata(
                            mediaId = "med_avatar_$currentUserId",
                            bucketId = uploaded.bucketId,
                            storagePath = uploaded.storagePath,
                            sanitizedFilename = File(uploaded.storagePath).name,
                            mimeType = uploaded.mimeType,
                            fileExtension = uploaded.fileExtension,
                            fileSizeBytes = uploaded.fileSizeBytes,
                            mediaKind = "IMAGE",
                            checksumSha256 = uploaded.sha256Hex,
                            linkedTable = "user_profiles",
                            linkedRecordId = currentUserId
                        )
                        uploaded.signedUrl ?: uploaded.storageRef
                    }
                    is AppResult.Failure -> {
                        _optimisticProfile.update { it.clearPatch(opId) }
                        showMessage(uploadRes.error.userMessage)
                        return@launch
                    }
                }
            } else {
                cleanUri
            }
            cloudRepo.updateUserProfile(mapOf("photoUri" to finalPhotoUrl))
                .onSuccess {
                    showMessage("Profile photo uploaded & synced.")
                    delay(400L)
                    _optimisticProfile.update { it.clearPatch(opId) }
                }
                .onFailure { err ->
                    _optimisticProfile.update { it.clearPatch(opId) }
                    SafeHerSecurityLogger.logInternalError("PROFILE", "Profile photo update failed", err)
                    showMessage(SafeHerSecurityLogger.toPublicErrorMessage(err, "Could not update profile photo."))
                }
        }
    }

    fun validateAndSaveSafetyPin(pin: String): String? {
        val check = SecurityInputValidator.validateSafetyPinStrength(pin)
        if (check is ValidationResult.Invalid) {
            return check.publicMessage
        }
        saveSafetyPin(pin)
        return null
    }

    fun saveSafetyPin(pin: String) {
        if (SecurityInputValidator.validateSafetyPinStrength(pin) is ValidationResult.Invalid) {
            showMessage("Please choose a stronger 6-digit Safety PIN.")
            return
        }
        viewModelScope.launch {
            prefsStore.savePin(pin, enableLock = true)
            pinBruteForceProtector.recordSuccess(currentUserId)
            if (isCloudSignedIn) {
                cloudRepo.updateUserProfile(mapOf("twoFactorEnabled" to true))
            }
            showMessage("6-digit Safety PIN enabled.")
        }
    }

    /**
     * Verifies the Safety PIN with two-layer brute-force protection, constant-time PBKDF2 matching,
     * transparent legacy SHA-256 -> PBKDF2 migration, and uniform generic error responses.
     * Returns null on success or a generic error message on failure/throttle/lockout.
     */
    fun verifySafetyPinWithThrottle(pin: String): String? {
        when (val decision = pinBruteForceProtector.checkAllowed(currentUserId)) {
            is ThrottleDecision.Blocked -> return decision.publicMessage
            ThrottleDecision.Allowed -> Unit
        }
        val storedHash = securityPrefs.value.pinHash
        val valid = prefsStore.verifyPin(pin, storedHash)
        return if (valid) {
            pinBruteForceProtector.recordSuccess(currentUserId)
            viewModelScope.launch {
                // Transparently upgrade any legacy SHA-256 hash to PBKDF2-HMAC-SHA256
                prefsStore.verifyAndMigratePin(pin, storedHash)
            }
            null
        } else {
            pinBruteForceProtector.recordFailure(currentUserId).publicMessage
        }
    }

    fun verifySafetyPin(pin: String): Boolean {
        return verifySafetyPinWithThrottle(pin) == null
    }

    fun setPinLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setPinLockEnabled(enabled)
            if (isCloudSignedIn) {
                cloudRepo.updateUserProfile(mapOf("twoFactorEnabled" to enabled))
            }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setBiometricEnabled(enabled) }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            prefsStore.setLanguage(lang)
            voiceAssistant.applyLanguage(lang)
            if (isCloudSignedIn && lang in setOf("en", "hi", "gu")) {
                cloudRepo.updateUserProfile(mapOf("language" to lang))
            }
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
            val msg = when (lang) {
                "hi" -> "भाषा हिन्दी चुनी गई"
                "gu" -> "ભાષા ગુજરાતી પસંદ કરવામાં આવી"
                else -> "Language set to English"
            }
            showMessage(msg)
        }
    }

    fun setDarkModeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setDarkModeEnabled(enabled)
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
        }
    }

    fun setHighContrastEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setHighContrastEnabled(enabled)
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
        }
    }

    fun saveHomeWorkLocations(home: String, work: String) {
        viewModelScope.launch {
            prefsStore.setSavedPlaces(home, work)
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
            showMessage("Home & Work safe destinations saved.")
        }
    }

    fun toggleFavoriteRoute(destination: String) {
        viewModelScope.launch {
            val cleanDest = SecurityInputValidator.stripHtmlTags(destination).trim().take(120)
            if (cleanDest.isBlank()) return@launch
            val existed = securityPrefs.value.favoriteRoutes.contains(cleanDest)
            prefsStore.toggleFavoriteRoute(cleanDest)
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
            val routeId = "rte_${cleanDest.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40).ifBlank { "fav" }}"
            if (isCloudSignedIn) {
                val canSyncNow = hardwareMonitor.status.value.online && !OfflineSyncCoordinator.simulatedOfflineMode
                if (existed) {
                    val delRes = if (canSyncNow) cloudRepo.deleteSavedRoute(routeId) else Result.failure(IllegalStateException("offline"))
                    if (delRes.isFailure) {
                        enqueuePendingOperation(
                            operationType = OfflineSyncCoordinator.OP_SAVED_ROUTE_DELETE,
                            targetRecordId = routeId,
                            payloadJson = "{}"
                        )
                    }
                } else {
                    val record = SavedRouteRecord(
                        id = routeId,
                        userId = currentUserId,
                        name = cleanDest,
                        originLabel = hardwareMonitor.status.value.locationLabel,
                        destinationLabel = cleanDest,
                        isFavorite = true
                    )
                    val upRes = if (canSyncNow) cloudRepo.upsertSavedRoute(record).map { Unit } else Result.failure(IllegalStateException("offline"))
                    if (upRes.isFailure) {
                        enqueuePendingOperation(
                            operationType = OfflineSyncCoordinator.OP_SAVED_ROUTE_UPSERT,
                            targetRecordId = routeId,
                            payloadJson = SafeHerSupabaseClient.json.encodeToString(
                                SavedRouteRow.serializer(),
                                record.toSupabaseRow(currentUserId)
                            )
                        )
                    }
                }
            }
            showMessage(if (existed) "Removed from favorite routes." else "Saved '$cleanDest' to favorites.")
        }
    }

    fun downloadOfflineMapArea() {
        val count = offlineMapRegions.value.size
        showMessage(
            if (count > 0) {
                "$count offline map region(s) stored on device. Open Offline Maps to manage areas."
            } else {
                "Open Offline Maps to search and download real OpenStreetMap tiles for your area."
            }
        )
    }

    fun updateSmartNotificationPrefs(
        nightTravel: Boolean,
        weather: Boolean,
        longStop: Boolean,
        shareLocation: Boolean
    ) {
        viewModelScope.launch {
            prefsStore.updateSmartNotificationPrefs(nightTravel, weather, longStop, shareLocation)
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
            persistUserConsentToCloudOrQueue(consentType = "GUARDIAN_LIVE_SHARE", granted = shareLocation)
            showMessage("Smart notification & privacy settings updated.")
        }
    }

    fun speakGuidance(text: String) {
        voiceAssistant.speak(text, securityPrefs.value.language)
    }

    fun handleVoiceResult(spokenText: String, onNavigateToDestination: (String) -> Unit) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) return
        if (VoiceAndTtsAssistant.isDistressVoiceCommand(clean)) {
            voiceAssistant.speak("Emergency SOS triggered via voice command. Alerting guardians now.", securityPrefs.value.language)
            triggerSos(triggerType = "VOICE", silentMode = false)
        } else {
            val dest = clean
                .removePrefix("navigate to ")
                .removePrefix("go to ")
                .removePrefix("take me to ")
                .trim()
                .ifBlank { clean }
            searchMapArea(dest)
            voiceAssistant.speak("Searching live map for $dest.", securityPrefs.value.language)
            onNavigateToDestination(dest)
        }
    }

    fun setShakeSosEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setShakeSosEnabled(enabled)
            hardwareMonitor.updateShakeListener(enabled)
            if (isCloudSignedIn) {
                cloudRepo.updateUserProfile(mapOf("shakeSosEnabled" to enabled))
            }
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
        }
    }

    fun setSilentSosDefault(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setSilentSosDefault(enabled)
            if (isCloudSignedIn) {
                cloudRepo.updateUserProfile(mapOf("silentSosDefault" to enabled))
            }
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
        }
    }

    fun setAutoAudioConsent(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setAutoAudioConsent(enabled)
            if (isCloudSignedIn) {
                cloudRepo.updateUserProfile(mapOf("autoAudioRecord" to enabled))
            }
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
            persistUserConsentToCloudOrQueue(consentType = "AUTO_AUDIO_RECORDING", granted = enabled)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setNotificationsEnabled(enabled)
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
        }
    }

    fun setVoiceGuardEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsStore.setVoiceGuardEnabled(enabled)
            persistUserSettingsToCloudOrQueue(prefsStore.prefsFlow.first())
        }
    }

    private suspend fun persistUserSettingsToCloudOrQueue(prefs: SecurityPreferences) {
        if (!isCloudSignedIn) return
        val record = UserSettingsRecord(
            userId = currentUserId,
            language = prefs.language,
            notificationsEnabled = prefs.notificationsEnabled,
            nightTravelWarnings = prefs.nightTravelWarnings,
            weatherWarnings = prefs.weatherWarnings,
            longStopAlerts = prefs.longStopAlerts,
            shareLiveLocationDefault = prefs.shareLiveLocationDefault,
            shakeSosEnabled = prefs.shakeSosEnabled,
            silentSosDefault = prefs.silentSosDefault,
            autoAudioRecord = prefs.autoAudioRecordConsent,
            lowBatteryWarningEnabled = prefs.lowBatteryWarningEnabled,
            voiceGuardEnabled = prefs.voiceGuardEnabled,
            bleRelayOptIn = prefs.bleRelayOptIn,
            sosCountdownSeconds = prefs.sosCountdownSeconds,
            darkModeEnabled = prefs.darkModeEnabled,
            highContrastEnabled = prefs.highContrastEnabled,
            homeLocation = prefs.homeLocation,
            workLocation = prefs.workLocation,
            favoriteRoutes = prefs.favoriteRoutes.toList()
        )
        val canSyncNow = hardwareMonitor.status.value.online && !OfflineSyncCoordinator.simulatedOfflineMode
        val result = if (canSyncNow) cloudRepo.upsertUserSettings(record) else Result.failure(IllegalStateException("offline"))
        if (result.isFailure) {
            enqueuePendingOperation(
                operationType = OfflineSyncCoordinator.OP_USER_SETTINGS,
                targetRecordId = currentUserId,
                payloadJson = SafeHerSupabaseClient.json.encodeToString(
                    UserSettingsRow.serializer(),
                    record.toSupabaseRow()
                )
            )
        }
    }

    private suspend fun persistUserConsentToCloudOrQueue(consentType: String, granted: Boolean) {
        if (!isCloudSignedIn) return
        val canSyncNow = hardwareMonitor.status.value.online && !OfflineSyncCoordinator.simulatedOfflineMode
        val result = if (canSyncNow) {
            cloudRepo.upsertUserConsent(consentType = consentType, granted = granted)
        } else {
            Result.failure(IllegalStateException("offline"))
        }
        if (result.isFailure) {
            enqueuePendingOperation(
                operationType = OfflineSyncCoordinator.OP_USER_CONSENT,
                targetRecordId = consentType,
                payloadJson = SafeHerSupabaseClient.json.encodeToString(
                    UserConsentRow.serializer(),
                    UserConsentRow(
                        id = "${currentUserId}_$consentType",
                        userId = currentUserId,
                        consentType = consentType,
                        granted = granted,
                        policyVersion = "1.0"
                    )
                )
            )
        }
    }

    private suspend fun enqueuePendingOperation(
        operationType: String,
        targetRecordId: String,
        payloadJson: String
    ) {
        if (!isCloudSignedIn) return
        val deterministicId = "${currentUserId}_${operationType}_${targetRecordId}"
        dao.upsertPendingSyncOperation(
            PendingSyncOperationEntity(
                id = deterministicId,
                ownerUid = currentUserId,
                operationType = operationType,
                targetRecordId = targetRecordId,
                payloadJson = payloadJson,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        OfflineSyncScheduler.enqueueWhenConnected(appContext)
    }

    fun markAllAlertsRead() {
        viewModelScope.launch { dao.markAllAlertsRead() }
    }

    fun refreshLiveLocation() {
        viewModelScope.launch {
            val last = dao.getLastKnownLocation()
            hardwareMonitor.refreshLocation(last?.latitude, last?.longitude, last?.locationLabel)
            val hw = hardwareMonitor.status.value
            if (LocationValidator.isValidCoordinate(hw.latitude, hw.longitude)) {
                dao.insertBreadcrumb(
                    LocationBreadcrumbEntity(
                        latitude = hw.latitude,
                        longitude = hw.longitude,
                        accuracyMeters = 12f,
                        locationLabel = hw.locationLabel,
                        source = hw.gpsSource
                    )
                )
            }
            showMessage("Location refreshed (${hw.gpsSource}).")
        }
    }

    suspend fun clearAllLocalAndCloudAccountData(): Result<Unit> {
        // 1. Stop any active emergency monitors, BLE beacons, Realtime channels, and queued background sync jobs
        sosTimerJob?.cancel()
        journeyTimerJob?.cancel()
        EmergencyBackgroundService.stop(appContext)
        meshController.stopMeshOperations()
        OfflineSyncScheduler.cancelAll(appContext)
        runCatching { SafeHerSupabaseClient.disconnectRealtime() }
        _activeSos.value = ActiveSosState(active = false, deliveryLifecycleState = EmergencyDeliveryState.CANCELLED)

        // 2. Delete all user-owned Firestore documents (subcollections + emergency_events + relay_logs + community_reports + volunteer + root profile)
        val cloudRes = if (isCloudSignedIn) cloudRepo.deleteAccountData() else Result.success(Unit)

        // 3. Wipe local SQLite (Room), encrypted DataStore preferences, caches, encrypted vault files, and offline map tiles
        sessionVaultPassphrase?.fill('\u0000')
        sessionVaultPassphrase = null
        _evidenceVaultUiState.value = EvidenceVaultUiState()
        _decryptedEvidencePreview.value = null
        dao.clearAllTablesInTransaction()
        prefsStore.clearAll()
        RenderedFragmentCache.shared.invalidateAll()
        runCatching { EvidenceVaultCrypto.vaultDirectory(appContext).deleteRecursively() }
        runCatching { EvidenceVaultCrypto.cameraCaptureDirectory(appContext).deleteRecursively() }
        runCatching { File(appContext.filesDir, "offline_maps").deleteRecursively() }

        // 4. Best-effort deletion of the Firebase Auth user account (if recently authenticated)
        if (isCloudSignedIn) {
            runCatching {
                Firebase.auth.currentUser?.delete()?.await()
            }
        }
        return cloudRes
    }

    suspend fun submitUserFeedback(
        type: com.safeher.shared.maintenance.FeedbackType,
        category: com.safeher.shared.maintenance.FeedbackCategory,
        rating: Int,
        message: String
    ): Result<String> {
        if (!isCloudSignedIn) {
            return Result.failure(IllegalStateException("Sign in to submit feedback securely to Firebase."))
        }
        return cloudRepo.submitUserFeedback(
            type = type,
            category = category,
            rating = rating,
            message = message,
            appVersion = com.example.BuildConfig.VERSION_NAME
        )
    }

    private suspend fun logAlert(
        category: String,
        title: String,
        message: String,
        severity: String
    ) {
        dao.insertAlert(
            SafetyAlertEntity(
                category = category,
                title = title,
                message = message,
                severity = severity
            )
        )
        val prefs = securityPrefs.value
        val shouldNotify = prefs.notificationsEnabled && (
            severity.equals("CRITICAL", ignoreCase = true) ||
                severity.equals("WARNING", ignoreCase = true) ||
                category.equals("SOS", ignoreCase = true) ||
                category.equals("JOURNEY", ignoreCase = true)
            )
        if (shouldNotify) {
            notificationHelper.postSafetyAlert(
                category = category,
                title = title,
                message = message,
                severity = severity,
                silent = _activeSos.value.active && _activeSos.value.silentMode
            )
            if (isCloudSignedIn && hardwareMonitor.status.value.online && !OfflineSyncCoordinator.simulatedOfflineMode) {
                cloudRepo.recordUserNotification(
                    title = title,
                    body = message,
                    category = category,
                    incidentId = _activeSos.value.incidentId ?: _activeSos.value.eventId
                )
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        sessionVaultPassphrase?.fill('\u0000')
        sessionVaultPassphrase = null
        sosTimerJob?.cancel()
        journeyTimerJob?.cancel()
        hardwareMonitor.stopMonitoring()
        meshController.stopMeshOperations()
        voiceAssistant.shutdown()
        kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
            SafeHerSupabaseClient.disconnectRealtime()
        }
    }
}

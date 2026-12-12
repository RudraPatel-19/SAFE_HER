package com.example

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import com.example.services.SafeHerFirebaseMessagingService
import com.safeher.shared.tracking.SharedOfflineMapMath
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.EmailAuthResult
import com.example.auth.EmailVerificationRefreshResult
import com.example.auth.EmailVerificationResendResult
import com.example.auth.initializeEmailPasswordAuth
import com.example.auth.performSafeSignOut
import com.example.auth.refreshEmailVerificationStatus
import com.example.auth.resendEmailVerificationSafe
import com.example.core.DeepLinkValidationResult
import com.example.core.DeepLinkValidator
import com.example.core.SafeDeepLinkTarget
import com.example.core.SafeHerSecurityLogger
import com.example.core.configureAppCheck
import com.example.data.local.SecurityPreferences
import com.example.data.local.SecurityPrefsStore
import com.example.features.sos.pin.DualPinSetupDialog
import com.example.features.sos.pin.DualPinVerifyResult
import com.example.features.sos.pin.FourDigitEmergencyPinDialog
import com.example.ui.components.SafeHerBottomBar
import com.example.ui.components.SafeHerNavigationRail
import com.example.ui.components.SafeHerTab
import com.example.ui.navigation.SafeHerNavState
import com.example.ui.navigation.SubOverlayScreen
import com.example.ui.screens.AiSafetyAssistantScreen
import com.example.ui.screens.AlertsCommunityScreen
import com.example.ui.screens.EmailVerificationRequiredScreen
import com.example.ui.screens.EvidenceVaultScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.IdentityPinVerificationScreen
import com.example.ui.screens.FeedbackSupportScreen
import com.example.ui.screens.LegalAndPrivacyScreen
import com.example.ui.screens.LegalDocumentTab
import com.example.ui.screens.LiveTrackingScreen
import com.example.ui.screens.OfflineEmergencyScreen
import com.example.ui.screens.OfflineMapsScreen
import com.example.ui.screens.PinVerificationMode
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SafeHerAuthScreen
import com.example.ui.screens.SafeHerOnboardingScreen
import com.example.ui.screens.SafeHerSplashScreen
import com.example.ui.screens.SafeMapNavigatorScreen
import com.example.ui.screens.SafePlacesScreen
import com.example.ui.screens.SafetyGuidesAndHelplinesScreen
import com.example.ui.screens.SafetyScoreScreen
import com.example.ui.screens.SosCommandScreen
import com.example.ui.screens.TrustedGuardiansScreen
import com.example.ui.theme.SafeHerTheme
import com.example.viewmodel.SafeHerViewModel
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : FragmentActivity() {
    private val pendingDeepLink = mutableStateOf<SafeDeepLinkTarget?>(null)
    private val pendingNotificationRoute = mutableStateOf<String?>(null)
    private val pendingNotificationId = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check and Email/Password Firebase Auth BEFORE Compose UI or ViewModels
        configureAppCheck(this, intent)
        initializeEmailPasswordAuth()
        com.example.auth.ensureEmailAuthThrottlePersistence(applicationContext)
        SafeHerFirebaseMessagingService.ensureChannels(applicationContext)
        handleIncomingIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )

        setContent {
            SafeHerRootApp(
                pendingDeepLink = pendingDeepLink.value,
                onDeepLinkConsumed = { pendingDeepLink.value = null },
                pendingNotificationRoute = pendingNotificationRoute.value,
                pendingNotificationId = pendingNotificationId.value,
                onNotificationRouteConsumed = {
                    pendingNotificationRoute.value = null
                    pendingNotificationId.value = null
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val fcmNav = intent?.getStringExtra(SafeHerFirebaseMessagingService.EXTRA_NAV_TARGET)
        if (!fcmNav.isNullOrBlank()) {
            pendingNotificationRoute.value = fcmNav
            pendingNotificationId.value = intent.getStringExtra(SafeHerFirebaseMessagingService.EXTRA_NOTIFICATION_ID)
        }
        when (val result = DeepLinkValidator.parseAndValidate(intent)) {
            is DeepLinkValidationResult.Allowed -> {
                pendingDeepLink.value = result.target
            }
            is DeepLinkValidationResult.Rejected -> {
                pendingDeepLink.value = null
            }
            DeepLinkValidationResult.None -> Unit
        }
    }
}

private fun safeFirebaseAuthOrNull(context: android.content.Context): FirebaseAuth? {
    return runCatching {
        if (FirebaseApp.getApps(context.applicationContext).isEmpty()) {
            FirebaseApp.initializeApp(context.applicationContext)
        }
        if (FirebaseApp.getApps(context.applicationContext).isEmpty()) {
            null
        } else {
            Firebase.auth
        }
    }.getOrNull()
}

@Composable
private fun SafeHerRootApp(
    pendingDeepLink: SafeDeepLinkTarget? = null,
    onDeepLinkConsumed: () -> Unit = {},
    pendingNotificationRoute: String? = null,
    pendingNotificationId: String? = null,
    onNotificationRouteConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val rootPrefsStore = remember(context) { SecurityPrefsStore(context.applicationContext) }
    val rootPrefs by rootPrefsStore.prefsFlow.collectAsStateWithLifecycle(initialValue = SecurityPreferences())
    var showSplash by remember { mutableStateOf(true) }
    var prefsReady by remember { mutableStateOf(false) }
    var startupError by remember { mutableStateOf<String?>(null) }
    var startupRetryNonce by remember { mutableIntStateOf(0) }
    var currentUser by remember { mutableStateOf(safeFirebaseAuthOrNull(context)?.currentUser) }
    var isEmailVerified by remember { mutableStateOf(currentUser?.isEmailVerified == true) }

    LaunchedEffect(startupRetryNonce) {
        startupError = null
        prefsReady = false
        try {
            withTimeoutOrNull(1200L) {
                rootPrefsStore.prefsFlow.first()
            }
            val authInstance = safeFirebaseAuthOrNull(context)
            currentUser = authInstance?.currentUser
            isEmailVerified = currentUser?.isEmailVerified == true
            prefsReady = true
        } catch (e: Exception) {
            SafeHerSecurityLogger.logEvent(
                category = "STARTUP",
                message = "Startup initialization error: ${e::class.java.simpleName}",
                severity = "ERROR"
            )
            startupError = "SafeHer could not finish loading local settings. You can retry or continue in Local Offline Safety Mode."
            prefsReady = true
            showSplash = false
        }
    }

    DisposableEffect(startupRetryNonce) {
        val authInstance = safeFirebaseAuthOrNull(context)
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            currentUser = user
            isEmailVerified = user?.isEmailVerified == true
        }
        if (authInstance != null) {
            runCatching { authInstance.addAuthStateListener(listener) }
        }
        onDispose {
            if (authInstance != null) {
                runCatching { authInstance.removeAuthStateListener(listener) }
            }
        }
    }

    val scope = rememberCoroutineScope()
    var authInFlight by remember { mutableStateOf(false) }
    val isSignedIn = currentUser != null || rootPrefs.hasLocalSession

    DisposableEffect(Unit) {
        val activity = context as? androidx.activity.ComponentActivity
        if (activity != null) {
            val barStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            activity.enableEdgeToEdge(
                statusBarStyle = barStyle,
                navigationBarStyle = barStyle
            )
        }
        onDispose {}
    }

    SafeHerTheme(
        darkTheme = false,
        highContrast = rootPrefs.highContrastEnabled
    ) {
        when {
            showSplash -> {
                SafeHerSplashScreen(
                    isStartupReady = prefsReady,
                    onFinished = { showSplash = false }
                )
            }

            startupError != null && !isSignedIn -> {
                SafeHerStartupErrorScreen(
                    message = startupError ?: "Startup interrupted.",
                    onRetry = {
                        startupError = null
                        showSplash = true
                        startupRetryNonce++
                    },
                    onContinueOffline = {
                        startupError = null
                        scope.launch {
                            rootPrefsStore.setOnboardingCompleted(true)
                            rootPrefsStore.setLocalSessionPhone("local_offline_session")
                        }
                    },
                    onEmergency112Click = {
                        runCatching {
                            val dial = Intent(Intent.ACTION_DIAL, "tel:112".toUri())
                            context.startActivity(dial)
                        }
                    }
                )
            }

            !isSignedIn && !rootPrefs.onboardingCompleted -> {
                SafeHerOnboardingScreen(
                    selectedLanguage = rootPrefs.language,
                    onSelectLanguage = { lang ->
                        scope.launch { rootPrefsStore.setLanguage(lang) }
                    },
                    onFinishOnboarding = {
                        scope.launch { rootPrefsStore.setOnboardingCompleted(true) }
                    },
                    onEmergency112Click = {
                        runCatching {
                            val dial = Intent(Intent.ACTION_DIAL, "tel:112".toUri())
                            context.startActivity(dial)
                        }
                    }
                )
            }

            !isSignedIn || authInFlight -> {
                SafeHerAuthScreen(
                    onAuthSuccess = { _ ->
                        val activeUser = safeFirebaseAuthOrNull(context)?.currentUser
                        currentUser = activeUser
                        isEmailVerified = activeUser?.isEmailVerified == true
                        authInFlight = false
                        scope.launch {
                            rootPrefsStore.setLocalSessionPhone("")
                        }
                    },
                    onAuthInFlightChange = { inFlight ->
                        authInFlight = inFlight
                    },
                    onEmergency112Click = {
                        runCatching {
                            val dial = Intent(Intent.ACTION_DIAL, "tel:112".toUri())
                            context.startActivity(dial)
                        }
                    },
                    onLocalOfflineAuth = { identifier ->
                        scope.launch {
                            val cleanId = identifier.trim().ifBlank { "local_offline_session" }
                            if (!cleanId.contains("@") && cleanId != "local_offline_session") {
                                rootPrefsStore.setCachedPhone(cleanId)
                            }
                            rootPrefsStore.setLocalSessionPhone(cleanId)
                        }
                    }
                )
            }

            else -> {
                val uid = currentUser?.uid ?: "local_offline_user"
                val isLocalOfflineMode = currentUser == null
                key(uid) {
                    AuthenticatedSafeHerShell(
                        currentUserId = uid,
                        isLocalOfflineMode = isLocalOfflineMode,
                        isEmailVerified = isEmailVerified || isLocalOfflineMode,
                        pendingDeepLink = pendingDeepLink,
                        onDeepLinkConsumed = onDeepLinkConsumed,
                        pendingNotificationRoute = pendingNotificationRoute,
                        pendingNotificationId = pendingNotificationId,
                        onNotificationRouteConsumed = onNotificationRouteConsumed
                    )
                }
            }
        }
    }
}

@Composable
private fun SafeHerStartupErrorScreen(
    message: String,
    onRetry: () -> Unit,
    onContinueOffline: () -> Unit,
    onEmergency112Click: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("safeher_startup_error_screen"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = "Startup warning",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = "SafeHer Startup Interrupted",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_retry_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Retry Startup")
                }
                OutlinedButton(
                    onClick = onContinueOffline,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("startup_offline_fallback_button")
                ) {
                    Text("Continue in Local Offline Safety Mode")
                }
                TextButton(
                    onClick = onEmergency112Click,
                    modifier = Modifier.testTag("startup_emergency_112_button")
                ) {
                    Text("Emergency Dial 112", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedSafeHerShell(
    currentUserId: String,
    isLocalOfflineMode: Boolean = false,
    isEmailVerified: Boolean = true,
    pendingDeepLink: SafeDeepLinkTarget? = null,
    onDeepLinkConsumed: () -> Unit = {},
    pendingNotificationRoute: String? = null,
    pendingNotificationId: String? = null,
    onNotificationRouteConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localPrefsStore = remember(context) { SecurityPrefsStore(context.applicationContext) }

    val viewModel: SafeHerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                SafeHerViewModel(
                    appContext = context.applicationContext,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val guardians by viewModel.guardians.collectAsStateWithLifecycle()
    val incidents by viewModel.incidents.collectAsStateWithLifecycle()
    val journeys by viewModel.journeys.collectAsStateWithLifecycle()
    val communityReports by viewModel.communityReports.collectAsStateWithLifecycle()
    val volunteers by viewModel.volunteers.collectAsStateWithLifecycle()
    val offlinePackets by viewModel.offlinePackets.collectAsStateWithLifecycle()
    val localEvidence by viewModel.localEvidence.collectAsStateWithLifecycle()
    val breadcrumbs by viewModel.breadcrumbs.collectAsStateWithLifecycle()
    val alerts by viewModel.alerts.collectAsStateWithLifecycle()
    val offlineMapRegions by viewModel.offlineMapRegions.collectAsStateWithLifecycle()
    val offlineMapStorage by viewModel.offlineMapStorageStats.collectAsStateWithLifecycle()
    val activeOfflineDownload by viewModel.activeOfflineMapDownload.collectAsStateWithLifecycle()
    val prefs by viewModel.securityPrefs.collectAsStateWithLifecycle()
    val hardware by viewModel.hardwareStatus.collectAsStateWithLifecycle()
    val meshState by viewModel.meshState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val aiAssistantMessages by viewModel.aiAssistantMessages.collectAsStateWithLifecycle()
    val aiAssistantLoading by viewModel.aiAssistantLoading.collectAsStateWithLifecycle()
    val activeSos by viewModel.activeSos.collectAsStateWithLifecycle()
    val activeJourney by viewModel.activeJourney.collectAsStateWithLifecycle()
    val simulatedOffline by viewModel.simulatedOffline.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val cloudError by viewModel.cloudError.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val cloudConnectionCheck by viewModel.cloudConnectionCheck.collectAsStateWithLifecycle()

    // Real GIS, Crime Heatmap, Safety Zones, Live Sharing, and Community Assistance flows
    val nearbyPlaces by viewModel.mergedNearbySafePlaces.collectAsStateWithLifecycle()
    val defaultSafetyZones by viewModel.defaultSafetyZones.collectAsStateWithLifecycle()
    val placesLastUpdatedMs by viewModel.placesLastUpdatedMs.collectAsStateWithLifecycle()
    val routeComparison by viewModel.routeComparison.collectAsStateWithLifecycle()
    val placesLoading by viewModel.placesLoading.collectAsStateWithLifecycle()
    val placesError by viewModel.placesError.collectAsStateWithLifecycle()
    val mapSearchResults by viewModel.mapSearchResults.collectAsStateWithLifecycle()
    val mapSearchLoading by viewModel.mapSearchLoading.collectAsStateWithLifecycle()
    val mapSearchError by viewModel.mapSearchError.collectAsStateWithLifecycle()
    val calculatedRoutes by viewModel.calculatedRoutes.collectAsStateWithLifecycle()
    val selectedMapRoute by viewModel.selectedMapRoute.collectAsStateWithLifecycle()
    val routeLoading by viewModel.routeLoading.collectAsStateWithLifecycle()
    val routeError by viewModel.routeError.collectAsStateWithLifecycle()
    val selectedDestination by viewModel.selectedDestination.collectAsStateWithLifecycle()
    val selectedDestinationLabel by viewModel.selectedDestinationLabel.collectAsStateWithLifecycle()
    val crimeHeatmapPoints by viewModel.crimeHeatmapPoints.collectAsStateWithLifecycle()
    val myLocationShare by viewModel.myLocationShare.collectAsStateWithLifecycle()
    val incomingLocationShares by viewModel.incomingLocationShares.collectAsStateWithLifecycle()
    val assistanceRequests by viewModel.assistanceRequests.collectAsStateWithLifecycle()
    val incomingEmergencyAlerts by viewModel.incomingEmergencyAlerts.collectAsStateWithLifecycle()
    val myEmergencyEvents by viewModel.myEmergencyEvents.collectAsStateWithLifecycle()
    val activeIncidentAcknowledgments by viewModel.activeIncidentAcknowledgments.collectAsStateWithLifecycle()
    val pendingOfflineSosCount by viewModel.pendingOfflineSosCount.collectAsStateWithLifecycle()
    val pendingOfflineSyncCount by viewModel.pendingOfflineSyncCount.collectAsStateWithLifecycle()
    val offlineSyncDiagnosticState by viewModel.offlineSyncDiagnosticState.collectAsStateWithLifecycle()
    val unifiedEvidenceItems by viewModel.unifiedEvidenceItems.collectAsStateWithLifecycle()
    val evidenceVaultUiState by viewModel.evidenceVaultUiState.collectAsStateWithLifecycle()
    val decryptedEvidencePreview by viewModel.decryptedEvidencePreview.collectAsStateWithLifecycle()
    val locationBreadcrumbs by viewModel.breadcrumbs.collectAsStateWithLifecycle()

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.refreshLiveLocation()
            viewModel.startContinuousRealGpsTracking()
        } else {
            viewModel.showMessage("Location permission is required for live GPS, nearby emergency places, and routing.")
        }
    }
    val requestLocationPermission: () -> Unit = {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
    }
    val openLocationSettings: () -> Unit = {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }.onFailure {
            viewModel.showMessage("Please enable Location Services in device Settings.")
        }
    }

    LaunchedEffect(currentUserId, hardware.permissionGranted) {
        if (hardware.permissionGranted) {
            viewModel.startContinuousRealGpsTracking()
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    var navState by remember { mutableStateOf(SafeHerNavState()) }
    val selectedTab = navState.selectedTab
    val subScreen = navState.currentOverlay
    val alertsInitialSection = navState.alertsInitialSection
    val reportPrefillCoords = navState.reportPrefillCoords

    val pushOverlay: (SubOverlayScreen) -> Unit = { target ->
        navState = navState.openOverlay(target)
    }
    val pushAlertsOverlay: (Int) -> Unit = { section ->
        navState = navState.openOverlay(SubOverlayScreen.INCIDENT_REPORTING, alertsSection = section)
    }
    val popOverlayOrBack: () -> Unit = {
        navState = navState.navigateBack().first
    }
    val switchTab: (SafeHerTab) -> Unit = { tab ->
        navState = navState.selectTab(tab)
    }

    // 6-digit Vault PIN modal state
    var pinModalMode by remember { mutableStateOf<PinVerificationMode?>(null) }
    var pinErrorText by remember { mutableStateOf<String?>(null) }
    var vaultUnlockedSession by remember { mutableStateOf(false) }

    // 4-digit Normal & Duress Emergency PIN dialogs
    var showFourDigitPinDialog by remember { mutableStateOf(false) }
    var fourDigitPinError by remember { mutableStateOf<String?>(null) }
    var showDualPinSetupDialog by remember { mutableStateOf(false) }
    var dualPinSetupError by remember { mutableStateOf<String?>(null) }

    // System Back pops nested overlays first, then returns non-Home tabs to Home cleanly
    BackHandler(
        enabled = navState.canNavigateBack &&
            pinModalMode == null &&
            !showFourDigitPinDialog &&
            !showDualPinSetupDialog
    ) {
        popOverlayOrBack()
    }

    // Apply validated read-only deep link target ONLY after auth + email verification succeeded
    LaunchedEffect(pendingDeepLink, currentUserId) {
        val target = pendingDeepLink ?: return@LaunchedEffect
        navState = navState.applyDeepLink(target)
        onDeepLinkConsumed()
    }

    LaunchedEffect(pendingNotificationRoute, pendingNotificationId, currentUserId) {
        val route = pendingNotificationRoute ?: return@LaunchedEffect
        pendingNotificationId?.let { viewModel.acknowledgeCloudNotification(it) }
        navState = navState.applyNotificationRoute(route)
        onNotificationRouteConsumed()
    }

    LaunchedEffect(bannerMessage) {
        bannerMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(cloudError) {
        if (cloudError != null) {
            viewModel.clearCloudError()
        }
    }

    val isHindi = prefs.language == "hi"
    val unreadAlerts = alerts.count { !it.read }
    val pendingOfflineCount = offlinePackets.count { !it.syncedToCloud }

    // Fullscreen PIN Verification Overlay when active (matches Reference Image 2)
    val activePinMode = pinModalMode
    if (activePinMode != null) {
        IdentityPinVerificationScreen(
            mode = activePinMode,
            phoneNumberDisplay = profile?.phone?.ifBlank { prefs.cachedPhone } ?: prefs.cachedPhone,
            biometricEnabled = prefs.biometricEnabled,
            errorText = pinErrorText,
            onVerifyPin = { enteredPin ->
                when (activePinMode) {
                    PinVerificationMode.SETUP_NEW_PIN -> {
                        val strengthErr = viewModel.validateAndSaveSafetyPin(enteredPin)
                        if (strengthErr == null) {
                            pinErrorText = null
                            pinModalMode = null
                        } else {
                            pinErrorText = strengthErr
                        }
                    }

                    PinVerificationMode.CANCEL_SOS_VERIFICATION -> {
                        val err = viewModel.verifySafetyPinWithThrottle(enteredPin)
                        if (err == null) {
                            viewModel.cancelOrResolveActiveSos(resolvedSafely = true)
                            pinErrorText = null
                            pinModalMode = null
                        } else {
                            pinErrorText = err
                        }
                    }

                    PinVerificationMode.VAULT_UNLOCK -> {
                        val err = viewModel.verifySafetyPinWithThrottle(enteredPin)
                        if (err == null) {
                            vaultUnlockedSession = true
                            pushOverlay(SubOverlayScreen.VAULT)
                            pinErrorText = null
                            pinModalMode = null
                        } else {
                            pinErrorText = err
                        }
                    }

                    PinVerificationMode.APP_UNLOCK,
                    PinVerificationMode.OTP_LOGIN -> {
                        val err = if (activePinMode == PinVerificationMode.OTP_LOGIN) {
                            null
                        } else {
                            viewModel.verifySafetyPinWithThrottle(enteredPin)
                        }
                        if (err == null) {
                            pinErrorText = null
                            pinModalMode = null
                        } else {
                            pinErrorText = err
                        }
                    }
                }
            },
            onBiometricFallback = if (prefs.biometricEnabled && activePinMode != PinVerificationMode.CANCEL_SOS_VERIFICATION) {
                {
                    val hostActivity = context as? FragmentActivity
                    if (hostActivity == null) {
                        pinErrorText = "Biometric prompt unavailable; enter your 6-digit PIN."
                    } else {
                        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                        val canAuth = BiometricManager.from(hostActivity).canAuthenticate(authenticators)
                        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
                            pinErrorText = "No enrolled device biometric or lock-screen credential. Enter your 6-digit PIN."
                        } else {
                            val executor = ContextCompat.getMainExecutor(hostActivity)
                            val prompt = BiometricPrompt(
                                hostActivity,
                                executor,
                                object : BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                        scope.launch {
                                            val isLocalSession = currentUserId == "local_offline_user"
                                            val user = safeFirebaseAuthOrNull(context)?.currentUser
                                            val tokenValid = isLocalSession ||
                                                runCatching { user?.getIdToken(false)?.await()?.token != null }
                                                    .getOrDefault(false)
                                            if (!tokenValid) {
                                                pinErrorText = "Please sign in again to verify your account."
                                                return@launch
                                            }
                                            if (activePinMode == PinVerificationMode.VAULT_UNLOCK) {
                                                vaultUnlockedSession = true
                                                pushOverlay(SubOverlayScreen.VAULT)
                                            }
                                            pinErrorText = null
                                            pinModalMode = null
                                        }
                                    }

                                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                        pinErrorText = "Biometric verification cancelled or failed. Enter your PIN."
                                    }

                                    override fun onAuthenticationFailed() {
                                        pinErrorText = "Biometric did not match. Try again or enter your PIN."
                                    }
                                }
                            )
                            val info = BiometricPrompt.PromptInfo.Builder()
                                .setTitle("Unlock SafeHer Vault")
                                .setSubtitle("Verify your identity to access encrypted evidence")
                                .setAllowedAuthenticators(authenticators)
                                .build()
                            prompt.authenticate(info)
                        }
                    }
                }
            } else null,
            onDismiss = {
                pinErrorText = null
                pinModalMode = null
            }
        )
        return
    }

    // Dedicated sub-screens (with BackHandler)
    when (subScreen) {
        SubOverlayScreen.GUARDIANS -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0)
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    TrustedGuardiansScreen(
                        guardians = guardians,
                        onBack = popOverlayOrBack,
                        onAddGuardian = viewModel::addGuardian,
                        onToggleVerified = viewModel::toggleGuardianVerified,
                        onToggleLiveShare = viewModel::toggleGuardianLiveShare,
                        onDeleteGuardian = viewModel::removeGuardian,
                        onCallGuardian = viewModel::dialEmergency,
                        onUpdateGuardian = viewModel::updateGuardianDetails,
                        onSaveGuardiansBatch = viewModel::saveGuardiansBatch
                    )
                }
            }
            return
        }

        SubOverlayScreen.VAULT -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    EvidenceVaultScreen(
                        hardware = hardware,
                        evidenceItems = unifiedEvidenceItems,
                        vaultState = evidenceVaultUiState,
                        decryptedPreview = decryptedEvidencePreview,
                        activeEmergency = activeSos.active,
                        recordedBreadcrumbCount = locationBreadcrumbs.size,
                        onBack = popOverlayOrBack,
                        onToggleAudioRecord = viewModel::toggleManualAudioCapture,
                        onCaptureCameraPhoto = viewModel::captureEncryptedCameraPhoto,
                        onCaptureEncryptedMedia = { type, title, bytes ->
                            viewModel.saveEncryptedMediaEvidence(type, title, bytes)
                        },
                        onSealLocationHistory = { viewModel.sealLocationHistorySnapshot() },
                        onSyncCloudNow = viewModel::syncVaultToCloudNow,
                        onRestoreCloudItem = viewModel::restoreCloudEvidenceItem,
                        onVerifyIntegrity = viewModel::verifyEvidenceIntegrity,
                        onOpenDecryptedPreview = viewModel::openDecryptedEvidencePreview,
                        onCloseDecryptedPreview = viewModel::closeDecryptedEvidencePreview,
                        onSetRecoveryPassphrase = viewModel::setVaultRecoveryPassphrase,
                        onClearRecoveryPassphrase = viewModel::clearVaultRecoveryPassphrase,
                        onExportShare = { item ->
                            val shareIntent = viewModel.buildEvidenceShareIntent(item)
                            if (shareIntent != null) {
                                context.startActivity(Intent.createChooser(shareIntent, "Authorized Evidence Export"))
                            } else {
                                viewModel.showMessage("Encrypted file not found on device. Restore from cloud first.")
                            }
                        },
                        onDeleteItem = viewModel::deleteEvidenceItem,
                        onUploadRejected = viewModel::showMessage
                    )
                }
            }
            return
        }

        SubOverlayScreen.GUIDES -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    SafetyGuidesAndHelplinesScreen(
                        isHindi = isHindi,
                        languageCode = prefs.language,
                        realNearbyPlaces = nearbyPlaces,
                        onBack = popOverlayOrBack,
                        onDialNumber = viewModel::dialEmergency,
                        onOpenLiveSafePlaces = { switchTab(SafeHerTab.SAFE_PLACES) },
                        onNavigateToRealPlace = { place ->
                            viewModel.calculateRealRouteTo(place.latitude, place.longitude, place.name)
                            switchTab(SafeHerTab.SAFE_ROUTES)
                        }
                    )
                }
            }
            return
        }

        SubOverlayScreen.AI_ASSISTANT -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    AiSafetyAssistantScreen(
                        isHindi = isHindi,
                        languageCode = prefs.language,
                        hardware = hardware,
                        messages = aiAssistantMessages,
                        isLoading = aiAssistantLoading,
                        onBack = popOverlayOrBack,
                        onSendQuestion = viewModel::askAiSafetyAssistant,
                        onClearChat = viewModel::clearAiAssistantHistory,
                        onSpeakText = viewModel::speakGuidance,
                        onDialEmergency = viewModel::dialEmergency
                    )
                }
            }
            return
        }

        SubOverlayScreen.ONBOARDING_TOUR -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    SafeHerOnboardingScreen(
                        selectedLanguage = prefs.language,
                        onSelectLanguage = viewModel::setLanguage,
                        onFinishOnboarding = popOverlayOrBack,
                        onEmergency112Click = { viewModel.dialEmergency("112") },
                        isReplay = true
                    )
                }
            }
            return
        }

        SubOverlayScreen.SAFETY_SCORE -> {
            val computedScore = remember(hardware, communityReports) {
                val nearbyOpenCount = communityReports.count { rep ->
                    rep.status == "OPEN" && rep.hasRealCoordinates && hardware.locationAvailable &&
                        SharedOfflineMapMath.haversineMeters(
                            hardware.latitude, hardware.longitude, rep.latitude, rep.longitude
                        ) <= 5000.0
                }
                val base = 95 - (nearbyOpenCount * 6) - (if (!hardware.online) 8 else 0) - (if (!hardware.locationAvailable) 10 else 0)
                base.coerceIn(35, 98)
            }
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    SafetyScoreScreen(
                        safetyScore = computedScore,
                        hardwareStatus = hardware,
                        communityReports = communityReports,
                        aiState = aiState,
                        onRunAiCheck = { viewModel.runAiSafetyAssessment() },
                        onOpenSafeRoutes = { switchTab(SafeHerTab.SAFE_ROUTES) },
                        onBack = popOverlayOrBack
                    )
                }
            }
            return
        }

        SubOverlayScreen.LIVE_TRACKING -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    LiveTrackingScreen(
                        hardwareStatus = hardware,
                        activeJourney = activeJourney,
                        guardians = guardians,
                        myLocationShare = myLocationShare,
                        incomingLocationShares = incomingLocationShares,
                        onStartLiveCloudShare = viewModel::startLiveCloudLocationShare,
                        onStopLiveCloudShare = viewModel::stopLiveCloudLocationShare,
                        onToggleGuardianLiveShare = { g, _ ->
                            viewModel.toggleGuardianLiveShare(g)
                        },
                        onShareLiveLocationIntent = {
                            context.startActivity(
                                Intent.createChooser(
                                    viewModel.buildLiveLocationShareIntent(),
                                    "Share Live Location"
                                )
                            )
                        },
                        onOpenEmergencyContacts = { pushOverlay(SubOverlayScreen.GUARDIANS) },
                        onBack = popOverlayOrBack,
                        onRevokeRecipientEmail = viewModel::revokeLiveShareRecipient,
                        journeyHistory = journeys,
                        onRequestLocationPermission = requestLocationPermission,
                        onOpenLocationSettings = openLocationSettings,
                        onOpenSafeRoutes = { switchTab(SafeHerTab.SAFE_ROUTES) },
                        onEndActiveJourney = viewModel::completeSafeJourneyArrived
                    )
                }
            }
            return
        }

        SubOverlayScreen.OFFLINE_EMERGENCY -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    OfflineEmergencyScreen(
                        hardwareStatus = hardware,
                        meshState = meshState,
                        offlinePackets = offlinePackets,
                        guardiansCount = guardians.size,
                        onSetBleRelayOptIn = viewModel::setBleRelayOptIn,
                        onRefreshBlePermissions = viewModel::refreshBleCapabilities,
                        onStartScan = viewModel::scanOfflineMeshPeers,
                        onStopScan = viewModel::stopOfflineMesh,
                        onAcceptAndForwardRelay = viewModel::acceptAndForwardBleRelay,
                        onDismissRelay = viewModel::dismissBleRelay,
                        onSyncOfflineQueue = viewModel::syncPendingOfflineData,
                        onOpenEmergencyContacts = { pushOverlay(SubOverlayScreen.GUARDIANS) },
                        onBack = popOverlayOrBack,
                        downloadedMapsCount = offlineMapRegions.size,
                        onOpenOfflineMaps = { pushOverlay(SubOverlayScreen.OFFLINE_MAPS) }
                    )
                }
            }
            return
        }

        SubOverlayScreen.OFFLINE_MAPS -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    OfflineMapsScreen(
                        hardwareStatus = hardware,
                        downloadedRegions = offlineMapRegions,
                        storageStats = offlineMapStorage,
                        activeDownload = activeOfflineDownload,
                        onSearchLocations = viewModel::searchOfflineMapLocations,
                        onStartDownload = viewModel::startOfflineMapDownload,
                        onResumeRegion = viewModel::resumeOfflineMapRegion,
                        onPauseDownload = viewModel::pauseOfflineMapDownload,
                        onCancelDownload = viewModel::cancelOfflineMapDownload,
                        onSetActiveRegion = viewModel::setActiveOfflineMapRegion,
                        onDeleteRegion = viewModel::deleteOfflineMapRegion,
                        onResolveTileFile = viewModel::resolveOfflineMapTileFile,
                        onRefreshLocation = viewModel::refreshLiveLocation,
                        onBack = popOverlayOrBack
                    )
                }
            }
            return
        }

        SubOverlayScreen.INCIDENT_REPORTING -> {
            BackHandler { popOverlayOrBack() }
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    AlertsCommunityScreen(
                        initialSection = alertsInitialSection,
                        prefillPinCoords = reportPrefillCoords,
                        currentLocationLabel = hardware.locationLabel,
                        isHindi = isHindi,
                        languageCode = prefs.language,
                        prefs = prefs,
                        meshState = meshState,
                        alerts = alerts,
                        volunteers = volunteers,
                        communityReports = communityReports,
                        onMarkAllRead = viewModel::markAllAlertsRead,
                        onSetFieldTestMode = viewModel::setFieldTestMode,
                        onScanMeshPeers = viewModel::scanOfflineMeshPeers,
                        onStopMeshScan = viewModel::stopOfflineMesh,
                        onRegisterVolunteer = { area, radius, skills, avail ->
                            viewModel.registerAsVolunteer(area, radius, skills, avail, shareRealGps = false)
                        },
                        onSubmitReport = { cat, sev, loc, desc, anon, px, py, hasPhoto ->
                            viewModel.submitCommunityReport(cat, sev, loc, desc, anon, px, py, hasPhoto)
                        },
                        onSubmitReportWithMedia = { cat, sev, loc, desc, anon, px, py, hasPhoto, uri, isVid ->
                            viewModel.submitCommunityReport(cat, sev, loc, desc, anon, px, py, hasPhoto, uri, isVid)
                        },
                        onOpenMapForLocation = { switchTab(SafeHerTab.SAFE_ROUTES) },
                        onRefreshCurrentLocation = viewModel::refreshLiveLocation,
                        onClearPrefillPin = { navState = navState.clearPrefillPin() },
                        confirmedReportIds = prefs.confirmedReportIds,
                        onConfirmReport = viewModel::confirmCommunityReport,
                        isOnline = hardware.online,
                        offlinePackets = offlinePackets,
                        onFlushOfflineQueue = viewModel::syncPendingOfflineData,
                        onConnectMeshPeer = viewModel::connectToMeshPeer,
                        onDisconnectMeshPeer = viewModel::disconnectMeshPeer,
                        currentUserId = currentUserId,
                        assistanceRequests = assistanceRequests,
                        onSendAssistanceRequest = viewModel::sendAssistanceRequest,
                        onRespondAssistanceRequest = viewModel::respondToAssistanceRequest,
                        onDeleteOwnReport = viewModel::deleteOwnCommunityReport,
                        onResolveOwnReport = viewModel::resolveOwnCommunityReport,
                        onRegisterVolunteerWithLocation = viewModel::registerAsVolunteer,
                        currentLat = hardware.latitude,
                        currentLng = hardware.longitude,
                        hasRealLocation = hardware.locationAvailable,
                        pendingSyncCount = pendingOfflineSyncCount,
                        onFlagReport = viewModel::flagCommunityReport,
                        onBack = popOverlayOrBack,
                        onOpenNotificationSettings = { switchTab(SafeHerTab.PROFILE) }
                    )
                }
            }
            return
        }

        SubOverlayScreen.PRIVACY_POLICY -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    LegalAndPrivacyScreen(
                        initialTab = LegalDocumentTab.PRIVACY_POLICY,
                        onBack = popOverlayOrBack
                    )
                }
            }
            return
        }

        SubOverlayScreen.TERMS_AND_CONDITIONS -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    LegalAndPrivacyScreen(
                        initialTab = LegalDocumentTab.TERMS_AND_CONDITIONS,
                        onBack = popOverlayOrBack
                    )
                }
            }
            return
        }

        SubOverlayScreen.FEEDBACK_AND_SUPPORT -> {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { inner ->
                Box(Modifier.padding(inner)) {
                    FeedbackSupportScreen(
                        isSignedIn = safeFirebaseAuthOrNull(context)?.currentUser != null,
                        onSubmitFeedback = viewModel::submitUserFeedback,
                        onBack = popOverlayOrBack
                    )
                }
            }
            return
        }

        SubOverlayScreen.EMAIL_VERIFICATION -> {
            var verifyStatusMsg by remember { mutableStateOf<String?>(null) }
            var verifyStatusErr by remember { mutableStateOf(false) }
            var isRefreshingVerify by remember { mutableStateOf(false) }
            var isResendingVerify by remember { mutableStateOf(false) }
            val firebaseUser = safeFirebaseAuthOrNull(context)?.currentUser
            EmailVerificationRequiredScreen(
                emailDisplay = firebaseUser?.email ?: profile?.email.orEmpty(),
                statusMessage = verifyStatusMsg,
                statusIsError = verifyStatusErr,
                isRefreshing = isRefreshingVerify,
                isResending = isResendingVerify,
                onResendVerificationEmail = {
                    val user = safeFirebaseAuthOrNull(context)?.currentUser
                    if (user != null) {
                        scope.launch {
                            isResendingVerify = true
                            when (val res = resendEmailVerificationSafe(user)) {
                                is EmailVerificationResendResult.Sent -> {
                                    verifyStatusErr = false
                                    verifyStatusMsg = res.message
                                }
                                is EmailVerificationResendResult.Failed -> {
                                    verifyStatusErr = true
                                    verifyStatusMsg = res.message
                                }
                            }
                            isResendingVerify = false
                        }
                    }
                },
                onRefreshVerificationStatus = {
                    val user = safeFirebaseAuthOrNull(context)?.currentUser
                    if (user != null) {
                        scope.launch {
                            isRefreshingVerify = true
                            when (val res = refreshEmailVerificationStatus(user)) {
                                is EmailVerificationRefreshResult.Verified -> {
                                    verifyStatusErr = false
                                    verifyStatusMsg = "Email verified! Cloud sync is active."
                                    popOverlayOrBack()
                                }
                                is EmailVerificationRefreshResult.StillUnverified -> {
                                    verifyStatusErr = false
                                    verifyStatusMsg = res.message
                                }
                                is EmailVerificationRefreshResult.Failed -> {
                                    verifyStatusErr = true
                                    verifyStatusMsg = res.message
                                }
                            }
                            isRefreshingVerify = false
                        }
                    }
                },
                onSignOut = {
                    navState = navState.clearOverlays()
                    performSafeSignOut(
                        scope = scope,
                        context = context,
                        beforeSignOut = {
                            viewModel.clearFcmTokenBeforeSignOut()
                            localPrefsStore.setLocalSessionPhone("")
                        }
                    )
                },
                onBack = popOverlayOrBack
            )
            return
        }

        SubOverlayScreen.NONE -> Unit
    }

    val openVaultAction: () -> Unit = {
        if (prefs.pinLockEnabled && prefs.hasPinConfigured && !vaultUnlockedSession) {
            pinErrorText = null
            pinModalMode = PinVerificationMode.VAULT_UNLOCK
        } else {
            pushOverlay(SubOverlayScreen.VAULT)
        }
    }

    // Never visually expose a Discreet Duress SOS in the navigation bar/rail
    val showVisibleSosIndicator = activeSos.active && !activeSos.discreetMode
    val homeSafetyScore = remember(hardware, communityReports) {
        val nearbyOpenCount = communityReports.count { rep ->
            rep.status == "OPEN" && rep.hasRealCoordinates && hardware.locationAvailable &&
                SharedOfflineMapMath.haversineMeters(
                    hardware.latitude, hardware.longitude, rep.latitude, rep.longitude
                ) <= 5000.0
        }
        (95 - (nearbyOpenCount * 6) - (if (!hardware.online) 8 else 0) - (if (!hardware.locationAvailable) 10 else 0))
            .coerceIn(35, 98)
    }

    // 4-Digit Normal / Duress PIN Verification Dialog
    if (showFourDigitPinDialog) {
        FourDigitEmergencyPinDialog(
            title = "Enter 4-Digit Safety PIN",
            subtitle = "Enter your 4-digit PIN to verify status.",
            confirmLabel = "Confirm PIN",
            errorText = fourDigitPinError,
            onSubmitPin = { enteredPin ->
                when (val result = viewModel.verifyFourDigitEmergencyPin(enteredPin)) {
                    DualPinVerifyResult.NormalPinMatched -> {
                        fourDigitPinError = null
                        showFourDigitPinDialog = false
                    }
                    DualPinVerifyResult.DuressPinMatched -> {
                        // Neutral non-alarming closure — background emergency stays active silently
                        fourDigitPinError = null
                        showFourDigitPinDialog = false
                    }
                    is DualPinVerifyResult.Incorrect -> {
                        fourDigitPinError = result.message
                    }
                    is DualPinVerifyResult.LockedOut -> {
                        fourDigitPinError = result.message
                    }
                    DualPinVerifyResult.NotConfigured -> {
                        fourDigitPinError = "Set up your 4-digit Normal & Duress PINs first."
                    }
                }
            },
            onDismiss = {
                fourDigitPinError = null
                showFourDigitPinDialog = false
            }
        )
    }

    // 4-Digit Normal + Duress PIN Setup / Change Dialog
    if (showDualPinSetupDialog) {
        DualPinSetupDialog(
            hasExistingPins = prefs.hasFourDigitDualPinConfigured,
            errorText = dualPinSetupError,
            onSavePins = { currentNormal, newNormal, newDuress, confirmDuress ->
                val err = viewModel.configureFourDigitDualPins(
                    currentNormalPin = currentNormal,
                    newNormalPin = newNormal,
                    newDuressPin = newDuress,
                    confirmDuressPin = confirmDuress
                )
                if (err == null) {
                    dualPinSetupError = null
                    showDualPinSetupDialog = false
                } else {
                    dualPinSetupError = err
                }
            },
            onDismiss = {
                dualPinSetupError = null
                showDualPinSetupDialog = false
            },
            onRecoverPins = {
                val hostActivity = context as? FragmentActivity
                val user = safeFirebaseAuthOrNull(context)?.currentUser
                if (hostActivity == null || user == null) {
                    dualPinSetupError = "Sign in to your verified SafeHer account to recover and reset your 4-digit PINs."
                } else {
                    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    val canAuth = BiometricManager.from(hostActivity).canAuthenticate(authenticators)
                    if (canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                        val executor = ContextCompat.getMainExecutor(hostActivity)
                        val prompt = BiometricPrompt(
                            hostActivity,
                            executor,
                            object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                    val err = viewModel.recoverFourDigitPinsAfterReauth(reauthenticated = true)
                                    if (err == null) {
                                        dualPinSetupError = null
                                        showDualPinSetupDialog = false
                                    } else {
                                        dualPinSetupError = err
                                    }
                                }

                                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                    dualPinSetupError = "Identity re-verification cancelled or failed."
                                }

                                override fun onAuthenticationFailed() {
                                    dualPinSetupError = "Biometric verification did not match."
                                }
                            }
                        )
                        val promptInfo = BiometricPrompt.PromptInfo.Builder()
                            .setTitle("Verify Identity to Reset PINs")
                            .setSubtitle("Confirm your device lock or biometrics before clearing local 4-digit PINs")
                            .setAllowedAuthenticators(authenticators)
                            .build()
                        prompt.authenticate(promptInfo)
                    } else {
                        // Fall back only if the user signed in freshly within the last 5 minutes
                        val lastSignInMs = user.metadata?.lastSignInTimestamp ?: 0L
                        val isRecentSignIn = lastSignInMs > 0L && (System.currentTimeMillis() - lastSignInMs) <= 5 * 60 * 1000L
                        val err = viewModel.recoverFourDigitPinsAfterReauth(reauthenticated = isRecentSignIn)
                        if (err == null) {
                            dualPinSetupError = null
                            showDualPinSetupDialog = false
                        } else {
                            dualPinSetupError = err
                        }
                    }
                }
            }
        )
    }

    // Adaptive Layout: BottomBar on Compact/Medium, NavigationRail on Expanded tablets/foldables
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavRail) {
                SafeHerNavigationRail(
                    selectedTab = selectedTab,
                    isHindi = isHindi,
                    languageCode = prefs.language,
                    sosActive = showVisibleSosIndicator,
                    onSelectTab = switchTab
                )
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useNavRail) {
                        SafeHerBottomBar(
                            selectedTab = selectedTab,
                            isHindi = isHindi,
                            languageCode = prefs.language,
                            sosActive = showVisibleSosIndicator,
                            unreadAlertsCount = if (activeSos.discreetMode) 0 else unreadAlerts,
                            onSelectTab = switchTab
                        )
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(bottom = innerPadding.calculateBottomPadding())
                ) {
                    if (isLocalOfflineMode && !activeSos.discreetMode) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("local_offline_mode_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudOff,
                                        contentDescription = "Local Offline Safety Mode",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Local Offline Safety Mode · Cloud sync paused",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            localPrefsStore.setLocalSessionPhone("")
                                        }
                                    },
                                    modifier = Modifier.testTag("offline_banner_sign_in_button")
                                ) {
                                    Text(
                                        text = "Sign In",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (hardware.simulatedOffline && !activeSos.discreetMode) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("simulated_offline_diagnostic_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CloudOff,
                                        contentDescription = "Simulated Offline Mode Active",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Diagnostic: Simulated Offline Active · $pendingOfflineSosCount SOS queued",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                TextButton(
                                    onClick = { viewModel.toggleSimulatedOffline(false) },
                                    modifier = Modifier.testTag("simulated_offline_restore_button")
                                ) {
                                    Text(
                                        text = "Restore",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Crossfade(
                        targetState = selectedTab,
                        animationSpec = tween(durationMillis = 180),
                        label = "safeher_tab_crossfade"
                    ) { activeTab ->
                        when (activeTab) {
                            SafeHerTab.HOME -> HomeDashboardScreen(
                                userProfile = profile,
                                hardwareStatus = hardware,
                                meshState = meshState,
                                activeSos = activeSos,
                                activeJourney = activeJourney,
                                guardiansCount = guardians.size,
                                unreadAlertsCount = unreadAlerts,
                                safetyScore = homeSafetyScore,
                                onTriggerSos = {
                                    viewModel.triggerSos("HOME_BUTTON", prefs.silentSosDefault)
                                    switchTab(SafeHerTab.SOS)
                                },
                                onOpenSosScreen = { switchTab(SafeHerTab.SOS) },
                                onSearchDestination = { query ->
                                    viewModel.searchMapArea(query)
                                    switchTab(SafeHerTab.SAFE_ROUTES)
                                },
                                onOpenSafeRoutes = { switchTab(SafeHerTab.SAFE_ROUTES) },
                                onOpenSafetyScore = { pushOverlay(SubOverlayScreen.SAFETY_SCORE) },
                                onOpenLiveTracking = { pushOverlay(SubOverlayScreen.LIVE_TRACKING) },
                                onOpenEmergencyContacts = { pushOverlay(SubOverlayScreen.GUARDIANS) },
                                onOpenIncidentReporting = { pushAlertsOverlay(2) },
                                onOpenOfflineEmergency = { pushOverlay(SubOverlayScreen.OFFLINE_EMERGENCY) },
                                onOpenNearbySafePlaces = { switchTab(SafeHerTab.SAFE_PLACES) },
                                onOpenProfile = { switchTab(SafeHerTab.PROFILE) },
                                onOpenNotifications = { pushAlertsOverlay(0) },
                                downloadedMapsCount = offlineMapRegions.size,
                                onOpenOfflineMaps = { pushOverlay(SubOverlayScreen.OFFLINE_MAPS) },
                                languageCode = prefs.language,
                                cloudSyncStatus = cloudSyncStatus,
                                pendingOfflineSyncCount = pendingOfflineSyncCount,
                                isLocalOfflineMode = isLocalOfflineMode,
                                onRetryCloudSync = { viewModel.retryCloudSync(userInitiated = true) }
                            )

                            SafeHerTab.SAFE_ROUTES -> SafeMapNavigatorScreen(
                                hardware = hardware,
                                activeJourney = activeJourney,
                                nearbyPlaces = nearbyPlaces,
                                placesLoading = placesLoading,
                                placesError = placesError,
                                searchResults = mapSearchResults,
                                searchLoading = mapSearchLoading,
                                searchError = mapSearchError,
                                calculatedRoutes = calculatedRoutes,
                                selectedRoute = selectedMapRoute,
                                routeLoading = routeLoading,
                                routeError = routeError,
                                selectedDestination = selectedDestination,
                                selectedDestinationLabel = selectedDestinationLabel,
                                communityReports = communityReports,
                                activeEvents = (myEmergencyEvents + incomingEmergencyAlerts).distinctBy { it.id },
                                heatPoints = crimeHeatmapPoints,
                                volunteers = volunteers,
                                incomingShares = incomingLocationShares,
                                onSearchArea = viewModel::searchMapArea,
                                onClearSearch = viewModel::clearMapSearch,
                                onSelectSearchResult = viewModel::selectMapSearchResult,
                                onRefreshNearbyPlaces = { lat, lng ->
                                    viewModel.refreshLiveLocation()
                                    viewModel.loadNearbyEmergencyPlaces(lat, lng)
                                },
                                onRouteToCoordinate = viewModel::calculateRealRouteTo,
                                onSelectRouteOption = viewModel::selectRealRouteOption,
                                onClearRoute = viewModel::clearCalculatedRoute,
                                onStartJourney = { route, destName ->
                                    viewModel.startSafeJourneyFromRealRoute(
                                        destination = destName,
                                        route = route,
                                        checkInMinutes = 5,
                                        sharedWithGuardians = true,
                                        autoSosEnabled = true
                                    )
                                },
                                onConfirmCheckIn = viewModel::confirmJourneyCheckIn,
                                onCompleteJourney = viewModel::completeSafeJourneyArrived,
                                onSubmitGeoIncidentReport = viewModel::submitGeoIncidentReport,
                                onRequestLocationPermission = requestLocationPermission,
                                onOpenLocationSettings = openLocationSettings,
                                onRefreshGps = viewModel::refreshLiveLocation,
                                onDialPlace = viewModel::dialEmergency,
                                onDownloadOfflineMap = { pushOverlay(SubOverlayScreen.OFFLINE_MAPS) },
                                safetyZones = defaultSafetyZones,
                                placesLastUpdatedMs = placesLastUpdatedMs,
                                routeComparison = routeComparison,
                                lastKnownGeo = breadcrumbs.firstOrNull {
                                    com.example.features.maps.RealMapEngine.isUsableRealCoordinate(it.latitude, it.longitude)
                                }?.let { com.example.features.maps.RealGeoPoint(it.latitude, it.longitude) },
                                onInspectArea = viewModel::inspectSafetyAreaAt,
                                onTriggerEmergencySos = {
                                    viewModel.triggerSos(triggerType = "MAP_SOS_FAB", silentMode = prefs.silentSosDefault)
                                    switchTab(SafeHerTab.SOS)
                                }
                            )

                            SafeHerTab.SOS -> SosCommandScreen(
                                isHindi = isHindi,
                                languageCode = prefs.language,
                                hardware = hardware,
                                meshState = meshState,
                                prefs = prefs,
                                activeSos = activeSos,
                                offlinePackets = offlinePackets,
                                incidentHistory = incidents,
                                guardians = guardians,
                                onTriggerSos = viewModel::triggerSos,
                                onRequestCancelSos = {
                                    if (prefs.hasFourDigitDualPinConfigured) {
                                        fourDigitPinError = null
                                        showFourDigitPinDialog = true
                                    } else if (prefs.pinLockEnabled && prefs.hasPinConfigured) {
                                        pinErrorText = null
                                        pinModalMode = PinVerificationMode.CANCEL_SOS_VERIFICATION
                                    } else {
                                        viewModel.cancelOrResolveActiveSos(resolvedSafely = true)
                                    }
                                },
                                onDial112 = { viewModel.dialEmergency("112") },
                                onSendEmergencySms = viewModel::sendEmergencySmsToGuardians,
                                onToggleShakeSos = viewModel::setShakeSosEnabled,
                                onToggleSilentDefault = viewModel::setSilentSosDefault,
                                onToggleAutoAudio = viewModel::setAutoAudioConsent,
                                onFlushOfflineQueue = viewModel::syncPendingOfflineData,
                                onShareIncident = { inc ->
                                    context.startActivity(
                                        Intent.createChooser(
                                            viewModel.buildIncidentSummaryShareIntent(inc),
                                            "Share Incident Summary"
                                        )
                                    )
                                },
                                onOpenDualPinSetup = {
                                    dualPinSetupError = null
                                    showDualPinSetupDialog = true
                                },
                                onOpenPinVerify = {
                                    fourDigitPinError = null
                                    showFourDigitPinDialog = true
                                },
                                incomingEmergencyAlerts = incomingEmergencyAlerts,
                                activeIncidentAcknowledgments = activeIncidentAcknowledgments,
                                onSetSosCountdownSeconds = viewModel::setSosCountdownSeconds,
                                onAcknowledgeEmergency = { incId, status ->
                                    viewModel.acknowledgeIncomingEmergency(incId, status)
                                },
                                onOpenEmergencyContacts = { pushOverlay(SubOverlayScreen.GUARDIANS) }
                            )

                            SafeHerTab.SAFE_PLACES -> SafePlacesScreen(
                                hardware = hardware,
                                places = nearbyPlaces,
                                isLoading = placesLoading,
                                errorMessage = placesError,
                                onRefreshPlaces = { viewModel.loadNearbyEmergencyPlaces() },
                                onRequestLocationPermission = requestLocationPermission,
                                onNavigateToPlace = { place ->
                                    viewModel.calculateRealRouteTo(place.latitude, place.longitude, place.name)
                                    switchTab(SafeHerTab.SAFE_ROUTES)
                                },
                                onCallNumber = viewModel::dialEmergency
                            )

                            SafeHerTab.PROFILE -> ProfileScreen(
                                isHindi = isHindi,
                                languageCode = prefs.language,
                                profile = profile,
                                prefs = prefs,
                                guardiansCount = guardians.size,
                                evidenceCount = localEvidence.size,
                                onUpdateProfile = viewModel::updateProfileFields,
                                onUpdatePhotoUri = viewModel::updateProfilePhoto,
                                onOpenGuardians = { pushOverlay(SubOverlayScreen.GUARDIANS) },
                                onOpenSosTab = { switchTab(SafeHerTab.SOS) },
                                onOpenVault = openVaultAction,
                                onOpenGuides = { pushOverlay(SubOverlayScreen.GUIDES) },
                                onOpenPinSetup = {
                                    pinErrorText = null
                                    pinModalMode = PinVerificationMode.SETUP_NEW_PIN
                                },
                                onToggleBiometric = viewModel::setBiometricEnabled,
                                onToggleLanguage = {
                                    viewModel.setLanguage(if (isHindi) "en" else "hi")
                                },
                                onSelectLanguage = viewModel::setLanguage,
                                onToggleNotifications = viewModel::setNotificationsEnabled,
                                onToggleDarkMode = viewModel::setDarkModeEnabled,
                                onToggleHighContrast = viewModel::setHighContrastEnabled,
                                onSaveHomeWork = viewModel::saveHomeWorkLocations,
                                onUpdateSmartNotifications = viewModel::updateSmartNotificationPrefs,
                                onSignOut = {
                                    performSafeSignOut(
                                        scope = scope,
                                        context = context,
                                        beforeSignOut = {
                                            com.example.workers.OfflineSyncScheduler.cancelAll(context)
                                            viewModel.clearFcmTokenBeforeSignOut()
                                            localPrefsStore.setLocalSessionPhone("")
                                        }
                                    )
                                },
                                onDeleteAccount = {
                                    performSafeSignOut(
                                        scope = scope,
                                        context = context,
                                        beforeSignOut = { viewModel.clearAllLocalAndCloudAccountData() }
                                    )
                                },
                                onUploadRejected = viewModel::showMessage,
                                onReplayOnboarding = { pushOverlay(SubOverlayScreen.ONBOARDING_TOUR) },
                                onDialEmergency = viewModel::dialEmergency,
                                onOpenDualPinSetup = {
                                    dualPinSetupError = null
                                    showDualPinSetupDialog = true
                                },
                                onOpenFourDigitPinVerify = {
                                    fourDigitPinError = null
                                    showFourDigitPinDialog = true
                                },
                                onToggleBleRelayOptIn = viewModel::setBleRelayOptIn,
                                onOpenOfflineEmergency = { pushOverlay(SubOverlayScreen.OFFLINE_EMERGENCY) },
                                downloadedMapsCount = offlineMapRegions.size,
                                onOpenOfflineMaps = { pushOverlay(SubOverlayScreen.OFFLINE_MAPS) },
                                onClearCachedData = viewModel::clearCachedAppData,
                                isEmailVerified = isEmailVerified,
                                onResendVerificationEmail = {
                                    val user = safeFirebaseAuthOrNull(context)?.currentUser
                                    if (user != null) {
                                        scope.launch {
                                            when (val res = resendEmailVerificationSafe(user)) {
                                                is EmailVerificationResendResult.Sent -> viewModel.showMessage(res.message)
                                                is EmailVerificationResendResult.Failed -> viewModel.showMessage(res.message)
                                            }
                                        }
                                    }
                                },
                                onOpenEmailVerification = { pushOverlay(SubOverlayScreen.EMAIL_VERIFICATION) },
                                onOpenAiAssistant = { pushOverlay(SubOverlayScreen.AI_ASSISTANT) },
                                onOpenNotificationsDashboard = { pushAlertsOverlay(0) },
                                onOpenPrivacyPolicy = { pushOverlay(SubOverlayScreen.PRIVACY_POLICY) },
                                onOpenTermsAndConditions = { pushOverlay(SubOverlayScreen.TERMS_AND_CONDITIONS) },
                                onOpenFeedback = { pushOverlay(SubOverlayScreen.FEEDBACK_AND_SUPPORT) },
                                isOnline = hardware.online,
                                isSimulatedOffline = hardware.simulatedOffline,
                                pendingOfflineSosCount = pendingOfflineSosCount,
                                pendingOfflineSyncCount = pendingOfflineSyncCount,
                                offlineSyncDiagnosticState = offlineSyncDiagnosticState,
                                onToggleSimulatedOffline = viewModel::toggleSimulatedOffline,
                                onRunOfflineQueueSyncDiagnostic = viewModel::runOfflineQueueSyncDiagnostic,
                                onSyncOfflineQueueNow = viewModel::syncPendingOfflineData,
                                onResetOfflineSyncDiagnostic = viewModel::resetOfflineSyncDiagnostic,
                                cloudConnectionCheck = cloudConnectionCheck,
                                onVerifyCloudConnection = { viewModel.verifyCloudConnectionNow(true) }
                            )
                        }
                    }
                    }
                }
            }
        }
    }
}

package com.example.ui.screens

import android.app.Activity
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Balance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsSubway
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TurnRight
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.HardwareStatus
import com.example.core.VoiceAndTtsAssistant
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.SafeJourneyRecord
import com.example.data.cloud.TrustedGuardian
import com.example.data.local.IndiaSafetyDirectory
import com.example.data.local.LocationBreadcrumbEntity
import com.example.data.local.SecurityPreferences
import com.example.data.local.VectorRouteOption
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerCalloutBanner
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerIconSquareButton
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.SafeHerTextField
import com.example.ui.components.StatusPill
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.SafeHerPrimaryGradient
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AmberWarnSoft
import com.example.ui.theme.CardBorderLavender
import com.example.ui.theme.CardWhite
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.LavenderSurfaceTint
import com.example.ui.theme.MapBaseBg
import com.example.ui.theme.MapBlockNeutral
import com.example.ui.theme.MapParkSage
import com.example.ui.theme.MapWaterMist
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.RoyalVioletDark
import com.example.ui.theme.RoyalVioletLight
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldSoft
import com.example.ui.theme.SlateLavender
import com.example.ui.theme.SosCrimson
import com.example.ui.theme.SosCrimsonSoft
import com.example.ui.theme.VioletGlow
import com.example.viewmodel.ActiveJourneyUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SafeMapNavigatorScreen(
    isHindi: Boolean,
    languageCode: String = if (isHindi) "hi" else "en",
    prefs: SecurityPreferences = SecurityPreferences(),
    journeys: List<SafeJourneyRecord> = emptyList(),
    hardware: HardwareStatus,
    activeJourney: ActiveJourneyUiState,
    guardians: List<TrustedGuardian>,
    communityReports: List<CommunityReport>,
    breadcrumbs: List<LocationBreadcrumbEntity>,
    unreadAlertsCount: Int,
    onSelectRoute: (String, VectorRouteOption) -> Unit,
    onStartJourney: (String, VectorRouteOption, Int, Boolean, Boolean) -> Unit,
    onConfirmCheckIn: () -> Unit,
    onTogglePauseJourney: () -> Unit = {},
    onAdvanceTurnStep: () -> Unit = {},
    onRecalculateSafestRoute: () -> Unit = {},
    onTriggerLongStop: () -> Unit = {},
    onSimulateDeviation: (Boolean) -> Unit,
    onEmergencyReroute: () -> Unit,
    onCompleteJourney: () -> Unit,
    onCancelJourney: () -> Unit = {},
    onSubmitJourneyFeedback: (Int, String) -> Unit = { _, _ -> },
    onToggleFavoriteRoute: (String) -> Unit = {},
    onDownloadOfflineMap: () -> Unit = {},
    onSpeakGuidance: (String) -> Unit = {},
    onVoiceDestinationSpoken: (String) -> Unit = {},
    onDialPlace: (String) -> Unit,
    onQuickDropReport: (Float, Float) -> Unit,
    onRefreshLocation: () -> Unit,
    onShareLiveLocation: () -> Unit = {},
    onOpenGuardians: () -> Unit,
    onOpenSos: () -> Unit,
    onOpenAlerts: () -> Unit
) {
    var destinationQuery by remember { mutableStateOf(activeJourney.destinationLabel) }
    LaunchedEffect(activeJourney.destinationLabel) {
        if (activeJourney.destinationLabel.isNotBlank()) {
            destinationQuery = activeJourney.destinationLabel
        }
    }
    val routeOptions = remember(destinationQuery) {
        IndiaSafetyDirectory.buildRoutesForDestination(destinationQuery.ifBlank { "Infocity Metro Station" })
    }
    var selectedRouteId by remember { mutableStateOf(activeJourney.selectedRoute.id) }
    val selectedRoute = routeOptions.firstOrNull { it.id == selectedRouteId } ?: routeOptions.first()

    var showLitOverlay by remember { mutableStateOf(true) }
    var showHotspots by remember { mutableStateOf(true) }
    var checkInIntervalMin by remember { mutableIntStateOf(5) }
    var shareWithGuardians by remember { mutableStateOf(prefs.shareLiveLocationDefault) }
    var autoSosEscalation by remember { mutableStateOf(true) }
    var droppedPin by remember { mutableStateOf<Pair<Float, Float>?>(null) }
    var selectedSafeZoneFilter by remember { mutableStateOf("ALL") }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var showCancelJourneyDialog by remember { mutableStateOf(false) }
    var showLocationHistoryDialog by remember { mutableStateOf(false) }
    val trailTimeFmt = remember { SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault()) }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                destinationQuery = spoken
                onVoiceDestinationSpoken(spoken)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SafeHerSoftBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        if (activeJourney.active) {
            // =========================================================================
            // MODE A: JOURNEY IN PROGRESS (Faithful to Uploaded Reference Image 8)
            // =========================================================================
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isHindi) "यात्रा जारी है" else "Journey In Progress",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Real-time route & guardian monitoring",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SosCrimsonSoft,
                        border = BorderStroke(1.dp, SosCrimson.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(SosCrimson)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = SosCrimson,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }

            // Signature Violet Active Telemetry Banner (Image 8 Top Card)
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(SafeHerPrimaryGradient))
                            .padding(16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.LocationOn, null, tint = RoyalViolet, modifier = Modifier.size(22.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Destination", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                                Text(
                                    text = activeJourney.destinationLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            StatusPill(
                                text = "Check-in ${activeJourney.checkInCountdownSec}s",
                                containerColor = if (activeJourney.checkInDue) SosCrimson else Color.White.copy(alpha = 0.22f),
                                contentColor = Color.White
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TelemetryMetric("ETA", "${activeJourney.etaRemainingMin} min", "On time")
                            TelemetryMetric("Distance", "${activeJourney.selectedRoute.distanceKm} km", "remaining")
                            TelemetryMetric("Route", "${activeJourney.selectedRoute.safetyScore}/100", "Very Safe")
                        }
                    }
                }
            }

            if (activeJourney.routeDeviated || activeJourney.delayedWarning) {
                item {
                    SafeHerCalloutBanner(
                        icon = Icons.Filled.Warning,
                        title = if (activeJourney.routeDeviated) "Route Deviation Detected" else "Delayed Arrival Notice",
                        text = if (activeJourney.routeDeviated) {
                            "You appear off the selected lit route. Tap Reroute Police or confirm I'm Safe immediately."
                        } else {
                            "Arrival is running behind schedule — guardians have been notified."
                        },
                        containerColor = AmberWarnSoft,
                        borderColor = AmberWarn.copy(alpha = 0.4f),
                        iconTint = AmberWarn,
                        modifier = Modifier.widthIn(max = 680.dp)
                    )
                }
            }

            // Full-featured Light Neutral Live Vector Map matching Image 8
            item {
                SafeHerCard(
                    modifier = Modifier.widthIn(max = 680.dp),
                    cornerRadius = 22.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(310.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    val nx = (offset.x / size.width).coerceIn(0.05f, 0.95f)
                                    val ny = (offset.y / size.height).coerceIn(0.05f, 0.95f)
                                    droppedPin = nx to ny
                                }
                            }
                            .testTag("offline_vector_safety_map")
                    ) {
                        OfflineSafetyVectorCanvas(
                            routeOptions = routeOptions,
                            activeRoute = activeJourney.selectedRoute,
                            communityReports = communityReports,
                            showLitOverlay = showLitOverlay,
                            showHotspots = showHotspots,
                            progressFraction = activeJourney.progressFraction,
                            routeDeviated = activeJourney.routeDeviated,
                            droppedPin = droppedPin
                        )

                        // Floating Left Live Tracking Mini-Card (Image 8 signature overlay)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                                .width(172.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(SafeEmerald)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Live Tracking", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Current Location", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = hardware.locationLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(8.dp))
                                val pct = (activeJourney.progressFraction * 100).toInt().coerceIn(5, 100)
                                Text("Journey Progress  $pct%", style = MaterialTheme.typography.labelSmall, color = RoyalViolet)
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { activeJourney.progressFraction.coerceIn(0.05f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = if (activeJourney.routeDeviated) SosCrimson else RoyalViolet,
                                    trackColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            }
                        }

                        // Right Floating Circular Map Controls (Image 8)
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FloatingMapControlPill(Icons.Filled.MyLocation, "Center", false, onRefreshLocation)
                            FloatingMapControlPill(Icons.Filled.LightMode, "Lit", showLitOverlay) { showLitOverlay = !showLitOverlay }
                            FloatingMapControlPill(Icons.Filled.Layers, "Risk", showHotspots) { showHotspots = !showHotspots }
                        }
                    }
                }
            }

            // 2-Column Watching Your Journey + Route Safety Score Cards (Image 8)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SafeHerCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Groups, null, tint = RoyalViolet, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Watching You", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val shown = guardians.take(3)
                                if (shown.isEmpty()) {
                                    Text("No guardians yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    shown.forEach { g ->
                                        GuardianInitialDot(g.name)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.CheckCircle, null, tint = SafeEmerald, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Tracking Active", style = MaterialTheme.typography.labelSmall, color = SafeEmerald)
                            }
                            Spacer(Modifier.height(8.dp))
                            Surface(
                                onClick = onOpenGuardians,
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("View Guardians", style = MaterialTheme.typography.labelSmall, color = RoyalViolet)
                                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = RoyalViolet, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }

                    SafeHerCard(modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.VerifiedUser, null, tint = RoyalViolet, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Route Safety", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(
                                        text = if (activeJourney.routeDeviated) "Deviated" else "Safe Route",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (activeJourney.routeDeviated) SosCrimson else SafeEmerald
                                    )
                                }
                                ScoreRingBadge(
                                    score = activeJourney.selectedRoute.safetyScore,
                                    ringColor = if (activeJourney.routeDeviated) SosCrimson else SafeEmerald
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "${communityReports.size} community alert(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 4-Action Quick Control Row matching Image 8
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    JourneyActionTile(
                        icon = Icons.Filled.Shield,
                        label = "Emergency\nSOS",
                        iconTint = Color.White,
                        iconBg = SosCrimson,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenSos
                    )
                    JourneyActionTile(
                        icon = Icons.Filled.CheckCircle,
                        label = if (activeJourney.checkInDue) "Check-In\nNOW" else "I'm Safe\nCheck-In",
                        iconTint = SafeEmerald,
                        iconBg = SafeEmeraldSoft,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("map_confirm_checkin_button"),
                        onClick = onConfirmCheckIn
                    )
                    JourneyActionTile(
                        icon = Icons.Filled.Navigation,
                        label = "Reroute\nPolice",
                        iconTint = RoyalViolet,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                        onClick = onEmergencyReroute
                    )
                    JourneyActionTile(
                        icon = Icons.Filled.Stop,
                        label = "Arrived\nSafely",
                        iconTint = SafeEmerald,
                        iconBg = SafeEmeraldSoft,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("map_arrived_safely_button"),
                        onClick = {
                            onCompleteJourney()
                            showFeedbackDialog = true
                        }
                    )
                }
            }

            item {
                SafeHerOutlinedButton(
                    text = "Cancel Active Journey",
                    onClick = { showCancelJourneyDialog = true },
                    borderColor = SosCrimson.copy(alpha = 0.45f),
                    contentColor = SosCrimson,
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("map_cancel_journey_button")
                )
            }

            // Turn-by-Turn Voice-Guided Navigation & Pause / Recalculate Card
            item {
                val steps = activeJourney.selectedRoute.turnByTurnSteps
                val currentStepText = steps.getOrNull(activeJourney.currentStepIndex)
                    ?: "Continue along ${activeJourney.selectedRoute.titleEn} toward ${activeJourney.destinationLabel}."
                SafeHerCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LavenderIconBadge(icon = Icons.Filled.TurnRight, sizeDp = 38, cornerRadiusDp = 11)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Turn-by-Turn Guidance (${activeJourney.currentStepIndex + 1}/${steps.size.coerceAtLeast(1)})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (activeJourney.paused) "Journey Paused" else "Voice guidance ready",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (activeJourney.paused) AmberWarn else SafeEmerald
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onSpeakGuidance(currentStepText) },
                                modifier = Modifier.testTag("map_tts_speak_step_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak turn instruction", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Text(currentStepText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SafeHerOutlinedButton(
                                text = if (activeJourney.paused) "Resume" else "Pause",
                                icon = if (activeJourney.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                onClick = onTogglePauseJourney,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("map_pause_resume_button")
                            )
                            SafeHerOutlinedButton(
                                text = "Next Step",
                                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                onClick = onAdvanceTurnStep,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("map_next_turn_button")
                            )
                            SafeHerOutlinedButton(
                                text = "Recalc",
                                icon = Icons.Filled.Refresh,
                                onClick = onRecalculateSafestRoute,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("map_recalculate_button")
                            )
                        }
                    }
                }
            }

            // Route Monitoring Active Callout + Deviation & Long-Stop Controls
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SafeHerCalloutBanner(
                        icon = Icons.Filled.VerifiedUser,
                        title = if (activeJourney.longStopDetected) "Long-Stop Alert Active" else "Route Monitoring Active",
                        text = if (activeJourney.longStopDetected) {
                            "Unusual stationary pause detected. Confirm 'I'm Safe' or tap Emergency SOS if you need help."
                        } else {
                            "If you leave the selected route, stop unexpectedly, or miss a check-in, SafeHer checks on you and notifies guardians."
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SafeHerOutlinedButton(
                            text = "Test Deviation",
                            icon = Icons.Filled.Warning,
                            borderColor = MaterialTheme.colorScheme.outline,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconTint = AmberWarn,
                            onClick = { onSimulateDeviation(true) },
                            modifier = Modifier.weight(1f)
                        )
                        SafeHerOutlinedButton(
                            text = "Test Long-Stop",
                            icon = Icons.Filled.Pause,
                            borderColor = MaterialTheme.colorScheme.outline,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            iconTint = RoyalViolet,
                            onClick = onTriggerLongStop,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else {
            // =========================================================================
            // MODE B: START SAFE JOURNEY (Faithful to Uploaded Reference Image 7)
            // =========================================================================
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (isHindi) "सुरक्षित यात्रा शुरू करें" else "Start Safe Journey",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "Travel confidently with real-time protection.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    SafeHerIconSquareButton(
                        icon = Icons.Outlined.Notifications,
                        contentDescription = "Alerts",
                        badgeCount = unreadAlertsCount,
                        onClick = onOpenAlerts
                    )
                }
            }

            // 1. Search + From/To Connector Card matching Image 7
            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SafeHerTextField(
                            value = destinationQuery,
                            onValueChange = { destinationQuery = it },
                            placeholder = "Where are you going?",
                            leadingIcon = Icons.Filled.Search,
                            trailingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val isFav = prefs.favoriteRoutes.contains(destinationQuery.trim())
                                    if (destinationQuery.isNotBlank()) {
                                        IconButton(
                                            onClick = { onToggleFavoriteRoute(destinationQuery) },
                                            modifier = Modifier.testTag("map_favorite_route_button")
                                        ) {
                                            Icon(
                                                imageVector = if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                                contentDescription = "Save Favorite Route",
                                                tint = if (isFav) SosCrimson else RoyalViolet,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            try {
                                                voiceSearchLauncher.launch(
                                                    VoiceAndTtsAssistant.buildSpeechRecognitionIntent(
                                                        languageCode = languageCode,
                                                        prompt = "Say your destination"
                                                    )
                                                )
                                            } catch (_: Exception) {
                                            }
                                        },
                                        modifier = Modifier.testTag("map_voice_search_button")
                                    ) {
                                        Icon(Icons.Filled.Mic, contentDescription = "Voice destination search", tint = RoyalViolet, modifier = Modifier.size(20.dp))
                                    }
                                }
                            },
                            modifier = Modifier.testTag("map_destination_input")
                        )

                        Spacer(Modifier.height(10.dp))

                        val quickDestinations = remember(prefs.homeLocation, prefs.workLocation, prefs.favoriteRoutes) {
                            (listOf(prefs.homeLocation, prefs.workLocation) + prefs.favoriteRoutes.toList() + IndiaSafetyDirectory.sampleDestinations)
                                .distinct()
                                .take(7)
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(quickDestinations) { dest ->
                                val isSelected = dest.equals(destinationQuery, ignoreCase = true)
                                Surface(
                                    onClick = {
                                        destinationQuery = dest
                                        val first = IndiaSafetyDirectory.buildRoutesForDestination(dest).first()
                                        selectedRouteId = first.id
                                        onSelectRoute(dest, first)
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = if (isSelected) RoyalViolet else MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (dest == prefs.homeLocation) {
                                            Icon(Icons.Filled.Home, null, tint = if (isSelected) Color.White else RoyalViolet, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                        } else if (dest == prefs.workLocation) {
                                            Icon(Icons.Filled.Work, null, tint = if (isSelected) Color.White else RoyalViolet, modifier = Modifier.size(13.dp))
                                            Spacer(Modifier.width(4.dp))
                                        }
                                        Text(
                                            text = dest,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Current Location row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LavenderIconBadge(Icons.Filled.MyLocation, sizeDp = 36, cornerRadiusDp = 10)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Current Location", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = hardware.locationLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = onShareLiveLocation,
                                    modifier = Modifier.testTag("map_share_live_location_btn")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share live location", tint = SafeEmerald, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share", color = SafeEmerald, style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(onClick = onRefreshLocation) {
                                    Text("Refresh", color = RoyalViolet, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )

                        // Destination row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LavenderIconBadge(Icons.Filled.LocationOn, sizeDp = 36, cornerRadiusDp = 10)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Destination", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = destinationQuery.ifBlank { "Infocity Metro Station" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${selectedRoute.distanceKm} km • ${selectedRoute.etaMinutes} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 2. Choose Your Route Card matching Image 7 exactly
            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isHindi) "अपना मार्ग चुनें" else "Choose Your Route",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        routeOptions.forEach { option ->
                            val isSelected = option.id == selectedRoute.id
                            val isRecommended = option.routeType == "SAFEST_LIT"
                            val icon = when (option.routeType) {
                                "SAFEST_LIT" -> Icons.Filled.VerifiedUser
                                "BALANCED" -> Icons.Filled.Balance
                                "FASTEST" -> Icons.Filled.Bolt
                                else -> Icons.Filled.Warning
                            }
                            Surface(
                                onClick = {
                                    selectedRouteId = option.id
                                    onSelectRoute(destinationQuery.ifBlank { "Infocity Metro Station" }, option)
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) RoyalViolet else MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("route_option_${option.routeType}")
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    if (isRecommended || option.nightRecommended) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
                                        ) {
                                            if (option.nightRecommended) {
                                                StatusPill("Night Safe", MaterialTheme.colorScheme.primaryContainer, RoyalViolet, icon = Icons.Filled.NightsStay)
                                            }
                                            if (isRecommended) {
                                                StatusPill("AI Safest", RoyalViolet, Color.White)
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        LavenderIconBadge(
                                            icon = icon,
                                            tint = if (isSelected) Color.White else RoyalViolet,
                                            containerColor = if (isSelected) RoyalViolet else MaterialTheme.colorScheme.primaryContainer,
                                            sizeDp = 40
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = when (languageCode) {
                                                    "hi" -> option.titleHi
                                                    "gu" -> option.titleGu
                                                    else -> option.titleEn
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "${option.etaMinutes} min • ${option.distanceKm} km • AI ${option.aiConfidenceScore}%",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = option.lightingLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isRecommended) SafeEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Safety", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(
                                                text = "${option.safetyScore}/100",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (option.safetyScore >= 85) SafeEmerald else if (option.safetyScore >= 70) RoyalViolet else AmberWarn,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = {
                                                selectedRouteId = option.id
                                                onSelectRoute(destinationQuery.ifBlank { "Infocity Metro Station" }, option)
                                            },
                                            colors = RadioButtonDefaults.colors(selectedColor = RoyalViolet)
                                        )
                                    }

                                    // Explainable AI Risk Factor Breakdown for Selected Route
                                    if (isSelected) {
                                        Spacer(Modifier.height(10.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            StatusPill("Light ${option.streetLightingScore}%", MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface)
                                            StatusPill("Crowd ${option.crowdScore}%", MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface)
                                            StatusPill("Traffic ${option.trafficScore}%", MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Weather: ${option.weatherRiskLabel} • Road: ${option.roadConditionLabel} • ${option.nearbyPoliceCount} Police • ${option.nearbyHospitalCount} Hospital(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = option.riskExplanation,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Interactive Offline Vector Map Preview + Journey Protection Checklist (Image 7)
            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Route Preview", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MapChipToggle("Lit Corridors", showLitOverlay) { showLitOverlay = !showLitOverlay }
                                MapChipToggle("Hotspots", showHotspots) { showHotspots = !showHotspots }
                            }
                        }
                        Spacer(Modifier.height(10.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        val nx = (offset.x / size.width).coerceIn(0.05f, 0.95f)
                                        val ny = (offset.y / size.height).coerceIn(0.05f, 0.95f)
                                        droppedPin = nx to ny
                                    }
                                }
                                .testTag("offline_vector_safety_map")
                        ) {
                            OfflineSafetyVectorCanvas(
                                routeOptions = routeOptions,
                                activeRoute = selectedRoute,
                                communityReports = communityReports,
                                showLitOverlay = showLitOverlay,
                                showHotspots = showHotspots,
                                progressFraction = 0f,
                                routeDeviated = false,
                                droppedPin = droppedPin
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = RoyalViolet,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "Safe Route",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.93f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "Tap map anywhere to report a spot",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        droppedPin?.let { (px, py) ->
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, RoyalViolet.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Pinned (${String.format(Locale.US, "%.2f", px)}, ${String.format(Locale.US, "%.2f", py)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row {
                                        TextButton(onClick = { droppedPin = null }) { Text("Clear", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                        Button(
                                            onClick = {
                                                onQuickDropReport(px, py)
                                                droppedPin = null
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                                        ) {
                                            Icon(Icons.Filled.AddLocationAlt, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Report")
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.height(12.dp))

                        Text("Journey Protection", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = shareWithGuardians,
                                onCheckedChange = { shareWithGuardians = it },
                                colors = CheckboxDefaults.colors(checkedColor = RoyalViolet)
                            )
                            Text("Live Tracking & Guardian Monitoring", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = autoSosEscalation,
                                onCheckedChange = { autoSosEscalation = it },
                                colors = CheckboxDefaults.colors(checkedColor = RoyalViolet)
                            )
                            Text("Route Deviation & Auto-SOS Escalation", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            // 4. Journey Shared With Card (Image 7)
            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Journey Shared With", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(8.dp))
                            if (guardians.isEmpty()) {
                                Text("Add guardians to share live ETA", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    guardians.take(3).forEach { g ->
                                        GuardianInitialDot(g.name)
                                    }
                                    if (guardians.size > 3) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text("+${guardians.size - 3}", style = MaterialTheme.typography.labelSmall, color = RoyalViolet)
                                        }
                                    }
                                }
                            }
                        }
                        SafeHerOutlinedButton(
                            text = "Manage",
                            icon = Icons.Filled.Groups,
                            borderColor = RoyalViolet.copy(alpha = 0.45f),
                            contentColor = RoyalViolet,
                            onClick = onOpenGuardians,
                            modifier = Modifier.height(42.dp)
                        )
                    }
                }
            }

            // 5. Primary Start Protected Journey CTA matching Image 7
            item {
                VioletGradientButton(
                    text = "Start Protected Journey (${selectedRoute.etaMinutes} min)",
                    icon = Icons.Filled.VerifiedUser,
                    trailingArrow = true,
                    onClick = {
                        onStartJourney(
                            destinationQuery.ifBlank { "Infocity Metro Station" },
                            selectedRoute,
                            checkInIntervalMin,
                            shareWithGuardians,
                            autoSosEscalation
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .testTag("map_start_journey_button")
                )
            }
        }

        // Safe Zone Finder (All 8 Categories + Offline Map Area Cache + Directions)
        item {
            val safeZoneCategories = listOf(
                "ALL" to "All (8)",
                "POLICE" to "Police",
                "HOSPITAL" to "Hospital",
                "PHARMACY" to "Pharmacy",
                "FIRE_STATION" to "Fire",
                "METRO" to "Metro",
                "BUS_STATION" to "Bus",
                "WOMEN_HELP" to "Women Help",
                "SHELTER" to "Shelter"
            )
            val filteredPlaces = remember(selectedSafeZoneFilter) {
                if (selectedSafeZoneFilter == "ALL") IndiaSafetyDirectory.nearbySafePlaces
                else IndiaSafetyDirectory.nearbySafePlaces.filter { it.type == selectedSafeZoneFilter }
            }

            SafeHerCard(modifier = Modifier.widthIn(max = 680.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "सुरक्षित स्थान खोजें (ऑफ़लाइन)" else "Safe Zone Finder (8 Categories)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            onClick = onDownloadOfflineMap,
                            shape = RoundedCornerShape(50),
                            color = if (prefs.offlineMapCached) SafeEmeraldSoft else MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudDownload,
                                    contentDescription = "Offline Map Cache",
                                    tint = if (prefs.offlineMapCached) SafeEmerald else RoyalViolet,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (prefs.offlineMapCached) "Offline Map Ready" else "Cache Map",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (prefs.offlineMapCached) SafeEmerald else RoyalViolet
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(safeZoneCategories) { (code, label) ->
                            val selected = selectedSafeZoneFilter == code
                            Surface(
                                onClick = { selectedSafeZoneFilter = code },
                                shape = RoundedCornerShape(50),
                                color = if (selected) RoyalViolet else MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    filteredPlaces.forEachIndexed { idx, place ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val (pIcon, pTint, pBg) = when (place.type) {
                                "POLICE" -> Triple(Icons.Filled.LocalPolice, RoyalViolet, MaterialTheme.colorScheme.primaryContainer)
                                "HOSPITAL" -> Triple(Icons.Filled.LocalHospital, SosCrimson, SosCrimsonSoft)
                                "PHARMACY" -> Triple(Icons.Filled.LocalPharmacy, SafeEmerald, SafeEmeraldSoft)
                                "FIRE_STATION" -> Triple(Icons.Filled.LocalFireDepartment, AmberWarn, AmberWarnSoft)
                                "METRO" -> Triple(Icons.Filled.DirectionsSubway, RoyalViolet, MaterialTheme.colorScheme.primaryContainer)
                                "BUS_STATION" -> Triple(Icons.Filled.DirectionsBus, RoyalViolet, MaterialTheme.colorScheme.primaryContainer)
                                "WOMEN_HELP" -> Triple(Icons.Filled.VerifiedUser, RoyalViolet, MaterialTheme.colorScheme.surfaceVariant)
                                else -> Triple(Icons.Filled.Shield, SafeEmerald, SafeEmeraldSoft)
                            }
                            LavenderIconBadge(icon = pIcon, tint = pTint, containerColor = pBg, sizeDp = 40)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(place.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                Text("${place.distanceLabel} • ${place.address}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(
                                onClick = {
                                    destinationQuery = place.name
                                    val safest = IndiaSafetyDirectory.buildRoutesForDestination(place.name).first()
                                    selectedRouteId = safest.id
                                    onSelectRoute(place.name, safest)
                                    onSpeakGuidance("Directions ready to ${place.name}, ${place.distanceLabel}.")
                                }
                            ) {
                                Icon(Icons.Filled.Navigation, contentDescription = "Directions to ${place.name}", tint = SafeEmerald)
                            }
                            IconButton(onClick = { onDialPlace(place.phone) }) {
                                Icon(Icons.Filled.Call, contentDescription = "Call ${place.name}", tint = RoyalViolet)
                            }
                        }
                        if (idx < filteredPlaces.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Surface(
                        onClick = { showLocationHistoryDialog = true },
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("map_location_history_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Filled.History, contentDescription = null, tint = RoyalViolet, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (breadcrumbs.isNotEmpty()) {
                                        "Location History: ${breadcrumbs.size} GPS breadcrumb(s) cached"
                                    } else {
                                        "View Location History & GPS Trail"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text("View", style = MaterialTheme.typography.labelMedium, color = RoyalViolet, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Journey History & Safety Score Analytics Card
        if (journeys.isNotEmpty()) {
            item {
                val avgScore = journeys.map { it.safetyScore }.average().toInt()
                SafeHerCard(modifier = Modifier.widthIn(max = 680.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LavenderIconBadge(icon = Icons.Filled.History, sizeDp = 34, cornerRadiusDp = 10)
                                Spacer(Modifier.width(10.dp))
                                Text("Journey & Safety History", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                            StatusPill("Avg $avgScore/100", SafeEmeraldSoft, SafeEmerald)
                        }
                        journeys.take(5).forEachIndexed { idx, j ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${j.originLabel} -> ${j.destinationLabel}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${j.routeType.replace('_', ' ')} • ${j.etaMinutes} min • ${j.status}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    text = "${j.safetyScore}/100",
                                    containerColor = if (j.safetyScore >= 80) SafeEmeraldSoft else AmberWarnSoft,
                                    contentColor = if (j.safetyScore >= 80) SafeEmerald else AmberWarn
                                )
                            }
                            if (idx < journeys.take(5).lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showFeedbackDialog) {
        var rating by remember { mutableIntStateOf(5) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showFeedbackDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("How Safe Was Your Journey?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Your rating helps improve SafeHer AI route safety scores for other women.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { star ->
                            IconButton(onClick = { rating = star }, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = "$star stars",
                                    tint = if (star <= rating) AmberWarn else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                    SafeHerTextField(
                        value = note,
                        onValueChange = { note = it },
                        placeholder = "Optional note on lighting, crowd, or road safety..."
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitJourneyFeedback(rating, note)
                        showFeedbackDialog = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                ) { Text("Submit Rating") }
            },
            dismissButton = {
                TextButton(onClick = { showFeedbackDialog = false }) { Text("Skip", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }

    if (showCancelJourneyDialog) {
        AlertDialog(
            onDismissRequest = { showCancelJourneyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Cancel Active Journey?", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Text(
                    text = "This will stop live route tracking and check-in timers to ${activeJourney.destinationLabel}. If you need help, use SOS instead.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelJourneyDialog = false
                        onCancelJourney()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SosCrimson)
                ) { Text("Cancel Journey") }
            },
            dismissButton = {
                TextButton(onClick = { showCancelJourneyDialog = false }) {
                    Text("Keep Tracking", color = RoyalViolet)
                }
            }
        )
    }

    if (showLocationHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showLocationHistoryDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Location History & GPS Trail", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Encrypted on-device GPS breadcrumbs are cached in Room for offline last-known SOS fallback.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (breadcrumbs.isEmpty()) {
                        Text(
                            text = "No GPS breadcrumbs recorded yet. Tap Refresh Location or start a Safe Journey to record your trail.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        breadcrumbs.take(8).forEachIndexed { idx, crumb ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = crumb.locationLabel.ifBlank { "Recorded GPS Fix" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.5f", crumb.latitude)}, ${String.format(Locale.US, "%.5f", crumb.longitude)} • ±${crumb.accuracyMeters.toInt()}m (${crumb.source})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalViolet
                                )
                                Text(
                                    text = trailTimeFmt.format(Date(crumb.timestampMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (idx < breadcrumbs.take(8).lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLocationHistoryDialog = false
                        onShareLiveLocation()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                ) { Text("Share Live GPS") }
            },
            dismissButton = {
                TextButton(onClick = { showLocationHistoryDialog = false }) { Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }
}

@Composable
private fun OfflineSafetyVectorCanvas(
    routeOptions: List<VectorRouteOption>,
    activeRoute: VectorRouteOption,
    communityReports: List<CommunityReport>,
    showLitOverlay: Boolean,
    showHotspots: Boolean,
    progressFraction: Float,
    routeDeviated: Boolean,
    droppedPin: Pair<Float, Float>?
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val mapBase = if (isDark) Color(0xFF0F172A) else MapBaseBg
    val mapPark = if (isDark) Color(0xFF132A23) else MapParkSage
    val mapWater = if (isDark) Color(0xFF10243C) else MapWaterMist
    val mapBlock = if (isDark) Color(0xFF1E293B) else MapBlockNeutral
    val mapRoad = if (isDark) Color(0xFF334155) else Color.White
    val altRouteColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    val destDotColor = MaterialTheme.colorScheme.onSurface

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(mapBase)
    ) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            color = mapPark,
            topLeft = Offset(w * 0.05f, h * 0.56f),
            size = Size(w * 0.28f, h * 0.34f),
            cornerRadius = CornerRadius(18f, 18f)
        )
        drawRoundRect(
            color = mapPark,
            topLeft = Offset(w * 0.58f, h * 0.14f),
            size = Size(w * 0.24f, h * 0.26f),
            cornerRadius = CornerRadius(18f, 18f)
        )
        drawRoundRect(
            color = mapWater,
            topLeft = Offset(w * 0.80f, h * 0.04f),
            size = Size(w * 0.17f, h * 0.44f),
            cornerRadius = CornerRadius(24f, 24f)
        )

        for (col in 0..4) {
            for (row in 0..3) {
                if (!((col == 0 && row >= 2) || (col == 3 && row == 0))) {
                    drawRoundRect(
                        color = mapBlock,
                        topLeft = Offset(w * (0.04f + col * 0.195f), h * (0.06f + row * 0.23f)),
                        size = Size(w * 0.145f, h * 0.16f),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
        }

        listOf(0.24f, 0.49f, 0.74f).forEach { y ->
            drawLine(mapRoad, Offset(0f, h * y), Offset(w, h * y), strokeWidth = 11f)
        }
        listOf(0.22f, 0.46f, 0.69f, 0.86f).forEach { x ->
            drawLine(mapRoad, Offset(w * x, 0f), Offset(w * x, h), strokeWidth = 11f)
        }

        if (showLitOverlay) {
            drawCircle(
                color = SafeEmerald.copy(alpha = 0.16f),
                radius = w * 0.19f,
                center = Offset(w * 0.36f, h * 0.42f)
            )
        }

        if (showHotspots) {
            val builtInHotspots = listOf(0.24f to 0.72f, 0.68f to 0.76f)
            builtInHotspots.forEach { (hx, hy) ->
                drawCircle(
                    color = SosCrimson.copy(alpha = 0.16f),
                    radius = 34f,
                    center = Offset(w * hx, h * hy)
                )
                drawCircle(
                    color = SosCrimson,
                    radius = 7f,
                    center = Offset(w * hx, h * hy)
                )
            }
            communityReports.forEach { rep ->
                val rx = rep.mapX.toFloat().coerceIn(0.05f, 0.95f)
                val ry = rep.mapY.toFloat().coerceIn(0.05f, 0.95f)
                val pinColor = if (rep.category == "SAFE_HAVEN") SafeEmerald else AmberWarn
                drawCircle(color = pinColor.copy(alpha = 0.22f), radius = 24f, center = Offset(w * rx, h * ry))
                drawCircle(color = pinColor, radius = 7f, center = Offset(w * rx, h * ry))
            }
        }

        routeOptions.filter { it.id != activeRoute.id }.forEach { alt ->
            val p = Path()
            alt.waypoints.forEachIndexed { idx, (px, py) ->
                if (idx == 0) p.moveTo(w * px, h * py) else p.lineTo(w * px, h * py)
            }
            drawPath(
                path = p,
                color = altRouteColor,
                style = Stroke(
                    width = 5f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
                )
            )
        }

        val routeColor = if (routeDeviated) SosCrimson else RoyalViolet
        val mainPath = Path()
        activeRoute.waypoints.forEachIndexed { idx, (px, py) ->
            if (idx == 0) mainPath.moveTo(w * px, h * py) else mainPath.lineTo(w * px, h * py)
        }
        drawPath(
            path = mainPath,
            color = routeColor.copy(alpha = 0.20f),
            style = Stroke(width = 18f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = mainPath,
            color = routeColor,
            style = Stroke(width = 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        IndiaSafetyDirectory.nearbySafePlaces.forEach { place ->
            val c = Offset(w * place.mapX, h * place.mapY)
            val pinColor = when (place.type) {
                "POLICE" -> SafeEmerald
                "HOSPITAL" -> SosCrimson
                else -> RoyalViolet
            }
            drawCircle(color = Color.White, radius = 13f, center = c)
            drawCircle(color = pinColor, radius = 9f, center = c)
        }

        val startPt = activeRoute.waypoints.first()
        val endPt = activeRoute.waypoints.last()
        val userX = startPt.first + (endPt.first - startPt.first) * progressFraction +
            (if (routeDeviated) 0.08f else 0f)
        val userY = startPt.second + (endPt.second - startPt.second) * progressFraction
        val userPos = Offset(w * userX.coerceIn(0.05f, 0.95f), h * userY.coerceIn(0.05f, 0.95f))

        drawCircle(color = routeColor.copy(alpha = 0.24f), radius = 26f, center = userPos)
        drawCircle(color = Color.White, radius = 13f, center = userPos)
        drawCircle(color = routeColor, radius = 8.5f, center = userPos)

        val destPos = Offset(w * endPt.first, h * endPt.second)
        drawCircle(color = Color.White, radius = 13f, center = destPos)
        drawCircle(color = destDotColor, radius = 9f, center = destPos)

        droppedPin?.let { (dx, dy) ->
            val dp = Offset(w * dx, h * dy)
            drawCircle(color = SosCrimson.copy(alpha = 0.28f), radius = 22f, center = dp)
            drawCircle(color = SosCrimson, radius = 8f, center = dp)
        }
    }
}

@Composable
private fun TelemetryMetric(label: String, value: String, sub: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.78f))
        Text(value, style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
        Text(sub, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
    }
}

@Composable
private fun FloatingMapControlPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (active) colors.primary else colors.surface.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, if (active) colors.primary else colors.outline),
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) Color.White else colors.primary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) Color.White else colors.onSurface,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun GuardianInitialDot(name: String) {
    val colors = MaterialTheme.colorScheme
    Box(modifier = Modifier.size(38.dp)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(colors.primaryContainer)
                .border(1.dp, colors.primary.copy(alpha = 0.30f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "G"
            Text(initial, style = MaterialTheme.typography.titleSmall, color = colors.primary)
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(11.dp)
                .clip(CircleShape)
                .background(SafeEmerald)
                .border(1.5.dp, colors.surface, CircleShape)
        )
    }
}

@Composable
private fun ScoreRingBadge(score: Int, ringColor: Color) {
    val trackColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier.size(52.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 7f)
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * (score / 100f),
                useCenter = false,
                style = Stroke(width = 7f, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "$score",
            style = MaterialTheme.typography.titleSmall,
            color = labelColor,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun JourneyActionTile(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    iconBg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurface,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun MapChipToggle(label: String, active: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) colors.primary else colors.primaryContainer
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) Color.White else colors.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.safeher.shared.tracking.SharedOfflineMapMath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.MeshEngineState
import com.example.core.MeshPeerDevice
import com.example.data.cloud.CommunityAssistanceRequest
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.VolunteerProfile
import com.example.data.local.OfflineSosPacketEntity
import com.example.data.local.SafetyAlertEntity
import com.example.data.local.SecurityPreferences
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerCalloutBanner
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.SafeHerTextField
import com.example.ui.components.StatusPill
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AmberWarnSoft
import com.example.ui.theme.CardBorderLavender
import com.example.ui.theme.CardWhite
import com.example.ui.theme.CommunityBlue
import com.example.ui.theme.CommunityBlueSoft
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.LavenderSurfaceTint
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.RoyalVioletDark
import com.example.ui.theme.RoyalVioletDeep
import com.example.ui.theme.SafeHerPrimaryGradient
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldSoft
import com.example.ui.theme.SlateLavender
import com.example.ui.theme.SosCrimson
import com.example.ui.theme.SosCrimsonSoft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class IncidentCategoryOption(
    val code: String,
    val label: String,
    val riskBadge: String,
    val defaultSeverity: String,
    val icon: ImageVector,
    val iconTint: Color,
    val badgeBg: Color,
    val badgeFg: Color
)

private val incidentCategories = listOf(
    IncidentCategoryOption("HARASSMENT", "Harassment", "High Risk", "HIGH", Icons.Filled.RecordVoiceOver, SosCrimson, SosCrimsonSoft, SosCrimson),
    IncidentCategoryOption("STALKING", "Stalking", "High Risk", "HIGH", Icons.Filled.PersonSearch, AmberWarn, SosCrimsonSoft, SosCrimson),
    IncidentCategoryOption("EVE_TEASING", "Eve Teasing", "High Risk", "HIGH", Icons.Filled.Visibility, RoyalViolet, SosCrimsonSoft, SosCrimson),
    IncidentCategoryOption("UNSAFE_TAXI", "Unsafe Auto", "Medium Risk", "MEDIUM", Icons.Filled.DirectionsCar, CommunityBlue, AmberWarnSoft, AmberWarn),
    IncidentCategoryOption("POOR_LIGHTING", "Poor Lighting", "Medium Risk", "MEDIUM", Icons.Filled.Lightbulb, AmberWarn, AmberWarnSoft, AmberWarn),
    IncidentCategoryOption("SUSPICIOUS_ACTIVITY", "Suspicious", "Medium Risk", "MEDIUM", Icons.Filled.ReportProblem, RoyalViolet, AmberWarnSoft, AmberWarn),
    IncidentCategoryOption("UNSAFE_LOCATION", "Unsafe Area", "High Risk", "HIGH", Icons.Filled.Warning, SosCrimson, SosCrimsonSoft, SosCrimson),
    IncidentCategoryOption("SAFE_HAVEN", "Safe Haven", "Community", "LOW", Icons.Filled.VerifiedUser, SafeEmerald, CommunityBlueSoft, CommunityBlue),
    IncidentCategoryOption("OTHER", "Other", "Community", "LOW", Icons.Filled.MoreHoriz, SlateLavender, CommunityBlueSoft, CommunityBlue)
)

@Composable
fun AlertsCommunityScreen(
    initialSection: Int,
    prefillPinCoords: Pair<Float, Float>?,
    currentLocationLabel: String,
    isHindi: Boolean,
    prefs: SecurityPreferences,
    meshState: MeshEngineState,
    alerts: List<SafetyAlertEntity>,
    volunteers: List<VolunteerProfile>,
    communityReports: List<CommunityReport>,
    onMarkAllRead: () -> Unit,
    onSetFieldTestMode: (Boolean) -> Unit,
    onScanMeshPeers: () -> Unit,
    onStopMeshScan: () -> Unit,
    onRegisterVolunteer: (String, Long, String, Boolean) -> Unit,
    onSubmitReport: (String, String, String, String, Boolean, Double, Double, Boolean) -> Unit,
    onOpenMapForLocation: () -> Unit,
    onRefreshCurrentLocation: () -> Unit,
    onClearPrefillPin: () -> Unit,
    confirmedReportIds: Set<String> = emptySet(),
    onConfirmReport: (CommunityReport) -> Unit = {},
    isOnline: Boolean = true,
    offlinePackets: List<OfflineSosPacketEntity> = emptyList(),
    onFlushOfflineQueue: () -> Unit = {},
    onConnectMeshPeer: (MeshPeerDevice) -> Unit = {},
    onDisconnectMeshPeer: (MeshPeerDevice) -> Unit = {},
    currentUserId: String = "",
    assistanceRequests: List<CommunityAssistanceRequest> = emptyList(),
    onSendAssistanceRequest: (VolunteerProfile, String) -> Unit = { _, _ -> },
    onRespondAssistanceRequest: (String, String) -> Unit = { _, _ -> },
    onDeleteOwnReport: (String) -> Unit = {},
    onResolveOwnReport: (CommunityReport) -> Unit = {},
    onRegisterVolunteerWithLocation: ((String, Long, String, Boolean, Boolean) -> Unit)? = null,
    onSubmitReportWithMedia: ((String, String, String, String, Boolean, Double, Double, Boolean, Uri?, Boolean) -> Unit)? = null,
    currentLat: Double = 0.0,
    currentLng: Double = 0.0,
    hasRealLocation: Boolean = false,
    pendingSyncCount: Int = 0,
    onFlagReport: (reportId: String, reason: String, details: String) -> Unit = { _, _, _ -> },
    onBack: (() -> Unit)? = null,
    onOpenNotificationSettings: (() -> Unit)? = null,
    languageCode: String = if (isHindi) "hi" else "en"
) {
    val isGujarati = languageCode == "gu"
    // 0 = Alerts, 1 = Mesh & Helpers, 2 = Reporting Hub (New Report / My Reports)
    var activeSection by remember(initialSection) { mutableIntStateOf(initialSection) }
    var reportSubTab by remember { mutableIntStateOf(0) } // 0 = New Report, 1 = My Reports
    var selectedMeshPeer by remember { mutableStateOf<MeshPeerDevice?>(null) }
    var selectedVolunteer by remember { mutableStateOf<VolunteerProfile?>(null) }
    var reportToFlag by remember { mutableStateOf<CommunityReport?>(null) }
    var filterCategory by remember { mutableStateOf("ALL") }
    var filterDateWindow by remember { mutableStateOf("ALL") } // ALL, 24H, 7D, 30D
    var filterDistanceKm by remember { mutableIntStateOf(0) } // 0=All, 1, 5, 15
    var visibleReportLimit by remember { mutableIntStateOf(10) }
    val timeFmt = remember { SimpleDateFormat("dd/MM/yyyy, hh:mm a", Locale.getDefault()) }

    // Reporting Hub state
    var selectedCategory by remember { mutableStateOf(incidentCategories.first()) }
    var reportLocation by remember(prefillPinCoords, currentLocationLabel) {
        mutableStateOf(
            prefillPinCoords?.let { (x, y) -> "Map Spot (${String.format(Locale.US, "%.2f", x)}, ${String.format(Locale.US, "%.2f", y)})" }
                ?: currentLocationLabel
        )
    }
    var reportDesc by remember { mutableStateOf("") }
    var reportAnonymous by remember { mutableStateOf(true) }
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }

    val reportPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            selectedVideoUri = null
        }
    }

    val reportVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedVideoUri = uri
            selectedPhotoUri = null
        }
    }

    // Volunteer form state (never hardcoded to a fake city)
    var volArea by remember(currentLocationLabel) {
        val clean = if (currentLocationLabel.contains("unavailable", ignoreCase = true) ||
            currentLocationLabel.contains("permission", ignoreCase = true) ||
            currentLocationLabel.contains("Acquiring", ignoreCase = true)
        ) "" else currentLocationLabel
        mutableStateOf(clean)
    }
    var volSkills by remember { mutableStateOf("First Aid, Safe Escort & Offline Mesh Relay") }
    var volAvailable by remember { mutableStateOf(true) }
    var volShareGps by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SafeHerSoftBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Smooth SafeHer Purple Gradient Top Header (#A855E8 -> #8B45D8)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                        .background(Brush.horizontalGradient(SafeHerPrimaryGradient))
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (onBack != null) {
                            Surface(
                                onClick = onBack,
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("alerts_community_back_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        } else {
                            Spacer(Modifier.size(44.dp))
                        }
                        Text(
                            text = when (activeSection) {
                                2 -> when {
                                    isHindi -> "रिपोर्टिंग हब"
                                    isGujarati -> "રિપોર્ટિંગ હબ"
                                    else -> "Reporting Hub"
                                }
                                1 -> when {
                                    isHindi -> "ऑफ़लाइन मेश और समुदाय"
                                    isGujarati -> "ઓફલાઇન મેશ અને સમુદાય"
                                    else -> "Offline Mesh & Helpers"
                                }
                                else -> when {
                                    isHindi -> "सुरक्षा अलर्ट केंद्र"
                                    isGujarati -> "સુરક્ષા એલર્ટ કેન્દ્ર"
                                    else -> "Safety Alerts & Hub"
                                }
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                        if (onOpenNotificationSettings != null) {
                            Surface(
                                onClick = onOpenNotificationSettings,
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("alerts_notification_settings_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Tune,
                                        contentDescription = "Notification Settings",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        } else {
                            Spacer(Modifier.size(44.dp))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Map unsafe areas, relay offline SOS & protect the community",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))

                    // Clean translucent pill segmented control matching Image 9 header
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            listOf("Alerts", "Mesh & Helpers", "Reporting Hub").forEachIndexed { idx, label ->
                                val selected = activeSection == idx
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                                        .clickable { activeSection = idx }
                                        .padding(vertical = 10.dp)
                                        .testTag("alerts_tab_$idx"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) RoyalViolet else Color.White,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        when (activeSection) {
            // =========================================================================
            // SECTION 0: SAFETY NOTIFICATIONS & ALERTS
            // =========================================================================
            0 -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Notifications (${alerts.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(onClick = onMarkAllRead) {
                            Icon(Icons.Filled.DoneAll, null, tint = RoyalViolet, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Mark All Read", color = RoyalViolet)
                        }
                    }
                }

                if (alerts.isEmpty()) {
                    item {
                        SafeHerCard(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .widthIn(max = 640.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                LavenderIconBadge(icon = Icons.Filled.NotificationsActive, sizeDp = 52)
                                Spacer(Modifier.height(10.dp))
                                Text("All Clear", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "SOS activations, journey check-ins, offline mesh relay confirmations, and battery alerts will appear here.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(alerts, key = { it.id }) { alert ->
                        val (bg, fg) = when (alert.severity) {
                            "CRITICAL" -> SosCrimsonSoft to SosCrimson
                            "WARNING" -> AmberWarnSoft to AmberWarn
                            "SUCCESS" -> SafeEmeraldSoft to SafeEmerald
                            else -> MaterialTheme.colorScheme.primaryContainer to RoyalViolet
                        }
                        val isUnread = !alert.read
                        SafeHerCard(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .widthIn(max = 640.dp),
                            containerColor = if (isUnread) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            borderColor = if (isUnread) VioletGlow else MaterialTheme.colorScheme.outline
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                LavenderIconBadge(
                                    icon = Icons.Filled.NotificationsActive,
                                    tint = if (alert.severity == "CRITICAL") SosCrimson else RoyalViolet,
                                    containerColor = if (isUnread) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer,
                                    sizeDp = 38,
                                    cornerRadiusDp = 12
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = alert.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = timeFmt.format(Date(alert.timestampMs)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(alert.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusPill(alert.category, bg, fg)
                                        if (isUnread) {
                                            StatusPill("NEW", MaterialTheme.colorScheme.surface, RoyalViolet)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // SECTION 1: OFFLINE BLE / WI-FI DIRECT MESH & COMMUNITY VOLUNTEERS
            // =========================================================================
            1 -> {
                // Network Synchronization Status Card
                item {
                    val pendingCount = offlinePackets.count { !it.syncedToCloud }
                    SafeHerCard(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .widthIn(max = 640.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LavenderIconBadge(
                                    icon = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                    tint = if (isOnline) SafeEmerald else AmberWarn,
                                    containerColor = if (isOnline) SafeEmeraldSoft else AmberWarnSoft
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Network Synchronization Status", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        text = if (isOnline) {
                                            "Cloud link active • $pendingCount packet(s) pending upload"
                                        } else {
                                            "Offline mode active • Store-and-forward queue armed ($pendingCount queued)"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusPill(
                                    text = if (isOnline) "ONLINE" else "OFFLINE",
                                    containerColor = if (isOnline) SafeEmeraldSoft else AmberWarnSoft,
                                    contentColor = if (isOnline) SafeEmerald else AmberWarn
                                )
                            }
                            SafeHerOutlinedButton(
                                text = if (pendingCount > 0) "Sync $pendingCount Queued Packet(s) Now" else "Verify Cloud Sync",
                                icon = Icons.Filled.Sync,
                                onClick = onFlushOfflineQueue,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mesh_sync_now_button")
                            )
                        }
                    }
                }

                item {
                    SafeHerCard(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .widthIn(max = 640.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LavenderIconBadge(icon = Icons.Filled.Radar)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("Offline BLE & Wi-Fi Direct Mesh", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(meshState.statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }

                            Spacer(Modifier.height(12.dp))

                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Connectionless BLE 0xFE9A Emergency Beacon",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Scans real nearby SafeHer BLE beacons only. Simulated peers are disabled in production.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                VioletGradientButton(
                                    text = if (meshState.scanningActive) "Rescan Relays" else "Discover Nearby Relays",
                                    icon = Icons.AutoMirrored.Filled.BluetoothSearching,
                                    onClick = onScanMeshPeers,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mesh_scan_button")
                                )
                                if (meshState.scanningActive) {
                                    SafeHerOutlinedButton(
                                        text = "Stop",
                                        onClick = onStopMeshScan,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Text(meshState.lastRelayLog, style = MaterialTheme.typography.bodySmall, color = RoyalViolet)

                            if (meshState.discoveredPeers.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Tap any nearby relay device to inspect or establish a direct relay connection:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(6.dp))
                                meshState.discoveredPeers.forEach { peer ->
                                    val isConnected = meshState.connectedPeerIds.contains(peer.id)
                                    Surface(
                                        onClick = { selectedMeshPeer = peer },
                                        color = if (isConnected) SafeEmeraldSoft.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isConnected) SafeEmerald.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp)
                                            .testTag("mesh_peer_${peer.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(peer.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                                    if (peer.volunteerVerified) {
                                                        Spacer(Modifier.width(4.dp))
                                                        Icon(Icons.Filled.Verified, null, tint = SafeEmerald, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                                Text(
                                                    text = "${peer.transport} • ${peer.distanceEstimate} • ${peer.rssiDbm} dBm${if (peer.simulated) " • Field Test" else ""}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusPill(
                                                text = if (isConnected) "CONNECTED" else "CONNECT",
                                                containerColor = if (isConnected) SafeEmeraldSoft else MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = if (isConnected) SafeEmerald else RoyalViolet
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Offline Message History Card
                item {
                    SafeHerCard(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .widthIn(max = 640.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    LavenderIconBadge(icon = Icons.Filled.History, sizeDp = 36, cornerRadiusDp = 10)
                                    Spacer(Modifier.width(10.dp))
                                    Text("Offline Message History (${offlinePackets.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                            if (offlinePackets.isEmpty()) {
                                Text(
                                    text = "No offline SOS relay packets yet. Triggering SOS while offline stores signed packets here and broadcasts them over BLE/Wi-Fi Direct.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                offlinePackets.take(6).forEachIndexed { idx, pkt ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = "${pkt.triggerType.replace('_', ' ')} • ${pkt.locationLabel}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${timeFmt.format(Date(pkt.createdAtMs))} • ${pkt.transport} • ${pkt.hopCount} hop(s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            text = if (pkt.syncedToCloud) "SYNCED" else "QUEUED",
                                            containerColor = if (pkt.syncedToCloud) SafeEmeraldSoft else AmberWarnSoft,
                                            contentColor = if (pkt.syncedToCloud) SafeEmerald else AmberWarn
                                        )
                                    }
                                    if (idx < offlinePackets.take(6).lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Community Volunteer Helper Registration
                item {
                    SafeHerCard(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .widthIn(max = 640.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LavenderIconBadge(icon = Icons.Filled.VolunteerActivism)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Join Community Volunteer Network", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text("Receive nearby help pings & act as an offline relay node", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            SafeHerTextField(
                                value = volArea,
                                onValueChange = { volArea = it },
                                label = "Neighborhood / Area",
                                placeholder = "Enter your neighborhood"
                            )
                            SafeHerTextField(
                                value = volSkills,
                                onValueChange = { volSkills = it },
                                label = "Support Capabilities",
                                placeholder = "First aid, safe escort, mesh relay"
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Available to assist nearby alerts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                Switch(
                                    checked = volAvailable,
                                    onCheckedChange = { volAvailable = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = SafeEmerald)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Opt-in: share live GPS pin on Safe Map", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                Switch(
                                    checked = volShareGps,
                                    onCheckedChange = { volShareGps = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoyalViolet)
                                )
                            }
                            VioletGradientButton(
                                text = "Save Volunteer Helper Profile",
                                icon = Icons.Filled.Groups,
                                onClick = {
                                    if (onRegisterVolunteerWithLocation != null) {
                                        onRegisterVolunteerWithLocation(volArea, 5L, volSkills, volAvailable, volShareGps)
                                    } else {
                                        onRegisterVolunteer(volArea, 5L, volSkills, volAvailable)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("volunteer_save_button")
                            )
                        }
                    }
                }

                // Community Helpers Nearby List
                item {
                    SafeHerCard(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .widthIn(max = 640.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Community Helpers Nearby (${volunteers.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(8.dp))
                            if (volunteers.isEmpty()) {
                                Text("Register above to join the verified community safety network.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                volunteers.forEachIndexed { idx, v ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selectedVolunteer = v }
                                            .padding(vertical = 8.dp, horizontal = 4.dp)
                                            .testTag("volunteer_row_$idx"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LavenderIconBadge(icon = Icons.Filled.Campaign, sizeDp = 38)
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(v.displayName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                            Text("${v.areaLabel} • ${v.radiusKm}km • ${v.skills}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        StatusPill(
                                            text = if (v.available) "ACTIVE" else "AWAY",
                                            containerColor = if (v.available) SafeEmeraldSoft else MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = if (v.available) SafeEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (idx < volunteers.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                                }
                            }
                        }
                    }
                }

                // Live Community Assistance Requests (Incoming & Outgoing)
                item {
                    SafeHerCard(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .widthIn(max = 640.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Assistance Requests (${assistanceRequests.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (assistanceRequests.isEmpty()) {
                                Text(
                                    text = "Tap any opted-in community helper above to send a real assistance request.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                assistanceRequests.forEachIndexed { idx, req ->
                                    val isIncoming = req.volunteerUid == currentUserId && currentUserId.isNotBlank()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (isIncoming) "From ${req.requesterName}" else "To ${req.volunteerName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            StatusPill(
                                                text = req.status,
                                                containerColor = when (req.status) {
                                                    "ACCEPTED", "RESOLVED" -> SafeEmeraldSoft
                                                    "DECLINED", "CANCELLED" -> SosCrimsonSoft
                                                    else -> AmberWarnSoft
                                                },
                                                contentColor = when (req.status) {
                                                    "ACCEPTED", "RESOLVED" -> SafeEmerald
                                                    "DECLINED", "CANCELLED" -> SosCrimson
                                                    else -> AmberWarn
                                                }
                                            )
                                        }
                                        Text(req.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Location: ${req.locationLabel}", style = MaterialTheme.typography.labelSmall, color = RoyalViolet)
                                        if (req.status == "PENDING" || req.status == "ACCEPTED") {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                if (isIncoming && req.status == "PENDING") {
                                                    Button(
                                                        onClick = { onRespondAssistanceRequest(req.id, "ACCEPTED") },
                                                        colors = ButtonDefaults.buttonColors(containerColor = SafeEmerald),
                                                        shape = RoundedCornerShape(10.dp)
                                                    ) { Text("Accept") }
                                                    TextButton(onClick = { onRespondAssistanceRequest(req.id, "DECLINED") }) {
                                                        Text("Decline", color = SosCrimson)
                                                    }
                                                } else if (req.status == "ACCEPTED") {
                                                    Button(
                                                        onClick = { onRespondAssistanceRequest(req.id, "RESOLVED") },
                                                        colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                                                        shape = RoundedCornerShape(10.dp)
                                                    ) { Text("Mark Resolved") }
                                                } else if (!isIncoming && req.status == "PENDING") {
                                                    TextButton(onClick = { onRespondAssistanceRequest(req.id, "CANCELLED") }) {
                                                        Text("Cancel Request", color = SosCrimson)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (idx < assistanceRequests.lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =========================================================================
            // SECTION 2: REPORTING HUB (Faithful to Uploaded Reference Image 9!)
            // =========================================================================
            else -> {
                // Sub-tabs: "+ New Report" | "My Reports & Status" (Image 9 exact pattern)
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .padding(horizontal = 16.dp)
                    ) {
                        Row(modifier = Modifier.padding(4.dp)) {
                            listOf("New Report", "My Reports (${communityReports.size})").forEachIndexed { idx, label ->
                                val selected = reportSubTab == idx
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) RoyalViolet else Color.Transparent)
                                        .clickable { reportSubTab = idx }
                                        .padding(vertical = 10.dp)
                                        .testTag("reporting_subtab_$idx"),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (idx == 0) {
                                        Icon(
                                            imageVector = Icons.Filled.AddCircleOutline,
                                            contentDescription = null,
                                            tint = if (selected) Color.White else RoyalViolet,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                if (reportSubTab == 0) {
                    // 1. Incident Category 3x3 Grid matching Image 9
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "1. Incident Category",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            incidentCategories.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { cat ->
                                        val isSelected = selectedCategory.code == cat.code
                                        Surface(
                                            onClick = { selectedCategory = cat },
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(
                                                width = if (isSelected) 1.5.dp else 1.dp,
                                                color = if (isSelected) RoyalViolet else MaterialTheme.colorScheme.outline
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("report_cat_${cat.code}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Icon(
                                                    imageVector = cat.icon,
                                                    contentDescription = cat.label,
                                                    tint = cat.iconTint,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = cat.label,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(Modifier.height(5.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = cat.badgeBg
                                                ) {
                                                    Text(
                                                        text = cat.riskBadge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = cat.badgeFg,
                                                        fontSize = 9.5.sp,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Location Card matching Image 9
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "2. Location",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            SafeHerCard {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SafeHerTextField(
                                        value = reportLocation,
                                        onValueChange = { reportLocation = it },
                                        placeholder = "Using current location...",
                                        leadingIcon = Icons.Filled.LocationOn,
                                        modifier = Modifier.testTag("report_location_input")
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SafeHerOutlinedButton(
                                            text = "Detect Location",
                                            icon = Icons.Filled.MyLocation,
                                            borderColor = RoyalViolet.copy(alpha = 0.4f),
                                            contentColor = RoyalViolet,
                                            onClick = {
                                                onRefreshCurrentLocation()
                                                reportLocation = currentLocationLabel
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                        )
                                        SafeHerOutlinedButton(
                                            text = "Open Map",
                                            icon = Icons.Filled.Map,
                                            borderColor = RoyalViolet.copy(alpha = 0.4f),
                                            contentColor = RoyalViolet,
                                            onClick = onOpenMapForLocation,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(44.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. Details + Media + Anonymous Toggle + Submit matching Image 9
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "3. Details",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            SafeHerCard {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column {
                                        SafeHerTextField(
                                            value = reportDesc,
                                            onValueChange = { if (it.length <= 500) reportDesc = it },
                                            placeholder = "Describe what happened...",
                                            singleLine = false,
                                            minLines = 3,
                                            maxLines = 5,
                                            modifier = Modifier.testTag("report_description_input")
                                        )
                                        Text(
                                            text = "${reportDesc.length}/500",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            textAlign = TextAlign.End
                                        )
                                    }

                                    // Real Photo / Video Media Attachment Buttons (uploaded to Firebase Storage)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MediaAttachTile(
                                            icon = Icons.Filled.PhotoCamera,
                                            label = if (selectedPhotoUri != null) "Photo Attached" else "Add Photo",
                                            attached = selectedPhotoUri != null,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                reportPhotoPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                        )
                                        MediaAttachTile(
                                            icon = Icons.Filled.Videocam,
                                            label = if (selectedVideoUri != null) "Video Attached" else "Add Video",
                                            attached = selectedVideoUri != null,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                reportVideoPicker.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                                )
                                            }
                                        )
                                    }
                                    if (selectedPhotoUri != null || selectedVideoUri != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (selectedPhotoUri != null) "Photo ready for encrypted cloud upload" else "Video ready for encrypted cloud upload",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SafeEmerald
                                            )
                                            TextButton(
                                                onClick = {
                                                    selectedPhotoUri = null
                                                    selectedVideoUri = null
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                            ) {
                                                Text("Remove", color = SosCrimson, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }

                                    // Report Anonymously row
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            LavenderIconBadge(icon = Icons.Filled.Shield, sizeDp = 36)
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text("Report Anonymously", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                                Text("Hide your profile details from public view", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Switch(
                                                checked = reportAnonymous,
                                                onCheckedChange = { reportAnonymous = it },
                                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoyalViolet)
                                            )
                                        }
                                    }

                                    VioletGradientButton(
                                        text = "Submit Report",
                                        icon = Icons.AutoMirrored.Filled.Send,
                                        enabled = reportDesc.trim().length >= 3,
                                        onClick = {
                                            val px = prefillPinCoords?.first?.toDouble() ?: 0.5
                                            val py = prefillPinCoords?.second?.toDouble() ?: 0.5
                                            val attachedUri = selectedPhotoUri ?: selectedVideoUri
                                            val isVideo = selectedVideoUri != null
                                            val hasMedia = attachedUri != null
                                            if (onSubmitReportWithMedia != null) {
                                                onSubmitReportWithMedia(
                                                    selectedCategory.code,
                                                    selectedCategory.defaultSeverity,
                                                    reportLocation.ifBlank { currentLocationLabel },
                                                    reportDesc,
                                                    reportAnonymous,
                                                    px.coerceIn(0.05, 0.95),
                                                    py.coerceIn(0.05, 0.95),
                                                    hasMedia,
                                                    attachedUri,
                                                    isVideo
                                                )
                                            } else {
                                                onSubmitReport(
                                                    selectedCategory.code,
                                                    selectedCategory.defaultSeverity,
                                                    reportLocation.ifBlank { currentLocationLabel },
                                                    reportDesc,
                                                    reportAnonymous,
                                                    px.coerceIn(0.05, 0.95),
                                                    py.coerceIn(0.05, 0.95),
                                                    hasMedia
                                                )
                                            }
                                            reportDesc = ""
                                            selectedPhotoUri = null
                                            selectedVideoUri = null
                                            onClearPrefillPin()
                                            reportSubTab = 1
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("report_submit_button")
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // =========================================================================
                    // MY REPORTS & REAL FIRESTORE STATUS STEPPER TIMELINE
                    // =========================================================================
                    val myOwnReports = if (currentUserId.isBlank()) {
                        emptyList()
                    } else {
                        communityReports.filter { it.authorUid == currentUserId }
                    }
                    val latestReport = myOwnReports.firstOrNull()
                    item {
                        SafeHerCard(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .widthIn(max = 640.dp)
                        ) {
                            Column(modifier = Modifier.padding(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("My Report Status", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                        Text(
                                            text = if (latestReport != null) "ID: SAFE-${latestReport.id.take(6).uppercase()}" else "No personal reports submitted yet",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val statusLabel = when (latestReport?.status?.uppercase()) {
                                        "RESOLVED" -> "Resolved"
                                        "REVIEWED" -> "Reviewed"
                                        "OPEN" -> "Open (Unverified)"
                                        else -> "No Reports"
                                    }
                                    val (stBg, stFg) = when (latestReport?.status?.uppercase()) {
                                        "RESOLVED" -> SafeEmeraldSoft to SafeEmerald
                                        "REVIEWED" -> CommunityBlueSoft to CommunityBlue
                                        "OPEN" -> AmberWarnSoft to AmberWarn
                                        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    StatusPill(
                                        text = statusLabel,
                                        containerColor = stBg,
                                        contentColor = stFg
                                    )
                                }

                                Spacer(Modifier.height(16.dp))

                                val repStatus = latestReport?.status?.uppercase() ?: ""
                                val isSubmitted = latestReport != null
                                val isReviewed = repStatus == "REVIEWED" || repStatus == "RESOLVED"
                                val isResolved = repStatus == "RESOLVED"
                                val currentIdx = when {
                                    !isSubmitted -> -1
                                    isResolved -> 2
                                    isReviewed -> 1
                                    else -> 0
                                }

                                val phases = listOf(
                                    Triple("Submitted", "Saved to Firestore and visible as unverified on the safety map.", isSubmitted),
                                    Triple("Reviewed", "Marked reviewed after community or moderator validation.", isReviewed),
                                    Triple("Resolved", "Marked resolved when the reported condition is cleared.", isResolved)
                                )

                                phases.forEachIndexed { idx, (title, desc, done) ->
                                    val isCurrent = idx == currentIdx
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        when {
                                                            done -> RoyalViolet
                                                            else -> MaterialTheme.colorScheme.surface
                                                        }
                                                    )
                                                    .border(2.dp, if (done || isCurrent) RoyalViolet else MaterialTheme.colorScheme.outline, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (done) {
                                                    Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                }
                                            }
                                            if (idx < phases.lastIndex) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .height(34.dp)
                                                        .background(if (done) RoyalViolet.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.padding(bottom = 12.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                                if (isCurrent) {
                                                    Spacer(Modifier.width(8.dp))
                                                    StatusPill("Current", MaterialTheme.colorScheme.primaryContainer, RoyalViolet)
                                                }
                                            }
                                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))
                                SafeHerCalloutBanner(
                                    icon = Icons.Filled.VerifiedUser,
                                    text = "Statuses reflect live Firestore document state (OPEN, REVIEWED, or RESOLVED)."
                                )
                            }
                        }
                    }

                    // Live Community Reports Feed (with Category, Date, Distance Filters + Pagination)
                    val nowMs = System.currentTimeMillis()
                    val filteredReports = communityReports.filter { rep ->
                        val catOk = filterCategory == "ALL" || rep.category.equals(filterCategory, ignoreCase = true)
                        val createdMs = (rep.createdAt?.seconds ?: 0L) * 1000L
                        val dateOk = when (filterDateWindow) {
                            "24H" -> createdMs == 0L || (nowMs - createdMs) <= 24L * 3_600_000L
                            "7D" -> createdMs == 0L || (nowMs - createdMs) <= 7L * 24L * 3_600_000L
                            "30D" -> createdMs == 0L || (nowMs - createdMs) <= 30L * 24L * 3_600_000L
                            else -> true
                        }
                        val distOk = if (filterDistanceKm <= 0 || !hasRealLocation) {
                            true
                        } else if (!rep.hasRealCoordinates) {
                            false
                        } else {
                            SharedOfflineMapMath.haversineMeters(
                                currentLat, currentLng, rep.latitude, rep.longitude
                            ) <= (filterDistanceKm * 1000.0)
                        }
                        catOk && dateOk && distOk
                    }
                    val pagedReports = filteredReports.take(visibleReportLimit)

                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Community Safety Feed (${filteredReports.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (pendingSyncCount > 0 || !isOnline) {
                                    StatusPill(
                                        text = if (!isOnline) "Offline ($pendingSyncCount queued)" else "$pendingSyncCount syncing",
                                        containerColor = AmberWarnSoft,
                                        contentColor = AmberWarn
                                    )
                                }
                            }
                            if (prefs.lastSuccessfulSyncAtMs > 0L) {
                                Text(
                                    text = "Last synced: ${timeFmt.format(Date(prefs.lastSuccessfulSyncAtMs))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val cats = listOf(
                                    "ALL" to "All",
                                    "HARASSMENT" to "Harassment",
                                    "STALKING" to "Stalking",
                                    "UNSAFE_LOCATION" to "Unsafe Area",
                                    "POOR_LIGHTING" to "Poor Lighting",
                                    "SAFE_HAVEN" to "Safe Haven"
                                )
                                items(cats, key = { it.first }) { (code, label) ->
                                    FilterChip(
                                        selected = filterCategory == code,
                                        onClick = { filterCategory = code; visibleReportLimit = 10 },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("filter_cat_$code")
                                    )
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val dates = listOf("ALL" to "Any Time", "24H" to "24h", "7D" to "7 Days", "30D" to "30 Days")
                                items(dates, key = { it.first }) { (code, label) ->
                                    FilterChip(
                                        selected = filterDateWindow == code,
                                        onClick = { filterDateWindow = code; visibleReportLimit = 10 },
                                        label = { Text(label) }
                                    )
                                }
                                if (hasRealLocation) {
                                    val dists = listOf(0 to "Any Dist", 1 to "1 km", 5 to "5 km", 15 to "15 km")
                                    items(dists, key = { "dist_${it.first}" }) { (km, label) ->
                                        FilterChip(
                                            selected = filterDistanceKm == km,
                                            onClick = { filterDistanceKm = km; visibleReportLimit = 10 },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(pagedReports, key = { it.id }) { rep ->
                        val (bg, fg) = when (rep.severity) {
                            "HIGH" -> SosCrimsonSoft to SosCrimson
                            "MEDIUM" -> AmberWarnSoft to AmberWarn
                            else -> SafeEmeraldSoft to SafeEmerald
                        }
                        val userConfirmed = confirmedReportIds.contains(rep.id)
                        val credibilityLabel = when {
                            rep.status.equals("RESOLVED", ignoreCase = true) -> "Resolved"
                            rep.status.equals("REVIEWED", ignoreCase = true) -> "Reviewed"
                            userConfirmed -> "Confirmed by you"
                            else -> "Community Reported (Unverified)"
                        }
                        val (credBg, credFg) = when {
                            rep.status.equals("RESOLVED", ignoreCase = true) -> SafeEmeraldSoft to SafeEmerald
                            rep.status.equals("REVIEWED", ignoreCase = true) -> CommunityBlueSoft to CommunityBlue
                            userConfirmed -> SafeEmeraldSoft to SafeEmerald
                            else -> MaterialTheme.colorScheme.primaryContainer to RoyalViolet
                        }
                        SafeHerCard(
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .widthIn(max = 640.dp)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(rep.locationLabel, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill("${rep.severity} • ${rep.status}", bg, fg)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(rep.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${rep.category.replace('_', ' ')} • By ${rep.reporterLabel}${if (rep.hasEvidencePhoto) " • Photo verified" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalViolet,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(credibilityLabel, credBg, credFg)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        if (currentUserId.isNotBlank() && rep.authorUid == currentUserId) {
                                            if (rep.status != "RESOLVED") {
                                                TextButton(
                                                    onClick = { onResolveOwnReport(rep) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Resolve", style = MaterialTheme.typography.labelSmall, color = SafeEmerald)
                                                }
                                            }
                                            TextButton(
                                                onClick = { onDeleteOwnReport(rep.id) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("Withdraw", style = MaterialTheme.typography.labelSmall, color = SosCrimson)
                                            }
                                        } else {
                                            TextButton(
                                                onClick = { reportToFlag = rep },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                                modifier = Modifier.testTag("flag_report_${rep.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Flag,
                                                    contentDescription = "Flag report",
                                                    tint = AmberWarn,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text("Flag", style = MaterialTheme.typography.labelSmall, color = AmberWarn)
                                            }
                                            Surface(
                                                onClick = { if (!userConfirmed) onConfirmReport(rep) },
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (userConfirmed) SafeEmeraldSoft else MaterialTheme.colorScheme.surfaceVariant,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (userConfirmed) SafeEmerald.copy(alpha = 0.5f) else RoyalViolet.copy(alpha = 0.45f)
                                                ),
                                                modifier = Modifier.testTag("confirm_report_${rep.id}")
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = if (userConfirmed) Icons.Filled.Verified else Icons.Filled.CheckCircle,
                                                        contentDescription = "Confirm report",
                                                        tint = if (userConfirmed) SafeEmerald else RoyalViolet,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(Modifier.width(5.dp))
                                                    Text(
                                                        text = if (userConfirmed) "Confirmed" else "Verify Report",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (userConfirmed) SafeEmerald else RoyalViolet,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredReports.size > visibleReportLimit) {
                        item {
                            TextButton(
                                onClick = { visibleReportLimit += 10 },
                                modifier = Modifier.testTag("community_load_more_reports_btn")
                            ) {
                                Text(
                                    text = "Load More (${filteredReports.size - visibleReportLimit} remaining)",
                                    color = RoyalViolet,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    reportToFlag?.let { target ->
        var selectedReason by remember(target.id) { mutableStateOf("INACCURATE") }
        var flagDetails by remember(target.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reportToFlag = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Flag Community Report", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Report inaccurate, duplicate, or abusive submissions for moderation review.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val reasons = listOf(
                        "INACCURATE" to "Inaccurate",
                        "DUPLICATE" to "Duplicate",
                        "SPAM" to "Spam",
                        "ABUSIVE" to "Abusive",
                        "RESOLVED_ON_SITE" to "Resolved"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(reasons, key = { it.first }) { (code, label) ->
                            FilterChip(
                                selected = selectedReason == code,
                                onClick = { selectedReason = code },
                                label = { Text(label) }
                            )
                        }
                    }
                    SafeHerTextField(
                        value = flagDetails,
                        onValueChange = { if (it.length <= 280) flagDetails = it },
                        label = "Optional Context",
                        placeholder = "Why should moderators review this report?"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onFlagReport(target.id, selectedReason, flagDetails.trim())
                        reportToFlag = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberWarn),
                    modifier = Modifier.testTag("confirm_flag_report_btn")
                ) {
                    Text("Submit Flag", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { reportToFlag = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    selectedMeshPeer?.let { peer ->
        AlertDialog(
            onDismissRequest = { selectedMeshPeer = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.BluetoothConnected, contentDescription = null, tint = RoyalViolet)
                    Spacer(Modifier.width(8.dp))
                    Text("Nearby BLE Beacon Details", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(peer.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            text = "DETECTED",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = RoyalViolet
                        )
                    }
                    Text("Transport: ${peer.transport}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Estimated Distance: ${peer.distanceEstimate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Signal Strength: ${peer.rssiDbm} dBm", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        text = "SafeHer uses connectionless BLE 0xFE9A service-data broadcasts so nearby opted-in helpers can relay emergency alerts without GATT pairing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { selectedMeshPeer = null },
                    modifier = Modifier.testTag("mesh_peer_dialog_action_btn")
                ) {
                    Text("Close", color = RoyalViolet)
                }
            }
        )
    }

    selectedVolunteer?.let { vol ->
        var assistanceMsg by remember(vol.id) { mutableStateOf("") }
        val canRequest = vol.userId.isNotBlank() && vol.userId != currentUserId && vol.available
        AlertDialog(
            onDismissRequest = { selectedVolunteer = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Community Volunteer Details", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(vol.displayName, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    StatusPill(
                        text = if (vol.available) "ACTIVE & READY" else "CURRENTLY AWAY",
                        containerColor = if (vol.available) SafeEmeraldSoft else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (vol.available) SafeEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Coverage Area: ${vol.areaLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("Response Radius: ${vol.radiusKm} km", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Capabilities: ${vol.skills}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (canRequest) {
                        SafeHerTextField(
                            value = assistanceMsg,
                            onValueChange = { if (it.length <= 280) assistanceMsg = it },
                            label = "Request Assistance Message",
                            placeholder = "Need escort or safe check-in near..."
                        )
                    }
                }
            },
            confirmButton = {
                if (canRequest) {
                    Button(
                        enabled = assistanceMsg.trim().length >= 3,
                        onClick = {
                            onSendAssistanceRequest(vol, assistanceMsg.trim())
                            selectedVolunteer = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                    ) { Text("Send Request") }
                } else {
                    Button(
                        onClick = { selectedVolunteer = null },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                    ) { Text("Done") }
                }
            },
            dismissButton = {
                if (canRequest) {
                    TextButton(onClick = { selectedVolunteer = null }) { Text("Close") }
                }
            }
        )
    }
}

@Composable
private fun MediaAttachTile(
    icon: ImageVector,
    label: String,
    attached: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (attached) SafeEmeraldSoft else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (attached) SafeEmerald.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = if (attached) Icons.Filled.CheckCircle else icon,
                contentDescription = label,
                tint = if (attached) SafeEmerald else RoyalViolet,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (attached) SafeEmerald else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (attached) "Attached" else "(Optional)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 9.5.sp
            )
        }
    }
}

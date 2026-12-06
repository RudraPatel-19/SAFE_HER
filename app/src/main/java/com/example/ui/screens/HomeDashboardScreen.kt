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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.AiAssessmentState
import com.example.core.HardwareStatus
import com.example.core.MeshEngineState
import com.example.core.VoiceAndTtsAssistant
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.SafeJourneyRecord
import com.example.data.cloud.SosIncident
import com.example.data.cloud.TrustedGuardian
import com.example.data.cloud.UserProfile
import com.example.data.local.SecurityPreferences
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerIconSquareButton
import com.example.ui.components.SafeHerSectionHeader
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.SafeHerTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandSecondary
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandWarning
import com.example.ui.theme.PoppinsFont
import com.example.viewmodel.ActiveJourneyUiState
import com.example.viewmodel.ActiveSosState
import java.util.Calendar

@Composable
fun HomeDashboardScreen(
    isHindi: Boolean,
    languageCode: String = if (isHindi) "hi" else "en",
    prefs: SecurityPreferences = SecurityPreferences(),
    journeys: List<SafeJourneyRecord> = emptyList(),
    incidents: List<SosIncident> = emptyList(),
    profile: UserProfile?,
    hardware: HardwareStatus,
    meshState: MeshEngineState,
    activeSos: ActiveSosState,
    activeJourney: ActiveJourneyUiState,
    aiState: AiAssessmentState,
    guardians: List<TrustedGuardian>,
    communityReports: List<CommunityReport>,
    unreadAlertsCount: Int,
    pendingOfflineCount: Int,
    evidenceCount: Int,
    simulatedOffline: Boolean,
    onToggleSimulatedOffline: (Boolean) -> Unit,
    onRefreshLocation: () -> Unit,
    onRunAiCheck: (String?) -> Unit,
    onDismissFalseAlarm: () -> Unit,
    onOpenMapJourney: () -> Unit,
    onQuickNavigateDestination: (String) -> Unit = { onOpenMapJourney() },
    onVoiceCommandReceived: (String) -> Unit = {},
    onSpeakGuidance: (String) -> Unit = {},
    onConfirmCheckIn: () -> Unit,
    onOpenSos: () -> Unit,
    onDialNumber: (String) -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenMeshRadar: () -> Unit,
    onOpenReportsHub: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenGuardians: () -> Unit,
    onOpenGuides: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAiAssistant: () -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    var quickSearchQuery by remember { mutableStateOf("") }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                quickSearchQuery = spoken
                onVoiceCommandReceived(spoken)
            }
        }
    }

    val firstName = profile?.fullName?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "there"
    val greetingPrefix = remember(languageCode) {
        when (languageCode) {
            "hi" -> "नमस्ते"
            "gu" -> "નમસ્તે"
            else -> {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                when {
                    hour < 12 -> "Good morning"
                    hour < 17 -> "Good afternoon"
                    else -> "Good evening"
                }
            }
        }
    }

    val computedSafetyScore = remember(communityReports.size, activeSos.active, hardware.online) {
        val base = 92 - (communityReports.count { it.severity == "HIGH" } * 3) - (if (!hardware.online) 5 else 0)
        if (activeSos.active) 48 else base.coerceIn(66, 97)
    }

    val statusDotColor = when {
        activeSos.active -> BrandEmergency
        !hardware.online -> BrandWarning
        else -> BrandSuccess
    }
    val statusText = when {
        activeSos.active -> if (isHindi) "आपातकालीन SOS सक्रिय" else "Emergency SOS Active"
        !hardware.online -> if (isHindi) "ऑफ़लाइन मेश सुरक्षा सक्रिय" else "Offline Mesh Protection"
        else -> if (isHindi) "सुरक्षा सक्रिय • लाइव" else "Protected • All Systems Ready"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        SafeHerSoftBackdrop()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Clean Top Header Bar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "$greetingPrefix, $firstName",
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.onBackground,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusDotColor)
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SafeHerIconSquareButton(
                            icon = Icons.Outlined.Notifications,
                            contentDescription = "Alerts and Notifications",
                            badgeCount = unreadAlertsCount,
                            onClick = onOpenAlerts,
                            modifier = Modifier.testTag("home_notifications_button")
                        )

                        Surface(
                            onClick = onOpenProfile,
                            shape = CircleShape,
                            color = colors.primaryContainer,
                            border = BorderStroke(1.5.dp, colors.primary.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("home_profile_avatar")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                val photo = profile?.photoUri.orEmpty()
                                if (photo.isNotBlank()) {
                                    AsyncImage(
                                        model = photo,
                                        contentDescription = "Profile photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = "Open Profile",
                                        tint = colors.primary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Hero Safety Status Card (Fintech Cobalt -> Violet Gradient)
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = if (activeSos.active) {
                                    listOf(BrandEmergency, Color(0xFF991B1B))
                                } else {
                                    listOf(BrandPrimary, BrandSecondary)
                                }
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi) "वर्तमान क्षेत्र सुरक्षा स्कोर" else "CURRENT AREA SAFETY",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.78f),
                                    letterSpacing = 0.9.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (activeSos.active) {
                                        "Emergency Mode Active"
                                    } else if (computedSafetyScore >= 85) {
                                        "Safe Environment"
                                    } else {
                                        "Stay Alert Nearby"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.90f),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = hardware.locationLabel.ifBlank { "Acquiring live GPS..." },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.90f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    IconButton(
                                        onClick = onRefreshLocation,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .testTag("home_refresh_gps_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = "Refresh GPS",
                                            tint = Color.White,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.width(12.dp))

                            // Crisp Radial Safety Score Ring
                            Box(
                                modifier = Modifier.size(72.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.22f),
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke
                                    )
                                    drawArc(
                                        color = Color.White,
                                        startAngle = -90f,
                                        sweepAngle = 360f * (computedSafetyScore / 100f),
                                        useCenter = false,
                                        style = stroke
                                    )
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$computedSafetyScore",
                                        fontFamily = PoppinsFont,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "/100",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }

                        // Compact Telemetry Strip inside Hero Card
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroMetricPill(
                                icon = if (hardware.online) Icons.Filled.Shield else Icons.Filled.WifiOff,
                                label = if (hardware.online) "Cloud Synced" else "Mesh (${meshState.discoveredPeers.size})",
                                modifier = Modifier.weight(1f)
                            )
                            HeroMetricPill(
                                icon = Icons.Filled.Groups,
                                label = "${guardians.size} Contacts",
                                modifier = Modifier.weight(1f)
                            )
                            HeroMetricPill(
                                icon = Icons.Filled.BatteryChargingFull,
                                label = "${hardware.batteryPercent}%",
                                modifier = Modifier.weight(0.75f)
                            )
                        }
                    }
                }
            }

            // 3. Prominent Emergency SOS Action Card (Safe entry — never auto-triggers)
            item {
                SafeHerCard(
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = if (activeSos.active) {
                        BrandEmergency.copy(alpha = 0.12f)
                    } else {
                        colors.surface
                    },
                    borderColor = BrandEmergency.copy(alpha = if (activeSos.active) 0.55f else 0.25f),
                    cornerRadius = 22.dp,
                    elevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(BrandEmergency),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "SOS",
                                    fontFamily = PoppinsFont,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = Color.White
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (activeSos.active) {
                                        "Emergency Broadcast Active"
                                    } else if (isHindi) {
                                        "आपातकालीन SOS केंद्र"
                                    } else {
                                        "Emergency SOS Command"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (activeSos.active) BrandEmergency else colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (activeSos.active) {
                                        "Live GPS & ${activeSos.meshHops} mesh relay hop(s) transmitting"
                                    } else {
                                        "3-second countdown SOS, silent alert & instant 112 dial"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenSos,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandEmergency,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .height(48.dp)
                                    .testTag("home_open_sos_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (activeSos.active) "Manage Active SOS" else "Open SOS Panel",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Surface(
                                onClick = { onDialNumber("112") },
                                shape = RoundedCornerShape(14.dp),
                                color = BrandEmergency.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, BrandEmergency.copy(alpha = 0.30f)),
                                modifier = Modifier
                                    .weight(0.75f)
                                    .height(48.dp)
                                    .testTag("home_quick_call_112_btn")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = "Call 112",
                                        tint = BrandEmergency,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "112",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BrandEmergency,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Quick Destination Search + Safe Nav Chips
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SafeHerTextField(
                            value = quickSearchQuery,
                            onValueChange = { quickSearchQuery = it },
                            placeholder = if (isHindi) "सुरक्षित मार्ग खोजें..." else "Where are you heading safely?",
                            leadingIcon = Icons.Filled.Search,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_quick_destination_input")
                        )
                        SafeHerIconSquareButton(
                            icon = Icons.Filled.Mic,
                            contentDescription = "Voice Safety Command",
                            tint = colors.primary,
                            onClick = {
                                runCatching {
                                    voiceLauncher.launch(
                                        VoiceAndTtsAssistant.buildSpeechRecognitionIntent(
                                            languageCode = languageCode,
                                            prompt = if (isHindi) "गंतव्य बोलें या मदद कहें" else "Speak destination or say Help for SOS"
                                        )
                                    )
                                }
                            },
                            modifier = Modifier.testTag("home_voice_btn")
                        )
                        if (quickSearchQuery.isNotBlank()) {
                            SafeHerIconSquareButton(
                                icon = Icons.Filled.Route,
                                contentDescription = "Navigate safely",
                                tint = BrandSuccess,
                                onClick = {
                                    onQuickNavigateDestination(quickSearchQuery.trim())
                                    quickSearchQuery = ""
                                },
                                modifier = Modifier.testTag("home_go_route_btn")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickDestinationPill(
                            label = "Home",
                            icon = Icons.Filled.Home,
                            onClick = { onQuickNavigateDestination(prefs.homeLocation.ifBlank { "Home" }) }
                        )
                        QuickDestinationPill(
                            label = "Work",
                            icon = Icons.Filled.Work,
                            onClick = { onQuickNavigateDestination(prefs.workLocation.ifBlank { "Work" }) }
                        )
                        QuickDestinationPill(
                            label = "Police Station",
                            icon = Icons.Filled.LocalPolice,
                            onClick = { onQuickNavigateDestination("Nearest Police Station") }
                        )
                        QuickDestinationPill(
                            label = "Hospital",
                            icon = Icons.Filled.LocalHospital,
                            onClick = { onQuickNavigateDestination("Nearest 24x7 Hospital") }
                        )
                    }
                }
            }

            // 5. Active Safe Journey Card (shown prominently when active)
            if (activeJourney.active) {
                item {
                    SafeHerCard(
                        modifier = Modifier.widthIn(max = 640.dp),
                        containerColor = BrandSuccess.copy(alpha = 0.10f),
                        borderColor = BrandSuccess.copy(alpha = 0.35f),
                        cornerRadius = 20.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Route,
                                        contentDescription = null,
                                        tint = BrandSuccess,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Live Safe Journey",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.onSurface,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "To ${activeJourney.destinationLabel} • ${activeJourney.etaRemainingMin} min left",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                StatusPill(
                                    text = "LIVE",
                                    containerColor = BrandSuccess.copy(alpha = 0.18f),
                                    contentColor = BrandSuccess
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onConfirmCheckIn,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = BrandSuccess,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("home_journey_checkin_btn")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("I'm Safe", fontWeight = FontWeight.SemiBold)
                                }
                                Surface(
                                    onClick = onOpenMapJourney,
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.surface,
                                    border = BorderStroke(1.dp, colors.outline),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("home_journey_open_map_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "Open Live Map",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Core 2x2 Action Grid
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SafeHerSectionHeader(
                        title = if (isHindi) "त्वरित सुरक्षा उपकरण" else "Quick Actions"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardActionTile(
                            icon = Icons.Filled.Route,
                            title = if (isHindi) "सुरक्षित यात्रा" else "Safe Journey",
                            subtitle = if (journeys.isNotEmpty()) "${journeys.size} trips logged" else "Live route & ETA",
                            accent = BrandPrimary,
                            onClick = onOpenMapJourney,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_action_safe_journey")
                        )
                        DashboardActionTile(
                            icon = Icons.Filled.Groups,
                            title = if (isHindi) "विश्वसनीय संपर्क" else "Trusted Contacts",
                            subtitle = if (guardians.isEmpty()) "Add emergency contacts" else "${guardians.size} guardian(s) ready",
                            accent = BrandSecondary,
                            onClick = onOpenGuardians,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_action_guardians")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DashboardActionTile(
                            icon = Icons.Filled.AutoAwesome,
                            title = if (isHindi) "AI सुरक्षा सहायक" else "AI Safety Coach",
                            subtitle = "24x7 Gemini guidance",
                            accent = BrandSuccess,
                            onClick = onOpenAiAssistant,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_action_ai_assistant")
                        )
                        DashboardActionTile(
                            icon = Icons.Filled.FolderSpecial,
                            title = if (isHindi) "एन्क्रिप्टेड वॉल्ट" else "Evidence Vault",
                            subtitle = "$evidenceCount encrypted file(s)",
                            accent = BrandWarning,
                            onClick = onOpenVault,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_action_vault")
                        )
                    }
                }
            }

            // 7. Compact AI Risk Assessment Card
            item {
                val aiLoading = aiState is AiAssessmentState.Loading
                val aiSuccess = aiState as? AiAssessmentState.Success
                val aiError = aiState as? AiAssessmentState.Error
                val assessment = aiSuccess?.assessment
                val riskLevelLabel = assessment?.riskLevel ?: "LOW"
                val safetyScoreLabel = assessment?.safetyScore ?: computedSafetyScore
                val advisoryText = when {
                    assessment != null -> assessment.advisorySummary
                    aiError != null -> aiError.message
                    else -> "Tap Analyze to run a real-time AI safety check for ${hardware.locationLabel}."
                }

                SafeHerCard(
                    modifier = Modifier.widthIn(max = 640.dp),
                    cornerRadius = 20.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(colors.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = if (isHindi) "AI जोखिम विश्लेषण" else "AI Safety Check",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Risk: $riskLevelLabel • Score $safetyScoreLabel/100",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when (riskLevelLabel) {
                                            "ELEVATED", "HIGH", "CRITICAL" -> BrandEmergency
                                            "MODERATE" -> BrandWarning
                                            else -> BrandSuccess
                                        },
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (assessment != null && assessment.advisorySummary.isNotBlank()) {
                                    IconButton(
                                        onClick = { onSpeakGuidance(assessment.advisorySummary) },
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Speak guidance",
                                            tint = colors.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = { onRunAiCheck(null) },
                                    enabled = !aiLoading,
                                    modifier = Modifier.testTag("home_run_ai_check_btn")
                                ) {
                                    if (aiLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = colors.primary
                                        )
                                    } else {
                                        Text(
                                            text = "Analyze",
                                            color = colors.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = advisoryText,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (assessment != null && assessment.riskLevel != "LOW" && assessment.falseAlarmCheckQuestion.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = BrandWarning.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, BrandWarning.copy(alpha = 0.30f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = assessment.falseAlarmCheckQuestion,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = onDismissFalseAlarm) {
                                        Text("Yes, I'm Safe", color = BrandSuccess, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 8. Recent Emergency & Community Activity
            item {
                SafeHerCard(
                    modifier = Modifier.widthIn(max = 640.dp),
                    cornerRadius = 20.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SafeHerSectionHeader(
                            title = if (isHindi) "हाल की सुरक्षा गतिविधि" else "Recent Safety Activity",
                            actionLabel = "View All",
                            onActionClick = onOpenReportsHub
                        )

                        if (incidents.isEmpty() && communityReports.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = BrandSuccess,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "No recent emergency incidents or high-risk alerts near your location.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        } else {
                            incidents.take(2).forEach { incident ->
                                ActivitySummaryRow(
                                    icon = Icons.Filled.History,
                                    accent = if (incident.status == "ACTIVE") BrandEmergency else BrandSuccess,
                                    title = "${incident.triggerType} SOS • ${incident.locationLabel}",
                                    subtitle = "Status: ${incident.status} • ${incident.deliveryStatus}",
                                    onClick = onOpenSos
                                )
                            }
                            if (incidents.isNotEmpty() && communityReports.isNotEmpty()) {
                                HorizontalDivider(color = colors.outlineVariant)
                            }
                            communityReports.take(2).forEach { report ->
                                val severityColor = when (report.severity) {
                                    "HIGH" -> BrandEmergency
                                    "MEDIUM" -> BrandWarning
                                    else -> BrandPrimary
                                }
                                ActivitySummaryRow(
                                    icon = Icons.Filled.Warning,
                                    accent = severityColor,
                                    title = "${report.category.replace('_', ' ')} • ${report.locationLabel.ifBlank { "Nearby Area" }}",
                                    subtitle = report.description,
                                    onClick = onOpenReportsHub
                                )
                            }
                        }
                    }
                }
            }

            // 9. Compact Utilities Row (Mesh Radar, Legal Guides, Offline Simulation)
            item {
                SafeHerCard(
                    modifier = Modifier.widthIn(max = 640.dp),
                    cornerRadius = 20.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                onClick = onOpenMeshRadar,
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_open_mesh_radar_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.BluetoothConnected,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Mesh Radar",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.onSurface,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${meshState.discoveredPeers.size} peer(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = onOpenGuides,
                                shape = RoundedCornerShape(14.dp),
                                color = colors.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_open_guides_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = colors.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Safety Guides",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.onSurface,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "112, 181 & Laws",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Simulate Offline Mesh Mode",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (pendingOfflineCount > 0) {
                                        "$pendingOfflineCount queued SOS packet(s) ready to sync"
                                    } else {
                                        "Test zero-signal BLE/Wi-Fi Direct relay safely"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = simulatedOffline,
                                onCheckedChange = onToggleSimulatedOffline,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = colors.primary
                                ),
                                modifier = Modifier.testTag("home_offline_sim_switch")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun QuickDestinationPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurface,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun DashboardActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ActivitySummaryRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(accent.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

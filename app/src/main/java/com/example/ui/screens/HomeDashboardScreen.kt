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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Traffic
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VolumeUp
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.AiAssessmentState
import com.example.core.HardwareStatus
import com.example.core.MeshEngineState
import com.example.core.VoiceAndTtsAssistant
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.SafeJourneyRecord
import com.example.data.cloud.TrustedGuardian
import com.example.data.cloud.UserProfile
import com.example.data.local.IndiaSafetyDirectory
import com.example.data.local.SecurityPreferences
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerBrandMark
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
import com.example.ui.theme.CommunityBlue
import com.example.ui.theme.CommunityBlueSoft
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.LavenderSurfaceTint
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
import com.example.viewmodel.ActiveSosState
import java.util.Calendar

@Composable
fun HomeDashboardScreen(
    isHindi: Boolean,
    languageCode: String = if (isHindi) "hi" else "en",
    prefs: SecurityPreferences = SecurityPreferences(),
    journeys: List<SafeJourneyRecord> = emptyList(),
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

    val firstName = profile?.fullName?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Sarah"
    val greetingPrefix = remember(languageCode) {
        when (languageCode) {
            "hi" -> "नमस्ते"
            "gu" -> "નમસ્તે"
            else -> {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                when {
                    hour < 12 -> "Good Morning"
                    hour < 17 -> "Good Afternoon"
                    else -> "Good Evening"
                }
            }
        }
    }

    val computedSafetyScore = remember(communityReports.size, activeSos.active, hardware.online) {
        val base = 91 - (communityReports.count { it.severity == "HIGH" } * 3) - (if (!hardware.online) 4 else 0)
        if (activeSos.active) 48 else base.coerceIn(68, 96)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LavenderCanvas)
    ) {
        SafeHerSoftBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        // 1. Top Header Bar matching Image 6 (Brand Mark left, Notification Bell + Avatar right)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SafeHerBrandMark()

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

                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(LavenderSurfaceTint)
                            .border(2.dp, VioletGlow, CircleShape)
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_avatar_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!profile?.photoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.photoUri,
                                contentDescription = "Open Profile",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = "Open Profile",
                                tint = RoyalViolet,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Greeting + Inline Protection Status matching Image 6
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "$greetingPrefix, $firstName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MidnightIndigo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (activeSos.active) Icons.Filled.Warning
                            else if (!hardware.online) Icons.Filled.WifiOff
                            else Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = if (activeSos.active) SosCrimson
                            else if (!hardware.online) AmberWarn
                            else SafeEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                activeSos.active -> if (isHindi) "आपातकालीन SOS सक्रिय" else "Emergency SOS Active"
                                !hardware.online -> if (isHindi) "ऑफ़लाइन मेश तैयार" else "Offline Mesh Protected"
                                else -> if (isHindi) "आप सुरक्षित हैं" else "You're Protected"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = when {
                                activeSos.active -> SosCrimson
                                !hardware.online -> AmberWarn
                                else -> SafeEmerald
                            }
                        )
                    }
                }

                StatusPill(
                    text = "${hardware.batteryPercent}%",
                    containerColor = if (hardware.lowBatteryWarning) SosCrimsonSoft else CardWhite,
                    contentColor = if (hardware.lowBatteryWarning) SosCrimson else MidnightIndigo,
                    icon = if (hardware.lowBatteryWarning) Icons.Filled.BatteryAlert else Icons.Filled.BatteryChargingFull
                )
            }
        }

        // 2B. Destination Search + Voice Assistant + Quick Navigation Shortcuts (Home / Work / Police / Hospital)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SafeHerTextField(
                        value = quickSearchQuery,
                        onValueChange = { quickSearchQuery = it },
                        placeholder = when (languageCode) {
                            "hi" -> "कहाँ जाना है? सुरक्षित मार्ग खोजें..."
                            "gu" -> "ક્યાં જવું છે? સુરક્ષિત માર્ગ શોધો..."
                            else -> "Search destination for AI safe route..."
                        },
                        leadingIcon = Icons.Filled.Search,
                        trailingContent = {
                            IconButton(
                                onClick = {
                                    if (quickSearchQuery.isNotBlank()) {
                                        onQuickNavigateDestination(quickSearchQuery)
                                    } else {
                                        try {
                                            voiceLauncher.launch(
                                                VoiceAndTtsAssistant.buildSpeechRecognitionIntent(
                                                    languageCode = languageCode,
                                                    prompt = "Say destination or 'Help' for Voice SOS"
                                                )
                                            )
                                        } catch (_: Exception) {
                                            onOpenMapJourney()
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("home_voice_search_button")
                            ) {
                                Icon(
                                    imageVector = if (quickSearchQuery.isNotBlank()) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.Filled.Mic,
                                    contentDescription = "Voice Search or Navigate",
                                    tint = RoyalViolet
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_destination_search_input")
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        QuickNavChip(
                            icon = Icons.Filled.Home,
                            label = "Home",
                            onClick = { onQuickNavigateDestination(prefs.homeLocation) }
                        )
                    }
                    item {
                        QuickNavChip(
                            icon = Icons.Filled.Work,
                            label = "Work",
                            onClick = { onQuickNavigateDestination(prefs.workLocation) }
                        )
                    }
                    item {
                        QuickNavChip(
                            icon = Icons.Filled.LocalPolice,
                            label = "Nearest Police",
                            onClick = { onQuickNavigateDestination("Sector 7 Women's Police Station") }
                        )
                    }
                    item {
                        QuickNavChip(
                            icon = Icons.Filled.LocalHospital,
                            label = "Hospital",
                            onClick = { onQuickNavigateDestination("Civil General Hospital Emergency") }
                        )
                    }
                }
            }
        }

        // Active SOS Urgent Alert Strip (when active)
        if (activeSos.active) {
            item {
                Surface(
                    onClick = onOpenSos,
                    shape = RoundedCornerShape(18.dp),
                    color = SosCrimson,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .testTag("home_active_sos_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "आपातकालीन SOS प्रसारण जारी है" else "EMERGENCY SOS BROADCASTING",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White
                            )
                            Text(
                                text = "${activeSos.packetId} • ${activeSos.meshHops} mesh hop(s) • Tap to manage",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // 3. Signature Safety Status Hero Card matching Image 6
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = SafeHerPrimaryGradient
                            )
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White.copy(alpha = 0.22f))
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = "Safety Status Shield",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }

                            Spacer(Modifier.width(14.dp))

                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = if (isHindi) "सुरक्षा स्थिति" else "Safety Status",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Text(
                                    text = if (activeSos.active) "Alert Mode" else if (isHindi) "सुरक्षित" else "Protected",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White
                                )
                                Text(
                                    text = "Current Area Safety Score",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)) {
                                            append("$computedSafetyScore")
                                        }
                                        withStyle(SpanStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)) {
                                            append("/100")
                                        }
                                    },
                                    color = Color.White
                                )
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color.White.copy(alpha = 0.20f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (computedSafetyScore >= 80) Color(0xFF4ADE80) else Color(0xFFFBBF24))
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = if (computedSafetyScore >= 80) "Very Safe" else "Stay Alert",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = Color.White.copy(alpha = 0.18f))
                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = hardware.locationLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.94f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onRefreshLocation)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("home_refresh_gps_button"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Updated now",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh GPS",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Centerpiece Circular Emergency SOS Hub matching Image 6
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Subtle dashed connector curves linking Call Police <-> Emergency SOS <-> Alert Guardians
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                        val leftPath = Path().apply {
                            moveTo(size.width * 0.22f, size.height * 0.44f)
                            quadraticTo(size.width * 0.30f, size.height * 0.44f, size.width * 0.36f, size.height * 0.50f)
                        }
                        val rightPath = Path().apply {
                            moveTo(size.width * 0.78f, size.height * 0.44f)
                            quadraticTo(size.width * 0.70f, size.height * 0.44f, size.width * 0.64f, size.height * 0.50f)
                        }
                        drawPath(leftPath, color = VioletGlow, style = Stroke(width = 3f, pathEffect = dash))
                        drawPath(rightPath, color = VioletGlow, style = Stroke(width = 3f, pathEffect = dash))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Satellite: Call Police (112)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onDialNumber("112") }
                                .padding(6.dp)
                                .testTag("home_quick_call_police")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = CardWhite,
                                border = BorderStroke(1.dp, CardBorderLavender),
                                shadowElevation = 3.dp,
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = "Call Police 112",
                                        tint = RoyalViolet,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isHindi) "पुलिस 112" else "Call Police",
                                style = MaterialTheme.typography.labelMedium,
                                color = MidnightIndigo
                            )
                        }

                        // Center Focal Point: Circular Emergency SOS Shield
                        Box(
                            modifier = Modifier
                                .size(156.dp)
                                .clip(CircleShape)
                                .background(
                                    if (activeSos.active) SosCrimson.copy(alpha = 0.14f)
                                    else RoyalViolet.copy(alpha = 0.08f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(134.dp)
                                    .shadow(
                                        elevation = 10.dp,
                                        shape = CircleShape,
                                        spotColor = if (activeSos.active) SosCrimson else RoyalViolet
                                    )
                                    .clip(CircleShape)
                                    .background(CardWhite)
                                    .padding(5.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.verticalGradient(
                                            if (activeSos.active) listOf(SosCrimson, Color(0xFFB91C1C))
                                            else listOf(RoyalVioletLight, RoyalViolet)
                                        )
                                    )
                                    .clickable(onClick = onOpenSos)
                                    .testTag("home_center_sos_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(2.dp, Color.White, RoundedCornerShape(14.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "SOS",
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = if (activeSos.active) "SOS Active" else "Emergency\nSOS",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        lineHeight = 16.sp,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                }
                            }
                        }

                        // Right Satellite: Alert Guardians
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenGuardians)
                                .padding(6.dp)
                                .testTag("home_quick_alert_guardians")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = CardWhite,
                                border = BorderStroke(1.dp, CardBorderLavender),
                                shadowElevation = 3.dp,
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Groups,
                                        contentDescription = "Alert Guardians",
                                        tint = RoyalViolet,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isHindi) "अभिभावक" else "Alert Guardians",
                                style = MaterialTheme.typography.labelMedium,
                                color = MidnightIndigo
                            )
                        }
                    }
                }
                Text(
                    text = if (isHindi) "तत्काल सहायता के लिए एक बार दबाएं" else "Press once for emergency assistance",
                    style = MaterialTheme.typography.labelMedium,
                    color = RoyalViolet
                )
            }
        }

        // 5. 2x2 Quick Action Cards matching Image 6 exactly
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeQuickActionCard(
                        icon = Icons.Filled.Route,
                        title = if (isHindi) "यात्रा शुरू करें" else "Start Journey",
                        subtitle = "Track your journey safely",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_start_journey_button"),
                        onClick = onOpenMapJourney
                    )
                    HomeQuickActionCard(
                        icon = Icons.Filled.Map,
                        title = if (isHindi) "सुरक्षित मार्ग" else "Safe Routes",
                        subtitle = "Find safer routes nearby",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_routes"),
                        onClick = onOpenMapJourney
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeQuickActionCard(
                        icon = Icons.Filled.Warning,
                        title = if (isHindi) "कम्युनिटी रिपोर्ट" else "Community Reports",
                        subtitle = "${communityReports.size} live safety reports",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_reports"),
                        onClick = onOpenReportsHub
                    )
                    HomeQuickActionCard(
                        icon = Icons.Filled.FolderSpecial,
                        title = if (isHindi) "एविडेंस वॉल्ट" else "Evidence Vault",
                        subtitle = "$evidenceCount encrypted items",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tile_vault"),
                        onClick = onOpenVault
                    )
                }
            }
        }

        // 6. Active / No Active Journey Card matching Image 6
        item {
            SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                if (activeJourney.active) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LavenderIconBadge(icon = Icons.Filled.DirectionsWalk, tint = SafeEmerald, containerColor = SafeEmeraldSoft)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Journey In Progress",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MidnightIndigo
                                    )
                                    Text(
                                        text = "${activeJourney.destinationLabel} • ETA ${activeJourney.etaRemainingMin} min",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateLavender
                                    )
                                }
                            }
                            StatusPill("LIVE", SosCrimsonSoft, SosCrimson)
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onConfirmCheckIn,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("home_journey_checkin_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SafeEmerald)
                            ) {
                                Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (activeJourney.checkInDue) "Check-In NOW" else "I'm Safe")
                            }
                            SafeHerOutlinedButton(
                                text = "Live Map",
                                onClick = onOpenMapJourney,
                                borderColor = RoyalViolet,
                                contentColor = RoyalViolet,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(LavenderMist),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DirectionsWalk,
                                contentDescription = null,
                                tint = RoyalViolet,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "कोई सक्रिय यात्रा नहीं" else "No Active Journey",
                                style = MaterialTheme.typography.titleMedium,
                                color = MidnightIndigo
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Start a safe journey to enable real-time route & guardian protection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateLavender
                            )
                            Spacer(Modifier.height(10.dp))
                            VioletGradientButton(
                                text = "Start Safe Journey",
                                trailingArrow = true,
                                onClick = onOpenMapJourney,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            )
                        }
                    }
                }
            }
        }

        // 7. Nearby Safety Updates + Community Safety Score Split Card matching Image 6
        item {
            SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHindi) "निकटतम सुरक्षा अपडेट" else "Nearby Safety Updates",
                            style = MaterialTheme.typography.titleMedium,
                            color = MidnightIndigo
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenReportsHub)
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("View Details", style = MaterialTheme.typography.labelMedium, color = RoyalViolet)
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = RoyalViolet,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left: Compact recent incident bullets
                        Column(
                            modifier = Modifier.weight(1.25f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (communityReports.isEmpty()) {
                                NearbyUpdateRow(
                                    icon = Icons.Filled.Lightbulb,
                                    tint = AmberWarn,
                                    bg = AmberWarnSoft,
                                    title = "Street Light Check",
                                    meta = "Main Corridor • Monitored"
                                )
                                NearbyUpdateRow(
                                    icon = Icons.Filled.Warning,
                                    tint = SosCrimson,
                                    bg = SosCrimsonSoft,
                                    title = "Community Watch",
                                    meta = "No high-risk alerts nearby"
                                )
                                NearbyUpdateRow(
                                    icon = Icons.Filled.Traffic,
                                    tint = CommunityBlue,
                                    bg = CommunityBlueSoft,
                                    title = "Safe Transit Active",
                                    meta = "Well-lit metro routes ready"
                                )
                            } else {
                                communityReports.take(3).forEach { rep ->
                                    val (ic, fg, bg) = when (rep.severity) {
                                        "HIGH" -> Triple(Icons.Filled.Warning, SosCrimson, SosCrimsonSoft)
                                        "MEDIUM" -> Triple(Icons.Filled.Lightbulb, AmberWarn, AmberWarnSoft)
                                        else -> Triple(Icons.Filled.VerifiedUser, SafeEmerald, SafeEmeraldSoft)
                                    }
                                    NearbyUpdateRow(
                                        icon = ic,
                                        tint = fg,
                                        bg = bg,
                                        title = rep.category.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                                        meta = rep.locationLabel
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(110.dp)
                                .background(CardBorderLavender)
                        )

                        // Right: Community Safety Score + Sparkline
                        Column(
                            modifier = Modifier.weight(0.95f),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = "Community Score",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateLavender
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = MidnightIndigo)) {
                                        append("$computedSafetyScore")
                                    }
                                    withStyle(SpanStyle(fontSize = 12.sp, color = SlateLavender)) {
                                        append("/100")
                                    }
                                }
                            )
                            Spacer(Modifier.height(4.dp))
                            StatusPill(
                                text = if (computedSafetyScore >= 80) "Very Safe" else "Moderate",
                                containerColor = SafeEmeraldSoft,
                                contentColor = SafeEmerald,
                                icon = Icons.Filled.CheckCircle
                            )
                            Spacer(Modifier.height(8.dp))
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                            ) {
                                val pts = listOf(0.75f, 0.55f, 0.62f, 0.35f, 0.48f, 0.16f)
                                val path = Path()
                                pts.forEachIndexed { idx, ny ->
                                    val x = size.width * (idx / (pts.lastIndex.toFloat()))
                                    val y = size.height * ny
                                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                }
                                drawPath(
                                    path = path,
                                    color = RoyalViolet,
                                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 8. Offline Mesh & Zero-Signal Relay Card (Preserving core offline innovation cleanly)
        item {
            SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LavenderIconBadge(
                            icon = Icons.Filled.BluetoothConnected,
                            tint = if (simulatedOffline) AmberWarn else RoyalViolet,
                            containerColor = if (simulatedOffline) AmberWarnSoft else LavenderSurfaceTint
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (isHindi) "ऑफ़लाइन मेश (बिना नेटवर्क मोड)" else "Offline Mesh Mode (Zero Signal)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MidnightIndigo
                            )
                            Text(
                                text = if (pendingOfflineCount > 0) {
                                    "$pendingOfflineCount packet(s) queued • ${meshState.discoveredPeers.size} BLE/Wi-Fi peer(s)"
                                } else {
                                    "${meshState.discoveredPeers.size} BLE/Wi-Fi relay peer(s) • Auto-sync ready"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateLavender
                            )
                        }
                        Switch(
                            checked = simulatedOffline,
                            onCheckedChange = onToggleSimulatedOffline,
                            modifier = Modifier.testTag("home_offline_mode_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AmberWarn
                            )
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SafeHerOutlinedButton(
                            text = "Open Mesh Radar",
                            icon = Icons.Filled.BluetoothConnected,
                            onClick = onOpenMeshRadar,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("home_tile_mesh")
                        )
                        SafeHerOutlinedButton(
                            text = "Safety Guides",
                            icon = Icons.Filled.MenuBook,
                            onClick = onOpenGuides,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("home_tile_guides")
                        )
                    }
                }
            }
        }

        // 9. AI Safety Monitor Card (Clean Material 3 advisory card)
        item {
            SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LavenderIconBadge(
                                icon = Icons.Filled.AutoAwesome,
                                tint = Color.White,
                                containerColor = RoyalViolet
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (isHindi) "SafeHer AI सुरक्षा मॉनिटर" else "SafeHer AI Monitor",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MidnightIndigo
                                )
                                Text(
                                    text = "Situational risk check & false-alarm guard",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateLavender
                                )
                            }
                        }
                        TextButton(
                            onClick = { onRunAiCheck(null) },
                            modifier = Modifier.testTag("home_run_ai_scan_button")
                        ) {
                            Text(if (isHindi) "जाँच करें" else "Scan Now", color = RoyalViolet)
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    when (aiState) {
                        is AiAssessmentState.Idle -> {
                            Text(
                                text = "Run an advisory safety scan using route lighting, time, battery, and local reports. Works online via AI Logic and locally offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateLavender
                            )
                        }

                        is AiAssessmentState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = RoyalViolet
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Analyzing location, lighting & safety context...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateLavender
                                )
                            }
                        }

                        is AiAssessmentState.Error -> {
                            Surface(
                                color = SosCrimsonSoft,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = aiState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SosCrimson,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        is AiAssessmentState.Success -> {
                            val a = aiState.assessment
                            val (pillBg, pillFg) = when (a.riskLevel) {
                                "ELEVATED" -> SosCrimsonSoft to SosCrimson
                                "MODERATE" -> AmberWarnSoft to AmberWarn
                                else -> SafeEmeraldSoft to SafeEmerald
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill("Score ${a.safetyScore}/100", pillBg, pillFg)
                                    StatusPill("AI ${a.aiConfidenceScore}%", LavenderSurfaceTint, RoyalViolet)
                                    if (a.offlineMode) {
                                        StatusPill("Offline", AmberWarnSoft, AmberWarn)
                                    }
                                }
                                IconButton(
                                    onClick = { onSpeakGuidance("${a.advisorySummary} ${a.routeInsight}") },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Filled.VolumeUp, contentDescription = "Read AI guidance aloud", tint = RoyalViolet, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(a.advisorySummary, style = MaterialTheme.typography.bodyMedium, color = MidnightIndigo)
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill("Light ${a.lightingScore}%", LavenderMist, MidnightIndigo)
                                StatusPill("Crowd ${a.crowdScore}%", LavenderMist, MidnightIndigo)
                                StatusPill("Traffic ${a.trafficScore}%", LavenderMist, MidnightIndigo)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Weather: ${a.weatherRiskLabel} • Road: ${a.roadConditionLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateLavender
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Explainable AI: ${a.routeInsight}",
                                style = MaterialTheme.typography.bodySmall,
                                color = RoyalViolet,
                                fontWeight = FontWeight.Medium
                            )
                            if (a.explainableFactors.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                                a.explainableFactors.take(3).forEach { factor ->
                                    Text("✓ $factor", style = MaterialTheme.typography.labelSmall, color = SlateLavender)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            a.recommendedActions.forEach { act ->
                                Text("• $act", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                            }
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = LavenderMist,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CardBorderLavender),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("False-Alarm Check", style = MaterialTheme.typography.labelSmall, color = RoyalViolet)
                                        Text(a.falseAlarmCheckQuestion, style = MaterialTheme.typography.bodySmall, color = MidnightIndigo)
                                    }
                                    TextButton(onClick = onDismissFalseAlarm) {
                                        Text("I'm Safe", color = SafeEmerald)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    VioletGradientButton(
                        text = if (isHindi) "AI सुरक्षा सहायक से पूछें" else "Ask AI Safety Assistant",
                        icon = Icons.Filled.AutoAwesome,
                        onClick = onOpenAiAssistant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_open_ai_assistant_button")
                    )
                    Spacer(Modifier.height(8.dp))
                    SafeHerOutlinedButton(
                        text = "Test Voice Distress Cue (\"Help me / Bachao\")",
                        icon = Icons.Filled.Mic,
                        onClick = { onRunAiCheck("Help me / Bachao") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("home_voice_distress_test_button")
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Advisory AI assists user awareness and never independently determines a crime has occurred.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateLavender
                    )
                }
            }
        }

        // 10. Recent Journeys & Favorite Routes Strip
        if (journeys.isNotEmpty() || prefs.favoriteRoutes.isNotEmpty()) {
            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LavenderIconBadge(icon = Icons.Filled.History, sizeDp = 34, cornerRadiusDp = 10)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (isHindi) "हाल की यात्राएँ" else "Recent & Favorite Journeys",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MidnightIndigo
                                )
                            }
                            TextButton(onClick = onOpenMapJourney) {
                                Text("Plan Route", color = RoyalViolet)
                            }
                        }
                        if (journeys.isNotEmpty()) {
                            journeys.take(3).forEachIndexed { idx, j ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onQuickNavigateDestination(j.destinationLabel) }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Route, null, tint = RoyalViolet, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(j.destinationLabel, style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                                        Text(
                                            text = "${j.routeType.replace('_', ' ')} • ${j.etaMinutes} min • ${j.status}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateLavender
                                        )
                                    }
                                    StatusPill(
                                        text = "${j.safetyScore}/100",
                                        containerColor = if (j.safetyScore >= 80) SafeEmeraldSoft else AmberWarnSoft,
                                        contentColor = if (j.safetyScore >= 80) SafeEmerald else AmberWarn
                                    )
                                }
                                if (idx < journeys.take(3).lastIndex) {
                                    HorizontalDivider(color = CardBorderLavender.copy(alpha = 0.5f))
                                }
                            }
                        } else {
                            prefs.favoriteRoutes.take(3).forEach { fav ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onQuickNavigateDestination(fav) }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.LocationOn, null, tint = RoyalViolet, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(fav, style = MaterialTheme.typography.titleSmall, color = MidnightIndigo, modifier = Modifier.weight(1f))
                                    Text("Go ->", style = MaterialTheme.typography.labelMedium, color = RoyalViolet)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 11. India Offline Helplines Strip
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isHindi) "आपातकालीन हेल्पलाइन (ऑफ़लाइन)" else "India Emergency Helplines",
                        style = MaterialTheme.typography.titleMedium,
                        color = MidnightIndigo
                    )
                    TextButton(onClick = onOpenGuides) {
                        Text(if (isHindi) "सभी देखें" else "Directory", color = RoyalViolet)
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(IndiaSafetyDirectory.helplines.take(5)) { line ->
                        Surface(
                            onClick = { onDialNumber(line.number) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (line.number == "112") SosCrimsonSoft else CardWhite,
                            border = BorderStroke(
                                1.dp,
                                if (line.number == "112") SosCrimson.copy(alpha = 0.30f) else CardBorderLavender
                            ),
                            modifier = Modifier
                                .width(142.dp)
                                .testTag("helpline_${line.number}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = line.number,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = if (line.number == "112") SosCrimson else RoyalViolet
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = "Call ${line.number}",
                                        tint = if (line.number == "112") SosCrimson else RoyalViolet,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (isHindi) line.titleHi else line.titleEn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MidnightIndigo,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun QuickNavChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorderLavender)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = RoyalViolet, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MidnightIndigo)
        }
    }
}

@Composable
private fun HomeQuickActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorderLavender),
        shadowElevation = 1.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LavenderIconBadge(icon = icon, sizeDp = 42, cornerRadiusDp = 12)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MidnightIndigo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateLavender,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = RoyalViolet.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun NearbyUpdateRow(
    icon: ImageVector,
    tint: Color,
    bg: Color,
    title: String,
    meta: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MidnightIndigo,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = SlateLavender,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

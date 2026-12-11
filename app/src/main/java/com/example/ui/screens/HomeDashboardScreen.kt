package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.HardwareStatus
import com.example.core.MeshEngineState
import com.example.data.cloud.UserProfile
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerSectionHeader
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandEmergencyDark
import com.example.ui.theme.BrandEmergencySoft
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandPrimaryDark
import com.example.ui.theme.BrandPrimarySoft
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandSuccessDark
import com.example.ui.theme.BrandSuccessSoft
import com.example.viewmodel.ActiveJourneyUiState
import com.example.viewmodel.ActiveSosState
import com.example.viewmodel.CloudSyncMode
import com.example.viewmodel.CloudSyncStatus
import com.example.viewmodel.resolveDisplayName
import java.util.Calendar

private data class QuickFeatureCardData(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badge: String? = null,
    val tag: String,
    val onClick: () -> Unit
)

/**
 * Clean, minimal SafeHer Home screen:
 * - Personalized greeting, profile avatar, notification bell
 * - Single concise Safety Status card (remains calm & neutral during discreet Duress SOS)
 * - Prominent Emergency SOS button
 * - Destination search input routing into Safe Routes
 * - 7 clean Quick-Access Feature Cards navigating to dedicated screens
 */
@Composable
fun HomeDashboardScreen(
    userProfile: UserProfile?,
    hardwareStatus: HardwareStatus,
    meshState: MeshEngineState,
    activeSos: ActiveSosState,
    activeJourney: ActiveJourneyUiState,
    guardiansCount: Int,
    unreadAlertsCount: Int,
    safetyScore: Int,
    onTriggerSos: () -> Unit,
    onOpenSosScreen: () -> Unit,
    onSearchDestination: (String) -> Unit,
    onOpenSafeRoutes: () -> Unit,
    onOpenSafetyScore: () -> Unit,
    onOpenLiveTracking: () -> Unit,
    onOpenEmergencyContacts: () -> Unit,
    onOpenIncidentReporting: () -> Unit,
    onOpenOfflineEmergency: () -> Unit,
    onOpenNearbySafePlaces: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenNotifications: () -> Unit,
    downloadedMapsCount: Int = 0,
    onOpenOfflineMaps: () -> Unit = {},
    languageCode: String = "en",
    cloudSyncStatus: CloudSyncStatus = CloudSyncStatus(),
    pendingOfflineSyncCount: Int = 0,
    isLocalOfflineMode: Boolean = false,
    onRetryCloudSync: () -> Unit = {}
) {
    val isHindi = languageCode == "hi"
    val isGujarati = languageCode == "gu"
    val resolvedName = resolveDisplayName(
        explicitName = userProfile?.fullName.orEmpty(),
        email = userProfile?.email.orEmpty(),
        isCloudSignedIn = !isLocalOfflineMode
    )
    val firstName = resolvedName
        .trim()
        .substringBefore(" ")
        .ifBlank { resolvedName }
    val initials = firstName.take(1).uppercase().ifBlank { "S" }

    val greeting = remember(languageCode) {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> when {
                isHindi -> "सुप्रभात"
                isGujarati -> "શુભ સવાર"
                else -> "Good morning"
            }
            in 12..16 -> when {
                isHindi -> "नमस्ते"
                isGujarati -> "શુભ બપોર"
                else -> "Good afternoon"
            }
            in 17..20 -> when {
                isHindi -> "शुभ संध्या"
                isGujarati -> "શુભ સાંજ"
                else -> "Good evening"
            }
            else -> when {
                isHindi -> "रात में सुरक्षित रहें"
                isGujarati -> "રાત્રે સુરક્ષિત રહો"
                else -> "Stay safe tonight"
            }
        }
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }

    // Discreet Duress SOS must look completely calm and non-alarming on Home
    val visibleEmergency = activeSos.active && !activeSos.discreetMode
    val activeRelaysCount = meshState.detectedRelays.size

    val quickFeatures = remember(
        safetyScore,
        activeJourney.active,
        guardiansCount,
        meshState.relayOptInEnabled,
        activeRelaysCount,
        downloadedMapsCount
    ) {
        listOf(
            QuickFeatureCardData(
                title = "Safe Route Navigation",
                subtitle = "Lit & safer corridors",
                icon = Icons.Filled.Directions,
                tag = "card_safe_routes",
                onClick = onOpenSafeRoutes
            ),
            QuickFeatureCardData(
                title = "Safety Score",
                subtitle = "$safetyScore / 100 area index",
                icon = Icons.Filled.GppGood,
                tag = "card_safety_score",
                onClick = onOpenSafetyScore
            ),
            QuickFeatureCardData(
                title = "Live Tracking",
                subtitle = if (activeJourney.active) "Journey active" else "Share live location",
                icon = Icons.Filled.MyLocation,
                badge = if (activeJourney.active) "LIVE" else null,
                tag = "card_live_tracking",
                onClick = onOpenLiveTracking
            ),
            QuickFeatureCardData(
                title = "Emergency Contacts",
                subtitle = if (guardiansCount == 0) "Add trusted circle" else "$guardiansCount contact(s)",
                icon = Icons.Filled.Contacts,
                tag = "card_emergency_contacts",
                onClick = onOpenEmergencyContacts
            ),
            QuickFeatureCardData(
                title = "Incident Reporting",
                subtitle = "Report & view alerts",
                icon = Icons.Filled.ReportProblem,
                tag = "card_incident_reporting",
                onClick = onOpenIncidentReporting
            ),
            QuickFeatureCardData(
                title = "Offline Emergency Mode",
                subtitle = if (meshState.relayOptInEnabled) "BLE relay active" else "BLE & offline queue",
                icon = Icons.AutoMirrored.Filled.BluetoothSearching,
                badge = if (activeRelaysCount > 0) "$activeRelaysCount" else null,
                tag = "card_offline_emergency",
                onClick = onOpenOfflineEmergency
            ),
            QuickFeatureCardData(
                title = "Offline Maps",
                subtitle = if (downloadedMapsCount > 0) "$downloadedMapsCount area(s) saved" else "Download maps for zero-net",
                icon = Icons.Filled.Map,
                badge = if (downloadedMapsCount > 0) "$downloadedMapsCount" else null,
                tag = "card_offline_maps",
                onClick = onOpenOfflineMaps
            ),
            QuickFeatureCardData(
                title = "Nearby Safe Places",
                subtitle = "Police, hospitals, 24/7",
                icon = Icons.Filled.LocalHospital,
                tag = "card_nearby_safe_places",
                onClick = onOpenNearbySafePlaces
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_dashboard_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Minimal Top Bar: Greeting + Avatar + Notifications
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(BrandPrimaryDark)
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_profile_avatar"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = firstName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .testTag("home_notifications_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = "Notifications",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (unreadAlertsCount > 0 && !activeSos.discreetMode) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(BrandEmergency)
                        )
                    }
                }
            }
        }

        // 2. Single Concise Safety Status Card (calm/neutral if Discreet Duress SOS is active)
        item {
            val statusBg = if (visibleEmergency) BrandEmergencySoft else MaterialTheme.colorScheme.surfaceVariant
            val statusBorder = if (visibleEmergency) BrandEmergency.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
            val badgeBg = if (visibleEmergency) BrandEmergency else BrandSuccessSoft
            val badgeFg = if (visibleEmergency) Color.White else BrandSuccessDark

            SafeHerCard(
                containerColor = statusBg,
                borderColor = statusBorder,
                elevation = 2.dp,
                modifier = Modifier
                    .clickable(onClick = if (visibleEmergency) onOpenSosScreen else onOpenSafetyScore)
                    .testTag("home_safety_status_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (visibleEmergency) Icons.Filled.Warning else Icons.Filled.Shield,
                            contentDescription = "Safety status",
                            tint = badgeFg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (visibleEmergency) {
                                when {
                                    isHindi -> "आपातकालीन अलर्ट सक्रिय"
                                    isGujarati -> "કટોકટી એલર્ટ સક્રિય"
                                    else -> "Emergency Alert Active"
                                }
                            } else {
                                when {
                                    isHindi -> "आप सुरक्षित हैं"
                                    isGujarati -> "તમે સુરક્ષિત છો"
                                    else -> "You are protected"
                                }
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (visibleEmergency) BrandEmergencyDark else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (visibleEmergency) {
                                "Tap to open SOS status & PIN controls"
                            } else {
                                val net = if (hardwareStatus.online) "Online" else "Offline BLE Ready"
                                val loc = if (hardwareStatus.locationAvailable) {
                                    hardwareStatus.locationLabel
                                } else {
                                    "Location permission needed"
                                }
                                "$net • $loc"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2b. Subtle, non-intrusive Cloud Sync Status indicator (shown ONLY when relevant, never during discreet Duress SOS)
        val showSyncNotice = !activeSos.discreetMode && !isLocalOfflineMode && (
            cloudSyncStatus.mode == CloudSyncMode.SYNCING ||
                cloudSyncStatus.mode == CloudSyncMode.PERMISSION_ERROR ||
                cloudSyncStatus.mode == CloudSyncMode.AUTH_REQUIRED ||
                cloudSyncStatus.mode == CloudSyncMode.TRANSIENT_ERROR ||
                (!hardwareStatus.online && pendingOfflineSyncCount > 0)
            )
        if (showSyncNotice) {
            item {
                val isErrorNotice = cloudSyncStatus.mode == CloudSyncMode.PERMISSION_ERROR ||
                    cloudSyncStatus.mode == CloudSyncMode.AUTH_REQUIRED
                val noticeBg = if (isErrorNotice) {
                    BrandEmergencySoft.copy(alpha = 0.7f)
                } else {
                    BrandPrimarySoft.copy(alpha = 0.7f)
                }
                val noticeFg = if (isErrorNotice) BrandEmergencyDark else BrandPrimaryDark
                val noticeText = when {
                    !hardwareStatus.online && pendingOfflineSyncCount > 0 ->
                        "$pendingOfflineSyncCount safety item(s) saved locally · Will sync when online"
                    cloudSyncStatus.mode == CloudSyncMode.SYNCING ->
                        "Syncing safety data..."
                    !cloudSyncStatus.message.isNullOrBlank() ->
                        cloudSyncStatus.message
                    else -> "Cloud sync paused"
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = noticeBg,
                    border = BorderStroke(1.dp, noticeFg.copy(alpha = 0.22f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_cloud_sync_status_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = when {
                                    !hardwareStatus.online -> Icons.Filled.CloudOff
                                    cloudSyncStatus.mode == CloudSyncMode.SYNCING -> Icons.Filled.Sync
                                    else -> Icons.Filled.Refresh
                                },
                                contentDescription = "Cloud sync status",
                                tint = noticeFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = noticeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = noticeFg,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (cloudSyncStatus.canRetry && hardwareStatus.online) {
                            TextButton(
                                onClick = onRetryCloudSync,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("home_cloud_sync_retry_button")
                            ) {
                                Text(
                                    text = "Retry",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = noticeFg
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Prominent Emergency SOS Action Button
        item {
            Button(
                onClick = {
                    if (visibleEmergency) onOpenSosScreen() else onTriggerSos()
                },
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandEmergency,
                    contentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("home_sos_primary_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = "Emergency SOS",
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (visibleEmergency) {
                        when {
                            isHindi -> "सक्रिय आपातकालीन SOS खोलें"
                            isGujarati -> "સક્રિય કટોકટી SOS ખોલો"
                            else -> "Open Active Emergency SOS"
                        }
                    } else {
                        when {
                            isHindi -> "आपातकालीन SOS"
                            isGujarati -> "કટોકટી SOS"
                            else -> "Emergency SOS"
                        }
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // 4. Destination Search Input -> Routes directly into Safe Routes
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = when {
                            isHindi -> "आप कहाँ जा रही हैं? सुरक्षित मार्ग खोजें"
                            isGujarati -> "તમે ક્યાં જઈ રહ્યા છો? સુરક્ષિત માર્ગ શોધો"
                            else -> "Where are you heading? Search safe routes"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "Search destination",
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .clickable {
                                    val target = searchQuery.trim()
                                    if (target.isNotEmpty()) {
                                        onSearchDestination(target)
                                    }
                                }
                                .testTag("home_search_go_button")
                        ) {
                            Text(
                                text = "Go",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (searchQuery.isNotBlank()) {
                            onSearchDestination(searchQuery.trim())
                        } else {
                            onOpenSafeRoutes()
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_destination_search")
            )
        }

        // 5. Quick-Access Feature Grid (Clean Feature Cards, 2 Columns)
        item {
            SafeHerSectionHeader(
                title = when {
                    isHindi -> "सुरक्षा उपकरण"
                    isGujarati -> "સુરક્ષા સાધનો"
                    else -> "Safety Tools"
                }
            )
        }

        val rows = quickFeatures.chunked(2)
        items(rows.size) { rowIdx ->
            val pair = rows[rowIdx]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { card ->
                    QuickFeatureTile(
                        item = card,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickFeatureTile(
    item: QuickFeatureCardData,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = item.onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 2.dp,
        modifier = modifier
            .height(126.dp)
            .testTag(item.tag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BrandPrimarySoft)
                        .border(1.dp, BrandPrimary.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = item.title,
                        tint = BrandPrimaryDark,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (!item.badge.isNullOrBlank()) {
                    Surface(
                        color = BrandPrimaryDark,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = item.badge,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.HardwareStatus
import com.example.data.cloud.LiveLocationShare
import com.example.data.cloud.SafeJourneyRecord
import com.example.data.cloud.TrustedGuardian
import com.example.ui.components.SafeHerCard
import com.example.ui.theme.BrandPrimaryDark
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandSuccessDark
import com.example.ui.theme.BrandSuccessSoft
import com.example.ui.theme.BrandWarningDark
import com.example.ui.theme.BrandWarningSoft
import com.example.ui.theme.SosCrimson
import com.example.viewmodel.ActiveJourneyUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveTrackingScreen(
    hardwareStatus: HardwareStatus,
    activeJourney: ActiveJourneyUiState,
    guardians: List<TrustedGuardian>,
    myLocationShare: LiveLocationShare?,
    incomingLocationShares: List<LiveLocationShare>,
    onStartLiveCloudShare: (recipientEmails: List<String>, durationMinutes: Long) -> Unit,
    onStopLiveCloudShare: () -> Unit,
    onToggleGuardianLiveShare: (TrustedGuardian, Boolean) -> Unit,
    onShareLiveLocationIntent: () -> Unit,
    onOpenEmergencyContacts: () -> Unit,
    onBack: () -> Unit,
    onRevokeRecipientEmail: (String) -> Unit = {},
    journeyHistory: List<SafeJourneyRecord> = emptyList(),
    onRequestLocationPermission: () -> Unit = {},
    onOpenLocationSettings: () -> Unit = {},
    onOpenSafeRoutes: () -> Unit = {},
    onEndActiveJourney: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    var recipientEmailInput by remember(myLocationShare) {
        mutableStateOf(myLocationShare?.sharedWithEmails?.joinToString(", ").orEmpty())
    }
    var selectedDurationMinutes by remember { mutableLongStateOf(60L) }
    val isLiveSharing = myLocationShare?.active == true
    val timeFmt = remember { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("live_tracking_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("live_tracking_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text(
                        text = "Live Location Sharing",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Real-time Firestore GPS stream with authorized contacts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Live GPS Status & Firestore Sharing Card
        item {
            SafeHerCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MyLocation,
                                contentDescription = "GPS",
                                tint = BrandPrimaryDark
                            )
                            Text(
                                text = if (isLiveSharing) "Live Cloud Sharing Active" else "Sharing Standby",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(
                            color = if (isLiveSharing) BrandSuccessSoft else MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (isLiveSharing) "LIVE" else "OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isLiveSharing) BrandSuccessDark else BrandPrimaryDark,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = if (hardwareStatus.locationAvailable) {
                            val acc = if (hardwareStatus.locationAccuracyMeters >= 0f) {
                                " (±${hardwareStatus.locationAccuracyMeters.toInt()}m)"
                            } else ""
                            val updated = if (hardwareStatus.lastLocationUpdatedAtMs > 0L) {
                                "\nUpdated: ${timeFmt.format(Date(hardwareStatus.lastLocationUpdatedAtMs))}"
                            } else ""
                            "${hardwareStatus.locationLabel}\n" +
                                "Coordinates: ${String.format(Locale.US, "%.5f", hardwareStatus.latitude)}, " +
                                "${String.format(Locale.US, "%.5f", hardwareStatus.longitude)}$acc$updated"
                        } else {
                            "Real GPS unavailable (${hardwareStatus.locationLabel}). Grant location permission and enable GPS to broadcast live coordinates."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!hardwareStatus.locationAvailable) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRequestLocationPermission,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_tracking_request_permission_btn")
                            ) {
                                Text("Grant Location")
                            }
                            OutlinedButton(
                                onClick = onOpenLocationSettings,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_tracking_location_settings_btn")
                            ) {
                                Text("GPS Settings")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.BatteryStd,
                                contentDescription = "Battery",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Battery ${hardwareStatus.batteryPercent}%", style = MaterialTheme.typography.labelMedium)
                        }
                        Text(
                            text = if (hardwareStatus.online) "• Cloud Online" else "• Offline (queued)",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hardwareStatus.online) BrandSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    OutlinedTextField(
                        value = recipientEmailInput,
                        onValueChange = { recipientEmailInput = it },
                        label = { Text("Authorized Contact Emails (comma-separated)") },
                        placeholder = { Text("guardian@example.com") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_share_emails_input")
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val durations = listOf(15L to "15 min", 60L to "1 hr", 240L to "4 hrs", 480L to "8 hrs")
                        items(durations) { (mins, label) ->
                            FilterChip(
                                selected = selectedDurationMinutes == mins,
                                onClick = { selectedDurationMinutes = mins },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isLiveSharing) {
                            Button(
                                onClick = onStopLiveCloudShare,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SosCrimson),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_tracking_stop_button")
                            ) {
                                Icon(Icons.Filled.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Stop Sharing")
                            }
                        } else {
                            Button(
                                onClick = {
                                    val emails = recipientEmailInput
                                        .split(",", ";", " ")
                                        .map { it.trim().lowercase() }
                                        .filter { it.contains("@") && it.contains(".") }
                                    onStartLiveCloudShare(emails, selectedDurationMinutes)
                                },
                                enabled = hardwareStatus.locationAvailable,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_tracking_toggle_button")
                            ) {
                                Text("Start Live Share")
                            }
                        }
                        OutlinedButton(
                            onClick = onShareLiveLocationIntent,
                            enabled = hardwareStatus.locationAvailable,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("live_tracking_share_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share link", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share Link")
                        }
                    }

                    if (myLocationShare != null && myLocationShare.active && myLocationShare.expiresAtMs > 0L) {
                        val remainingMins = ((myLocationShare.expiresAtMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
                        Text(
                            text = "Expires at ${timeFmt.format(Date(myLocationShare.expiresAtMs))} (${remainingMins}m left) • Shared with ${myLocationShare.sharedWithEmails.size} email(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandSuccessDark
                        )
                        if (myLocationShare.sharedWithEmails.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(myLocationShare.sharedWithEmails, key = { it }) { email ->
                                    FilterChip(
                                        selected = true,
                                        onClick = { onRevokeRecipientEmail(email) },
                                        label = { Text(email) },
                                        trailingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Close,
                                                contentDescription = "Revoke $email",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        modifier = Modifier.testTag("revoke_share_$email")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Incoming Real Live Shares from Authorized Contacts
        item {
            Text(
                text = "Shared With Me (${incomingLocationShares.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (incomingLocationShares.isEmpty()) {
            item {
                SafeHerCard {
                    Text(
                        text = "No contacts are currently sharing their live location with your account email.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(incomingLocationShares, key = { it.id }) { share ->
                SafeHerCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(share.ownerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Surface(color = BrandSuccessSoft, shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    text = "LIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandSuccessDark,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(share.locationLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            text = "GPS: ${String.format(Locale.US, "%.5f, %.5f", share.latitude, share.longitude)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Trusted Contacts Emergency SMS / Alert Circle
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Trusted Guardian Circle",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(
                    onClick = onOpenEmergencyContacts,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("live_tracking_manage_contacts_button")
                ) {
                    Text("Manage")
                }
            }
        }

        if (guardians.isEmpty()) {
            item {
                SafeHerCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("No emergency contacts configured", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Add at least one trusted contact so they receive SOS coordinates and SMS fallback links.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(guardians, key = { it.id }) { guardian ->
                SafeHerCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(imageVector = Icons.Filled.Person, contentDescription = null, tint = BrandPrimaryDark)
                            Column {
                                Text(guardian.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${guardian.relation} • ${guardian.phone}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = guardian.liveShareEnabled,
                            onCheckedChange = { enabled -> onToggleGuardianLiveShare(guardian, enabled) },
                            modifier = Modifier.testTag("live_share_switch_${guardian.id}")
                        )
                    }
                }
            }
        }

        // Active Journey & Tracking History (Firestore users/{uid}/journeys)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Journey Tracking & History (${journeyHistory.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedButton(
                    onClick = onOpenSafeRoutes,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("live_tracking_start_journey_btn")
                ) {
                    Text(if (activeJourney.active) "View Map" else "Start Journey")
                }
            }
        }

        if (activeJourney.active) {
            item {
                SafeHerCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Active Journey: ${activeJourney.destinationLabel.ifBlank { "In Progress" }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(color = BrandSuccessSoft, shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandSuccessDark,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = "Route: ${activeJourney.selectedRoute?.label ?: "Safe Route"} • ETA ${activeJourney.etaRemainingMin} min • Missed check-ins: ${activeJourney.missedCheckIns}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Button(
                            onClick = onEndActiveJourney,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark),
                            modifier = Modifier.testTag("live_tracking_end_journey_btn")
                        ) {
                            Text("Mark Arrived & End Journey")
                        }
                    }
                }
            }
        }

        if (journeyHistory.isEmpty()) {
            item {
                SafeHerCard {
                    Text(
                        text = "No past journeys recorded yet. Start a Safe Route from the Map tab to track ETA and check-ins.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(journeyHistory.take(12), key = { it.id }) { journey ->
                val dateLabel = journey.createdAt?.toDate()?.let { timeFmt.format(it) } ?: "Recorded"
                val statusColors = when (journey.status.uppercase()) {
                    "COMPLETED" -> BrandSuccessSoft to BrandSuccessDark
                    "ACTIVE" -> MaterialTheme.colorScheme.primaryContainer to BrandPrimaryDark
                    else -> BrandWarningSoft to BrandWarningDark
                }
                SafeHerCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "${journey.originLabel.ifBlank { "Origin" }} -> ${journey.destinationLabel.ifBlank { "Destination" }}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${journey.routeType} • ${journey.etaMinutes} min • $dateLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(color = statusColors.first, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                text = journey.status,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusColors.second,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

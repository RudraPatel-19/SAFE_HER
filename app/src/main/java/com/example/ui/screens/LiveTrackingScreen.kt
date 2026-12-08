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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.HardwareStatus
import com.example.data.cloud.TrustedGuardian
import com.example.ui.components.SafeHerCard
import com.example.ui.theme.BrandPrimaryDark
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandSuccessDark
import com.example.ui.theme.BrandSuccessSoft
import com.example.viewmodel.ActiveJourneyUiState
import java.util.Locale

@Composable
fun LiveTrackingScreen(
    hardwareStatus: HardwareStatus,
    activeJourney: ActiveJourneyUiState,
    guardians: List<TrustedGuardian>,
    onStartOrStopJourney: () -> Unit,
    onToggleGuardianLiveShare: (TrustedGuardian, Boolean) -> Unit,
    onShareLiveLocationIntent: () -> Unit,
    onOpenEmergencyContacts: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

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
                        text = "Live Tracking",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Share real-time location with your trusted circle",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Live GPS Status Card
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
                                text = if (activeJourney.active) "Live Tracking Active" else "Tracking Standby",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Surface(
                            color = if (activeJourney.active) BrandSuccessSoft else MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (activeJourney.active) "LIVE" else "READY",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (activeJourney.active) BrandSuccessDark else BrandPrimaryDark,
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
                            "${hardwareStatus.locationLabel}\n" +
                                "Coordinates: ${String.format(Locale.US, "%.5f", hardwareStatus.latitude)}, " +
                                "${String.format(Locale.US, "%.5f", hardwareStatus.longitude)}$acc"
                        } else {
                            "Location currently unavailable. Grant GPS permission to share accurate live coordinates."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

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
                            Text(
                                text = "Battery ${hardwareStatus.batteryPercent}%",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Text(
                            text = if (hardwareStatus.online) "• Cloud Online" else "• Offline Breadcrumbs",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hardwareStatus.online) BrandSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onStartOrStopJourney,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_tracking_toggle_button")
                        ) {
                            Text(if (activeJourney.active) "End Live Session" else "Start Live Session")
                        }
                        OutlinedButton(
                            onClick = onShareLiveLocationIntent,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("live_tracking_share_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = "Share link",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }

        // Trusted Contacts Live Share Toggles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Shared With Contacts",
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
                        Text(
                            text = "No emergency contacts configured",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Add at least one trusted contact so they can receive your live location updates.",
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
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = BrandPrimaryDark
                            )
                            Column {
                                Text(
                                    text = guardian.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${guardian.relation} • ${guardian.phone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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

        item { Spacer(Modifier.height(16.dp)) }
    }
}

package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.BluetoothSearching
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Warning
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
import com.example.core.MeshEngineState
import com.example.data.local.OfflineSosPacketEntity
import com.example.features.bluetooth.relay.DetectedBleEmergencyRelay
import com.example.ui.components.SafeHerCard
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandEmergencyDark
import com.example.ui.theme.BrandEmergencySoft
import com.example.ui.theme.BrandPrimaryDark
import com.example.ui.theme.BrandSuccessDark
import com.example.ui.theme.BrandSuccessSoft

/**
 * Dedicated Offline Emergency Mode & SafeHer-to-SafeHer Bluetooth LE Relay screen.
 *
 * Allows User B to opt in to SafeHer BLE relay, grant Android 12+ Bluetooth permissions,
 * scan exclusively for verified SafeHer emergency beacons (UUID 0xFE9A), inspect incoming
 * anonymous beacons, Accept & Forward multi-hop relays, and flush queued offline SOS packets.
 */
@Composable
fun OfflineEmergencyScreen(
    hardwareStatus: HardwareStatus,
    meshState: MeshEngineState,
    offlinePackets: List<OfflineSosPacketEntity>,
    guardiansCount: Int,
    onSetBleRelayOptIn: (Boolean) -> Unit,
    onRefreshBlePermissions: () -> Unit,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onAcceptAndForwardRelay: (String) -> Unit,
    onDismissRelay: (String) -> Unit,
    onSyncOfflineQueue: () -> Unit,
    onOpenEmergencyContacts: () -> Unit,
    onBack: () -> Unit,
    downloadedMapsCount: Int = 0,
    onOpenOfflineMaps: () -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val blePermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshBlePermissions()
    }

    val pendingPackets = offlinePackets.count { !it.syncedToCloud }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("offline_emergency_screen"),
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
                    modifier = Modifier.testTag("offline_emergency_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Spacer(Modifier.width(4.dp))
                Column {
                    Text(
                        text = "Offline Emergency Mode",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "SafeHer-to-SafeHer Bluetooth LE Relay & Queue",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Offline Maps Quick Access
        item {
            SafeHerCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Map,
                        contentDescription = "Offline Maps",
                        tint = BrandPrimaryDark,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Offline Maps & Local Viewer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (downloadedMapsCount > 0) {
                                "$downloadedMapsCount downloaded region(s) ready without internet"
                            } else {
                                "Download your city or travel area before going offline"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onOpenOfflineMaps,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("offline_emergency_open_maps_button")
                    ) {
                        Text("Open")
                    }
                }
            }
        }

        // Connectivity & Offline Readiness Summary
        item {
            SafeHerCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Offline Readiness",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            color = if (hardwareStatus.online) BrandSuccessSoft else MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = if (hardwareStatus.online) "ONLINE" else "OFFLINE MODE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hardwareStatus.online) BrandSuccessDark else BrandPrimaryDark,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = (if (downloadedMapsCount > 0) {
                            "• Offline map regions downloaded on-device: $downloadedMapsCount\n"
                        } else {
                            "• Offline map regions: None downloaded yet (open Offline Maps to download)\n"
                        }) +
                            "• Emergency Contacts saved locally: $guardiansCount\n" +
                            "• Pending offline SOS packets waiting to sync: $pendingPackets",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onSyncOfflineQueue,
                            enabled = hardwareStatus.online,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("offline_sync_queue_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Sync Queue")
                        }
                        OutlinedButton(
                            onClick = onOpenEmergencyContacts,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("offline_contacts_button")
                        ) {
                            Text("Contacts")
                        }
                    }
                }
            }
        }

        // BLE SafeHer-to-SafeHer Relay Controls
        item {
            SafeHerCard {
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.BluetoothSearching,
                                contentDescription = "BLE Relay",
                                tint = BrandPrimaryDark
                            )
                            Column {
                                Text(
                                    text = "Participate in BLE Relay",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Detect & forward verified nearby SafeHer emergency beacons (UUID 0xFE9A)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = meshState.relayOptInEnabled,
                            onCheckedChange = onSetBleRelayOptIn,
                            modifier = Modifier.testTag("ble_relay_opt_in_switch")
                        )
                    }

                    // Radio & Permission Status
                    val radioStatus = when {
                        !meshState.bleAvailable -> "BLE hardware unavailable on this device."
                        !meshState.bluetoothEnabled -> "Bluetooth is OFF. Enable Bluetooth in device settings."
                        !meshState.hasBlePermissions -> "Bluetooth permissions required to scan and advertise SafeHer beacons."
                        else -> meshState.statusMessage
                    }
                    Text(
                        text = radioStatus,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!meshState.hasBlePermissions) {
                            Button(
                                onClick = { permissionLauncher.launch(blePermissions) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ble_grant_permissions_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Bluetooth,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Grant Bluetooth Access")
                            }
                        } else {
                            Button(
                                onClick = { if (meshState.scanningActive) onStopScan() else onStartScan() },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ble_toggle_scan_button")
                            ) {
                                Text(if (meshState.scanningActive) "Stop BLE Scan" else "Scan Nearby SafeHer")
                            }
                        }
                    }

                    Text(
                        text = meshState.lastRelayLog,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Detected Nearby SafeHer Emergency Relays (User B Acceptance & Forwarding)
        item {
            Text(
                text = "Nearby SafeHer Emergency Beacons (${meshState.detectedRelays.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (meshState.detectedRelays.isEmpty()) {
            item {
                SafeHerCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "No verified SafeHer emergency beacons nearby",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Non-SafeHer Bluetooth devices are automatically filtered out. Only authenticated SafeHer UUID 0xFE9A beacons appear here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(meshState.detectedRelays, key = { it.incidentToken }) { relay ->
                DetectedBleRelayCard(
                    relay = relay,
                    onAcceptAndForward = { onAcceptAndForwardRelay(relay.incidentToken) },
                    onDismiss = { onDismissRelay(relay.incidentToken) }
                )
            }
        }

        // Honest Platform & Hardware Limitations Disclosure
        item {
            SafeHerCard(containerColor = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = "Limitations",
                        tint = BrandPrimaryDark,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Bluetooth LE relay is short-range (~10–50m depending on obstacles) and requires Bluetooth + Android 12+ nearby permissions. Background scanning may be throttled by OEM battery optimization. Beacons contain zero personal identity data.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun DetectedBleRelayCard(
    relay: DetectedBleEmergencyRelay,
    onAcceptAndForward: () -> Unit,
    onDismiss: () -> Unit
) {
    SafeHerCard(
        containerColor = if (relay.acceptedByUser) BrandSuccessSoft else BrandEmergencySoft,
        borderColor = if (relay.acceptedByUser) BrandSuccessDark.copy(alpha = 0.35f) else BrandEmergency.copy(alpha = 0.45f),
        modifier = Modifier.testTag("ble_relay_card_${relay.incidentToken}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (relay.acceptedByUser) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (relay.acceptedByUser) BrandSuccessDark else BrandEmergencyDark,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (relay.acceptedByUser) {
                            "Relaying SafeHer Beacon #${relay.incidentToken.take(6)}"
                        } else {
                            "Nearby SafeHer Emergency #${relay.incidentToken.take(6)}"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (relay.acceptedByUser) BrandSuccessDark else BrandEmergencyDark
                    )
                    Text(
                        text = "${relay.distanceEstimate} • Hop ${relay.hopCount} • RSSI ${relay.rssiDbm} dBm" +
                            if (relay.syncedToCloud) " • Synced" else " • Local Relay",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!relay.acceptedByUser) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onAcceptAndForward,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandEmergency),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ble_accept_forward_${relay.incidentToken}")
                    ) {
                        Text("Accept & Forward Relay", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("ble_dismiss_${relay.incidentToken}")
                    ) {
                        Text("Dismiss")
                    }
                }
            }
        }
    }
}

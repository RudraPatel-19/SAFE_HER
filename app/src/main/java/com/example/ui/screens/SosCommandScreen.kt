package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.FilterChip
import com.example.core.HardwareStatus
import com.example.core.MeshEngineState
import com.example.data.cloud.EmergencyAcknowledgmentRecord
import com.example.data.cloud.EmergencyEventRecord
import com.example.data.cloud.SosIncident
import com.example.data.cloud.TrustedGuardian
import com.example.data.local.OfflineSosPacketEntity
import com.example.data.local.SecurityPreferences
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCalloutBanner
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandEmergencyDark
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandSecondary
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandWarning
import com.example.ui.theme.PoppinsFont
import com.example.viewmodel.ActiveSosState
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SosCommandScreen(
    isHindi: Boolean,
    hardware: HardwareStatus,
    meshState: MeshEngineState,
    prefs: SecurityPreferences,
    activeSos: ActiveSosState,
    offlinePackets: List<OfflineSosPacketEntity>,
    incidentHistory: List<SosIncident>,
    guardians: List<TrustedGuardian> = emptyList(),
    onTriggerSos: (String, Boolean) -> Unit,
    onRequestCancelSos: () -> Unit,
    onDial112: () -> Unit,
    onSendEmergencySms: () -> Unit,
    onToggleShakeSos: (Boolean) -> Unit,
    onToggleSilentDefault: (Boolean) -> Unit,
    onToggleAutoAudio: (Boolean) -> Unit,
    onFlushOfflineQueue: () -> Unit,
    onShareIncident: (SosIncident) -> Unit = {},
    onOpenDualPinSetup: () -> Unit = {},
    onOpenPinVerify: () -> Unit = {},
    incomingEmergencyAlerts: List<EmergencyEventRecord> = emptyList(),
    activeIncidentAcknowledgments: List<EmergencyAcknowledgmentRecord> = emptyList(),
    onSetSosCountdownSeconds: (Int) -> Unit = {},
    onAcknowledgeEmergency: (incidentId: String, responseStatus: String) -> Unit = { _, _ -> },
    onOpenEmergencyContacts: () -> Unit = {},
    languageCode: String = if (isHindi) "hi" else "en"
) {
    val isGujarati = languageCode == "gu"
    val colors = MaterialTheme.colorScheme
    val showVisibleSos = activeSos.active && !activeSos.discreetMode
    val configuredCountdown = prefs.sosCountdownSeconds.coerceIn(3, 10)
    var countdownActive by remember { mutableStateOf(false) }
    var countdownSeconds by remember(configuredCountdown) { mutableIntStateOf(configuredCountdown) }
    var selectedIncident by remember { mutableStateOf<SosIncident?>(null) }

    LaunchedEffect(countdownActive, configuredCountdown) {
        if (countdownActive) {
            countdownSeconds = configuredCountdown
            while (countdownSeconds > 0 && countdownActive) {
                delay(1000L)
                countdownSeconds--
            }
            if (countdownActive) {
                countdownActive = false
                onTriggerSos("COUNTDOWN_SOS", prefs.silentSosDefault)
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "sosPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(920, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        SafeHerSoftBackdrop()

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Clean Header
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SafeHerBrandMark(compact = true)
                        StatusPill(
                            text = "${hardware.batteryPercent}% Battery",
                            containerColor = if (hardware.lowBatteryWarning) {
                                BrandEmergency.copy(alpha = 0.14f)
                            } else {
                                colors.primaryContainer
                            },
                            contentColor = if (hardware.lowBatteryWarning) BrandEmergency else colors.primary
                        )
                    }
                    Column {
                        Text(
                            text = when {
                                isHindi -> "आपातकालीन SOS केंद्र"
                                isGujarati -> "કટોકટી SOS કેન્દ્ર"
                                else -> "Emergency SOS"
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (hardware.online) {
                                "Cloud alerts + Offline BLE/Wi-Fi Direct Mesh armed"
                            } else {
                                "Zero-Signal Mesh Mode • Local queue + BLE relay ready"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            // 2. 3-Tile Live Readiness Strip (Contacts, GPS, Network/Mesh)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SosReadinessTile(
                        icon = Icons.Filled.Groups,
                        title = "Contacts",
                        value = if (guardians.isEmpty()) "Add Now" else "${guardians.size} Ready",
                        accent = if (guardians.isEmpty()) BrandWarning else BrandSuccess,
                        onClick = onOpenEmergencyContacts,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sos_contacts_readiness_tile")
                    )
                    SosReadinessTile(
                        icon = Icons.Filled.LocationOn,
                        title = "GPS Lock",
                        value = hardware.locationLabel.ifBlank { "Locked" },
                        accent = BrandPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    SosReadinessTile(
                        icon = if (hardware.online) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                        title = "Network",
                        value = if (hardware.online) "Online" else "Mesh (${meshState.discoveredPeers.size})",
                        accent = if (hardware.online) BrandSuccess else BrandWarning,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2b. 4-Digit Normal & Duress PIN Quick Access Card
            item {
                SafeHerCard(
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = colors.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "4-Digit Safety & Duress PIN",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface
                            )
                            Text(
                                text = if (prefs.hasFourDigitDualPinConfigured) {
                                    "Configured locally with Android Keystore protection"
                                } else {
                                    "Set separate Normal & Duress 4-digit PINs"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (prefs.hasFourDigitDualPinConfigured) {
                                TextButton(
                                    onClick = onOpenPinVerify,
                                    modifier = Modifier.testTag("sos_verify_4digit_pin_button")
                                ) {
                                    Text("Verify PIN", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            TextButton(
                                onClick = onOpenDualPinSetup,
                                modifier = Modifier.testTag("sos_configure_dual_pin_button")
                            ) {
                                Text(
                                    text = if (prefs.hasFourDigitDualPinConfigured) "Change" else "Set Up",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // 2c. Incoming Emergency Alerts where this user is an Authorized Contact
            if (incomingEmergencyAlerts.isNotEmpty()) {
                item {
                    SafeHerCard(
                        modifier = Modifier.widthIn(max = 640.dp),
                        containerColor = BrandEmergency.copy(alpha = 0.09f),
                        borderColor = BrandEmergency.copy(alpha = 0.45f)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Active SOS Alerts From Your Circle (${incomingEmergencyAlerts.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = BrandEmergency,
                                fontWeight = FontWeight.Bold
                            )
                            incomingEmergencyAlerts.forEach { ev ->
                                val locLabel = ev.location.label.ifBlank { "Location unavailable" }
                                val locAvailable = ev.location.available
                                val lat = ev.location.latitude
                                val lng = ev.location.longitude
                                Surface(
                                    color = colors.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, colors.outline)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Incident ${ev.incidentId.take(16)}",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = colors.onSurface
                                            )
                                            StatusPill(
                                                text = ev.lifecycleStatus.ifBlank { ev.status },
                                                containerColor = BrandEmergency.copy(alpha = 0.14f),
                                                contentColor = BrandEmergency
                                            )
                                        }
                                        Text(
                                            text = if (locAvailable) {
                                                "$locLabel (${String.format(Locale.US, "%.5f, %.5f", lat, lng)})"
                                            } else {
                                                "GPS unavailable ($locLabel)"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = { onAcknowledgeEmergency(ev.incidentId.ifBlank { ev.id }, "ACKNOWLEDGED") },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = colors.primary),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("ack_emergency_${ev.id}")
                                            ) {
                                                Text("Acknowledge", style = MaterialTheme.typography.labelMedium)
                                            }
                                            Button(
                                                onClick = { onAcknowledgeEmergency(ev.incidentId.ifBlank { ev.id }, "RESPONDING") },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = BrandSuccess),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("respond_emergency_${ev.id}")
                                            ) {
                                                Text("Responding", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Main SOS Trigger / Active Broadcast Card (remains neutral during Discreet Duress SOS)
            item {
                SafeHerCard(
                    modifier = Modifier.widthIn(max = 640.dp),
                    containerColor = if (showVisibleSos) {
                        BrandEmergency.copy(alpha = 0.10f)
                    } else {
                        colors.surface
                    },
                    borderColor = if (showVisibleSos || countdownActive) {
                        BrandEmergency.copy(alpha = 0.50f)
                    } else {
                        colors.outline
                    },
                    cornerRadius = 24.dp,
                    elevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = if (hardware.online) "Online + Mesh" else "Zero-Signal Mesh",
                                containerColor = if (hardware.online) {
                                    BrandSuccess.copy(alpha = 0.14f)
                                } else {
                                    BrandWarning.copy(alpha = 0.15f)
                                },
                                contentColor = if (hardware.online) BrandSuccess else BrandWarning,
                                icon = Icons.Filled.BluetoothConnected
                            )
                            StatusPill(
                                text = "${meshState.discoveredPeers.size} Relay Peer(s)",
                                containerColor = colors.primaryContainer,
                                contentColor = colors.primary
                            )
                        }

                        Spacer(Modifier.height(18.dp))

                        if (showVisibleSos) {
                            Text(
                                text = if (activeSos.silentMode) "SILENT SOS ACTIVE" else "EMERGENCY SOS BROADCASTING",
                                style = MaterialTheme.typography.titleLarge,
                                color = BrandEmergency,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            val mins = activeSos.elapsedSeconds / 60
                            val secs = activeSos.elapsedSeconds % 60
                            Text(
                                text = "Packet ${activeSos.packetId} • ${String.format(Locale.US, "%02d:%02d", mins, secs)} • ${activeSos.deliveryStatus}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )

                            Spacer(Modifier.height(18.dp))

                            Box(
                                modifier = Modifier.size(168.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(156.dp)
                                        .scale(pulseScale)
                                        .clip(CircleShape)
                                        .background(BrandEmergency.copy(alpha = 0.22f))
                                )
                                Box(
                                    modifier = Modifier
                                        .size(126.dp)
                                        .shadow(12.dp, CircleShape, spotColor = BrandEmergency)
                                        .clip(CircleShape)
                                        .background(colors.surface)
                                        .padding(5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(BrandEmergency, BrandEmergencyDark)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "ACTIVE",
                                            fontFamily = PoppinsFont,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 20.sp
                                        )
                                        Text(
                                            text = "${activeSos.meshHops} Hop(s)",
                                            color = Color.White.copy(alpha = 0.90f),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            if (activeSos.audioRecordingActive) {
                                StatusPill(
                                    text = "Encrypted Audio Evidence Recording",
                                    containerColor = colors.surface,
                                    contentColor = BrandEmergency,
                                    icon = Icons.Filled.GraphicEq
                                )
                                Spacer(Modifier.height(12.dp))
                            }

                            Surface(
                                color = colors.surface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, colors.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(
                                        text = "Offline Relay & AI Responder Brief",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    if (activeSos.generatingSummary) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = colors.primary
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Preparing incident brief...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = activeSos.aiEmergencySummary.ifBlank { meshState.lastRelayLog },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.onSurface
                                        )
                                    }
                                    if (activeSos.relayedPeers.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Mesh Relays: ${activeSos.relayedPeers.joinToString(" -> ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrandSuccess
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    HorizontalDivider(color = colors.outlineVariant)
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Emergency Delivery Lifecycle • ${activeSos.deliveryLifecycleState.displayLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (activeSos.deliveryLifecycleState.name == "DELIVERY_FAILED") BrandEmergency else colors.onSurface,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = activeSos.deliveryFailureReason ?: activeSos.deliveryLifecycleState.detailText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (activeSos.deliveryFailureReason != null) BrandEmergency else colors.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    SosStatusStepRow(
                                        if (hardware.locationAvailable) {
                                            val acc = if (hardware.locationAccuracyMeters >= 0f) " (±${hardware.locationAccuracyMeters.toInt()}m)" else ""
                                            "Location Captured (${hardware.locationLabel}$acc)"
                                        } else {
                                            "Location Unavailable (Grant GPS permission)"
                                        },
                                        completed = hardware.locationAvailable
                                    )
                                    SosStatusStepRow("1. Stored Locally in Offline Queue (${activeSos.packetId})", completed = true)
                                    SosStatusStepRow("2. Best-Effort BLE / Mesh Broadcast (${activeSos.meshHops} hop(s))", completed = activeSos.meshHops > 0 || meshState.broadcastingSos)
                                    SosStatusStepRow(
                                        if (activeSos.deliveryLifecycleState.isBackendAccepted) {
                                            "3. Submitted to SafeHer Cloud Backup (not SMS/112 receipt)"
                                        } else if (activeSos.deliveryFailureReason != null) {
                                            "3. Cloud Sync Failed — Queued Locally for Retry"
                                        } else {
                                            "3. Pending Cloud Sync (waiting for connectivity)"
                                        },
                                        completed = activeSos.deliveryLifecycleState.isBackendAccepted
                                    )
                                    SosStatusStepRow(
                                        if (activeSos.manualAlertHandoffCompleted) {
                                            "4. Emergency SMS / 112 Dialer Handoff Opened"
                                        } else {
                                            "4. External Alert Handoff Pending (tap SOS SMS or Call 112)"
                                        },
                                        completed = activeSos.manualAlertHandoffCompleted
                                    )
                                    if (activeIncidentAcknowledgments.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        HorizontalDivider(color = colors.outlineVariant)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "Contact Acknowledgments (${activeIncidentAcknowledgments.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = BrandSuccess,
                                            fontWeight = FontWeight.Bold
                                        )
                                        activeIncidentAcknowledgments.forEach { ack ->
                                            Text(
                                                text = "• ${ack.responderName}: ${ack.responseStatus}${if (ack.note.isNotBlank()) " — ${ack.note}" else ""}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            Button(
                                onClick = onRequestCancelSos,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("sos_cancel_verified_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.onBackground,
                                    contentColor = colors.background
                                )
                            ) {
                                Icon(Icons.Filled.Lock, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (prefs.hasFourDigitDualPinConfigured || prefs.hasPinConfigured) {
                                        "I'm Safe — Enter PIN"
                                    } else {
                                        "I'm Safe — Deactivate SOS"
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        } else {
                            Text(
                                text = when {
                                    countdownActive -> "Sending Emergency SOS in ${countdownSeconds}s"
                                    isHindi -> "तत्काल आपातकालीन सहायता"
                                    isGujarati -> "તાત્કાલિક કટોકટી સહાય (${configuredCountdown}s)"
                                    else -> "Tap for ${configuredCountdown}-Second Emergency SOS"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = if (countdownActive) BrandEmergency else colors.onSurface,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (countdownActive) {
                                    "Tap Cancel below to stop before contacts and mesh relays are alerted."
                                } else {
                                    "Safe ${configuredCountdown}-second countdown prevents accidental alerts. SafeHer does not silently dial 112 or send carrier SMS—use Call 112 / SOS SMS below alongside linked guardian push alerts."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(22.dp))

                            Box(
                                modifier = Modifier.size(176.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(164.dp)
                                        .scale(pulseScale)
                                        .clip(CircleShape)
                                        .background(BrandEmergency.copy(alpha = if (countdownActive) 0.25f else 0.13f))
                                )
                                Box(
                                    modifier = Modifier
                                        .size(136.dp)
                                        .shadow(14.dp, CircleShape, spotColor = BrandEmergency)
                                        .clip(CircleShape)
                                        .background(colors.surface)
                                        .padding(5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(BrandEmergency, BrandEmergencyDark)
                                            )
                                        )
                                        .combinedClickable(
                                            onClick = {
                                                if (countdownActive) {
                                                    countdownActive = false
                                                } else {
                                                    countdownActive = true
                                                }
                                            },
                                            onLongClick = {
                                                countdownActive = false
                                                onTriggerSos("LONG_PRESS", prefs.silentSosDefault)
                                            }
                                        )
                                        .testTag("sos_big_trigger_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = if (countdownActive) "$countdownSeconds" else "SOS",
                                            fontFamily = PoppinsFont,
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = if (countdownActive) 42.sp else 32.sp,
                                            letterSpacing = 1.5.sp
                                        )
                                        Text(
                                            text = if (countdownActive) "TAP TO CANCEL" else "TAP • HOLD NOW",
                                            color = Color.White.copy(alpha = 0.92f),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            if (countdownActive) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { countdownActive = false },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.onBackground,
                                            contentColor = colors.background
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("sos_cancel_countdown_button")
                                    ) {
                                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                                    }
                                    Button(
                                        onClick = {
                                            countdownActive = false
                                            onTriggerSos("IMMEDIATE_OVERRIDE", prefs.silentSosDefault)
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = BrandEmergency,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("sos_send_immediately_button")
                                    ) {
                                        Text("Send Now", fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    SafeHerOutlinedButton(
                                        text = "${configuredCountdown}s Countdown",
                                        icon = Icons.Filled.PowerSettingsNew,
                                        borderColor = BrandEmergency.copy(alpha = 0.45f),
                                        contentColor = BrandEmergency,
                                        onClick = { countdownActive = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("sos_countdown_trigger_button")
                                    )
                                    SafeHerOutlinedButton(
                                        text = "Silent SOS",
                                        icon = Icons.Filled.NotificationsOff,
                                        borderColor = colors.secondary.copy(alpha = 0.45f),
                                        contentColor = colors.secondary,
                                        onClick = { onTriggerSos("SILENT", true) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("sos_silent_trigger_button")
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onDial112,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("sos_call_112_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandEmergency,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Filled.Call, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Call 112", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = onSendEmergencySms,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("sos_send_sms_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.primary,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(Icons.Filled.Sms, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SOS SMS", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 4. Hands-Free Triggers & Consent Card
            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = when {
                                isHindi -> "हैंड्स-फ़्री SOS सेटिंग्स"
                                isGujarati -> "હેન્ડ્સ-ફ્રી SOS સેટિંગ્સ"
                                else -> "Hands-Free Triggers & Consent"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(12.dp))
                        TriggerToggleRow(
                            icon = Icons.Filled.Vibration,
                            title = "Shake-to-Trigger SOS",
                            subtitle = if (hardware.shakeGuardActive) "Accelerometer active (3 firm shakes)" else "Paused",
                            checked = prefs.shakeSosEnabled,
                            onCheckedChange = onToggleShakeSos
                        )
                        HorizontalDivider(
                            color = colors.outlineVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        TriggerToggleRow(
                            icon = Icons.Filled.NotificationsOff,
                            title = "Silent SOS Default",
                            subtitle = "Discreet alert without siren or vibration",
                            checked = prefs.silentSosDefault,
                            onCheckedChange = onToggleSilentDefault
                        )
                        HorizontalDivider(
                            color = colors.outlineVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        TriggerToggleRow(
                            icon = Icons.Filled.Mic,
                            title = "Auto Audio Recording (Consent)",
                            subtitle = "Encrypts ambient audio into Evidence Vault during SOS",
                            checked = prefs.autoAudioRecordConsent,
                            onCheckedChange = onToggleAutoAudio
                        )
                        HorizontalDivider(
                            color = colors.outlineVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        Text(
                            text = "Accidental-Activation Countdown",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 5, 10).forEach { sec ->
                                FilterChip(
                                    selected = configuredCountdown == sec,
                                    onClick = { onSetSosCountdownSeconds(sec) },
                                    label = { Text("${sec}s") },
                                    modifier = Modifier.testTag("sos_countdown_chip_$sec")
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        SafeHerCalloutBanner(
                            icon = Icons.Filled.PowerSettingsNew,
                            text = "Honesty Note: SafeHer triggers cloud guardian push alerts and BLE relay, and opens your phone dialer/SMS app on tap. It does not automatically contact 112 without your confirmation."
                        )
                    }
                }
            }

            // 5. Offline Store-and-Forward Queue
            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Offline Store-and-Forward Queue",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${offlinePackets.count { !it.syncedToCloud }} pending sync • ${offlinePackets.size} total",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = onFlushOfflineQueue,
                                modifier = Modifier.testTag("sos_sync_queue_button")
                            ) {
                                Icon(Icons.Filled.CloudSync, null, tint = colors.primary, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sync", color = colors.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (offlinePackets.isEmpty()) {
                            Text(
                                text = "No queued packets. Offline SOS triggers store encrypted packets locally and auto-sync when connectivity returns.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        } else {
                            offlinePackets.take(5).forEach { pkt ->
                                Surface(
                                    color = colors.surfaceVariant.copy(alpha = 0.50f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, colors.outline),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = "${pkt.packetId} • ${pkt.triggerType}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.onSurface,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${pkt.locationLabel} • ${pkt.hopCount} hop(s) • ${pkt.transport}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            text = if (pkt.syncedToCloud) "SYNCED" else pkt.deliveryStatus,
                                            containerColor = if (pkt.syncedToCloud) {
                                                BrandSuccess.copy(alpha = 0.14f)
                                            } else {
                                                BrandWarning.copy(alpha = 0.15f)
                                            },
                                            contentColor = if (pkt.syncedToCloud) BrandSuccess else BrandWarning
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Emergency Incident History
            if (incidentHistory.isNotEmpty()) {
                item {
                    SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Emergency Incident History",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            incidentHistory.take(6).forEachIndexed { idx, inc ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectedIncident = inc }
                                        .padding(vertical = 8.dp, horizontal = 4.dp)
                                        .testTag("sos_incident_row_$idx"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "${inc.triggerType} SOS • ${inc.locationLabel}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.onSurface,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (inc.aiSummary.isNotBlank()) {
                                            Text(
                                                text = inc.aiSummary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant,
                                                maxLines = 2
                                            )
                                        }
                                        Text(
                                            text = "Tap for full incident summary",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.primary
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill(
                                        text = inc.status,
                                        containerColor = if (inc.status == "ACTIVE") {
                                            BrandEmergency.copy(alpha = 0.14f)
                                        } else {
                                            BrandSuccess.copy(alpha = 0.14f)
                                        },
                                        contentColor = if (inc.status == "ACTIVE") BrandEmergency else BrandSuccess
                                    )
                                }
                                if (idx < incidentHistory.take(6).lastIndex) {
                                    HorizontalDivider(color = colors.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedIncident?.let { inc ->
        AlertDialog(
            onDismissRequest = { selectedIncident = null },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "${inc.triggerType} SOS Incident Summary",
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            text = inc.status,
                            containerColor = if (inc.status == "ACTIVE") {
                                BrandEmergency.copy(alpha = 0.14f)
                            } else {
                                BrandSuccess.copy(alpha = 0.14f)
                            },
                            contentColor = if (inc.status == "ACTIVE") BrandEmergency else BrandSuccess
                        )
                        StatusPill(inc.deliveryStatus, colors.primaryContainer, colors.primary)
                    }
                    Text(
                        text = "Location: ${inc.locationLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface
                    )
                    Text(
                        text = "Coordinates: ${String.format(Locale.US, "%.5f", inc.latitude)}, ${String.format(Locale.US, "%.5f", inc.longitude)} • Mesh Hops: ${inc.meshHops}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    if (inc.aiSummary.isNotBlank()) {
                        HorizontalDivider(color = colors.outlineVariant)
                        Text(
                            text = "AI Responder Summary",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = inc.aiSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurface
                        )
                    }
                    if (inc.notes.isNotBlank()) {
                        Text(
                            text = "Notes: ${inc.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedIncident = null
                        onShareIncident(inc)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share Brief")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedIncident = null }) {
                    Text("Close", color = colors.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun SosReadinessTile(
    icon: ImageVector,
    title: String,
    value: String,
    accent: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline),
        shadowElevation = 1.dp,
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurface,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SosStatusStepRow(label: String, completed: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (completed) BrandSuccess else colors.onSurfaceVariant.copy(alpha = 0.35f),
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (completed) colors.onSurface else colors.onSurfaceVariant
        )
    }
}

@Composable
private fun TriggerToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LavenderIconBadge(icon = icon, sizeDp = 40)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.primary
            )
        )
    }
}

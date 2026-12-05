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
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Vibration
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
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.HardwareStatus
import com.example.core.MeshEngineState
import com.example.data.cloud.SosIncident
import com.example.data.local.OfflineSosPacketEntity
import com.example.data.local.SecurityPreferences
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCalloutBanner
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AmberWarnSoft
import com.example.ui.theme.CardBorderLavender
import com.example.ui.theme.CardWhite
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.LavenderSurfaceTint
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldSoft
import com.example.ui.theme.SlateLavender
import com.example.ui.theme.SosCrimson
import com.example.ui.theme.SosCrimsonDark
import com.example.ui.theme.SosCrimsonSoft
import com.example.viewmodel.ActiveSosState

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
    onTriggerSos: (String, Boolean) -> Unit,
    onRequestCancelSos: () -> Unit,
    onDial112: () -> Unit,
    onSendEmergencySms: () -> Unit,
    onToggleShakeSos: (Boolean) -> Unit,
    onToggleSilentDefault: (Boolean) -> Unit,
    onToggleAutoAudio: (Boolean) -> Unit,
    onFlushOfflineQueue: () -> Unit,
    onShareIncident: (SosIncident) -> Unit = {}
) {
    var countdownActive by remember { mutableStateOf(false) }
    var countdownSeconds by remember { mutableIntStateOf(3) }
    var selectedIncident by remember { mutableStateOf<SosIncident?>(null) }

    LaunchedEffect(countdownActive) {
        if (countdownActive) {
            countdownSeconds = 3
            while (countdownSeconds > 0 && countdownActive) {
                delay(1000L)
                countdownSeconds--
            }
            if (countdownActive) {
                countdownActive = false
                onTriggerSos("COUNTDOWN_HOLD", prefs.silentSosDefault)
            }
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "sosPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LavenderCanvas)
    ) {
        SafeHerSoftBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        // 1. Clean Screen Header with consistent SafeHer branding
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
                        text = "${hardware.batteryPercent}%",
                        containerColor = if (hardware.lowBatteryWarning) SosCrimsonSoft else LavenderSurfaceTint,
                        contentColor = if (hardware.lowBatteryWarning) SosCrimson else RoyalViolet
                    )
                }
                Column {
                    Text(
                        text = if (isHindi) "आपातकालीन SOS केंद्र" else "Emergency SOS",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MidnightIndigo
                    )
                    Text(
                        text = if (hardware.online) "Cloud + Offline BLE/Wi-Fi Mesh Ready" else "Offline Mesh Mode Active",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateLavender
                    )
                }
            }
        }

        // 2. Main SOS Trigger / Active Broadcast Card
        item {
            SafeHerCard(
                modifier = Modifier.widthIn(max = 640.dp),
                containerColor = if (activeSos.active) SosCrimsonSoft else CardWhite,
                borderColor = if (activeSos.active) SosCrimson.copy(alpha = 0.5f) else CardBorderLavender,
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
                            containerColor = if (hardware.online) SafeEmeraldSoft else AmberWarnSoft,
                            contentColor = if (hardware.online) SafeEmerald else AmberWarn,
                            icon = Icons.Filled.BluetoothConnected
                        )
                        StatusPill(
                            text = "${meshState.discoveredPeers.size} Relay Peer(s)",
                            containerColor = LavenderSurfaceTint,
                            contentColor = RoyalViolet
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    if (activeSos.active) {
                        Text(
                            text = if (activeSos.silentMode) "SILENT SOS ACTIVE" else "EMERGENCY SOS BROADCASTING",
                            style = MaterialTheme.typography.titleLarge,
                            color = SosCrimson,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        val mins = activeSos.elapsedSeconds / 60
                        val secs = activeSos.elapsedSeconds % 60
                        Text(
                            text = "Packet ${activeSos.packetId} • ${String.format("%02d:%02d", mins, secs)} • ${activeSos.deliveryStatus}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MidnightIndigo
                        )

                        Spacer(Modifier.height(18.dp))

                        Box(
                            modifier = Modifier.size(164.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(152.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(SosCrimson.copy(alpha = 0.20f))
                            )
                            Box(
                                modifier = Modifier
                                    .size(124.dp)
                                    .shadow(10.dp, CircleShape, spotColor = SosCrimson)
                                    .clip(CircleShape)
                                    .background(CardWhite)
                                    .padding(5.dp)
                                    .clip(CircleShape)
                                    .background(SosCrimson),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("ACTIVE", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp)
                                    Text("${activeSos.meshHops} Hop(s)", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        if (activeSos.audioRecordingActive) {
                            StatusPill(
                                text = "Encrypted Audio Evidence Recording",
                                containerColor = CardWhite,
                                contentColor = SosCrimson,
                                icon = Icons.Filled.GraphicEq
                            )
                            Spacer(Modifier.height(12.dp))
                        }

                        Surface(
                            color = CardWhite,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, CardBorderLavender),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text("Offline Relay & AI Responder Brief", style = MaterialTheme.typography.titleSmall, color = RoyalViolet)
                                Spacer(Modifier.height(4.dp))
                                if (activeSos.generatingSummary) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = RoyalViolet)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Preparing incident brief...", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                                    }
                                } else {
                                    Text(
                                        text = activeSos.aiEmergencySummary.ifBlank { meshState.lastRelayLog },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MidnightIndigo
                                    )
                                }
                                if (activeSos.relayedPeers.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Mesh Relays: ${activeSos.relayedPeers.joinToString(" -> ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SafeEmerald
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(color = CardBorderLavender)
                                Spacer(Modifier.height(8.dp))
                                Text("Emergency Alert Status", style = MaterialTheme.typography.labelMedium, color = MidnightIndigo, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                SosStatusStepRow("GPS Location Captured (${hardware.locationLabel})", completed = true)
                                SosStatusStepRow("Stored in Local Offline Queue (${activeSos.packetId})", completed = true)
                                SosStatusStepRow("Offline Mesh Broadcast (${activeSos.meshHops} hop(s))", completed = activeSos.meshHops > 0)
                                SosStatusStepRow("Cloud & Guardians Notified", completed = activeSos.deliveryStatus == "SYNCED_CLOUD")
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
                            colors = ButtonDefaults.buttonColors(containerColor = MidnightIndigo)
                        ) {
                            Icon(Icons.Filled.Lock, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (prefs.hasPinConfigured) "I'm Safe — Cancel with PIN" else "I'm Safe — Deactivate SOS")
                        }
                    } else {
                        Text(
                            text = if (countdownActive) {
                                "Emergency Countdown: ${countdownSeconds}s"
                            } else if (isHindi) {
                                "तत्काल आपातकालीन सहायता"
                            } else {
                                "One-Tap or Hold for Emergency SOS"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = if (countdownActive) SosCrimson else MidnightIndigo,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (countdownActive) {
                                "Tap Cancel below to stop before emergency broadcast triggers."
                            } else {
                                "Tap for instant SOS or Press & Hold for a 3-second countdown. Broadcasts live location & offline BLE/Wi-Fi relays."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateLavender,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(22.dp))

                        Box(
                            modifier = Modifier.size(172.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(162.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(SosCrimson.copy(alpha = if (countdownActive) 0.24f else 0.12f))
                            )
                            Box(
                                modifier = Modifier
                                    .size(134.dp)
                                    .shadow(12.dp, CircleShape, spotColor = SosCrimson)
                                    .clip(CircleShape)
                                    .background(CardWhite)
                                    .padding(5.dp)
                                    .clip(CircleShape)
                                    .background(SosCrimson)
                                    .combinedClickable(
                                        onClick = {
                                            if (countdownActive) {
                                                countdownActive = false
                                            } else {
                                                onTriggerSos("BUTTON", prefs.silentSosDefault)
                                            }
                                        },
                                        onLongClick = {
                                            if (!countdownActive) {
                                                countdownActive = true
                                            }
                                        }
                                    )
                                    .testTag("sos_big_trigger_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (countdownActive) "$countdownSeconds" else "SOS",
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = if (countdownActive) 42.sp else 32.sp,
                                        letterSpacing = 2.sp
                                    )
                                    Text(
                                        text = if (countdownActive) {
                                            "TAP TO CANCEL"
                                        } else if (prefs.silentSosDefault) {
                                            "TAP / HOLD"
                                        } else {
                                            "TAP OR HOLD"
                                        },
                                        color = Color.White.copy(alpha = 0.92f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        if (countdownActive) {
                            Button(
                                onClick = { countdownActive = false },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MidnightIndigo),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("sos_cancel_countdown_button")
                            ) {
                                Text("Cancel Countdown")
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SafeHerOutlinedButton(
                                    text = "3s Countdown SOS",
                                    icon = Icons.Filled.PowerSettingsNew,
                                    borderColor = SosCrimson.copy(alpha = 0.45f),
                                    contentColor = SosCrimson,
                                    onClick = { countdownActive = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("sos_countdown_trigger_button")
                                )
                                SafeHerOutlinedButton(
                                    text = "Silent SOS",
                                    icon = Icons.Filled.NotificationsOff,
                                    borderColor = RoyalViolet.copy(alpha = 0.45f),
                                    contentColor = RoyalViolet,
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
                            colors = ButtonDefaults.buttonColors(containerColor = SosCrimson)
                        ) {
                            Icon(Icons.Filled.Call, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Call 112")
                        }
                        Button(
                            onClick = onSendEmergencySms,
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("sos_send_sms_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                        ) {
                            Icon(Icons.Filled.Sms, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("SOS SMS")
                        }
                    }
                }
            }
        }

        // 3. Hands-Free Triggers & Consent Card
        item {
            SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (isHindi) "हैंड्स-फ़्री SOS सेटिंग्स" else "Hands-Free Triggers & Consent",
                        style = MaterialTheme.typography.titleMedium,
                        color = MidnightIndigo
                    )
                    Spacer(Modifier.height(12.dp))
                    TriggerToggleRow(
                        icon = Icons.Filled.Vibration,
                        title = "Shake-to-Trigger SOS",
                        subtitle = if (hardware.shakeGuardActive) "Accelerometer active (3 firm shakes)" else "Paused",
                        checked = prefs.shakeSosEnabled,
                        onCheckedChange = onToggleShakeSos
                    )
                    HorizontalDivider(color = CardBorderLavender.copy(alpha = 0.7f), modifier = Modifier.padding(vertical = 8.dp))
                    TriggerToggleRow(
                        icon = Icons.Filled.NotificationsOff,
                        title = "Silent SOS Default",
                        subtitle = "Discreet alert without siren or vibration",
                        checked = prefs.silentSosDefault,
                        onCheckedChange = onToggleSilentDefault
                    )
                    HorizontalDivider(color = CardBorderLavender.copy(alpha = 0.7f), modifier = Modifier.padding(vertical = 8.dp))
                    TriggerToggleRow(
                        icon = Icons.Filled.Mic,
                        title = "Auto Audio Recording (Consent)",
                        subtitle = "Encrypts ambient audio into Evidence Vault during SOS",
                        checked = prefs.autoAudioRecordConsent,
                        onCheckedChange = onToggleAutoAudio
                    )
                    Spacer(Modifier.height(12.dp))
                    SafeHerCalloutBanner(
                        icon = Icons.Filled.PowerSettingsNew,
                        text = "Tip: Rapidly pressing the Android Power button 3–5 times invokes system Emergency SOS (112) alongside SafeHer."
                    )
                }
            }
        }

        // 4. Offline Store-and-Forward Queue
        item {
            SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Offline Store-and-Forward Queue", style = MaterialTheme.typography.titleMedium, color = MidnightIndigo)
                            Text(
                                text = "${offlinePackets.count { !it.syncedToCloud }} pending sync • ${offlinePackets.size} total",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateLavender
                            )
                        }
                        TextButton(
                            onClick = onFlushOfflineQueue,
                            modifier = Modifier.testTag("sos_sync_queue_button")
                        ) {
                            Icon(Icons.Filled.CloudSync, null, tint = RoyalViolet, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Sync", color = RoyalViolet)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (offlinePackets.isEmpty()) {
                        Text(
                            text = "No queued packets. Offline SOS triggers store encrypted packets locally and auto-sync when connectivity returns.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateLavender
                        )
                    } else {
                        offlinePackets.take(5).forEach { pkt ->
                            Surface(
                                color = LavenderMist,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, CardBorderLavender),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${pkt.packetId} • ${pkt.triggerType}", style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                                        Text("${pkt.locationLabel} • ${pkt.hopCount} hop(s) • ${pkt.transport}", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                                    }
                                    StatusPill(
                                        text = if (pkt.syncedToCloud) "SYNCED" else pkt.deliveryStatus,
                                        containerColor = if (pkt.syncedToCloud) SafeEmeraldSoft else AmberWarnSoft,
                                        contentColor = if (pkt.syncedToCloud) SafeEmerald else AmberWarn
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Emergency Incident History
        if (incidentHistory.isNotEmpty()) {
            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Emergency Incident History", style = MaterialTheme.typography.titleMedium, color = MidnightIndigo)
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
                                    Text("${inc.triggerType} SOS • ${inc.locationLabel}", style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                                    if (inc.aiSummary.isNotBlank()) {
                                        Text(inc.aiSummary, style = MaterialTheme.typography.bodySmall, color = SlateLavender, maxLines = 2)
                                    }
                                    Text("Tap for full incident summary", style = MaterialTheme.typography.labelSmall, color = RoyalViolet)
                                }
                                Spacer(Modifier.width(8.dp))
                                StatusPill(
                                    text = inc.status,
                                    containerColor = if (inc.status == "ACTIVE") SosCrimsonSoft else SafeEmeraldSoft,
                                    contentColor = if (inc.status == "ACTIVE") SosCrimson else SafeEmerald
                                )
                            }
                            if (idx < incidentHistory.take(6).lastIndex) {
                                HorizontalDivider(color = CardBorderLavender.copy(alpha = 0.7f))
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
            containerColor = CardWhite,
            title = { Text("${inc.triggerType} SOS Incident Summary", color = MidnightIndigo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            text = inc.status,
                            containerColor = if (inc.status == "ACTIVE") SosCrimsonSoft else SafeEmeraldSoft,
                            contentColor = if (inc.status == "ACTIVE") SosCrimson else SafeEmerald
                        )
                        StatusPill(inc.deliveryStatus, LavenderSurfaceTint, RoyalViolet)
                    }
                    Text("Location: ${inc.locationLabel}", style = MaterialTheme.typography.bodySmall, color = MidnightIndigo)
                    Text(
                        text = "Coordinates: ${String.format("%.5f", inc.latitude)}, ${String.format("%.5f", inc.longitude)} • Mesh Hops: ${inc.meshHops}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateLavender
                    )
                    if (inc.aiSummary.isNotBlank()) {
                        HorizontalDivider(color = CardBorderLavender)
                        Text("AI Responder Summary", style = MaterialTheme.typography.labelMedium, color = RoyalViolet, fontWeight = FontWeight.Bold)
                        Text(inc.aiSummary, style = MaterialTheme.typography.bodySmall, color = MidnightIndigo)
                    }
                    if (inc.notes.isNotBlank()) {
                        Text("Notes: ${inc.notes}", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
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
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share Brief")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedIncident = null }) { Text("Close", color = SlateLavender) }
            }
        )
    }
}

@Composable
private fun SosStatusStepRow(label: String, completed: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = if (completed) SafeEmerald else SlateLavender.copy(alpha = 0.4f),
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (completed) MidnightIndigo else SlateLavender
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LavenderIconBadge(icon = icon, sizeDp = 40)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateLavender)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = RoyalViolet
            )
        )
    }
}

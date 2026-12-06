package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AllowedMediaKind
import com.example.core.HardwareStatus
import com.example.core.MediaUploadValidator
import com.example.core.MediaValidationResult
import com.example.data.local.LocalEvidenceEntity
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.StatusPill
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldSoft
import com.example.ui.theme.SosCrimson
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EvidenceVaultScreen(
    hardware: HardwareStatus,
    localEvidence: List<LocalEvidenceEntity>,
    onBack: () -> Unit,
    onToggleAudioRecord: () -> Unit,
    onCaptureEncryptedMedia: (String, String, ByteArray) -> Unit,
    onExportShare: (LocalEvidenceEntity) -> Unit,
    onDeleteItem: (LocalEvidenceEntity) -> Unit,
    onUploadRejected: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var selectedEvidenceDetail by remember { mutableStateOf<LocalEvidenceEntity?>(null) }
    var pendingDeleteEvidence by remember { mutableStateOf<LocalEvidenceEntity?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    val photoEvidencePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val validation = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    MediaUploadValidator.readAndValidateStream(stream, AllowedMediaKind.PHOTO)
                } ?: MediaValidationResult.Rejected("Unable to read selected photo.")
            } catch (_: Exception) {
                MediaValidationResult.Rejected("Unable to verify selected photo.")
            }
            when (validation) {
                is MediaValidationResult.Accepted ->
                    onCaptureEncryptedMedia("PHOTO", "Encrypted Photo Evidence", validation.bytes)
                is MediaValidationResult.Rejected ->
                    onUploadRejected(validation.reason)
            }
        }
    }

    val videoEvidencePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val validation = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    MediaUploadValidator.readAndValidateStream(stream, AllowedMediaKind.VIDEO)
                } ?: MediaValidationResult.Rejected("Unable to read selected video.")
            } catch (_: Exception) {
                MediaValidationResult.Rejected("Unable to verify selected video.")
            }
            when (validation) {
                is MediaValidationResult.Accepted ->
                    onCaptureEncryptedMedia("VIDEO", "Encrypted Video Clip", validation.bytes)
                is MediaValidationResult.Rejected ->
                    onUploadRejected(validation.reason)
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { SubScreenTopBar("Evidence Vault", onBack) }

            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LavenderIconBadge(icon = Icons.Filled.EnhancedEncryption, tint = Color.White, containerColor = RoyalViolet)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("AES-256-GCM Offline Vault", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Text("Files encrypt locally with GPS & SHA-256 checksum, then back up metadata when online.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onToggleAudioRecord,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vault_record_audio_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hardware.recordingAudio) SosCrimson else RoyalViolet
                                )
                            ) {
                                Icon(if (hardware.recordingAudio) Icons.Filled.Stop else Icons.Filled.Mic, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (hardware.recordingAudio) "Stop" else "Audio")
                            }
                            SafeHerOutlinedButton(
                                text = "Photo",
                                icon = Icons.Filled.PhotoLibrary,
                                borderColor = RoyalViolet.copy(alpha = 0.45f),
                                contentColor = RoyalViolet,
                                onClick = {
                                    photoEvidencePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vault_add_photo_button")
                            )
                            SafeHerOutlinedButton(
                                text = "Video",
                                icon = Icons.Filled.Videocam,
                                borderColor = RoyalViolet.copy(alpha = 0.45f),
                                contentColor = RoyalViolet,
                                onClick = {
                                    videoEvidencePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vault_add_video_button")
                            )
                        }
                    }
                }
            }

            if (localEvidence.isEmpty()) {
                item {
                    SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            LavenderIconBadge(Icons.Filled.Lock, sizeDp = 50)
                            Spacer(Modifier.height(10.dp))
                            Text("Vault is Empty", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Record encrypted audio or lock photo/video evidence above. All captures stay accessible offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(localEvidence, key = { it.evidenceId }) { ev ->
                    SafeHerCard(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .clickable { selectedEvidenceDetail = ev }
                            .testTag("vault_item_${ev.evidenceId}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LavenderIconBadge(
                                    icon = when (ev.mediaType) {
                                        "AUDIO" -> Icons.Filled.GraphicEq
                                        "VIDEO" -> Icons.Filled.Videocam
                                        else -> Icons.Filled.PhotoLibrary
                                    }
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(ev.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        text = "${ev.locationLabel} • ${dateFmt.format(Date(ev.createdAtMs))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "SHA-256: ${ev.checksumSha256.take(12)}... • Tap for details",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoyalViolet
                                    )
                                }
                                StatusPill(
                                    text = if (ev.syncedToCloud) "Backed Up" else "Offline Local",
                                    containerColor = if (ev.syncedToCloud) SafeEmeraldSoft else MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = if (ev.syncedToCloud) SafeEmerald else RoyalViolet
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = { selectedEvidenceDetail = ev }) {
                                    Text("Details", color = MaterialTheme.colorScheme.onSurface)
                                }
                                TextButton(onClick = { onExportShare(ev) }) {
                                    Icon(Icons.Filled.Share, null, tint = RoyalViolet, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Export", color = RoyalViolet)
                                }
                                TextButton(onClick = { pendingDeleteEvidence = ev }) {
                                    Text("Delete", color = SosCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedEvidenceDetail?.let { detail ->
        AlertDialog(
            onDismissRequest = { selectedEvidenceDetail = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(detail.title, color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        text = "${detail.mediaType} • ${if (detail.encrypted) "AES-256-GCM Encrypted" else "Local"}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = RoyalViolet
                    )
                    Text("Evidence ID: ${detail.evidenceId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("Captured: ${dateFmt.format(Date(detail.createdAtMs))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Location: ${detail.locationLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = "GPS: ${String.format(Locale.US, "%.5f", detail.latitude)}, ${String.format(Locale.US, "%.5f", detail.longitude)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (detail.durationSec > 0) {
                        Text("Duration: ${detail.durationSec}s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("Vault File: ${detail.fileName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Cloud Metadata: ${if (detail.syncedToCloud) "Synced" else "Queued Offline"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = "SHA-256 Integrity Digest:\n${detail.checksumSha256}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalViolet
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedEvidenceDetail = null
                        onExportShare(detail)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                ) { Text("Authorized Export") }
            },
            dismissButton = {
                TextButton(onClick = { selectedEvidenceDetail = null }) { Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }

    pendingDeleteEvidence?.let { toDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEvidence = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete Evidence Item?", color = SosCrimson) },
            text = {
                Text(
                    text = "Permanently erase \"${toDelete.title}\" (${toDelete.mediaType}) from this device's encrypted Evidence Vault? This action cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteItem(toDelete)
                        pendingDeleteEvidence = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SosCrimson),
                    modifier = Modifier.testTag("vault_confirm_delete_button")
                ) { Text("Delete Permanently") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEvidence = null }) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }
}

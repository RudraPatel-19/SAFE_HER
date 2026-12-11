package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.AllowedMediaKind
import com.example.core.DecryptedEvidencePreview
import com.example.core.EvidenceEncryptionMode
import com.example.core.EvidenceVaultCrypto
import com.example.core.EvidenceVaultItem
import com.example.core.EvidenceVaultUiState
import com.example.core.HardwareStatus
import com.example.core.MediaUploadValidator
import com.example.core.MediaValidationResult
import com.example.core.VaultIntegrityResult
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.StatusPill
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldSoft
import com.example.ui.theme.SosCrimson
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class VaultFilter(val label: String, val mediaType: String?) {
    ALL("All", null),
    AUDIO("Audio", "AUDIO"),
    PHOTOS("Photos", "PHOTO"),
    LOCATION("Location History", "LOCATION_HISTORY")
}

@Composable
fun EvidenceVaultScreen(
    hardware: HardwareStatus,
    evidenceItems: List<EvidenceVaultItem>,
    vaultState: EvidenceVaultUiState,
    decryptedPreview: DecryptedEvidencePreview?,
    activeEmergency: Boolean,
    recordedBreadcrumbCount: Int,
    onBack: () -> Unit,
    onToggleAudioRecord: () -> Unit,
    onCaptureCameraPhoto: (File) -> Unit,
    onCaptureEncryptedMedia: (String, String, ByteArray) -> Unit,
    onSealLocationHistory: () -> Unit,
    onSyncCloudNow: () -> Unit,
    onRestoreCloudItem: (EvidenceVaultItem) -> Unit,
    onVerifyIntegrity: (EvidenceVaultItem, String?) -> Unit,
    onOpenDecryptedPreview: (EvidenceVaultItem, String?) -> Unit,
    onCloseDecryptedPreview: () -> Unit,
    onSetRecoveryPassphrase: (String) -> Unit,
    onClearRecoveryPassphrase: () -> Unit,
    onExportShare: (EvidenceVaultItem) -> Unit,
    onDeleteItem: (EvidenceVaultItem) -> Unit,
    onUploadRejected: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var activeFilter by remember { mutableStateOf(VaultFilter.ALL) }
    var selectedEvidenceDetail by remember { mutableStateOf<EvidenceVaultItem?>(null) }
    var pendingDeleteEvidence by remember { mutableStateOf<EvidenceVaultItem?>(null) }
    var showPassphraseDialog by remember { mutableStateOf(false) }
    var pendingCameraTempFile by remember { mutableStateOf<File?>(null) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleAudioRecord()
        } else {
            onUploadRejected("Microphone permission is required to record encrypted emergency audio.")
        }
    }

    val cameraPictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraTempFile
        pendingCameraTempFile = null
        if (success && captured != null) {
            onCaptureCameraPhoto(captured)
        } else {
            runCatching { captured?.delete() }
        }
    }

    val launchCameraCapture = {
        runCatching {
            val (tempFile, uri) = EvidenceVaultCrypto.createTemporaryCameraCaptureUri(context)
            pendingCameraTempFile = tempFile
            cameraPictureLauncher.launch(uri)
        }.onFailure {
            pendingCameraTempFile = null
            onUploadRejected("Unable to open camera for encrypted photo capture.")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onUploadRejected("Camera permission is required to capture emergency photo evidence.")
        }
    }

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

    val filteredItems = remember(evidenceItems, activeFilter) {
        val target = activeFilter.mediaType
        if (target == null) evidenceItems else evidenceItems.filter { it.mediaType.equals(target, ignoreCase = true) }
    }
    val cloudBackedCount = remember(evidenceItems) { evidenceItems.count { it.hasCloudBlobBackup } }
    val pendingUploadCount = remember(evidenceItems) { evidenceItems.count { it.localFileExists && !it.hasCloudBlobBackup } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SafeHerSoftBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item { SubScreenTopBar("Evidence Vault", onBack) }

            if (activeEmergency) {
                item {
                    SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SosCrimson.copy(alpha = 0.08f))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LavenderIconBadge(
                                icon = Icons.Filled.Lock,
                                tint = Color.White,
                                containerColor = SosCrimson
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Active Emergency Capture Linked",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SosCrimson
                                )
                                Text(
                                    text = "Audio, photos, and GPS location trails captured now automatically attach to your active SOS incident and seal on resolution.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Encryption & Cloud Backup Control Header
            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LavenderIconBadge(
                                icon = Icons.Filled.EnhancedEncryption,
                                tint = Color.White,
                                containerColor = RoyalViolet
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Encrypted Local & Cloud Vault",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "AES-256-GCM ciphertext stored locally and backed up end-to-end encrypted to owner-private cloud storage.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill(
                                text = "${evidenceItems.size} Encrypted",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = RoyalViolet
                            )
                            StatusPill(
                                text = "$cloudBackedCount Cloud E2EE",
                                containerColor = SafeEmeraldSoft,
                                contentColor = SafeEmerald
                            )
                            if (pendingUploadCount > 0) {
                                StatusPill(
                                    text = "$pendingUploadCount Pending Sync",
                                    containerColor = SosCrimson.copy(alpha = 0.12f),
                                    contentColor = SosCrimson
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SafeHerOutlinedButton(
                                text = if (vaultState.passphraseModeActive) "Passphrase E2EE" else "Keystore E2EE",
                                icon = Icons.Filled.VpnKey,
                                borderColor = RoyalViolet.copy(alpha = 0.45f),
                                contentColor = RoyalViolet,
                                onClick = { showPassphraseDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vault_passphrase_mode_button")
                            )
                            Button(
                                onClick = onSyncCloudNow,
                                enabled = !vaultState.isSyncing,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vault_sync_cloud_button")
                            ) {
                                if (vaultState.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.Filled.CloudSync,
                                        contentDescription = "Sync encrypted vault to cloud",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(if (vaultState.isSyncing) "Syncing..." else "Sync Cloud")
                            }
                        }
                    }
                }
            }

            // Quick Emergency Evidence Capture Controls
            item {
                SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Capture Encrypted Evidence",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (hardware.recordingAudio) {
                                        onToggleAudioRecord()
                                    } else if (ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                    ) {
                                        onToggleAudioRecord()
                                    } else {
                                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vault_record_audio_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hardware.recordingAudio) SosCrimson else RoyalViolet
                                )
                            ) {
                                Icon(
                                    imageVector = if (hardware.recordingAudio) Icons.Filled.Stop else Icons.Filled.Mic,
                                    contentDescription = if (hardware.recordingAudio) "Stop recording" else "Record audio",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (hardware.recordingAudio) "Stop & Seal" else "Record Audio")
                            }

                            SafeHerOutlinedButton(
                                text = "Camera Photo",
                                icon = Icons.Filled.PhotoCamera,
                                borderColor = RoyalViolet.copy(alpha = 0.45f),
                                contentColor = RoyalViolet,
                                onClick = {
                                    if (ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                    ) {
                                        launchCameraCapture()
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vault_camera_photo_button")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SafeHerOutlinedButton(
                                text = "Import Photo",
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
                                text = "Seal GPS (${recordedBreadcrumbCount})",
                                icon = Icons.Filled.MyLocation,
                                borderColor = SafeEmerald.copy(alpha = 0.65f),
                                contentColor = SafeEmerald,
                                onClick = onSealLocationHistory,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("vault_seal_location_button")
                            )
                        }
                    }
                }
            }

            // Category Filter Chips
            item {
                LazyRow(
                    modifier = Modifier.widthIn(max = 640.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(VaultFilter.entries) { filter ->
                        val count = if (filter.mediaType == null) {
                            evidenceItems.size
                        } else {
                            evidenceItems.count { it.mediaType.equals(filter.mediaType, ignoreCase = true) }
                        }
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text("${filter.label} ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoyalViolet,
                                selectedLabelColor = Color.White
                            ),
                            modifier = Modifier.testTag("vault_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            // Evidence Items List
            if (filteredItems.isEmpty()) {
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
                            Text(
                                text = if (evidenceItems.isEmpty()) "Evidence Vault is Empty" else "No ${activeFilter.label} Evidence Yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Capture encrypted audio, photos, or GPS location history above. Emergency SOS sessions also auto-seal audio and location trails.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredItems, key = { it.evidenceId }) { ev ->
                    EvidenceVaultItemCard(
                        item = ev,
                        dateFmt = dateFmt,
                        integrityResult = vaultState.integrityResults[ev.evidenceId],
                        isRestoring = vaultState.restoringEvidenceId == ev.evidenceId,
                        isVerifying = vaultState.verifyingEvidenceId == ev.evidenceId,
                        onSelectDetail = { selectedEvidenceDetail = ev },
                        onOpenPreview = { onOpenDecryptedPreview(ev, null) },
                        onVerify = { onVerifyIntegrity(ev, null) },
                        onRestore = { onRestoreCloudItem(ev) },
                        onExport = { onExportShare(ev) },
                        onRequestDelete = { pendingDeleteEvidence = ev }
                    )
                }
            }
        }
    }

    // In-memory decrypted Audio/Photo/Location History preview host
    DecryptedEvidencePreviewHost(
        preview = decryptedPreview,
        onDismiss = onCloseDecryptedPreview,
        onRetryWithPassphrase = { evId, pass ->
            val target = evidenceItems.firstOrNull { it.evidenceId == evId }
            if (target != null) {
                onOpenDecryptedPreview(target, pass)
            }
        }
    )

    if (showPassphraseDialog) {
        VaultPassphraseConfigDialog(
            passphraseModeActive = vaultState.passphraseModeActive,
            onSetPassphrase = onSetRecoveryPassphrase,
            onClearPassphrase = onClearRecoveryPassphrase,
            onDismiss = { showPassphraseDialog = false }
        )
    }

    selectedEvidenceDetail?.let { detail ->
        AlertDialog(
            onDismissRequest = { selectedEvidenceDetail = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(detail.title, color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        text = "${detail.mediaType} • ${EvidenceEncryptionMode.displayLabel(detail.encryptionMode)}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = RoyalViolet
                    )
                    Text("Evidence ID: ${detail.evidenceId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    if (!detail.incidentId.isNullOrBlank()) {
                        Text("Linked SOS Incident: ${detail.incidentId}", style = MaterialTheme.typography.bodySmall, color = SosCrimson)
                    }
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
                    if (detail.pointCount > 0) {
                        Text("Encrypted GPS Points: ${detail.pointCount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (detail.fileSizeBytes > 0) {
                        Text("Encrypted Blob Size: ${formatVaultBytes(detail.fileSizeBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        text = "Cloud Backup: ${
                            when {
                                detail.hasCloudBlobBackup -> "Encrypted Blob + Metadata Synced"
                                detail.syncedToCloud -> "Metadata Synced (Blob Pending)"
                                else -> "Queued Offline"
                            }
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = "SHA-256 Plaintext Integrity Digest:\n${detail.checksumSha256}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalViolet
                    )
                }
            },
            confirmButton = {
                if (detail.localFileExists) {
                    Button(
                        onClick = {
                            selectedEvidenceDetail = null
                            onExportShare(detail)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                    ) { Text("Authorized Export") }
                } else if (detail.canRestoreFromCloud) {
                    Button(
                        onClick = {
                            selectedEvidenceDetail = null
                            onRestoreCloudItem(detail)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                    ) { Text("Restore Blob") }
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedEvidenceDetail = null }) {
                    Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    pendingDeleteEvidence?.let { toDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEvidence = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete Encrypted Evidence?", color = SosCrimson) },
            text = {
                Text(
                    text = "Permanently erase \"${toDelete.title}\" (${toDelete.mediaType}) from both this device's encrypted vault and your cloud backup? This action cannot be undone.",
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
                TextButton(onClick = { pendingDeleteEvidence = null }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun EvidenceVaultItemCard(
    item: EvidenceVaultItem,
    dateFmt: SimpleDateFormat,
    integrityResult: VaultIntegrityResult?,
    isRestoring: Boolean,
    isVerifying: Boolean,
    onSelectDetail: () -> Unit,
    onOpenPreview: () -> Unit,
    onVerify: () -> Unit,
    onRestore: () -> Unit,
    onExport: () -> Unit,
    onRequestDelete: () -> Unit
) {
    SafeHerCard(
        modifier = Modifier
            .widthIn(max = 640.dp)
            .clickable(onClick = onSelectDetail)
            .testTag("vault_item_${item.evidenceId}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LavenderIconBadge(
                    icon = when (item.mediaType.uppercase()) {
                        "AUDIO" -> Icons.Filled.GraphicEq
                        "LOCATION_HISTORY" -> Icons.Filled.MyLocation
                        "VIDEO" -> Icons.Filled.Videocam
                        else -> Icons.Filled.PhotoCamera
                    }
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = "${item.locationLabel} • ${dateFmt.format(Date(item.createdAtMs))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val metaParts = buildList {
                        if (item.pointCount > 0) add("${item.pointCount} GPS pts")
                        if (item.durationSec > 0) add("${item.durationSec}s")
                        if (item.fileSizeBytes > 0) add(formatVaultBytes(item.fileSizeBytes))
                        add("SHA-256: ${item.checksumSha256.take(10)}…")
                    }
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalViolet
                    )
                }
            }

            // Status Badges Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val (cloudLabel, cloudBg, cloudFg) = when {
                    item.hasCloudBlobBackup && item.localFileExists ->
                        Triple("Local + Cloud E2EE", SafeEmeraldSoft, SafeEmerald)
                    item.isCloudOnly ->
                        Triple("Cloud Backup Only", MaterialTheme.colorScheme.primaryContainer, RoyalViolet)
                    item.syncedToCloud ->
                        Triple("Metadata Synced", MaterialTheme.colorScheme.primaryContainer, RoyalViolet)
                    else ->
                        Triple("Local Encrypted", MaterialTheme.colorScheme.primaryContainer, RoyalViolet)
                }
                StatusPill(text = cloudLabel, containerColor = cloudBg, contentColor = cloudFg)

                if (!item.incidentId.isNullOrBlank()) {
                    StatusPill(
                        text = "SOS Linked",
                        containerColor = SosCrimson.copy(alpha = 0.12f),
                        contentColor = SosCrimson
                    )
                }

                when (integrityResult) {
                    is VaultIntegrityResult.Verified -> StatusPill(
                        text = "Integrity OK",
                        containerColor = SafeEmeraldSoft,
                        contentColor = SafeEmerald
                    )
                    is VaultIntegrityResult.Failed -> StatusPill(
                        text = "Check Failed",
                        containerColor = SosCrimson.copy(alpha = 0.14f),
                        contentColor = SosCrimson
                    )
                    else -> Unit
                }
            }

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.canRestoreFromCloud) {
                    TextButton(
                        onClick = onRestore,
                        enabled = !isRestoring,
                        modifier = Modifier.testTag("vault_restore_${item.evidenceId}")
                    ) {
                        if (isRestoring) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = RoyalViolet)
                        } else {
                            Icon(Icons.Filled.CloudDownload, contentDescription = "Restore from cloud", tint = RoyalViolet, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRestoring) "Restoring" else "Restore", color = RoyalViolet)
                    }
                }
                if (item.localFileExists) {
                    TextButton(
                        onClick = onOpenPreview,
                        modifier = Modifier.testTag("vault_open_${item.evidenceId}")
                    ) {
                        Icon(
                            imageVector = if (item.mediaType == "AUDIO") Icons.Filled.PlayArrow else Icons.Filled.Visibility,
                            contentDescription = "Decrypt and open",
                            tint = RoyalViolet,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (item.mediaType == "AUDIO") "Play" else "View", color = RoyalViolet)
                    }
                    TextButton(
                        onClick = onVerify,
                        enabled = !isVerifying,
                        modifier = Modifier.testTag("vault_verify_${item.evidenceId}")
                    ) {
                        Icon(
                            imageVector = if (integrityResult is VaultIntegrityResult.Verified) Icons.Filled.CloudDone else Icons.Filled.VerifiedUser,
                            contentDescription = "Verify cryptographic integrity",
                            tint = SafeEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isVerifying) "..." else "Verify", color = SafeEmerald)
                    }
                    TextButton(onClick = onExport) {
                        Icon(Icons.Filled.Share, contentDescription = "Export encrypted file", tint = RoyalViolet, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", color = RoyalViolet)
                    }
                }
                TextButton(onClick = onRequestDelete) {
                    Text("Delete", color = SosCrimson)
                }
            }
        }
    }
}

private fun formatVaultBytes(bytes: Long): String {
    if (bytes < 1024L) return "${bytes} B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}

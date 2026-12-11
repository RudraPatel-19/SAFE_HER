package com.example.ui.screens

import android.graphics.BitmapFactory
import android.media.MediaDataSource
import android.media.MediaPlayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.DecryptedEvidencePreview
import com.example.ui.components.StatusPill
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldSoft
import com.example.ui.theme.SosCrimson
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private class InMemoryByteArrayMediaDataSource(
    private val data: ByteArray
) : MediaDataSource() {
    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position >= data.size) return -1
        val pos = position.toInt()
        val length = minOf(size, data.size - pos)
        System.arraycopy(data, pos, buffer, offset, length)
        return length
    }

    override fun getSize(): Long = data.size.toLong()
    override fun close() = Unit
}

@Composable
fun DecryptedEvidencePreviewHost(
    preview: DecryptedEvidencePreview?,
    onDismiss: () -> Unit,
    onRetryWithPassphrase: (evidenceId: String, passphrase: String) -> Unit
) {
    when (preview) {
        null -> Unit
        is DecryptedEvidencePreview.Audio -> DecryptedAudioDialog(preview, onDismiss)
        is DecryptedEvidencePreview.Photo -> DecryptedPhotoDialog(preview, onDismiss)
        is DecryptedEvidencePreview.LocationHistory -> DecryptedLocationTrailDialog(preview, onDismiss)
        is DecryptedEvidencePreview.PassphraseRequired -> {
            var passInput by remember(preview.evidenceId) { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text("Enter Vault Recovery Passphrase", color = MaterialTheme.colorScheme.onSurface) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "\"${preview.title}\" is encrypted with a portable PBKDF2-AES-256-GCM recovery passphrase. Enter it to decrypt in memory.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = passInput,
                            onValueChange = { passInput = it },
                            label = { Text("Recovery Passphrase") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("vault_decrypt_passphrase_input")
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onRetryWithPassphrase(preview.evidenceId, passInput) },
                        enabled = passInput.trim().length >= 8,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                        modifier = Modifier.testTag("vault_decrypt_passphrase_submit")
                    ) { Text("Decrypt") }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            )
        }
        is DecryptedEvidencePreview.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = MaterialTheme.colorScheme.surface,
                title = { Text(preview.title, color = SosCrimson) },
                text = {
                    Text(
                        text = preview.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                    ) { Text("Close") }
                }
            )
        }
    }
}

@Composable
private fun DecryptedAudioDialog(
    preview: DecryptedEvidencePreview.Audio,
    onDismiss: () -> Unit
) {
    var isPlaying by remember(preview.evidenceId) { mutableStateOf(false) }
    var progress by remember(preview.evidenceId) { mutableFloatStateOf(0f) }
    var playbackError by remember(preview.evidenceId) { mutableStateOf<String?>(null) }
    var playerRef by remember(preview.evidenceId) { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(preview.evidenceId) {
        val player = runCatching {
            MediaPlayer().apply {
                setDataSource(InMemoryByteArrayMediaDataSource(preview.audioBytes))
                setOnCompletionListener {
                    isPlaying = false
                    progress = 1f
                }
                prepare()
            }
        }.onFailure {
            playbackError = "Unable to decode decrypted audio stream on this device."
        }.getOrNull()
        playerRef = player

        onDispose {
            runCatching {
                if (player?.isPlaying == true) player.stop()
                player?.release()
            }
            playerRef = null
        }
    }

    LaunchedEffect(isPlaying, playerRef) {
        while (isPlaying) {
            val mp = playerRef
            if (mp != null && mp.duration > 0) {
                progress = (mp.currentPosition.toFloat() / mp.duration.toFloat()).coerceIn(0f, 1f)
            }
            delay(150L)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = RoyalViolet)
                Spacer(Modifier.width(8.dp))
                Text(preview.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusPill(
                    text = "Decrypted in RAM Only • Never Written Plaintext",
                    containerColor = SafeEmeraldSoft,
                    contentColor = SafeEmerald
                )
                if (playbackError != null) {
                    Text(playbackError!!, style = MaterialTheme.typography.bodySmall, color = SosCrimson)
                } else {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = RoyalViolet
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Duration: ${preview.durationSec.coerceAtLeast(1L)}s",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                val mp = playerRef ?: return@Button
                                if (isPlaying) {
                                    runCatching { mp.pause() }
                                    isPlaying = false
                                } else {
                                    runCatching {
                                        if (progress >= 0.99f) mp.seekTo(0)
                                        mp.start()
                                        isPlaying = true
                                    }.onFailure {
                                        playbackError = "Playback failed."
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                            modifier = Modifier.testTag("vault_audio_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause audio" else "Play audio",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isPlaying) "Pause" else "Play")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = RoyalViolet)
            }
        }
    )
}

@Composable
private fun DecryptedPhotoDialog(
    preview: DecryptedEvidencePreview.Photo,
    onDismiss: () -> Unit
) {
    val bitmap = remember(preview.evidenceId) {
        runCatching {
            BitmapFactory.decodeByteArray(preview.imageBytes, 0, preview.imageBytes.size)?.asImageBitmap()
        }.getOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(preview.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                StatusPill(
                    text = "AES-256-GCM Decrypted In-Memory",
                    containerColor = SafeEmeraldSoft,
                    contentColor = SafeEmerald
                )
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Decrypted evidence photo: ${preview.title}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 180.dp, max = 340.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.06f))
                    )
                } else {
                    Text(
                        text = "Unable to decode decrypted image bytes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SosCrimson
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = RoyalViolet)
            }
        }
    )
}

@Composable
private fun DecryptedLocationTrailDialog(
    preview: DecryptedEvidencePreview.LocationHistory,
    onDismiss: () -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault()) }
    val snap = preview.snapshot

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = RoyalViolet)
                Spacer(Modifier.width(8.dp))
                Text(preview.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = "${snap.points.size} GPS Points",
                        containerColor = SafeEmeraldSoft,
                        contentColor = SafeEmerald
                    )
                    if (!snap.incidentId.isNullOrBlank()) {
                        StatusPill(
                            text = "SOS ${snap.incidentId.take(14)}",
                            containerColor = SosCrimson.copy(alpha = 0.12f),
                            contentColor = SosCrimson
                        )
                    }
                }
                Text(
                    text = "Primary area: ${snap.summaryLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(snap.points) { index, pt ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "#${index + 1} • ${pt.source}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = RoyalViolet
                                    )
                                    Text(
                                        text = timeFmt.format(Date(pt.timestampMs)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = pt.locationLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%.5f, %.5f (±%.0fm)",
                                        pt.latitude,
                                        pt.longitude,
                                        pt.accuracyMeters
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = RoyalViolet)
            }
        }
    )
}

@Composable
fun VaultPassphraseConfigDialog(
    passphraseModeActive: Boolean,
    onSetPassphrase: (String) -> Unit,
    onClearPassphrase: () -> Unit,
    onDismiss: () -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val mismatch = confirm.isNotEmpty() && passphrase != confirm

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VpnKey, contentDescription = null, tint = RoyalViolet)
                Spacer(Modifier.width(8.dp))
                Text("Cloud Recovery Passphrase", color = MaterialTheme.colorScheme.onSurface)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                        .padding(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Filled.EnhancedEncryption,
                            contentDescription = null,
                            tint = RoyalViolet,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "By default, evidence uses your device's Hardware Keystore (device-bound). Setting a session passphrase derives an AES-256-GCM key via PBKDF2-SHA256 so cloud backups can be restored on a new device. SafeHer never stores or uploads this passphrase.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Passphrase (min 8 characters)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_passphrase_field")
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm Passphrase") },
                    singleLine = true,
                    isError = mismatch,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_passphrase_confirm_field")
                )
                if (mismatch) {
                    Text("Passphrases do not match.", style = MaterialTheme.typography.labelSmall, color = SosCrimson)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSetPassphrase(passphrase)
                    onDismiss()
                },
                enabled = passphrase.trim().length >= 8 && passphrase == confirm,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                modifier = Modifier.testTag("vault_passphrase_save_button")
            ) { Text("Enable Portable E2EE") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (passphraseModeActive) {
                    TextButton(
                        onClick = {
                            onClearPassphrase()
                            onDismiss()
                        }
                    ) {
                        Text("Use Hardware Key", color = SosCrimson)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    )
}

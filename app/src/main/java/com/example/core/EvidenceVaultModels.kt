package com.example.core

import com.example.data.cloud.EvidenceMetadata
import com.example.data.local.LocalEvidenceEntity
import java.io.File

/**
 * Unified local + cloud representation of an encrypted Evidence Vault record.
 * Merges Room [LocalEvidenceEntity] rows with owner-private Firestore [EvidenceMetadata]
 * records so cloud-backed items remain visible and restorable across devices/reinstalls.
 */
data class EvidenceVaultItem(
    val evidenceId: String,
    val mediaType: String, // AUDIO, PHOTO, VIDEO, LOCATION_HISTORY
    val title: String,
    val checksumSha256: String,
    val latitude: Double,
    val longitude: Double,
    val locationLabel: String,
    val durationSec: Long,
    val incidentId: String?,
    val createdAtMs: Long,
    val localFilePath: String,
    val localFileName: String,
    val localFileExists: Boolean,
    val syncedToCloud: Boolean,
    val storageUrl: String,
    val fileSizeBytes: Long,
    val encryptionMode: String,
    val pointCount: Int,
    val localEntity: LocalEvidenceEntity? = null,
    val cloudMetadata: EvidenceMetadata? = null
) {
    val hasCloudBlobBackup: Boolean
        get() = storageUrl.isNotBlank()

    val isCloudOnly: Boolean
        get() = !localFileExists && (syncedToCloud || cloudMetadata != null)

    val canRestoreFromCloud: Boolean
        get() = !localFileExists && storageUrl.isNotBlank()

    companion object {
        fun mergeLocalAndCloud(
            localItems: List<LocalEvidenceEntity>,
            cloudItems: List<EvidenceMetadata>
        ): List<EvidenceVaultItem> {
            val cloudById = cloudItems.associateBy { it.id }
            val merged = LinkedHashMap<String, EvidenceVaultItem>()

            for (local in localItems) {
                val cloud = cloudById[local.evidenceId]
                val fileExists = local.filePath.isNotBlank() && File(local.filePath).exists()
                val effectiveStorageUrl = local.storageUrl.ifBlank { cloud?.storageUrl.orEmpty() }
                val effectiveSize = if (local.fileSizeBytes > 0L) {
                    local.fileSizeBytes
                } else {
                    cloud?.fileSizeBytes ?: if (fileExists) File(local.filePath).length() else 0L
                }
                val effectivePointCount = if (local.pointCount > 0) {
                    local.pointCount
                } else {
                    cloud?.pointCount?.toInt() ?: 0
                }
                val effectiveMode = local.encryptionMode.ifBlank {
                    cloud?.encryptionMode.orEmpty().ifBlank { EvidenceEncryptionMode.DEVICE_KEYSTORE_AES256_GCM }
                }
                merged[local.evidenceId] = EvidenceVaultItem(
                    evidenceId = local.evidenceId,
                    mediaType = local.mediaType,
                    title = local.title,
                    checksumSha256 = local.checksumSha256,
                    latitude = local.latitude,
                    longitude = local.longitude,
                    locationLabel = local.locationLabel,
                    durationSec = local.durationSec,
                    incidentId = local.incidentId?.ifBlank { null } ?: cloud?.incidentId?.ifBlank { null },
                    createdAtMs = local.createdAtMs,
                    localFilePath = local.filePath,
                    localFileName = local.fileName,
                    localFileExists = fileExists,
                    syncedToCloud = local.syncedToCloud || cloud != null,
                    storageUrl = effectiveStorageUrl,
                    fileSizeBytes = effectiveSize,
                    encryptionMode = effectiveMode,
                    pointCount = effectivePointCount,
                    localEntity = local,
                    cloudMetadata = cloud
                )
            }

            for (cloud in cloudItems) {
                if (cloud.id.isBlank() || merged.containsKey(cloud.id)) continue
                val createdMs = (cloud.createdAt?.seconds ?: 0L) * 1000L
                merged[cloud.id] = EvidenceVaultItem(
                    evidenceId = cloud.id,
                    mediaType = cloud.mediaType.ifBlank { "AUDIO" },
                    title = cloud.title.ifBlank { "Cloud Encrypted Evidence" },
                    checksumSha256 = cloud.checksum,
                    latitude = cloud.latitude,
                    longitude = cloud.longitude,
                    locationLabel = cloud.locationLabel.ifBlank { "Recorded Location" },
                    durationSec = cloud.durationSec,
                    incidentId = cloud.incidentId.ifBlank { null },
                    createdAtMs = if (createdMs > 0L) createdMs else System.currentTimeMillis(),
                    localFilePath = "",
                    localFileName = cloud.localFileName,
                    localFileExists = false,
                    syncedToCloud = true,
                    storageUrl = cloud.storageUrl,
                    fileSizeBytes = cloud.fileSizeBytes,
                    encryptionMode = cloud.encryptionMode.ifBlank { EvidenceEncryptionMode.DEVICE_KEYSTORE_AES256_GCM },
                    pointCount = cloud.pointCount.toInt(),
                    localEntity = null,
                    cloudMetadata = cloud
                )
            }

            return merged.values.sortedByDescending { it.createdAtMs }
        }
    }
}

data class EvidenceVaultUiState(
    val isSyncing: Boolean = false,
    val restoringEvidenceId: String? = null,
    val verifyingEvidenceId: String? = null,
    val passphraseModeActive: Boolean = false,
    val integrityResults: Map<String, VaultIntegrityResult> = emptyMap()
)

sealed class DecryptedEvidencePreview {
    data class Audio(
        val evidenceId: String,
        val title: String,
        val audioBytes: ByteArray,
        val durationSec: Long
    ) : DecryptedEvidencePreview()

    data class Photo(
        val evidenceId: String,
        val title: String,
        val imageBytes: ByteArray
    ) : DecryptedEvidencePreview()

    data class LocationHistory(
        val evidenceId: String,
        val title: String,
        val snapshot: EncryptedLocationTrailSnapshot
    ) : DecryptedEvidencePreview()

    data class PassphraseRequired(
        val evidenceId: String,
        val title: String
    ) : DecryptedEvidencePreview()

    data class Error(
        val evidenceId: String,
        val title: String,
        val message: String
    ) : DecryptedEvidencePreview()
}

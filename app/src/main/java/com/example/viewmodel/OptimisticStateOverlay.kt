package com.example.viewmodel

import com.example.data.cloud.CommunityReport
import com.example.data.cloud.TrustedGuardian
import com.example.data.cloud.UserProfile
import com.example.data.cloud.VolunteerProfile

/**
 * Pure-Kotlin optimistic UI state overlays with per-operation rollback & server reconciliation.
 *
 * Each user action applies an optimistic mutation immediately to the exposed UI StateFlow:
 * - On server confirmation: the optimistic overlay reconciles cleanly with authoritative server data
 *   (and deduplicates temporary IDs against confirmed server IDs so items never flash or duplicate).
 * - On server failure: only the failed operation is rolled back so concurrent edits remain intact
 *   and the UI restores the exact pre-action state with an error message.
 */
data class OptimisticProfilePatch(
    val opId: String,
    val fullName: String? = null,
    val phone: String? = null,
    val dob: String? = null,
    val address: String? = null,
    val bloodGroup: String? = null,
    val medicalNotes: String? = null,
    val photoUri: String? = null,
    val volunteerMode: Boolean? = null
) {
    fun applyTo(base: UserProfile?): UserProfile? {
        val current = base ?: return null
        return current.copy(
            fullName = fullName ?: current.fullName,
            phone = phone ?: current.phone,
            dob = dob ?: current.dob,
            address = address ?: current.address,
            bloodGroup = bloodGroup ?: current.bloodGroup,
            medicalNotes = medicalNotes ?: current.medicalNotes,
            photoUri = photoUri ?: current.photoUri,
            volunteerMode = volunteerMode ?: current.volunteerMode
        )
    }
}

data class OptimisticProfileOverlay(
    val pendingPatches: List<OptimisticProfilePatch> = emptyList()
) {
    fun addPatch(patch: OptimisticProfilePatch): OptimisticProfileOverlay =
        copy(pendingPatches = pendingPatches + patch)

    fun clearPatch(opId: String): OptimisticProfileOverlay =
        copy(pendingPatches = pendingPatches.filterNot { it.opId == opId })

    fun merge(serverProfile: UserProfile?): UserProfile? {
        if (pendingPatches.isEmpty()) return serverProfile
        var merged = serverProfile
        pendingPatches.forEach { patch ->
            merged = patch.applyTo(merged)
        }
        return merged
    }
}

data class OptimisticGuardianAdd(
    val opId: String,
    val guardian: TrustedGuardian,
    val confirmedServerId: String? = null
)

data class OptimisticGuardianUpdate(
    val opId: String,
    val guardianId: String,
    val name: String? = null,
    val phone: String? = null,
    val relation: String? = null,
    val priority: Long? = null,
    val verified: Boolean? = null,
    val inviteStatus: String? = null,
    val liveShareEnabled: Boolean? = null
) {
    fun applyTo(item: TrustedGuardian): TrustedGuardian = item.copy(
        name = name ?: item.name,
        phone = phone ?: item.phone,
        relation = relation ?: item.relation,
        priority = priority ?: item.priority,
        verified = verified ?: item.verified,
        inviteStatus = inviteStatus ?: item.inviteStatus,
        liveShareEnabled = liveShareEnabled ?: item.liveShareEnabled
    )
}

data class OptimisticGuardianDelete(
    val opId: String,
    val guardianId: String
)

data class OptimisticGuardiansOverlay(
    val pendingAdds: List<OptimisticGuardianAdd> = emptyList(),
    val pendingUpdates: List<OptimisticGuardianUpdate> = emptyList(),
    val pendingDeletes: List<OptimisticGuardianDelete> = emptyList()
) {
    fun addOptimistic(opId: String, guardian: TrustedGuardian): OptimisticGuardiansOverlay =
        copy(pendingAdds = pendingAdds + OptimisticGuardianAdd(opId = opId, guardian = guardian))

    fun addUpdate(update: OptimisticGuardianUpdate): OptimisticGuardiansOverlay =
        copy(pendingUpdates = pendingUpdates + update)

    fun addDelete(opId: String, guardianId: String): OptimisticGuardiansOverlay =
        copy(pendingDeletes = pendingDeletes + OptimisticGuardianDelete(opId = opId, guardianId = guardianId))

    fun confirmAdd(opId: String, serverId: String): OptimisticGuardiansOverlay =
        copy(
            pendingAdds = pendingAdds.map {
                if (it.opId == opId) it.copy(confirmedServerId = serverId) else it
            }
        )

    fun clearOperation(opId: String): OptimisticGuardiansOverlay = copy(
        pendingAdds = pendingAdds.filterNot { it.opId == opId },
        pendingUpdates = pendingUpdates.filterNot { it.opId == opId },
        pendingDeletes = pendingDeletes.filterNot { it.opId == opId }
    )

    fun merge(serverGuardians: List<TrustedGuardian>): List<TrustedGuardian> {
        if (pendingAdds.isEmpty() && pendingUpdates.isEmpty() && pendingDeletes.isEmpty()) {
            return serverGuardians
        }
        val deletedIds = pendingDeletes.map { it.guardianId }.toSet()
        val serverIds = serverGuardians.map { it.id }.toSet()

        val updatedServer = serverGuardians
            .filterNot { it.id in deletedIds }
            .map { guardian ->
                var patched = guardian
                pendingUpdates.forEach { upd ->
                    if (upd.guardianId == patched.id) {
                        patched = upd.applyTo(patched)
                    }
                }
                patched
            }

        val visibleOptimisticAdds = pendingAdds
            .filter { add ->
                val confirmedId = add.confirmedServerId
                val alreadyInServer = confirmedId != null && confirmedId in serverIds
                val alreadyMatchedByPhone = serverGuardians.any {
                    it.phone.equals(add.guardian.phone, ignoreCase = true) &&
                        it.name.equals(add.guardian.name, ignoreCase = true)
                }
                !alreadyInServer && !alreadyMatchedByPhone && add.guardian.id !in deletedIds
            }
            .map { add ->
                var patched = add.guardian
                pendingUpdates.forEach { upd ->
                    if (upd.guardianId == patched.id) {
                        patched = upd.applyTo(patched)
                    }
                }
                patched
            }

        return (updatedServer + visibleOptimisticAdds).sortedBy { it.priority }
    }
}

data class OptimisticReportAdd(
    val opId: String,
    val report: CommunityReport,
    val confirmedServerId: String? = null
)

data class OptimisticReportStatusUpdate(
    val opId: String,
    val reportId: String,
    val status: String
)

data class OptimisticReportDelete(
    val opId: String,
    val reportId: String
)

data class OptimisticReportsOverlay(
    val pendingAdds: List<OptimisticReportAdd> = emptyList(),
    val pendingStatusUpdates: List<OptimisticReportStatusUpdate> = emptyList(),
    val pendingDeletes: List<OptimisticReportDelete> = emptyList()
) {
    fun addOptimistic(opId: String, report: CommunityReport): OptimisticReportsOverlay =
        copy(pendingAdds = pendingAdds + OptimisticReportAdd(opId = opId, report = report))

    fun addStatusUpdate(opId: String, reportId: String, status: String): OptimisticReportsOverlay =
        copy(pendingStatusUpdates = pendingStatusUpdates + OptimisticReportStatusUpdate(opId, reportId, status))

    fun addDelete(opId: String, reportId: String): OptimisticReportsOverlay =
        copy(pendingDeletes = pendingDeletes + OptimisticReportDelete(opId, reportId))

    fun confirmAdd(opId: String, serverId: String): OptimisticReportsOverlay =
        copy(
            pendingAdds = pendingAdds.map {
                if (it.opId == opId) it.copy(confirmedServerId = serverId) else it
            }
        )

    fun clearOperation(opId: String): OptimisticReportsOverlay = copy(
        pendingAdds = pendingAdds.filterNot { it.opId == opId },
        pendingStatusUpdates = pendingStatusUpdates.filterNot { it.opId == opId },
        pendingDeletes = pendingDeletes.filterNot { it.opId == opId }
    )

    fun merge(serverReports: List<CommunityReport>): List<CommunityReport> {
        if (pendingAdds.isEmpty() && pendingStatusUpdates.isEmpty() && pendingDeletes.isEmpty()) {
            return serverReports
        }
        val deletedIds = pendingDeletes.map { it.reportId }.toSet()
        val statusByReportId = LinkedHashMap<String, String>()
        pendingStatusUpdates.forEach { upd ->
            statusByReportId[upd.reportId] = upd.status
        }

        val serverIds = serverReports.map { it.id }.toSet()
        val updatedServer = serverReports
            .filterNot { it.id in deletedIds }
            .map { report ->
                val patchedStatus = statusByReportId[report.id]
                if (patchedStatus != null) report.copy(status = patchedStatus) else report
            }

        val visibleAdds = pendingAdds
            .filter { add ->
                val confirmedId = add.confirmedServerId
                val alreadyInServer = confirmedId != null && confirmedId in serverIds
                !alreadyInServer && add.report.id !in deletedIds
            }
            .map { add ->
                val patchedStatus = statusByReportId[add.report.id]
                if (patchedStatus != null) add.report.copy(status = patchedStatus) else add.report
            }

        return visibleAdds.reversed() + updatedServer
    }
}

data class OptimisticVolunteerUpsert(
    val opId: String,
    val profile: VolunteerProfile
)

data class OptimisticVolunteersOverlay(
    val pendingUpserts: List<OptimisticVolunteerUpsert> = emptyList()
) {
    fun addUpsert(opId: String, profile: VolunteerProfile): OptimisticVolunteersOverlay =
        copy(pendingUpserts = pendingUpserts + OptimisticVolunteerUpsert(opId, profile))

    fun clearOperation(opId: String): OptimisticVolunteersOverlay =
        copy(pendingUpserts = pendingUpserts.filterNot { it.opId == opId })

    fun merge(serverVolunteers: List<VolunteerProfile>): List<VolunteerProfile> {
        if (pendingUpserts.isEmpty()) return serverVolunteers
        val byUserId = LinkedHashMap<String, VolunteerProfile>()
        serverVolunteers.forEach { v ->
            val key = v.userId.ifBlank { v.id }
            byUserId[key] = v
        }
        pendingUpserts.forEach { upsert ->
            val key = upsert.profile.userId.ifBlank { upsert.profile.id }
            byUserId[key] = upsert.profile
        }
        return byUserId.values.toList()
    }
}

package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.cloud.GuardianBatchOp
import com.example.data.cloud.TrustedGuardian
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerIconSquareButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.StatusPill
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandSecondary
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.InterFont
import java.util.UUID

private val RelationshipOptions = listOf(
    "Mother",
    "Father",
    "Sister",
    "Brother",
    "Partner",
    "Friend",
    "Colleague",
    "Other"
)

private data class GuardianCardDraft(
    val localKey: String = UUID.randomUUID().toString(),
    val existingId: String? = null,
    val fullName: String = "",
    val phoneNumber: String = "",
    val relationship: String = "",
    val photoUri: Uri? = null,
    val originalName: String = "",
    val originalPhone: String = "",
    val originalRelation: String = ""
)

@Composable
fun TrustedGuardiansScreen(
    guardians: List<TrustedGuardian>,
    onBack: () -> Unit,
    onAddGuardian: (String, String, String, Long) -> Unit,
    onToggleVerified: (TrustedGuardian) -> Unit,
    onToggleLiveShare: (TrustedGuardian) -> Unit,
    onDeleteGuardian: (String) -> Unit,
    onCallGuardian: (String) -> Unit,
    onUpdateGuardian: (String, String, String, String, Long) -> Unit = { _, _, _, _, _ -> },
    onSaveGuardiansBatch: ((List<GuardianBatchOp>) -> Unit)? = null
) {
    BackHandler(onBack = onBack)

    val colors = MaterialTheme.colorScheme

    val drafts = remember {
        mutableStateListOf<GuardianCardDraft>().apply {
            if (guardians.isEmpty()) {
                add(GuardianCardDraft())
                add(GuardianCardDraft())
            } else {
                guardians.take(5).forEach { g ->
                    add(
                        GuardianCardDraft(
                            localKey = g.id.ifBlank { UUID.randomUUID().toString() },
                            existingId = g.id,
                            fullName = g.name,
                            phoneNumber = g.phone,
                            relationship = g.relation,
                            originalName = g.name,
                            originalPhone = g.phone,
                            originalRelation = g.relation
                        )
                    )
                }
                if (size < 2) {
                    add(GuardianCardDraft())
                }
            }
        }
    }

    var hasInitializedFromCloud by remember { mutableStateOf(guardians.isNotEmpty()) }
    LaunchedEffect(guardians) {
        if (!hasInitializedFromCloud && guardians.isNotEmpty()) {
            val allEmpty = drafts.all {
                it.existingId == null && it.fullName.isBlank() && it.phoneNumber.isBlank() && it.relationship.isBlank()
            }
            if (allEmpty) {
                drafts.clear()
                guardians.take(5).forEach { g ->
                    drafts.add(
                        GuardianCardDraft(
                            localKey = g.id.ifBlank { UUID.randomUUID().toString() },
                            existingId = g.id,
                            fullName = g.name,
                            phoneNumber = g.phone,
                            relationship = g.relation,
                            originalName = g.name,
                            originalPhone = g.phone,
                            originalRelation = g.relation
                        )
                    )
                }
                if (drafts.size < 2) {
                    drafts.add(GuardianCardDraft())
                }
            }
            hasInitializedFromCloud = true
        }
    }

    var activePhotoIndex by remember { mutableIntStateOf(-1) }
    var selectedGuardianDetail by remember { mutableStateOf<TrustedGuardian?>(null) }
    var pendingDeleteIndex by remember { mutableStateOf<Int?>(null) }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && activePhotoIndex in drafts.indices) {
            val current = drafts[activePhotoIndex]
            drafts[activePhotoIndex] = current.copy(photoUri = uri)
        }
        activePhotoIndex = -1
    }

    fun persistDraftsAndContinue() {
        val batchOps = buildList {
            drafts.forEachIndexed { idx, draft ->
                val cleanName = draft.fullName.trim()
                val cleanPhone = draft.phoneNumber.trim()
                val cleanRelation = draft.relationship.trim().ifBlank { "Family" }
                val priority = (idx + 1).toLong()
                if (cleanName.isNotEmpty() && cleanPhone.filter { it.isDigit() }.length >= 3) {
                    val isNew = draft.existingId == null
                    val isChanged = cleanName != draft.originalName ||
                        cleanPhone != draft.originalPhone ||
                        cleanRelation != draft.originalRelation
                    if (isNew || isChanged) {
                        add(
                            GuardianBatchOp(
                                existingId = draft.existingId,
                                name = cleanName,
                                phone = cleanPhone,
                                relation = cleanRelation,
                                priority = priority
                            )
                        )
                    }
                }
            }
        }
        if (batchOps.isNotEmpty()) {
            if (onSaveGuardiansBatch != null) {
                onSaveGuardiansBatch(batchOps)
            } else {
                batchOps.forEach { op ->
                    if (op.existingId == null) {
                        onAddGuardian(op.name, op.phone, op.relation, op.priority)
                    } else {
                        onUpdateGuardian(op.existingId, op.name, op.phone, op.relation, op.priority)
                    }
                }
            }
        }
        onBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        SafeHerSoftBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SafeHerIconSquareButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        modifier = Modifier.testTag("subscreen_back_button")
                    )

                    SafeHerBrandMark(compact = true)

                    StatusPill(
                        text = "${guardians.size}/5 Active",
                        containerColor = colors.primaryContainer,
                        contentColor = colors.primary
                    )
                }

                // Hero Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(BrandPrimary, BrandSecondary)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Trusted Contacts",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Add up to 5 family members or close friends who receive instant SOS alerts & live location links.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }
                    }
                }

                // Guardian Draft Cards
                drafts.forEachIndexed { index, draft ->
                    val savedGuardian = remember(guardians, draft.existingId) {
                        draft.existingId?.let { id -> guardians.firstOrNull { it.id == id } }
                    }
                    GuardianSetupCard(
                        index = index,
                        draft = draft,
                        savedGuardian = savedGuardian,
                        onNameChange = { updated ->
                            drafts[index] = draft.copy(fullName = updated)
                        },
                        onPhoneChange = { updated ->
                            drafts[index] = draft.copy(phoneNumber = updated)
                        },
                        onRelationshipChange = { updated ->
                            drafts[index] = draft.copy(relationship = updated)
                        },
                        onPickPhoto = {
                            activePhotoIndex = index
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onDelete = {
                            if (draft.existingId != null) {
                                pendingDeleteIndex = index
                            } else if (drafts.size > 1) {
                                drafts.removeAt(index)
                            } else {
                                drafts[0] = GuardianCardDraft()
                            }
                        },
                        onCall = {
                            val targetPhone = draft.phoneNumber.trim()
                            if (targetPhone.isNotEmpty()) onCallGuardian(targetPhone)
                        },
                        onToggleVerify = { savedGuardian?.let(onToggleVerified) },
                        onToggleLiveShare = { savedGuardian?.let(onToggleLiveShare) },
                        onInspectDetails = { savedGuardian?.let { selectedGuardianDetail = it } }
                    )
                }

                // Add Another Contact Dashed CTA
                val canAddMore = drafts.size < 5
                val dashColor = colors.primary.copy(alpha = 0.65f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .alpha(if (canAddMore) 1f else 0.45f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surface)
                        .drawBehind {
                            val strokePx = 1.4.dp.toPx()
                            val cornerPx = 16.dp.toPx()
                            drawRoundRect(
                                color = dashColor,
                                style = Stroke(
                                    width = strokePx,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                ),
                                cornerRadius = CornerRadius(cornerPx, cornerPx)
                            )
                        }
                        .clickable(enabled = canAddMore) {
                            if (drafts.size < 5) {
                                drafts.add(GuardianCardDraft())
                            }
                        }
                        .testTag("guardian_add_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddCircleOutline,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (canAddMore) "Add Another Trusted Contact" else "Maximum 5 Contacts Reached",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Info Banner
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.20f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(colors.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = BrandSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Trusted contacts receive SOS SMS, live GPS links, and journey delay alerts based on priority rank.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Save & Continue CTA
                VioletGradientButton(
                    text = "Save Trusted Contacts",
                    onClick = { persistDraftsAndContinue() },
                    trailingArrow = true,
                    modifier = Modifier.testTag("guardian_continue_button")
                )

                TextButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("guardian_skip_button")
                ) {
                    Text(
                        text = "Back Without Saving",
                        color = colors.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    selectedGuardianDetail?.let { g ->
        val latest = guardians.firstOrNull { it.id == g.id } ?: g
        AlertDialog(
            onDismissRequest = { selectedGuardianDetail = null },
            containerColor = colors.surface,
            title = {
                Text(
                    text = latest.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Relationship: ${latest.relation}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    Text("Phone: ${latest.phone}", style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
                    Text("Priority Rank: #${latest.priority}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    HorizontalDivider(color = colors.outlineVariant)
                    Text(
                        text = "Verification Status: ${if (latest.verified) "Verified Trusted Contact" else "Invite Pending"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (latest.verified) BrandSuccess else colors.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Live Location Sharing: ${if (latest.liveShareEnabled) "Enabled during Safe Journeys & SOS" else "Paused"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedGuardianDetail = null
                        onCallGuardian(latest.phone)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary)
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Call Guardian")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { onToggleVerified(latest) }) {
                        Text(if (latest.verified) "Unverify" else "Mark Verified", color = colors.primary)
                    }
                    TextButton(onClick = { selectedGuardianDetail = null }) {
                        Text("Close", color = colors.onSurfaceVariant)
                    }
                }
            }
        )
    }

    pendingDeleteIndex?.let { delIdx ->
        val targetDraft = drafts.getOrNull(delIdx)
        if (targetDraft != null) {
            AlertDialog(
                onDismissRequest = { pendingDeleteIndex = null },
                containerColor = colors.surface,
                title = { Text("Remove Trusted Guardian?", color = BrandEmergency, fontWeight = FontWeight.Bold) },
                text = {
                    Text(
                        text = "Remove ${targetDraft.fullName.ifBlank { "this contact" }} from your emergency safety network? They will no longer receive SOS alerts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            targetDraft.existingId?.let { onDeleteGuardian(it) }
                            if (drafts.size > 1) {
                                drafts.removeAt(delIdx)
                            } else {
                                drafts[0] = GuardianCardDraft()
                            }
                            pendingDeleteIndex = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandEmergency),
                        modifier = Modifier.testTag("guardian_confirm_delete_button")
                    ) { Text("Remove") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteIndex = null }) {
                        Text("Cancel", color = colors.onSurfaceVariant)
                    }
                }
            )
        }
    }
}

@Composable
private fun GuardianSetupCard(
    index: Int,
    draft: GuardianCardDraft,
    savedGuardian: TrustedGuardian?,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onRelationshipChange: (String) -> Unit,
    onPickPhoto: () -> Unit,
    onDelete: () -> Unit,
    onCall: () -> Unit,
    onToggleVerify: () -> Unit,
    onToggleLiveShare: () -> Unit,
    onInspectDetails: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var relationMenuExpanded by remember { mutableStateOf(false) }

    SafeHerCard(cornerRadius = 20.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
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
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colors.primaryContainer
                    ) {
                        Text(
                            text = "#${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "Trusted Contact",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDelete)
                        .testTag("guardian_delete_button_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = "Remove Trusted Guardian ${index + 1}",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(72.dp)
                        .clickable(onClick = onPickPhoto)
                        .testTag("guardian_avatar_picker_$index"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(colors.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (draft.photoUri != null) {
                            AsyncImage(
                                model = draft.photoUri,
                                contentDescription = "Trusted Guardian ${index + 1} Photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = "Profile Placeholder",
                                tint = colors.primary.copy(alpha = 0.65f),
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .offset(x = 1.dp, y = 1.dp)
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(colors.surface)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(colors.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = "Select Guardian Photo",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GuardianCompactField(
                        value = draft.fullName,
                        onValueChange = onNameChange,
                        placeholder = "Full Name",
                        icon = Icons.Outlined.Person,
                        keyboardType = KeyboardType.Text,
                        testTag = "guardian_name_input_$index"
                    )

                    GuardianCompactField(
                        value = draft.phoneNumber,
                        onValueChange = onPhoneChange,
                        placeholder = "Phone Number",
                        icon = Icons.Outlined.Phone,
                        keyboardType = KeyboardType.Phone,
                        testTag = "guardian_phone_input_$index"
                    )

                    Box(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surfaceVariant.copy(alpha = 0.45f))
                                .border(1.dp, colors.outline, RoundedCornerShape(12.dp))
                                .clickable { relationMenuExpanded = true }
                                .padding(horizontal = 12.dp)
                                .testTag("guardian_relation_dropdown_$index"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Groups,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = draft.relationship.ifBlank { "Relationship" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (draft.relationship.isBlank()) {
                                    colors.onSurfaceVariant.copy(alpha = 0.72f)
                                } else {
                                    colors.onSurface
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Select Relationship",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }

                        DropdownMenu(
                            expanded = relationMenuExpanded,
                            onDismissRequest = { relationMenuExpanded = false },
                            containerColor = colors.surface
                        ) {
                            RelationshipOptions.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onSurface
                                        )
                                    },
                                    onClick = {
                                        onRelationshipChange(option)
                                        relationMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (savedGuardian != null) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = colors.outlineVariant)
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onToggleVerify,
                        shape = RoundedCornerShape(50),
                        color = if (savedGuardian.verified) {
                            BrandSuccess.copy(alpha = 0.14f)
                        } else {
                            colors.primaryContainer
                        },
                        modifier = Modifier.testTag("guardian_verify_chip_$index")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (savedGuardian.verified) Icons.Filled.CheckCircle else Icons.Filled.VerifiedUser,
                                contentDescription = "Verify guardian",
                                tint = if (savedGuardian.verified) BrandSuccess else colors.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (savedGuardian.verified) "Verified" else "Verify",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (savedGuardian.verified) BrandSuccess else colors.primary
                            )
                        }
                    }

                    Surface(
                        onClick = onToggleLiveShare,
                        shape = RoundedCornerShape(50),
                        color = if (savedGuardian.liveShareEnabled) {
                            colors.primaryContainer
                        } else {
                            colors.surfaceVariant
                        },
                        modifier = Modifier.testTag("guardian_liveshare_chip_$index")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = "Toggle live location share",
                                tint = if (savedGuardian.liveShareEnabled) colors.primary else colors.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = if (savedGuardian.liveShareEnabled) "Live GPS" else "GPS Off",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (savedGuardian.liveShareEnabled) colors.primary else colors.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Surface(
                        onClick = onInspectDetails,
                        shape = RoundedCornerShape(50),
                        color = colors.surfaceVariant,
                        modifier = Modifier.testTag("guardian_details_btn_$index")
                    ) {
                        Text(
                            text = "Details",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        onClick = onCall,
                        shape = CircleShape,
                        color = BrandSuccess,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("guardian_call_btn_$index")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = "Call ${savedGuardian.name}",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuardianCompactField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    keyboardType: KeyboardType,
    testTag: String
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceVariant.copy(alpha = 0.45f))
            .border(1.dp, colors.outline, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant.copy(alpha = 0.72f)
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = TextStyle(
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = colors.onSurface
                ),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            )
        }
    }
}

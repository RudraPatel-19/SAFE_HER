package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.cloud.GuardianBatchOp
import com.example.data.cloud.TrustedGuardian
import com.example.ui.theme.InterFont
import com.example.ui.theme.PlusJakartaSans
import java.util.UUID

// Exact palette tokens sampled from SafeHer Guardian Setup reference (image_603fc9ec.png)
private val GuardianTopBg = Color(0xFFFCFBFD)
private val GuardianCanvasLavender = Color(0xFFF3EAFD)
private val GuardianCanvasBottom = Color(0xFFF8F4FE)
private val GuardianNavy = Color(0xFF1E183C)
private val GuardianBodyGray = Color(0xFF5A566E)
private val GuardianMutedGray = Color(0xFF7A768C)
private val GuardianPlaceholderGray = Color(0xFF9893A8)
private val GuardianPurplePrimary = Color(0xFF8B45D8)
private val GuardianPurpleGradTop = Color(0xFFB077EE)
private val GuardianPurpleGradMid = Color(0xFF9B5AE4)
private val GuardianPurpleGradBot = Color(0xFF8A45D8)
private val GuardianStepPillBg = Color(0xFFF4EDFC)
private val GuardianStepPillBorder = Color(0xFFE8DCF8)
private val GuardianStepInactiveBar = Color(0xFFE6DDF4)
private val GuardianCardBorder = Color(0xFFEEE8F7)
private val GuardianInputBorder = Color(0xFFE2DFEC)
private val GuardianInputIconTint = Color(0xFF433F59)
private val GuardianAvatarBg = Color(0xFFF5EFFC)
private val GuardianAvatarSilhouette = Color(0xFFC6A5F0)
private val GuardianBannerBg = Color(0xFFF3EAFC)
private val GuardianBannerBorder = Color(0xFFD8C2F3)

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

    // Sync initial cloud-loaded guardians if drafts are still untouched blanks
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

    // Zero-permission Android Photo Picker for guardian avatars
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
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to GuardianTopBg,
                        0.28f to GuardianCanvasLavender,
                        0.72f to GuardianCanvasLavender,
                        1.0f to GuardianCanvasBottom
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Seamless light status bar area + Header row matching reference exactly
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(GuardianTopBg)
                    .statusBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .height(48.dp)
                ) {
                    // Rounded square back button on the left
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(44.dp)
                            .shadow(
                                elevation = 3.dp,
                                shape = RoundedCornerShape(13.dp),
                                ambientColor = GuardianPurplePrimary.copy(alpha = 0.14f),
                                spotColor = GuardianPurplePrimary.copy(alpha = 0.16f)
                            )
                            .clip(RoundedCornerShape(13.dp))
                            .background(Color.White)
                            .border(1.dp, GuardianCardBorder, RoundedCornerShape(13.dp))
                            .clickable(onClick = onBack)
                            .testTag("subscreen_back_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = GuardianNavy,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Centered purple SafeHer shield-heart logo and text
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_safeher_logo_shield),
                            contentDescription = "SafeHer Logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "SafeHer",
                            style = TextStyle(
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                letterSpacing = (-0.2).sp,
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xFF7B3CE0),
                                        Color(0xFFAA74EB)
                                    )
                                )
                            )
                        )
                    }

                    // Step 1 of 3 indicator with 3 progress bars on the right
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .clip(RoundedCornerShape(13.dp))
                            .background(GuardianStepPillBg)
                            .border(1.dp, GuardianStepPillBorder, RoundedCornerShape(13.dp))
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Step 1 of 3",
                            fontFamily = InterFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            color = GuardianNavy
                        )
                        Spacer(Modifier.height(5.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(23.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(GuardianPurplePrimary)
                            )
                            Box(
                                modifier = Modifier
                                    .width(23.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(GuardianStepInactiveBar)
                            )
                            Box(
                                modifier = Modifier
                                    .width(23.dp)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(GuardianStepInactiveBar)
                            )
                        }
                    }
                }
            }

            // Exact 1:1 Hero Section (Heading, Subtitle, Woman + Guardians Illustration & Lavender Waves)
            Image(
                painter = painterResource(id = R.drawable.img_guardian_hero_band),
                contentDescription = "Build Your Safety Network. Add people who can help during emergencies.",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .aspectRatio(853f / 296f)
            )

            // Large White Rounded Outer Container matching reference proportions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 14.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(28.dp),
                        ambientColor = GuardianPurplePrimary.copy(alpha = 0.14f),
                        spotColor = GuardianPurplePrimary.copy(alpha = 0.12f)
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color.White)
                    .padding(horizontal = 15.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Guardian Cards (initially 2, up to 5)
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

                    if (index < drafts.lastIndex) {
                        Spacer(Modifier.height(14.dp))
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Add Another Guardian dotted purple outlined button
                val canAddMore = drafts.size < 5
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .alpha(if (canAddMore) 1f else 0.45f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .drawBehind {
                            val strokePx = 1.2.dp.toPx()
                            val cornerPx = 14.dp.toPx()
                            drawRoundRect(
                                color = GuardianPurplePrimary.copy(alpha = 0.72f),
                                style = Stroke(
                                    width = strokePx,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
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
                            tint = GuardianPurplePrimary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Add Another Guardian",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.5.sp,
                            color = GuardianPurplePrimary
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Maximum 5 Guardians",
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.5.sp,
                    color = GuardianMutedGray,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(14.dp))

                // Light Lavender Information Banner with Shield-Check Illustration
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GuardianBannerBg)
                        .border(1.dp, GuardianBannerBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_guardian_shield_check),
                        contentDescription = "Safety Shield",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Guardians receive SOS alerts, live location updates, and journey monitoring notifications.",
                        fontFamily = InterFont,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        color = GuardianBodyGray,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Large Purple Gradient Continue Button matching reference exactly
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(16.dp),
                            ambientColor = GuardianPurplePrimary,
                            spotColor = GuardianPurplePrimary
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    GuardianPurpleGradTop,
                                    GuardianPurpleGradMid,
                                    GuardianPurpleGradBot
                                )
                            )
                        )
                        .clickable { persistDraftsAndContinue() }
                        .testTag("guardian_continue_button")
                ) {
                    Text(
                        text = "Continue",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        color = Color.White,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 20.dp)
                            .size(21.dp)
                    )
                }

                Spacer(Modifier.height(16.dp))

                // Skip for Now purple centered text
                Text(
                    text = "Skip for Now",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.5.sp,
                    color = GuardianPurplePrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onBack)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("guardian_skip_button")
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "You can manage guardians anytime from Settings.",
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = GuardianMutedGray,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(16.dp))
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    selectedGuardianDetail?.let { g ->
        val latest = guardians.firstOrNull { it.id == g.id } ?: g
        AlertDialog(
            onDismissRequest = { selectedGuardianDetail = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = latest.name,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = GuardianNavy
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Relationship: ${latest.relation}", fontFamily = InterFont, fontSize = 14.sp, color = GuardianBodyGray)
                    Text("Phone: ${latest.phone}", fontFamily = InterFont, fontSize = 14.sp, color = GuardianNavy)
                    Text("Priority Rank: #${latest.priority}", fontFamily = InterFont, fontSize = 13.sp, color = GuardianMutedGray)
                    HorizontalDivider(color = GuardianCardBorder)
                    Text(
                        text = "Verification Status: ${if (latest.verified) "Verified Trusted Contact" else "Invite Pending"}",
                        fontFamily = InterFont,
                        fontSize = 13.sp,
                        color = if (latest.verified) Color(0xFF15803D) else GuardianPurplePrimary
                    )
                    Text(
                        text = "Live Location Sharing: ${if (latest.liveShareEnabled) "Enabled during Safe Journeys & SOS" else "Paused"}",
                        fontFamily = InterFont,
                        fontSize = 13.sp,
                        color = GuardianBodyGray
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
                    colors = ButtonDefaults.buttonColors(containerColor = GuardianPurplePrimary)
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Call Guardian")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { onToggleVerified(latest) }) {
                        Text(if (latest.verified) "Unverify" else "Mark Verified", color = GuardianPurplePrimary)
                    }
                    TextButton(onClick = { selectedGuardianDetail = null }) {
                        Text("Close", color = GuardianMutedGray)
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
                containerColor = Color.White,
                title = { Text("Remove Trusted Guardian?", color = Color(0xFFDC2626)) },
                text = {
                    Text(
                        text = "Remove ${targetDraft.fullName.ifBlank { "this contact" }} from your emergency safety network? They will no longer receive SOS alerts.",
                        fontFamily = InterFont,
                        fontSize = 13.5.sp,
                        color = GuardianBodyGray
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
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        modifier = Modifier.testTag("guardian_confirm_delete_button")
                    ) { Text("Remove") }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteIndex = null }) {
                        Text("Cancel", color = GuardianMutedGray)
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
    var relationMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = GuardianPurplePrimary.copy(alpha = 0.10f),
                spotColor = GuardianPurplePrimary.copy(alpha = 0.08f)
            )
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, GuardianCardBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 14.dp)
    ) {
        // Card Title & Delete Icon
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Trusted Guardian ${index + 1}",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 15.5.sp,
                color = GuardianNavy
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDelete)
                    .testTag("guardian_delete_button_$index"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = "Remove Trusted Guardian ${index + 1}",
                    tint = GuardianPurplePrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Left Profile Avatar + Right 3 Stacked Input Fields
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Circular Lavender Profile Placeholder with overlapping purple Camera Badge
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(76.dp)
                    .clickable(onClick = onPickPhoto)
                    .testTag("guardian_avatar_picker_$index"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .background(GuardianAvatarBg),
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
                            tint = GuardianAvatarSilhouette,
                            modifier = Modifier.size(50.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 1.dp, y = 1.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(GuardianPurplePrimary),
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

                // Relationship Dropdown Field
                Box(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFCFBFE))
                            .border(1.dp, GuardianInputBorder, RoundedCornerShape(10.dp))
                            .clickable { relationMenuExpanded = true }
                            .padding(horizontal = 11.dp)
                            .testTag("guardian_relation_dropdown_$index"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Groups,
                            contentDescription = null,
                            tint = GuardianInputIconTint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = draft.relationship.ifBlank { "Relationship" },
                            fontFamily = InterFont,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.5.sp,
                            color = if (draft.relationship.isBlank()) GuardianPlaceholderGray else GuardianNavy,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Select Relationship",
                            tint = GuardianNavy,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = relationMenuExpanded,
                        onDismissRequest = { relationMenuExpanded = false },
                        containerColor = Color.White
                    ) {
                        RelationshipOptions.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option,
                                        fontFamily = InterFont,
                                        fontSize = 14.sp,
                                        color = GuardianNavy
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

        // Quick Guardian Actions & Status Strip for saved guardians (Verify, Live Share, Call, Details)
        if (savedGuardian != null) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = GuardianCardBorder)
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onToggleVerify,
                    shape = RoundedCornerShape(50),
                    color = if (savedGuardian.verified) Color(0xFFE7F8EE) else GuardianStepPillBg,
                    modifier = Modifier.testTag("guardian_verify_chip_$index")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (savedGuardian.verified) Icons.Filled.CheckCircle else Icons.Filled.VerifiedUser,
                            contentDescription = "Verify guardian",
                            tint = if (savedGuardian.verified) Color(0xFF15803D) else GuardianPurplePrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (savedGuardian.verified) "Verified" else "Verify",
                            fontFamily = InterFont,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (savedGuardian.verified) Color(0xFF15803D) else GuardianPurplePrimary
                        )
                    }
                }

                Surface(
                    onClick = onToggleLiveShare,
                    shape = RoundedCornerShape(50),
                    color = if (savedGuardian.liveShareEnabled) GuardianBannerBg else Color(0xFFF3F4F6),
                    modifier = Modifier.testTag("guardian_liveshare_chip_$index")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = "Toggle live location share",
                            tint = if (savedGuardian.liveShareEnabled) GuardianPurplePrimary else GuardianMutedGray,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (savedGuardian.liveShareEnabled) "Live GPS ON" else "GPS Off",
                            fontFamily = InterFont,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (savedGuardian.liveShareEnabled) GuardianPurplePrimary else GuardianMutedGray
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                Surface(
                    onClick = onInspectDetails,
                    shape = RoundedCornerShape(50),
                    color = GuardianStepPillBg,
                    modifier = Modifier.testTag("guardian_details_btn_$index")
                ) {
                    Text(
                        text = "Details",
                        fontFamily = InterFont,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GuardianNavy,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }

                Surface(
                    onClick = onCall,
                    shape = CircleShape,
                    color = GuardianPurplePrimary,
                    modifier = Modifier
                        .size(32.dp)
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

@Composable
private fun GuardianCompactField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    keyboardType: KeyboardType,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFFFCFBFE))
            .border(1.dp, GuardianInputBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = GuardianInputIconTint,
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
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.5.sp,
                    color = GuardianPlaceholderGray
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
                    fontSize = 13.5.sp,
                    color = GuardianNavy
                ),
                cursorBrush = SolidColor(GuardianPurplePrimary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(testTag)
            )
        }
    }
}

package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Videocam
import android.net.Uri
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.core.AllowedMediaKind
import com.example.core.HardwareStatus
import com.example.core.MediaUploadValidator
import com.example.core.MediaValidationResult
import com.example.data.cloud.TrustedGuardian
import com.example.data.cloud.UserProfile
import com.example.data.local.IndiaSafetyDirectory
import com.example.data.local.LocalEvidenceEntity
import com.example.data.local.SecurityPreferences
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCalloutBanner
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerIconSquareButton
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.SafeHerTextField
import com.example.ui.components.StatusPill
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.CardBorderLavender
import com.example.ui.theme.CardWhite
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.LavenderSurfaceTint
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.RoyalVioletLight
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldSoft
import com.example.ui.theme.SlateLavender
import com.example.ui.theme.SosCrimson
import com.example.ui.theme.SosCrimsonSoft
import com.example.ui.theme.VioletGlow

// --- MAIN PROFILE SCREEN ---
@Composable
fun ProfileScreen(
    isHindi: Boolean,
    languageCode: String = if (isHindi) "hi" else "en",
    profile: UserProfile?,
    prefs: SecurityPreferences,
    guardiansCount: Int,
    evidenceCount: Int,
    onUpdateProfile: (String, String, String, String, String, String) -> Unit,
    onUpdatePhotoUri: (String) -> Unit,
    onOpenGuardians: () -> Unit,
    onOpenSosTab: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenGuides: () -> Unit,
    onOpenPinSetup: () -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleLanguage: () -> Unit,
    onSelectLanguage: (String) -> Unit = { onToggleLanguage() },
    onToggleNotifications: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit = {},
    onToggleHighContrast: (Boolean) -> Unit = {},
    onSaveHomeWork: (String, String) -> Unit = { _, _ -> },
    onUpdateSmartNotifications: (Boolean, Boolean, Boolean, Boolean) -> Unit = { _, _, _, _ -> },
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onUploadRejected: (String) -> Unit = {},
    onReplayOnboarding: () -> Unit = {},
    onDialEmergency: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showHomeWorkDialog by remember { mutableStateOf(false) }
    var showSmartNotifDialog by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    val isGujarati = languageCode == "gu"
    val currentLanguageLabel = when (languageCode) {
        "hi" -> "हिन्दी"
        "gu" -> "ગુજરાતી"
        else -> "English"
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val validation = try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    MediaUploadValidator.readAndValidateStream(stream, AllowedMediaKind.PHOTO)
                } ?: MediaValidationResult.Rejected("Unable to read selected image.")
            } catch (_: Exception) {
                MediaValidationResult.Rejected("Unable to verify selected image.")
            }
            when (validation) {
                is MediaValidationResult.Accepted -> onUpdatePhotoUri(uri.toString())
                is MediaValidationResult.Rejected -> onUploadRejected(validation.reason)
            }
        }
    }

    val displayName = profile?.fullName?.ifBlank { "Riya Sharma" } ?: "Riya Sharma"
    val displayEmail = profile?.email?.ifBlank { "Signed in with Google" } ?: "Signed in with Google"
    val displayPhone = profile?.phone?.ifBlank { prefs.cachedPhone } ?: prefs.cachedPhone
    val displayDob = profile?.dob?.ifBlank { "Not set" } ?: "Not set"
    val displayAddress = profile?.address?.ifBlank { "Gandhinagar, Gujarat, India" } ?: "Gandhinagar, Gujarat, India"
    val displayBlood = profile?.bloodGroup?.ifBlank { "Not set" } ?: "Not set"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LavenderCanvas)
    ) {
        SafeHerSoftBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Clean Lavender-White Atmospheric Header matching SafeHer Design System
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_auth_hero_1796462955830),
                        contentDescription = "Profile lavender backdrop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        LavenderCanvas.copy(alpha = 0.95f),
                                        LavenderCanvas.copy(alpha = 0.72f),
                                        LavenderCanvas.copy(alpha = 0.28f)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(horizontal = 20.dp)
                    ) {
                        SafeHerBrandMark(compact = true)
                        Spacer(Modifier.height(8.dp))
                    Text(
                        text = when {
                            isHindi -> "मेरी प्रोफ़ाइल"
                            isGujarati -> "મારી પ્રોફાઇલ"
                            else -> "My Profile"
                        },
                        style = MaterialTheme.typography.displaySmall,
                        color = MidnightIndigo
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            isHindi -> "अपना खाता, सुरक्षा सेटिंग्स और प्राथमिकताएं प्रबंधित करें"
                            isGujarati -> "તમારું ખાતું, સુરક્ષા સેટિંગ્સ અને પસંદગીઓ મેનેજ કરો"
                            else -> "Manage your account, safety\nsettings and preferences"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateLavender
                    )
                }
            }
        }

        // 2. Elevated White Identity Summary Card
        item {
            SafeHerCard(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 640.dp),
                elevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clickable {
                                avatarPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("profile_avatar_picker")
                    ) {
                        if (!profile?.photoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.photoUri,
                                contentDescription = "Profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .border(2.dp, VioletGlow, CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .background(LavenderSurfaceTint)
                                    .border(1.5.dp, VioletGlow, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = "Default profile avatar",
                                    tint = RoyalViolet,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(RoyalViolet)
                                .border(1.5.dp, CardWhite, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = "Change profile photo",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MidnightIndigo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified account",
                                tint = RoyalViolet,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = displayEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateLavender,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = displayPhone,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MidnightIndigo,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    OutlinedButton(
                        onClick = { showEditDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RoyalViolet.copy(alpha = 0.5f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("profile_edit_button")
                    ) {
                        Icon(Icons.Filled.Edit, null, tint = RoyalViolet, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", color = RoyalViolet, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // 3. Personal Information Group
        item {
            ProfileSectionHeader(if (isHindi) "व्यक्तिगत जानकारी" else "Personal Information")
            SafeHerCard(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 640.dp)
            ) {
                ProfileRowItem(Icons.Filled.Person, "Full Name", displayName) { showEditDialog = true }
                ProfileDivider()
                ProfileRowItem(Icons.Filled.Phone, "Mobile Number", displayPhone) { showEditDialog = true }
                ProfileDivider()
                ProfileRowItem(Icons.Filled.Email, "Email Address", displayEmail) { showEditDialog = true }
                ProfileDivider()
                ProfileRowItem(Icons.Filled.CalendarMonth, "Date of Birth", displayDob) { showEditDialog = true }
                ProfileDivider()
                ProfileRowItem(Icons.Filled.LocationOn, "Address", displayAddress) { showEditDialog = true }
                ProfileDivider()
                ProfileRowItem(Icons.Filled.MedicalInformation, "Emergency Medical", "Blood: $displayBlood") { showEditDialog = true }
            }
        }

        // 4. Safety & Emergency Group
        item {
            ProfileSectionHeader(if (isHindi) "सुरक्षा और आपातकाल" else "Safety & Emergency")
            SafeHerCard(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 640.dp)
            ) {
                ProfileActionRow(
                    icon = Icons.Filled.Groups,
                    iconTint = Color.White,
                    iconBg = RoyalViolet,
                    title = "Emergency Contacts",
                    subtitle = "$guardiansCount trusted guardian(s) added",
                    testTag = "profile_guardians_row",
                    onClick = onOpenGuardians
                )
                ProfileDivider()
                ProfileActionRow(
                    icon = Icons.Filled.Shield,
                    iconTint = Color.White,
                    iconBg = SosCrimson,
                    title = "SOS Settings & Mesh",
                    subtitle = "Shake SOS, Silent Mode, Audio Consent",
                    testTag = "profile_sos_settings_row",
                    onClick = onOpenSosTab
                )
                ProfileDivider()
                ProfileActionRow(
                    icon = Icons.Filled.EnhancedEncryption,
                    iconTint = RoyalViolet,
                    iconBg = LavenderSurfaceTint,
                    title = "Encrypted Evidence Vault",
                    subtitle = "$evidenceCount encrypted recording(s) & photos",
                    testTag = "profile_vault_row",
                    onClick = onOpenVault
                )
            }
        }

        // 5. Preferences, Accessibility & Saved Places Group
        item {
            ProfileSectionHeader(
                when {
                    isHindi -> "प्राथमिकताएं और एक्सेसिबिलिटी"
                    isGujarati -> "પસંદગીઓ અને ઍક્સેસિબિલિટી"
                    else -> "Preferences & Accessibility"
                }
            )
            SafeHerCard(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 640.dp)
            ) {
                ProfileActionRow(
                    icon = Icons.Filled.Language,
                    iconTint = Color.White,
                    iconBg = RoyalVioletLight,
                    title = "Language",
                    subtitle = "English, हिन्दी (Hindi), ગુજરાતી (Gujarati)",
                    trailingBadgeText = currentLanguageLabel,
                    trailingBadgeColor = RoyalViolet,
                    testTag = "profile_language_row",
                    onClick = { showLanguageDialog = true }
                )
                ProfileDivider()
                ProfileActionRow(
                    icon = Icons.Filled.HomeWork,
                    iconTint = Color.White,
                    iconBg = RoyalViolet,
                    title = "Home & Work Saved Locations",
                    subtitle = "${prefs.homeLocation} • ${prefs.workLocation}",
                    testTag = "profile_home_work_row",
                    onClick = { showHomeWorkDialog = true }
                )
                ProfileDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LavenderIconBadge(Icons.Filled.Notifications, tint = Color.White, containerColor = RoyalVioletLight, sizeDp = 38)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Notifications", style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                        Text("SOS, journey check-in & battery alerts", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                    }
                    Switch(
                        checked = prefs.notificationsEnabled,
                        onCheckedChange = onToggleNotifications,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoyalViolet)
                    )
                }
                ProfileDivider()
                ProfileActionRow(
                    icon = Icons.Filled.Tune,
                    iconTint = RoyalViolet,
                    iconBg = LavenderSurfaceTint,
                    title = "Smart Alerts & Privacy Preferences",
                    subtitle = "Night travel, weather risk, long-stop & live share",
                    testTag = "profile_smart_notifications_row",
                    onClick = { showSmartNotifDialog = true }
                )
                ProfileDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LavenderIconBadge(Icons.Filled.DarkMode, tint = RoyalViolet, containerColor = LavenderSurfaceTint, sizeDp = 38)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Dark Mode", style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                        Text("Low-glare theme for night travel comfort", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                    }
                    Switch(
                        checked = prefs.darkModeEnabled,
                        onCheckedChange = onToggleDarkMode,
                        modifier = Modifier.testTag("profile_dark_mode_switch"),
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoyalViolet)
                    )
                }
                ProfileDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LavenderIconBadge(Icons.Filled.Contrast, tint = Color.White, containerColor = RoyalViolet, sizeDp = 38)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("High-Contrast Accessibility", style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                        Text("Enhanced visual contrast & legible labels", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                    }
                    Switch(
                        checked = prefs.highContrastEnabled,
                        onCheckedChange = onToggleHighContrast,
                        modifier = Modifier.testTag("profile_high_contrast_switch"),
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoyalViolet)
                    )
                }
            }
        }

        // 6. Security & Privacy Group
        item {
            ProfileSectionHeader(if (isHindi) "सुरक्षा व गोपनीयता" else "Security & Privacy")
            SafeHerCard(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 640.dp)
            ) {
                ProfileActionRow(
                    icon = Icons.Filled.Lock,
                    iconTint = Color.White,
                    iconBg = RoyalViolet,
                    title = "Two-Factor / 6-Digit Safety PIN",
                    subtitle = "Required to unlock Vault & cancel SOS",
                    trailingBadgeText = if (prefs.pinLockEnabled) "Enabled" else "Set PIN",
                    trailingBadgeColor = if (prefs.pinLockEnabled) SafeEmerald else RoyalViolet,
                    testTag = "profile_2fa_pin_row",
                    onClick = onOpenPinSetup
                )
                ProfileDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LavenderIconBadge(Icons.Filled.Fingerprint, tint = Color.White, containerColor = RoyalVioletLight, sizeDp = 38)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Biometric App Lock", style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                        Text("Quick fingerprint / face verification", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                    }
                    Switch(
                        checked = prefs.biometricEnabled,
                        onCheckedChange = onToggleBiometric,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = SafeEmerald)
                    )
                }
                ProfileDivider()
                ProfileActionRow(
                    icon = Icons.Filled.Security,
                    iconTint = Color.White,
                    iconBg = RoyalViolet,
                    title = "Permissions & Battery Optimization",
                    subtitle = "Location, Mic, Camera, Bluetooth & background tips",
                    testTag = "profile_permissions_row",
                    onClick = { showPermissionsDialog = true }
                )
                ProfileDivider()
                ProfileActionRow(
                    icon = Icons.Filled.Devices,
                    iconTint = Color.White,
                    iconBg = RoyalVioletLight,
                    title = "Trusted Devices",
                    subtitle = "${profile?.trustedDevicesCount ?: 1} device trusted • AES-256 local encryption",
                    onClick = { showPermissionsDialog = true }
                )
            }
        }

        // 7. Awareness & App Settings Group
        item {
            ProfileSectionHeader(if (isHindi) "जागरूकता और ऐप सेटिंग्स" else "App Settings & Guides")
            SafeHerCard(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 640.dp)
            ) {
                ProfileActionRow(
                    icon = Icons.Filled.MenuBook,
                    iconTint = RoyalViolet,
                    iconBg = LavenderSurfaceTint,
                    title = "Safety Tips, Legal Rights & Helplines",
                    subtitle = "Offline Zero FIR guide, 112/181/1091 directory",
                    testTag = "profile_guides_row",
                    onClick = onOpenGuides
                )
                ProfileDivider()
                ProfileActionRow(
                    icon = Icons.Filled.HelpOutline,
                    iconTint = RoyalViolet,
                    iconBg = LavenderSurfaceTint,
                    title = "Help & Support",
                    subtitle = "FAQs, Replay App Tour, Support & 181/112 Helplines",
                    testTag = "profile_help_support_row",
                    onClick = { showHelpDialog = true }
                )
                ProfileDivider()
                ProfileActionRow(
                    icon = Icons.Filled.Info,
                    iconTint = Color.White,
                    iconBg = RoyalVioletLight,
                    title = "About SafeHer",
                    subtitle = "Offline-First Women's Safety Companion",
                    trailingBadgeText = "v1.0.0",
                    trailingBadgeColor = SlateLavender,
                    testTag = "profile_about_row",
                    onClick = { showAboutDialog = true }
                )
                ProfileDivider()
                ProfileActionRow(
                    icon = Icons.AutoMirrored.Filled.Logout,
                    iconTint = Color.White,
                    iconBg = RoyalViolet,
                    title = "Log Out",
                    titleColor = SosCrimson,
                    subtitle = "Sign out of Google account",
                    testTag = "profile_logout_row",
                    onClick = onSignOut
                )
                ProfileDivider()
                ProfileActionRow(
                    icon = Icons.Filled.DeleteOutline,
                    iconTint = SosCrimson,
                    iconBg = SosCrimsonSoft,
                    title = "Delete Account & All Data",
                    titleColor = SosCrimson,
                    subtitle = "Permanently wipe cloud & local SafeHer records",
                    testTag = "profile_delete_account_row",
                    onClick = { showDeleteDialog = true }
                )
            }
        }
        }
    }

    if (showEditDialog) {
        var name by remember { mutableStateOf(displayName) }
        var phone by remember { mutableStateOf(displayPhone) }
        var dob by remember { mutableStateOf(profile?.dob.orEmpty()) }
        var address by remember { mutableStateOf(profile?.address.orEmpty()) }
        var blood by remember { mutableStateOf(profile?.bloodGroup.orEmpty()) }
        var medical by remember { mutableStateOf(profile?.medicalNotes.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = CardWhite,
            title = { Text("Edit Profile & Emergency Info", color = MidnightIndigo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SafeHerTextField(value = name, onValueChange = { name = it }, label = "Full Name", placeholder = "Full Name")
                    SafeHerTextField(value = phone, onValueChange = { phone = it }, label = "Mobile Number", placeholder = "+91 ...")
                    SafeHerTextField(value = dob, onValueChange = { dob = it }, label = "Date of Birth", placeholder = "DD Mon YYYY")
                    SafeHerTextField(value = address, onValueChange = { address = it }, label = "City / Address", placeholder = "City, State")
                    SafeHerTextField(value = blood, onValueChange = { blood = it }, label = "Blood Group", placeholder = "e.g. B+")
                    SafeHerTextField(value = medical, onValueChange = { medical = it }, label = "Medical Notes", placeholder = "Allergies / conditions")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(name, phone, dob, address, blood, medical)
                        showEditDialog = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel", color = SlateLavender) }
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = CardWhite,
            title = { Text("Choose App & Voice Language", color = MidnightIndigo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("en", "English", "Default UI, AI Advisor & Voice TTS"),
                        Triple("hi", "हिन्दी (Hindi)", "हिन्दी इंटरफ़ेस, AI सलाहकार और वॉयस"),
                        Triple("gu", "ગુજરાતી (Gujarati)", "ગુજરાતી માર્ગદર્શન, AI સુરક્ષા અને વૉઇસ")
                    ).forEach { (code, title, subtitle) ->
                        val selected = languageCode == code
                        Surface(
                            onClick = {
                                onSelectLanguage(code)
                                showLanguageDialog = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) LavenderSurfaceTint else LavenderMist,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) RoyalViolet else CardBorderLavender
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("language_option_$code")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                                }
                                if (selected) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = RoyalViolet)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) { Text("Close", color = RoyalViolet) }
            }
        )
    }

    if (showHomeWorkDialog) {
        var homeInput by remember { mutableStateOf(prefs.homeLocation) }
        var workInput by remember { mutableStateOf(prefs.workLocation) }
        AlertDialog(
            onDismissRequest = { showHomeWorkDialog = false },
            containerColor = CardWhite,
            title = { Text("Home & Work Safe Places", color = MidnightIndigo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SafeHerTextField(
                        value = homeInput,
                        onValueChange = { homeInput = it },
                        label = "Home Destination",
                        placeholder = "e.g. Sector 7 Home, Gandhinagar"
                    )
                    SafeHerTextField(
                        value = workInput,
                        onValueChange = { workInput = it },
                        label = "Work / Campus Destination",
                        placeholder = "e.g. Infocity IT Park, Gandhinagar"
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveHomeWork(homeInput, workInput)
                        showHomeWorkDialog = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                ) { Text("Save Places") }
            },
            dismissButton = {
                TextButton(onClick = { showHomeWorkDialog = false }) { Text("Cancel", color = SlateLavender) }
            }
        )
    }

    if (showSmartNotifDialog) {
        var nightWarn by remember { mutableStateOf(prefs.nightTravelWarnings) }
        var weatherWarn by remember { mutableStateOf(prefs.weatherWarnings) }
        var longStopWarn by remember { mutableStateOf(prefs.longStopAlerts) }
        var liveShareDef by remember { mutableStateOf(prefs.shareLiveLocationDefault) }
        AlertDialog(
            onDismissRequest = { showSmartNotifDialog = false },
            containerColor = CardWhite,
            title = { Text("Smart Alerts & Privacy", color = MidnightIndigo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmartPrefToggleRow("Night-Time Travel Advisories", "Auto-prefer well-lit routes after sunset", nightWarn) { nightWarn = it }
                    SmartPrefToggleRow("Weather & Visibility Alerts", "Warn on rain, fog, or slippery roads", weatherWarn) { weatherWarn = it }
                    SmartPrefToggleRow("Long-Stop Detection", "Alert when stationary unexpectedly during trip", longStopWarn) { longStopWarn = it }
                    SmartPrefToggleRow("Default Live Guardian Sharing", "Share trip ETA with trusted contacts automatically", liveShareDef) { liveShareDef = it }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSmartNotifications(nightWarn, weatherWarn, longStopWarn, liveShareDef)
                        showSmartNotifDialog = false
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showSmartNotifDialog = false }) { Text("Cancel", color = SlateLavender) }
            }
        )
    }

    if (showPermissionsDialog) {
        PermissionsPrivacyDialog(context = context, onDismiss = { showPermissionsDialog = false })
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = CardWhite,
            title = { Text("Delete Account & Data?", color = SosCrimson) },
            text = {
                Text(
                    text = "This permanently erases your SafeHer profile, trusted guardians, incident history, encrypted Evidence Vault files, and signs you out.",
                    color = SlateLavender
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDeleteAccount()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SosCrimson)
                ) { Text("Delete Everything") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel", color = SlateLavender) }
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = CardWhite,
            title = { Text("Help & Support", color = MidnightIndigo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Need immediate assistance or help setting up SafeHer? Choose an option below:",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateLavender
                    )
                    SafeHerOutlinedButton(
                        text = "Replay Onboarding Tour",
                        icon = Icons.Filled.MenuBook,
                        onClick = {
                            showHelpDialog = false
                            onReplayOnboarding()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("help_replay_onboarding_btn")
                    )
                    SafeHerOutlinedButton(
                        text = "Safety Guides & Zero FIR Info",
                        icon = Icons.Filled.Shield,
                        onClick = {
                            showHelpDialog = false
                            onOpenGuides()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    SafeHerOutlinedButton(
                        text = "Call Women Helpline (181)",
                        icon = Icons.Filled.Call,
                        borderColor = SosCrimson.copy(alpha = 0.45f),
                        contentColor = SosCrimson,
                        iconTint = SosCrimson,
                        onClick = {
                            showHelpDialog = false
                            onDialEmergency("181")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    SafeHerOutlinedButton(
                        text = "Email SafeHer Support",
                        icon = Icons.Filled.Email,
                        onClick = {
                            showHelpDialog = false
                            runCatching {
                                val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:support@safeher.app")
                                    putExtra(Intent.EXTRA_SUBJECT, "SafeHer App Support Request")
                                }
                                context.startActivity(mailIntent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) { Text("Close", color = RoyalViolet) }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = CardWhite,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SafeHerBrandMark(compact = true)
                    StatusPill("v1.0.0", LavenderSurfaceTint, RoyalViolet)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Your Safety. Your Journey. Always Protected.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MidnightIndigo
                    )
                    Text(
                        text = "SafeHer is an offline-first women's safety companion combining AI Safe Route Navigation, Trusted Guardian Monitoring, Zero-Signal Bluetooth LE & Wi-Fi Direct SOS Mesh, and an AES-256-GCM Encrypted Evidence Vault.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateLavender
                    )
                    HorizontalDivider(color = CardBorderLavender)
                    Text(
                        text = "• Security: PBKDF2-HMAC-SHA256 PIN hashing, AES-256-GCM local vault, Firebase App Check & zero-trust Firestore rules.\n• Helplines: 112 (Emergency), 181 (Women), 1091 (Police Women Desk).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MidnightIndigo
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Done", color = RoyalViolet) }
            }
        )
    }
}

@Composable
private fun SmartPrefToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateLavender)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoyalViolet)
        )
    }
}

@Composable
private fun PermissionsPrivacyDialog(context: Context, onDismiss: () -> Unit) {
    val requiredPerms = remember {
        buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.RECORD_AUDIO)
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshTrigger++ }

    fun isGranted(p: String): Boolean =
        ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = { Text("Permissions & Battery Guidance", color = MidnightIndigo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val locOk = refreshTrigger >= 0 && isGranted(Manifest.permission.ACCESS_FINE_LOCATION)
                val micOk = isGranted(Manifest.permission.RECORD_AUDIO)
                val camOk = isGranted(Manifest.permission.CAMERA)
                PermRow("Precise Location (GPS & Safe Journey)", locOk)
                PermRow("Microphone (SOS Audio & Voice Cue)", micOk)
                PermRow("Camera (Evidence Vault Capture)", camOk)
                HorizontalDivider(color = CardBorderLavender)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.BatterySaver, null, tint = RoyalViolet, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Tip: Set SafeHer battery usage to 'Unrestricted' so offline Bluetooth/Wi-Fi relays stay dependable in background.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateLavender
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { permLauncher.launch(requiredPerms) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet)
            ) { Text("Grant Permissions") }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {
                        }
                    }
                ) { Text("Battery Settings", color = RoyalViolet) }
                TextButton(onClick = onDismiss) { Text("Close", color = SlateLavender) }
            }
        }
    )
}

@Composable
private fun PermRow(label: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MidnightIndigo, modifier = Modifier.weight(1f))
        StatusPill(
            text = if (granted) "Granted" else "Needed",
            containerColor = if (granted) SafeEmeraldSoft else LavenderSurfaceTint,
            contentColor = if (granted) SafeEmerald else RoyalViolet
        )
    }
}

// TrustedGuardiansScreen moved to dedicated TrustedGuardiansScreen.kt


// --- SUB-SCREEN: ENCRYPTED EVIDENCE VAULT ---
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
            .background(LavenderCanvas)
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
                            Text("AES-256-GCM Offline Vault", style = MaterialTheme.typography.titleMedium, color = MidnightIndigo)
                            Text("Files encrypt locally with GPS & SHA-256 checksum, then back up metadata when online.", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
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
                        Text("Vault is Empty", style = MaterialTheme.typography.titleMedium, color = MidnightIndigo)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Record encrypted audio or lock photo/video evidence above. All captures stay accessible offline.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateLavender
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
                                Text(ev.title, style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                                Text(
                                    text = "${ev.locationLabel} • ${dateFmt.format(Date(ev.createdAtMs))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateLavender
                                )
                                Text(
                                    text = "SHA-256: ${ev.checksumSha256.take(12)}... • Tap for details",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalViolet
                                )
                            }
                            StatusPill(
                                text = if (ev.syncedToCloud) "Backed Up" else "Offline Local",
                                containerColor = if (ev.syncedToCloud) SafeEmeraldSoft else LavenderSurfaceTint,
                                contentColor = if (ev.syncedToCloud) SafeEmerald else RoyalViolet
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { selectedEvidenceDetail = ev }) {
                                Text("Details", color = MidnightIndigo)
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
            containerColor = CardWhite,
            title = { Text(detail.title, color = MidnightIndigo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(
                        text = "${detail.mediaType} • ${if (detail.encrypted) "AES-256-GCM Encrypted" else "Local"}",
                        containerColor = LavenderSurfaceTint,
                        contentColor = RoyalViolet
                    )
                    Text("Evidence ID: ${detail.evidenceId}", style = MaterialTheme.typography.bodySmall, color = MidnightIndigo)
                    Text("Captured: ${dateFmt.format(Date(detail.createdAtMs))}", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                    Text("Location: ${detail.locationLabel}", style = MaterialTheme.typography.bodySmall, color = MidnightIndigo)
                    Text(
                        text = "GPS: ${String.format("%.5f", detail.latitude)}, ${String.format("%.5f", detail.longitude)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateLavender
                    )
                    if (detail.durationSec > 0) {
                        Text("Duration: ${detail.durationSec}s", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                    }
                    Text("Vault File: ${detail.fileName}", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                    Text("Cloud Metadata: ${if (detail.syncedToCloud) "Synced" else "Queued Offline"}", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                    HorizontalDivider(color = CardBorderLavender)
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
                TextButton(onClick = { selectedEvidenceDetail = null }) { Text("Close", color = SlateLavender) }
            }
        )
    }

    pendingDeleteEvidence?.let { toDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEvidence = null },
            containerColor = CardWhite,
            title = { Text("Delete Evidence Item?", color = SosCrimson) },
            text = {
                Text(
                    text = "Permanently erase \"${toDelete.title}\" (${toDelete.mediaType}) from this device's encrypted Evidence Vault? This action cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateLavender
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
                TextButton(onClick = { pendingDeleteEvidence = null }) { Text("Cancel", color = SlateLavender) }
            }
        )
    }
}

// --- SUB-SCREEN: EMERGENCY SERVICES, PERSONAL SAFETY GUIDES & OFFLINE HELPLINES ---
@Composable
fun SafetyGuidesAndHelplinesScreen(
    isHindi: Boolean,
    onBack: () -> Unit,
    onDialNumber: (String) -> Unit,
    onNavigateToPlace: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val locale = if (isHindi) "hi" else "en"
    val cachedFragment = remember(locale) {
        IndiaSafetyDirectory.getRenderedSafetyGuidesFragment(locale)
    }
    val nearbyPolice = remember {
        IndiaSafetyDirectory.nearbySafePlaces.filter { it.type == "POLICE" || it.type == "WOMEN_HELP" }
    }
    val nearbyHospitals = remember {
        IndiaSafetyDirectory.nearbySafePlaces.filter { it.type == "HOSPITAL" || it.type == "PHARMACY" }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LavenderCanvas)
    ) {
        SafeHerSoftBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        item { SubScreenTopBar(cachedFragment.screenTitle, onBack) }

        item {
            SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = cachedFragment.directoryHeading,
                        style = MaterialTheme.typography.titleMedium,
                        color = MidnightIndigo
                    )
                    Spacer(Modifier.height(8.dp))
                    cachedFragment.helplines.forEachIndexed { idx, h ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (h.isPrimaryEmergency) SosCrimsonSoft else LavenderSurfaceTint
                            ) {
                                Text(
                                    text = h.number,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (h.isPrimaryEmergency) SosCrimson else RoyalViolet,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(h.title, style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                                Text(h.subtitle, style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                            }
                            IconButton(onClick = { onDialNumber(h.number) }) {
                                Icon(Icons.Filled.Call, contentDescription = "Call ${h.number}", tint = RoyalViolet)
                            }
                        }
                        if (idx < cachedFragment.helplines.lastIndex) {
                            HorizontalDivider(color = CardBorderLavender.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }

        // Nearby Police Stations & Women's Help Desks (Emergency Services Dashboard)
        item {
            SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LavenderIconBadge(Icons.Filled.LocalPolice, tint = RoyalViolet, containerColor = LavenderSurfaceTint, sizeDp = 36)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isHindi) "निकटतम पुलिस स्टेशन और महिला हेल्प डेस्क" else "Nearby Police Stations & Help Desks",
                                style = MaterialTheme.typography.titleMedium,
                                color = MidnightIndigo
                            )
                            Text("Cached offline for rapid dispatch & safe rerouting", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    nearbyPolice.forEachIndexed { idx, place ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(place.name, style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                                Text("${place.distanceLabel} • ${place.address}", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                            }
                            IconButton(onClick = { onNavigateToPlace(place.name) }) {
                                Icon(Icons.Filled.Navigation, contentDescription = "Directions to ${place.name}", tint = SafeEmerald)
                            }
                            IconButton(onClick = { onDialNumber(place.phone) }) {
                                Icon(Icons.Filled.Call, contentDescription = "Call ${place.name}", tint = RoyalViolet)
                            }
                        }
                        if (idx < nearbyPolice.lastIndex) HorizontalDivider(color = CardBorderLavender.copy(alpha = 0.6f))
                    }
                }
            }
        }

        // Nearby Hospitals & 24x7 Medical Care
        item {
            SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LavenderIconBadge(Icons.Filled.LocalHospital, tint = SosCrimson, containerColor = SosCrimsonSoft, sizeDp = 36)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (isHindi) "निकटतम अस्पताल और चिकित्सा सहायता" else "Nearby Hospitals & Medical Care",
                                style = MaterialTheme.typography.titleMedium,
                                color = MidnightIndigo
                            )
                            Text("24x7 emergency wards & pharmacies", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    nearbyHospitals.forEachIndexed { idx, place ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(place.name, style = MaterialTheme.typography.titleSmall, color = MidnightIndigo)
                                Text("${place.distanceLabel} • ${place.address}", style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                            }
                            IconButton(onClick = { onNavigateToPlace(place.name) }) {
                                Icon(Icons.Filled.Navigation, contentDescription = "Directions to ${place.name}", tint = SafeEmerald)
                            }
                            IconButton(onClick = { onDialNumber(place.phone) }) {
                                Icon(Icons.Filled.Call, contentDescription = "Call ${place.name}", tint = SosCrimson)
                            }
                        }
                        if (idx < nearbyHospitals.lastIndex) HorizontalDivider(color = CardBorderLavender.copy(alpha = 0.6f))
                    }
                }
            }
        }

        items(cachedFragment.guides, key = { it.id }) { guide ->
            SafeHerCard(modifier = Modifier.widthIn(max = 640.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    StatusPill(guide.category, LavenderSurfaceTint, RoyalViolet)
                    Spacer(Modifier.height(8.dp))
                    Text(guide.title, style = MaterialTheme.typography.titleMedium, color = MidnightIndigo)
                    Spacer(Modifier.height(4.dp))
                    Text(guide.summary, style = MaterialTheme.typography.bodySmall, color = SlateLavender)
                    Spacer(Modifier.height(8.dp))
                    guide.bulletPoints.forEach { b ->
                        Text("• $b", style = MaterialTheme.typography.bodySmall, color = MidnightIndigo, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SubScreenTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SafeHerIconSquareButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            modifier = Modifier.testTag("subscreen_back_button")
        )
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MidnightIndigo)
    }
}

@Composable
private fun ProfileSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MidnightIndigo,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun ProfileRowItem(
    icon: ImageVector,
    label: String,
    trailingText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LavenderIconBadge(icon = icon, sizeDp = 34, cornerRadiusDp = 10)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MidnightIndigo, modifier = Modifier.weight(1f))
        Text(
            text = trailingText,
            style = MaterialTheme.typography.bodySmall,
            color = SlateLavender,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 170.dp)
        )
        Spacer(Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = SlateLavender, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    titleColor: Color = MidnightIndigo,
    trailingBadgeText: String? = null,
    trailingBadgeColor: Color = RoyalViolet,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (testTag != null) it.testTag(testTag) else it }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LavenderIconBadge(icon = icon, tint = iconTint, containerColor = iconBg, sizeDp = 38, cornerRadiusDp = 11)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = titleColor)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SlateLavender)
        }
        if (trailingBadgeText != null) {
            Text(
                text = trailingBadgeText,
                style = MaterialTheme.typography.labelMedium,
                color = trailingBadgeColor,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(4.dp))
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = SlateLavender, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ProfileDivider() {
    HorizontalDivider(
        color = CardBorderLavender.copy(alpha = 0.7f),
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

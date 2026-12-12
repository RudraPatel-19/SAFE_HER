package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MedicalInformation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.AllowedMediaKind
import com.example.core.MediaUploadValidator
import com.example.core.MediaValidationResult
import com.example.core.OfflineSyncDiagnosticState
import com.example.data.cloud.UserProfile
import com.example.data.local.SecurityPreferences
import com.example.data.supabase.SupabaseConnectionCheckResult
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerIconSquareButton
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.SafeHerTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.RoyalVioletLight
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldSoft
import com.example.ui.theme.SosCrimson
import com.example.ui.theme.SosCrimsonSoft
import com.example.ui.theme.VioletGlow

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
    onDialEmergency: (String) -> Unit = {},
    onOpenDualPinSetup: () -> Unit = {},
    onOpenFourDigitPinVerify: () -> Unit = {},
    onToggleBleRelayOptIn: (Boolean) -> Unit = {},
    onOpenOfflineEmergency: () -> Unit = {},
    downloadedMapsCount: Int = 0,
    onOpenOfflineMaps: () -> Unit = {},
    onClearCachedData: () -> Unit = {},
    isEmailVerified: Boolean = true,
    onResendVerificationEmail: () -> Unit = {},
    onOpenEmailVerification: () -> Unit = onResendVerificationEmail,
    onOpenAiAssistant: () -> Unit = {},
    onOpenNotificationsDashboard: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenTermsAndConditions: () -> Unit = {},
    onOpenFeedback: () -> Unit = {},
    isOnline: Boolean = true,
    isSimulatedOffline: Boolean = false,
    pendingOfflineSosCount: Int = 0,
    pendingOfflineSyncCount: Int = 0,
    offlineSyncDiagnosticState: OfflineSyncDiagnosticState = OfflineSyncDiagnosticState.Idle,
    onToggleSimulatedOffline: (Boolean) -> Unit = {},
    onRunOfflineQueueSyncDiagnostic: () -> Unit = {},
    onSyncOfflineQueueNow: () -> Unit = {},
    onResetOfflineSyncDiagnostic: () -> Unit = {},
    cloudConnectionCheck: SupabaseConnectionCheckResult? = null,
    onVerifyCloudConnection: () -> Unit = {}
) {
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showHomeWorkDialog by remember { mutableStateOf(false) }
    var showSmartNotifDialog by remember { mutableStateOf(false) }
    var showPermissionsDialog by remember { mutableStateOf(false) }
    var showTrustedDevicesDialog by remember { mutableStateOf(false) }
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

    val displayName = profile?.fullName?.ifBlank { "SafeHer Member" } ?: "SafeHer Member"
    val displayEmail = profile?.email?.ifBlank { "Local Offline Safety Mode" } ?: "Local Offline Safety Mode"
    val displayPhone = profile?.phone?.ifBlank { prefs.cachedPhone }?.ifBlank { "Not set" } ?: prefs.cachedPhone.ifBlank { "Not set" }
    val displayDob = profile?.dob?.ifBlank { "Not set" } ?: "Not set"
    val displayAddress = profile?.address?.ifBlank { "Not set" } ?: "Not set"
    val displayBlood = profile?.bloodGroup?.ifBlank { "Not set" } ?: "Not set"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SafeHerSoftBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 112.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(168.dp)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer,
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    MaterialTheme.colorScheme.background
                                )
                            )
                        )
                ) {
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
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = when {
                                isHindi -> "अपना खाता, सुरक्षा सेटिंग्स और प्राथमिकताएं प्रबंधित करें"
                                isGujarati -> "તમારું ખાતું, સુરક્ષા સેટિંગ્સ અને પસંદગીઓ મેનેજ કરો"
                                else -> "Manage your account, safety\nsettings and preferences"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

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
                            val photoUri = profile?.photoUri
                            if (!photoUri.isNullOrBlank()) {
                                val avatarRequest = remember(photoUri) {
                                    ImageRequest.Builder(context)
                                        .data(photoUri)
                                        .size(256)
                                        .crossfade(true)
                                        .build()
                                }
                                AsyncImage(
                                    model = avatarRequest,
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
                                        .background(MaterialTheme.colorScheme.primaryContainer)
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
                                    .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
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
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isEmailVerified) {
                                    Spacer(Modifier.width(5.dp))
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = "Verified account",
                                        tint = RoyalViolet,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = displayEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = displayPhone,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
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
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        title = "Encrypted Evidence Vault",
                        subtitle = "$evidenceCount encrypted recording(s) & photos",
                        testTag = "profile_vault_row",
                        onClick = onOpenVault
                    )
                }
            }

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
                            Text("Notifications", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("SOS, journey check-in & battery alerts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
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
                        LavenderIconBadge(Icons.Filled.Contrast, tint = Color.White, containerColor = RoyalViolet, sizeDp = 38)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("High-Contrast Accessibility", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Enhanced visual contrast & legible labels", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

            item {
                ProfileSectionHeader(if (isHindi) "सुरक्षा व गोपनीयता" else "Security & Privacy")
                SafeHerCard(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .widthIn(max = 640.dp)
                ) {
                    ProfileActionRow(
                        icon = Icons.Filled.Shield,
                        iconTint = Color.White,
                        iconBg = RoyalViolet,
                        title = "4-Digit Normal & Duress PINs",
                        subtitle = "Keystore-encrypted Normal cancel & discreet Duress SOS PINs",
                        trailingBadgeText = if (prefs.hasFourDigitDualPinConfigured) "Configured" else "Set PINs",
                        trailingBadgeColor = if (prefs.hasFourDigitDualPinConfigured) SafeEmerald else RoyalViolet,
                        testTag = "profile_dual_pin_row",
                        onClick = onOpenDualPinSetup
                    )
                    if (prefs.hasFourDigitDualPinConfigured) {
                        ProfileDivider()
                        ProfileActionRow(
                            icon = Icons.Filled.Lock,
                            iconTint = RoyalViolet,
                            iconBg = MaterialTheme.colorScheme.primaryContainer,
                            title = "Security PIN Verification",
                            subtitle = "Enter your 4-digit PIN to verify safety status",
                            testTag = "profile_verify_4digit_pin_row",
                            onClick = onOpenFourDigitPinVerify
                        )
                    }
                    ProfileDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LavenderIconBadge(Icons.Filled.Security, tint = Color.White, containerColor = RoyalVioletLight, sizeDp = 38)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Bluetooth LE Emergency Relay", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Opt in to detect & forward verified SafeHer beacons nearby", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = prefs.bleRelayOptIn,
                            onCheckedChange = onToggleBleRelayOptIn,
                            modifier = Modifier.testTag("profile_ble_relay_opt_in_switch"),
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RoyalViolet)
                        )
                    }
                    ProfileDivider()
                    ProfileActionRow(
                        icon = Icons.Filled.Lock,
                        iconTint = Color.White,
                        iconBg = RoyalViolet,
                        title = "Two-Factor / 6-Digit Vault PIN",
                        subtitle = "Required to unlock Evidence Vault",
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
                            Text("Biometric App Lock", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                            Text("Quick fingerprint / face verification", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        subtitle = "${profile?.trustedDevicesCount ?: 1} active device • Hardware Keystore & FCM sync",
                        testTag = "profile_trusted_devices_row",
                        onClick = { showTrustedDevicesDialog = true }
                    )
                }
            }

            item {
                ProfileSectionHeader(if (isHindi) "ऑफ़लाइन सिंक डायग्नोस्टिक्स" else "Offline Sync Diagnostics")
                SafeHerCard(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .widthIn(max = 640.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                LavenderIconBadge(
                                    icon = if (isSimulatedOffline || !isOnline) Icons.Filled.CloudOff else Icons.Filled.CloudSync,
                                    tint = Color.White,
                                    containerColor = if (isSimulatedOffline) SosCrimson else RoyalViolet,
                                    sizeDp = 38
                                )
                                Column {
                                    Text(
                                        text = "Emergency Queue & Sync Check",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Emergency queue: $pendingOfflineSosCount pending • Total offline: $pendingOfflineSyncCount",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            StatusPill(
                                text = when {
                                    isSimulatedOffline -> "SIM OFFLINE"
                                    isOnline -> "ONLINE"
                                    else -> "OFFLINE"
                                },
                                containerColor = when {
                                    isSimulatedOffline -> SosCrimsonSoft
                                    isOnline -> SafeEmeraldSoft
                                    else -> MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = when {
                                    isSimulatedOffline -> SosCrimson
                                    isOnline -> SafeEmerald
                                    else -> RoyalViolet
                                }
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = "Supabase Cloud Connection",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = cloudConnectionCheck?.statusMessage
                                            ?: "Tap Verify to test Firebase Auth JWT & Supabase PostgreSQL/Realtime",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (cloudConnectionCheck != null) {
                                    Spacer(Modifier.width(8.dp))
                                    StatusPill(
                                        text = when {
                                            cloudConnectionCheck.databaseReachable -> "${cloudConnectionCheck.latencyMs}ms"
                                            !cloudConnectionCheck.configured -> "UNCONFIGURED"
                                            !cloudConnectionCheck.authenticated -> "SIGNED OUT"
                                            else -> "RETRY"
                                        },
                                        containerColor = if (cloudConnectionCheck.databaseReachable) SafeEmeraldSoft else SosCrimsonSoft,
                                        contentColor = if (cloudConnectionCheck.databaseReachable) SafeEmerald else SosCrimson
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onVerifyCloudConnection,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, RoyalViolet.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_verify_cloud_connection_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudSync,
                                    contentDescription = "Verify Supabase Cloud Connection",
                                    tint = RoyalViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Verify Cloud Connection", color = RoyalViolet)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Simulate Offline Network State",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pauses cloud & background sync so emergency alerts queue locally in Room",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = isSimulatedOffline,
                                onCheckedChange = onToggleSimulatedOffline,
                                modifier = Modifier.testTag("settings_simulate_offline_switch"),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = SosCrimson
                                )
                            )
                        }

                        val isRunning = offlineSyncDiagnosticState is OfflineSyncDiagnosticState.Running
                        Button(
                            onClick = onRunOfflineQueueSyncDiagnostic,
                            enabled = !isRunning,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_offline_sync_diagnostic_button")
                        ) {
                            if (isRunning) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = (offlineSyncDiagnosticState as OfflineSyncDiagnosticState.Running).currentStep,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Science,
                                    contentDescription = "Verify Offline Queue Sync",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Simulate Offline & Verify Queue Sync")
                            }
                        }

                        if (pendingOfflineSyncCount > 0) {
                            OutlinedButton(
                                onClick = onSyncOfflineQueueNow,
                                enabled = isOnline && !isSimulatedOffline && !isRunning,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, RoyalViolet.copy(alpha = 0.5f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("settings_flush_offline_queue_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CloudSync,
                                    contentDescription = "Flush Pending Queue",
                                    tint = RoyalViolet,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Sync $pendingOfflineSyncCount Pending Item(s) Now",
                                    color = RoyalViolet
                                )
                            }
                        }

                        if (offlineSyncDiagnosticState is OfflineSyncDiagnosticState.Completed) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (offlineSyncDiagnosticState.passed) SafeEmeraldSoft.copy(alpha = 0.55f) else SosCrimsonSoft.copy(alpha = 0.65f),
                                border = BorderStroke(
                                    1.dp,
                                    if (offlineSyncDiagnosticState.passed) SafeEmerald.copy(alpha = 0.45f) else SosCrimson.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_offline_sync_diagnostic_result")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (offlineSyncDiagnosticState.passed) "Diagnostic Passed" else "Diagnostic Warning",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (offlineSyncDiagnosticState.passed) SafeEmerald else SosCrimson
                                        )
                                        TextButton(
                                            onClick = onResetOfflineSyncDiagnostic,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.testTag("settings_offline_sync_diagnostic_clear")
                                        ) {
                                            Text("Clear", style = MaterialTheme.typography.labelMedium, color = RoyalViolet)
                                        }
                                    }
                                    Text(
                                        text = offlineSyncDiagnosticState.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Queue depth: Before ${offlineSyncDiagnosticState.queueCountBefore} → Offline ${offlineSyncDiagnosticState.queueCountDuringOffline} → After ${offlineSyncDiagnosticState.queueCountAfter}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    offlineSyncDiagnosticState.steps.forEach { step ->
                                        Row(
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (step.passed) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                                                contentDescription = if (step.passed) "Passed" else "Failed",
                                                tint = if (step.passed) SafeEmerald else SosCrimson,
                                                modifier = Modifier
                                                    .padding(top = 2.dp)
                                                    .size(16.dp)
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = step.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = step.detail,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                ProfileSectionHeader(if (isHindi) "जागरूकता और ऐप सेटिंग्स" else "App Settings & Guides")
                SafeHerCard(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .widthIn(max = 640.dp)
                ) {
                    if (!isEmailVerified && !profile?.email.isNullOrBlank()) {
                        ProfileActionRow(
                            icon = Icons.Filled.Email,
                            iconTint = Color.White,
                            iconBg = RoyalViolet,
                            title = "Verify Email Address",
                            subtitle = "Open verification status or resend link to ${profile.email}",
                            trailingBadgeText = "Unverified",
                            trailingBadgeColor = RoyalViolet,
                            testTag = "profile_verify_email_row",
                            onClick = onOpenEmailVerification
                        )
                        ProfileDivider()
                    }
                    ProfileActionRow(
                        icon = Icons.Filled.Map,
                        iconTint = Color.White,
                        iconBg = RoyalViolet,
                        title = "Manage Downloaded Offline Maps",
                        subtitle = if (downloadedMapsCount > 0) {
                            "$downloadedMapsCount offline area(s) stored on device"
                        } else {
                            "Download maps for zero-internet navigation"
                        },
                        trailingBadgeText = if (downloadedMapsCount > 0) "$downloadedMapsCount saved" else "Download",
                        trailingBadgeColor = if (downloadedMapsCount > 0) SafeEmerald else RoyalViolet,
                        testTag = "profile_offline_maps_row",
                        onClick = onOpenOfflineMaps
                    )
                    ProfileDivider()
                    ProfileActionRow(
                        icon = Icons.Filled.DeleteOutline,
                        iconTint = RoyalViolet,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        title = "Clear Cached Data",
                        subtitle = "Clear temporary cache (keeps downloaded maps & vault)",
                        testTag = "profile_clear_cache_row",
                        onClick = onClearCachedData
                    )
                    ProfileDivider()
                    ProfileActionRow(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        iconTint = RoyalViolet,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        title = "Safety Tips, Legal Rights & Helplines",
                        subtitle = "Offline Zero FIR guide, 112/181/1091 directory",
                        testTag = "profile_guides_row",
                        onClick = onOpenGuides
                    )
                    ProfileDivider()
                    ProfileActionRow(
                        icon = Icons.Filled.Security,
                        iconTint = Color.White,
                        iconBg = RoyalViolet,
                        title = "AI Safety Assistant",
                        subtitle = "Safety advice, route checklists & emergency prep",
                        testTag = "profile_ai_assistant_row",
                        onClick = onOpenAiAssistant
                    )
                    ProfileDivider()
                    ProfileActionRow(
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        iconTint = RoyalViolet,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        title = "Help & Support",
                        subtitle = "FAQs, Replay App Tour, Support & 181/112 Helplines",
                        testTag = "profile_help_support_row",
                        onClick = { showHelpDialog = true }
                    )
                    ProfileDivider()
                    ProfileActionRow(
                        icon = Icons.Filled.Email,
                        iconTint = Color.White,
                        iconBg = RoyalViolet,
                        title = "Send Feedback & Report a Bug",
                        subtitle = "Rate SafeHer, suggest features, or report an issue",
                        testTag = "profile_feedback_row",
                        onClick = onOpenFeedback
                    )
                    ProfileDivider()
                    ProfileActionRow(
                        icon = Icons.Filled.Notifications,
                        iconTint = Color.White,
                        iconBg = RoyalViolet,
                        title = "Notifications & Alert History",
                        subtitle = "Emergency alerts, safety updates & read status",
                        testTag = "profile_notifications_history_row",
                        onClick = onOpenNotificationsDashboard
                    )
                    ProfileDivider()
                    ProfileActionRow(
                        icon = Icons.Filled.Shield,
                        iconTint = RoyalViolet,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        title = "Privacy Policy",
                        subtitle = "Location privacy, zero-PII BLE & data control",
                        testTag = "profile_privacy_policy_row",
                        onClick = onOpenPrivacyPolicy
                    )
                    ProfileDivider()
                    ProfileActionRow(
                        icon = Icons.Filled.Lock,
                        iconTint = RoyalViolet,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        title = "Terms & Conditions",
                        subtitle = "Safety companion scope, limits & community terms",
                        testTag = "profile_terms_row",
                        onClick = onOpenTermsAndConditions
                    )
                    ProfileDivider()
                    ProfileActionRow(
                        icon = Icons.Filled.Info,
                        iconTint = Color.White,
                        iconBg = RoyalVioletLight,
                        title = "About SafeHer",
                        subtitle = "Offline-First Women's Safety Companion",
                        trailingBadgeText = "v1.0.0",
                        trailingBadgeColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        subtitle = "Sign out of your SafeHer account",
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
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Edit Profile & Emergency Info", color = MaterialTheme.colorScheme.onSurface) },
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
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Choose App & Voice Language", color = MaterialTheme.colorScheme.onSurface) },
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
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) RoyalViolet else MaterialTheme.colorScheme.outline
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
                                    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

    if (showTrustedDevicesDialog) {
        AlertDialog(
            onDismissRequest = { showTrustedDevicesDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Trusted Devices & Security", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Active signed-in Android device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "• Local encryption: Android Keystore AES-256-GCM for Evidence Vault & Dual PINs.\n" +
                            "• Push alerts: Firebase Cloud Messaging token registered per device and cleared on sign-out.\n" +
                            "• Biometric lock: ${if (prefs.biometricEnabled) "Enabled (hardware BiometricPrompt)" else "Disabled"}.\n" +
                            "• Email verification: ${if (isEmailVerified) "Verified" else "Unverified"}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTrustedDevicesDialog = false }) {
                    Text("Done", color = RoyalViolet)
                }
            }
        )
    }

    if (showHomeWorkDialog) {
        var homeInput by remember { mutableStateOf(prefs.homeLocation) }
        var workInput by remember { mutableStateOf(prefs.workLocation) }
        AlertDialog(
            onDismissRequest = { showHomeWorkDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Home & Work Safe Places", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SafeHerTextField(
                        value = homeInput,
                        onValueChange = { homeInput = it },
                        label = "Home Destination",
                        placeholder = "Enter your home address or landmark"
                    )
                    SafeHerTextField(
                        value = workInput,
                        onValueChange = { workInput = it },
                        label = "Work / Campus Destination",
                        placeholder = "Enter your work, office, or campus address"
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
                TextButton(onClick = { showHomeWorkDialog = false }) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Smart Alerts & Privacy", color = MaterialTheme.colorScheme.onSurface) },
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
                TextButton(onClick = { showSmartNotifDialog = false }) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }

    if (showPermissionsDialog) {
        PermissionsPrivacyDialog(context = context, onDismiss = { showPermissionsDialog = false })
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete Account & Data?", color = SosCrimson) },
            text = {
                Text(
                    text = "This permanently erases your SafeHer profile, trusted guardians, incident history, encrypted Evidence Vault files, and signs you out.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        )
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Help & Support", color = MaterialTheme.colorScheme.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Need immediate assistance or help setting up SafeHer? Choose an option below:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SafeHerOutlinedButton(
                        text = "Replay Onboarding Tour",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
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
                                    data = "mailto:support@safeher.app".toUri()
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
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SafeHerBrandMark(compact = true)
                    StatusPill("v1.0.0", MaterialTheme.colorScheme.primaryContainer, RoyalViolet)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Your Safety. Your Journey. Always Protected.",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "SafeHer is an offline-first women's safety companion combining AI Safe Route Navigation, Trusted Guardian Monitoring, Zero-Signal Bluetooth LE & Wi-Fi Direct SOS Mesh, and an AES-256-GCM Encrypted Evidence Vault.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = "• Security: PBKDF2-HMAC-SHA256 PIN hashing, AES-256-GCM local vault, Firebase Auth & Supabase Row Level Security.\n• Helplines: 112 (Emergency), 181 (Women), 1091 (Police Women Desk).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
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
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("Permissions & Battery Guidance", color = MaterialTheme.colorScheme.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val locOk = refreshTrigger >= 0 && isGranted(Manifest.permission.ACCESS_FINE_LOCATION)
                val micOk = isGranted(Manifest.permission.RECORD_AUDIO)
                val camOk = isGranted(Manifest.permission.CAMERA)
                PermRow("Precise Location (GPS & Safe Journey)", locOk)
                PermRow("Microphone (SOS Audio & Voice Cue)", micOk)
                PermRow("Camera (Evidence Vault Capture)", camOk)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.BatterySaver, null, tint = RoyalViolet, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Tip: Set SafeHer battery usage to 'Unrestricted' so offline Bluetooth/Wi-Fi relays stay dependable in background.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                TextButton(onClick = onDismiss) { Text("Close", color = MaterialTheme.colorScheme.onSurfaceVariant) }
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
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        StatusPill(
            text = if (granted) "Granted" else "Needed",
            containerColor = if (granted) SafeEmeraldSoft else MaterialTheme.colorScheme.primaryContainer,
            contentColor = if (granted) SafeEmerald else RoyalViolet
        )
    }
}

@Composable
internal fun SubScreenTopBar(title: String, onBack: () -> Unit) {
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
        Text(title, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ProfileSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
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
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(
            text = trailingText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 170.dp)
        )
        Spacer(Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ProfileActionRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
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
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ProfileDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
        modifier = Modifier.padding(horizontal = 14.dp)
    )
}

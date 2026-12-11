package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.theme.BrandPrimaryDark
import com.example.ui.theme.BrandSuccess

enum class LegalDocumentTab {
    PRIVACY_POLICY,
    TERMS_AND_CONDITIONS
}

@Composable
fun LegalAndPrivacyScreen(
    initialTab: LegalDocumentTab = LegalDocumentTab.PRIVACY_POLICY,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("legal_and_privacy_screen")
    ) {
        SafeHerSoftBackdrop()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                SubScreenTopBar(
                    title = if (activeTab == LegalDocumentTab.PRIVACY_POLICY) {
                        "Privacy Policy"
                    } else {
                        "Terms & Conditions"
                    },
                    onBack = onBack
                )
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceVariant,
                    border = BorderStroke(1.dp, colors.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        listOf(
                            LegalDocumentTab.PRIVACY_POLICY to "Privacy Policy",
                            LegalDocumentTab.TERMS_AND_CONDITIONS to "Terms & Conditions"
                        ).forEach { (tab, label) ->
                            val selected = activeTab == tab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) BrandPrimaryDark else Color.Transparent)
                                    .clickable { activeTab = tab }
                                    .padding(vertical = 10.dp)
                                    .testTag("legal_tab_${tab.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) Color.White else colors.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            if (activeTab == LegalDocumentTab.PRIVACY_POLICY) {
                item {
                    LegalSectionCard(
                        icon = Icons.Filled.PrivacyTip,
                        title = "1. Data We Collect & Why",
                        body = "SafeHer stores only the personal safety data you explicitly provide: your account profile, trusted emergency contacts, active/historical SOS records, journey logs, and optional community safety reports. All personal records are scoped strictly to your Firebase Authentication UID."
                    )
                }
                item {
                    LegalSectionCard(
                        icon = Icons.Filled.Shield,
                        title = "2. Location Privacy & Live Sharing",
                        body = "GPS coordinates are captured only when you grant Location permission. Live Location Shares are opt-in, time-limited (15m–8h), revocable per recipient at any time, and protected by Supabase Row Level Security policies so only your listed verified recipients can read active unexpired shares."
                    )
                }
                item {
                    LegalSectionCard(
                        icon = Icons.Filled.Shield,
                        title = "3. On-Device Security, PINs & BLE Relay",
                        body = "Your 4-digit Normal and Duress PINs are hashed on-device using PBKDF2-HMAC-SHA256 and never uploaded to Firebase in plaintext or hash form. Offline Evidence Vault media is encrypted locally with AES-256-GCM. Opt-in Bluetooth LE emergency relay beacons (UUID 0xFE9A) transmit an 18-byte authenticated anonymous token with zero personal PII."
                    )
                }
                item {
                    LegalSectionCard(
                        icon = Icons.Filled.PrivacyTip,
                        title = "4. Your Control, Retention & Account Deletion",
                        body = "You may export or review your records, revoke live shares, clear local cache, or permanently delete your entire SafeHer account and cloud/local records from Profile -> Delete Account & All Data at any time."
                    )
                }
            } else {
                item {
                    LegalSectionCard(
                        icon = Icons.Filled.Gavel,
                        title = "1. Safety Companion Scope (Not an Emergency Dispatch Service)",
                        body = "SafeHer is a personal safety companion that assists with location sharing, trusted contact notifications, route awareness, and offline logging. SafeHer does NOT automatically dispatch police, medical responders, or emergency services. In immediate danger, always dial local emergency numbers (e.g., 112 / 911 / 181) directly."
                    )
                }
                item {
                    LegalSectionCard(
                        icon = Icons.Filled.Gavel,
                        title = "2. Connectivity, GPS & Hardware Limitations",
                        body = "Push notifications require active internet connectivity and FCM/APNs delivery. Offline SOS events are queued locally and synced when connectivity returns. BLE emergency relaying requires another opted-in SafeHer device within Bluetooth radio range and is subject to OS battery and background policies."
                    )
                }
                item {
                    LegalSectionCard(
                        icon = Icons.Filled.Gavel,
                        title = "3. Community Reports & Responsible Use",
                        body = "Community safety observations are user-submitted and unverified unless reviewed. You agree not to submit false emergencies, harassing content, spam, or personally identifying information about others. Abusive reports may be flagged and moderated."
                    )
                }
                item {
                    LegalSectionCard(
                        icon = Icons.Filled.Gavel,
                        title = "4. Account Responsibility",
                        body = "You are responsible for keeping your SafeHer password, email verification, emergency contact list, and 4-digit Normal/Duress PINs up to date and accurate."
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.primaryContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = BrandSuccess,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Effective: SafeHer Mobile v1.0.0 (Android & iOS) · Support: support@safeher.app",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onPrimaryContainer
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun LegalSectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
    val colors = MaterialTheme.colorScheme
    SafeHerCard(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = BrandPrimaryDark,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerIconSquareButton
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandEmergencyDark
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.PoppinsFont
import androidx.core.net.toUri
import kotlinx.coroutines.delay
import java.util.Locale

enum class PinVerificationMode {
    OTP_LOGIN,
    APP_UNLOCK,
    SETUP_NEW_PIN,
    CANCEL_SOS_VERIFICATION,
    VAULT_UNLOCK
}

@Composable
fun IdentityPinVerificationScreen(
    mode: PinVerificationMode,
    phoneNumberDisplay: String,
    biometricEnabled: Boolean,
    errorText: String?,
    onVerifyPin: (String) -> Unit,
    infoNotice: String? = null,
    suggestedAutofillCode: String? = null,
    isVerifying: Boolean = false,
    onResendCode: (() -> Unit)? = null,
    onBiometricFallback: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val otpFocusRequester = remember { FocusRequester() }

    if (onDismiss != null) {
        BackHandler(onBack = onDismiss)
    }

    var otpValue by remember { mutableStateOf(TextFieldValue("", TextRange(0))) }
    var countdownSec by remember { mutableIntStateOf(30) }
    var timerResetKey by remember { mutableIntStateOf(0) }
    var cursorVisible by remember { mutableStateOf(true) }
    var localNotice by remember { mutableStateOf<String?>(null) }
    var showResendDialog by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(mode, timerResetKey) {
        countdownSec = 30
        while (countdownSec > 0) {
            delay(1000L)
            countdownSec--
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(550L)
            cursorVisible = !cursorVisible
        }
    }

    val isOtpFlow = mode == PinVerificationMode.OTP_LOGIN
    val isSosCancel = mode == PinVerificationMode.CANCEL_SOS_VERIFICATION

    val headerTitle = when (mode) {
        PinVerificationMode.OTP_LOGIN -> "Verify Your Number"
        PinVerificationMode.APP_UNLOCK -> "Unlock SafeHer"
        PinVerificationMode.SETUP_NEW_PIN -> "Create Safety PIN"
        PinVerificationMode.CANCEL_SOS_VERIFICATION -> "Confirm Safe Cancellation"
        PinVerificationMode.VAULT_UNLOCK -> "Unlock Evidence Vault"
    }

    val headerSubtitle = when (mode) {
        PinVerificationMode.OTP_LOGIN -> "Enter the 6-digit code sent to your mobile number."
        PinVerificationMode.APP_UNLOCK -> "Enter your 6-digit Safety PIN to access your protection dashboard."
        PinVerificationMode.SETUP_NEW_PIN -> "Choose a 6-digit PIN to guard SOS cancellation and encrypted evidence."
        PinVerificationMode.CANCEL_SOS_VERIFICATION -> "Enter your 6-digit Safety PIN to stand down the active SOS alert."
        PinVerificationMode.VAULT_UNLOCK -> "Enter your 6-digit Safety PIN to decrypt your stored evidence records."
    }

    val ctaText = when (mode) {
        PinVerificationMode.OTP_LOGIN -> "Verify & Continue"
        PinVerificationMode.APP_UNLOCK -> "Unlock SafeHer"
        PinVerificationMode.SETUP_NEW_PIN -> "Save Safety PIN"
        PinVerificationMode.CANCEL_SOS_VERIFICATION -> "Verify & Stand Down"
        PinVerificationMode.VAULT_UNLOCK -> "Decrypt & Open Vault"
    }

    val heroAccent = if (isSosCancel) BrandEmergency else BrandPrimary
    val heroIcon = when (mode) {
        PinVerificationMode.CANCEL_SOS_VERIFICATION -> Icons.Filled.Warning
        PinVerificationMode.VAULT_UNLOCK, PinVerificationMode.APP_UNLOCK -> Icons.Filled.Lock
        else -> Icons.Filled.Security
    }

    val formattedPhone = remember(phoneNumberDisplay) {
        val trimmed = phoneNumberDisplay.trim()
        if (trimmed.isBlank()) "SafeHer Account" else trimmed
    }

    fun applyOtpDigits(raw: String) {
        val digits = raw.filter { it.isDigit() }.take(6)
        otpValue = TextFieldValue(
            text = digits,
            selection = TextRange(digits.length)
        )
        localNotice = null
    }

    fun tryAutoFillFromMessagesOrClipboard() {
        val clipText = clipboardManager.getText()?.text.orEmpty()
        val match = Regex("\\b\\d{6}\\b").find(clipText)
        if (match != null) {
            applyOtpDigits(match.value)
            localNotice = null
        } else if (!suggestedAutofillCode.isNullOrBlank() && suggestedAutofillCode.length == 6) {
            applyOtpDigits(suggestedAutofillCode)
            localNotice = null
        } else {
            localNotice = "Copy a 6-digit code to your clipboard or type it above."
            try {
                otpFocusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    fun handleResend() {
        timerResetKey++
        localNotice = "A new 6-digit verification code has been requested."
        onResendCode?.invoke()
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Row
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (onDismiss != null) {
                        SafeHerIconSquareButton(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .testTag("pin_back_button")
                        )
                    }

                    Box(modifier = Modifier.align(Alignment.Center)) {
                        SafeHerBrandMark(compact = true)
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Security Shield Illustration (purple shield + lock + phone + shield-check artwork)
                if (isSosCancel) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(BrandEmergency.copy(alpha = 0.14f))
                            .border(1.5.dp, BrandEmergency.copy(alpha = 0.30f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(BrandEmergency, BrandEmergencyDark)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = heroIcon,
                                contentDescription = headerTitle,
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_otp_security_hero),
                        contentDescription = headerTitle,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                }

                Spacer(Modifier.height(14.dp))

                Text(
                    text = headerTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = headerSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(Modifier.height(14.dp))

                // Context Identity Pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colors.primaryContainer,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.22f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isOtpFlow) Icons.Outlined.Call else Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = formattedPhone,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (isOtpFlow && onDismiss != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Edit Number",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onDismiss() }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("otp_edit_number_button")
                    )
                }

                Spacer(Modifier.height(18.dp))

                // 6-Digit PIN / OTP Card
                SafeHerCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isOtpFlow) "Enter 6-digit code" else "Enter 6-digit Safety PIN",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(14.dp))

                        BasicTextField(
                            value = otpValue,
                            onValueChange = { incoming -> applyOtpDigits(incoming.text) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            cursorBrush = SolidColor(Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(otpFocusRequester)
                                .testTag("pin_code_input"),
                            decorationBox = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val code = otpValue.text
                                    val activeIndex = code.length.coerceAtMost(5)
                                    repeat(6) { index ->
                                        val digitChar = code.getOrNull(index)
                                        val isActive = index == activeIndex && code.length < 6
                                        val highlighted = isActive || (index == 0 && code.isEmpty())
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(
                                                    if (digitChar != null) {
                                                        colors.primaryContainer.copy(alpha = 0.45f)
                                                    } else {
                                                        colors.surfaceVariant.copy(alpha = 0.45f)
                                                    }
                                                )
                                                .border(
                                                    width = if (highlighted) 1.8.dp else 1.dp,
                                                    color = when {
                                                        errorText != null -> BrandEmergency
                                                        highlighted -> heroAccent
                                                        digitChar != null -> heroAccent.copy(alpha = 0.50f)
                                                        else -> colors.outline
                                                    },
                                                    shape = RoundedCornerShape(14.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (digitChar != null) {
                                                Text(
                                                    text = if (isOtpFlow) digitChar.toString() else "●",
                                                    fontFamily = PoppinsFont,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = if (isOtpFlow) 20.sp else 18.sp,
                                                    color = colors.onSurface
                                                )
                                            } else if (highlighted) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .height(22.dp)
                                                        .background(
                                                            if (cursorVisible) heroAccent else heroAccent.copy(alpha = 0.20f)
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        )

                        val displayMessage = errorText ?: localNotice ?: infoNotice
                        if (!displayMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text = displayMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (errorText != null) BrandEmergency else colors.primary,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        }

                        if (isOtpFlow) {
                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { tryAutoFillFromMessagesOrClipboard() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("otp_autofill_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VerifiedUser,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Auto-fill OTP from messages",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(thickness = 1.dp, color = colors.outline)
                            Spacer(Modifier.height(12.dp))

                            val mins = countdownSec / 60
                            val secs = countdownSec % 60
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = countdownSec == 0) { handleResend() }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                    .testTag("otp_resend_timer_row"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                if (countdownSec > 0) {
                                    Text(
                                        text = buildAnnotatedString {
                                            withStyle(SpanStyle(color = colors.onSurfaceVariant)) {
                                                append("Resend OTP in ")
                                            }
                                            withStyle(
                                                SpanStyle(
                                                    color = colors.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            ) {
                                                append(String.format(Locale.US, "%02d:%02d", mins, secs))
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                } else {
                                    Text(
                                        text = "Resend OTP",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Soft Lavender Security Info Banner
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.primaryContainer,
                    border = BorderStroke(1.dp, colors.outlineVariant),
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
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Protected Verification",
                                tint = colors.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Text(
                            text = when {
                                isOtpFlow -> "Your phone verification helps prevent misuse and ensures emergency alerts reach trusted contacts."
                                isSosCancel -> "PIN verification prevents an attacker from silently cancelling your SOS broadcast."
                                else -> "Your 6-digit PIN is hashed locally with PBKDF2-SHA256 and never shared in plaintext."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Submit CTA
                VioletGradientButton(
                    text = if (isVerifying) "Verifying..." else ctaText,
                    onClick = {
                        if (otpValue.text.length == 6) {
                            localNotice = null
                            onVerifyPin(otpValue.text)
                        } else {
                            localNotice = "Please enter all 6 digits to continue."
                        }
                    },
                    enabled = !isVerifying,
                    trailingArrow = !isVerifying,
                    modifier = Modifier.testTag("verify_pin_submit_button")
                )

                if (biometricEnabled && onBiometricFallback != null && !isOtpFlow) {
                    Spacer(Modifier.height(10.dp))
                    SafeHerOutlinedButton(
                        text = "Use Device Biometrics",
                        onClick = onBiometricFallback,
                        icon = Icons.Filled.Fingerprint,
                        modifier = Modifier.testTag("pin_biometric_fallback_btn")
                    )
                }

                if (isOtpFlow) {
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Didn't receive code?",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (countdownSec == 0) handleResend() else showResendDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("otp_didnt_receive_button")
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Support Footer
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 1.dp,
                        color = colors.outlineVariant
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Need help?",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Contact Support",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showSupportDialog = true }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("otp_contact_support_button")
                    )
                    Spacer(Modifier.width(10.dp))
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 1.dp,
                        color = colors.outlineVariant
                    )
                }

                Spacer(Modifier.height(18.dp))
            }
        }
    }

    if (showResendDialog) {
        AlertDialog(
            onDismissRequest = { showResendDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "Didn't receive code?",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Verify your details ($formattedPhone) or wait ${countdownSec}s before requesting another 6-digit code.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                if (biometricEnabled && onBiometricFallback != null) {
                    TextButton(
                        onClick = {
                            showResendDialog = false
                            onBiometricFallback()
                        }
                    ) {
                        Text("Use Biometrics", color = colors.primary, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    TextButton(
                        onClick = {
                            showResendDialog = false
                            handleResend()
                        }
                    ) {
                        Text("Resend Now", color = colors.primary, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showResendDialog = false }) {
                    Text("Close", color = colors.onSurfaceVariant)
                }
            }
        )
    }

    if (showSupportDialog) {
        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            containerColor = colors.surface,
            title = {
                Text(
                    text = "SafeHer Support",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Having trouble unlocking or verifying? You can dial Women's Helpline (181) or National Emergency (112) immediately, or email SafeHer support.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSupportDialog = false
                        try {
                            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = "mailto:support@safeher.app?subject=SafeHer%20Verification%20Help".toUri()
                            }
                            context.startActivity(emailIntent)
                        } catch (_: Exception) {
                            localNotice = "Support email: support@safeher.app"
                        }
                    }
                ) {
                    Text("Email Support", color = colors.primary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showSupportDialog = false
                            try {
                                context.startActivity(Intent(Intent.ACTION_DIAL, "tel:181".toUri()))
                            } catch (_: Exception) {
                            }
                        }
                    ) {
                        Text("Call 181", color = colors.primary)
                    }
                    TextButton(onClick = { showSupportDialog = false }) {
                        Text("Close", color = colors.onSurfaceVariant)
                    }
                }
            }
        )
    }
}

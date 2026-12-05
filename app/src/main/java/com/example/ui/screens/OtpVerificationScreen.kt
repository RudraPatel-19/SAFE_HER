package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.InterFont
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.SosCrimson
import kotlinx.coroutines.delay

// Exact palette tokens sampled from SafeHer Verify Your Number reference (image_1ce8c22b.png)
private val OtpBgWhite = Color(0xFFFDFCFE)
private val OtpSoftBlob = Color(0xFFF5EEFC)
private val OtpNavy = Color(0xFF1E183C)
private val OtpBodyGray = Color(0xFF56516B)
private val OtpSubtitleGray = Color(0xFF7B778D)
private val OtpPurplePrimary = Color(0xFF8B45D8)
private val OtpPurpleDark = Color(0xFF6E30CF)
private val OtpPurpleGradTop = Color(0xFFAD76E7)
private val OtpPurpleGradMid = Color(0xFF9B5AE4)
private val OtpPurpleGradBot = Color(0xFF8E49DB)
private val OtpPhonePillBg = Color(0xFFF5EFFB)
private val OtpCardBorder = Color(0xFFF0EAF8)
private val OtpBoxInactiveBorder = Color(0xFFDFDCE9)
private val OtpDividerGray = Color(0xFFECE8F4)
private val OtpBannerBg = Color(0xFFF6F0FD)
private val OtpBannerBorder = Color(0xFFDFCEF5)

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
    onBiometricFallback: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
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

    val formattedPhone = remember(phoneNumberDisplay) {
        val trimmed = phoneNumberDisplay.trim()
        if (trimmed.isBlank()) "+91 XXXXXX XXXXX" else trimmed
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
        } else {
            localNotice = "Copy a 6-digit OTP from your messages or enter it above."
            try {
                otpFocusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }

    fun handleResend() {
        timerResetKey++
        localNotice = "A new 6-digit verification code has been requested."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OtpBgWhite)
    ) {
        // Subtle light lavender ambient shapes on far left & right matching reference
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = OtpSoftBlob.copy(alpha = 0.70f),
                radius = size.width * 0.28f,
                center = Offset(-size.width * 0.12f, size.height * 0.34f)
            )
            drawCircle(
                color = OtpSoftBlob.copy(alpha = 0.65f),
                radius = size.width * 0.30f,
                center = Offset(size.width * 1.12f, size.height * 0.31f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Header: Rounded-square Back button on left + Centered SafeHer shield-heart logo & text
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .height(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(44.dp)
                        .shadow(
                            elevation = 3.dp,
                            shape = RoundedCornerShape(13.dp),
                            ambientColor = OtpPurplePrimary.copy(alpha = 0.14f),
                            spotColor = OtpPurplePrimary.copy(alpha = 0.16f)
                        )
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color.White)
                        .border(1.dp, OtpCardBorder, RoundedCornerShape(13.dp))
                        .clickable { onDismiss?.invoke() }
                        .testTag("pin_back_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = OtpNavy,
                        modifier = Modifier.size(20.dp)
                    )
                }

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
                    Spacer(Modifier.width(6.dp))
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
            }

            // Exact 1:1 Security Illustration from Reference Screenshot
            Image(
                painter = painterResource(id = R.drawable.img_otp_security_hero),
                contentDescription = "Phone Number Security Verification",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .aspectRatio(845f / 260f)
            )

            // Main Content Column
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(4.dp))

                Text(
                    text = "Verify Your Number",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 27.sp,
                    lineHeight = 33.sp,
                    letterSpacing = (-0.3).sp,
                    color = OtpNavy,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Enter the 6-digit code sent to your\nmobile number.",
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp,
                    color = OtpSubtitleGray,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(16.dp))

                // Rounded Lavender Phone Number Container
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(OtpPhonePillBg)
                        .padding(horizontal = 22.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Call,
                        contentDescription = null,
                        tint = OtpPurplePrimary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formattedPhone,
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                        letterSpacing = 0.2.sp,
                        color = OtpNavy
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Edit Number Link
                Text(
                    text = "Edit Number",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = OtpPurplePrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDismiss?.invoke() }
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("otp_edit_number_button")
                )

                Spacer(Modifier.height(16.dp))

                // Large White Rounded OTP Input Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(24.dp),
                            ambientColor = OtpPurplePrimary.copy(alpha = 0.14f),
                            spotColor = OtpPurplePrimary.copy(alpha = 0.12f)
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .border(1.dp, OtpCardBorder, RoundedCornerShape(24.dp))
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Enter 6-digit code",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.5.sp,
                        color = OtpNavy,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(16.dp))

                    // 6 Separate OTP Input Boxes supporting auto-advance, backspace, and 6-digit paste
                    BasicTextField(
                        value = otpValue,
                        onValueChange = { incoming ->
                            applyOtpDigits(incoming.text)
                        },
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
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val code = otpValue.text
                                val activeIndex = code.length.coerceAtMost(5)
                                repeat(6) { index ->
                                    val digitChar = code.getOrNull(index)
                                    val isActive = index == activeIndex && code.length < 6
                                    val showPurpleBorder = isActive || (index == 0 && code.isEmpty())
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(58.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(Color.White)
                                            .border(
                                                width = if (showPurpleBorder) 1.6.dp else 1.dp,
                                                color = if (showPurpleBorder) OtpPurplePrimary else OtpBoxInactiveBorder,
                                                shape = RoundedCornerShape(14.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (digitChar != null) {
                                            Text(
                                                text = digitChar.toString(),
                                                fontFamily = PlusJakartaSans,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 21.sp,
                                                color = OtpNavy
                                            )
                                        } else if (showPurpleBorder) {
                                            Box(
                                                modifier = Modifier
                                                    .width(1.8.dp)
                                                    .height(22.dp)
                                                    .background(
                                                        if (cursorVisible) OtpPurplePrimary else OtpPurplePrimary.copy(alpha = 0.25f)
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    )

                    val displayMessage = errorText ?: localNotice
                    if (!displayMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = displayMessage,
                            fontFamily = InterFont,
                            fontSize = 12.sp,
                            color = if (errorText != null) SosCrimson else OtpPurplePrimary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    // Auto-fill OTP from messages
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
                            tint = OtpPurplePrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Auto-fill OTP from messages",
                            fontFamily = InterFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = OtpPurplePrimary
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    HorizontalDivider(thickness = 1.dp, color = OtpDividerGray)

                    Spacer(Modifier.height(14.dp))

                    // Resend OTP Timer (starts at 00:30, becomes clickable resend at 00:00)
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
                            tint = OtpSubtitleGray,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        if (countdownSec > 0) {
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = OtpBodyGray)) {
                                        append("Resend OTP in ")
                                    }
                                    withStyle(
                                        SpanStyle(
                                            color = OtpPurplePrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    ) {
                                        append(String.format("%02d:%02d", mins, secs))
                                    }
                                },
                                fontFamily = InterFont,
                                fontSize = 13.5.sp
                            )
                        } else {
                            Text(
                                text = "Resend OTP",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = OtpPurplePrimary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Phone Verification Information Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(OtpBannerBg)
                        .border(1.dp, OtpBannerBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(
                                elevation = 3.dp,
                                shape = CircleShape,
                                ambientColor = OtpPurplePrimary.copy(alpha = 0.16f),
                                spotColor = OtpPurplePrimary.copy(alpha = 0.16f)
                            )
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = "Verified Protection",
                            tint = OtpPurpleDark,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "Your phone verification helps prevent misuse and ensures emergency alerts reach trusted contacts.",
                        fontFamily = InterFont,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.5.sp,
                        lineHeight = 19.5.sp,
                        color = OtpBodyGray,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(18.dp))

                // Large Purple Gradient Verify & Continue Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(16.dp),
                            ambientColor = OtpPurplePrimary,
                            spotColor = OtpPurplePrimary
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    OtpPurpleGradTop,
                                    OtpPurpleGradMid,
                                    OtpPurpleGradBot
                                )
                            )
                        )
                        .clickable {
                            if (otpValue.text.length == 6) {
                                localNotice = null
                                onVerifyPin(otpValue.text)
                            } else {
                                localNotice = "Please enter the complete 6-digit verification code."
                            }
                        }
                        .testTag("verify_pin_submit_button")
                ) {
                    Text(
                        text = "Verify & Continue",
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

                Spacer(Modifier.height(18.dp))

                // Didn't receive code?
                Text(
                    text = "Didn't receive code?",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.5.sp,
                    color = OtpPurplePrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (countdownSec == 0) {
                                handleResend()
                            } else {
                                showResendDialog = true
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("otp_didnt_receive_button")
                )

                Spacer(Modifier.height(18.dp))

                // Bottom Contact Support Divider Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 1.dp,
                        color = OtpDividerGray
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "Need help?",
                        fontFamily = InterFont,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.5.sp,
                        color = OtpSubtitleGray
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Contact Support",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.5.sp,
                        color = OtpPurplePrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showSupportDialog = true }
                            .padding(vertical = 2.dp)
                            .testTag("otp_contact_support_button")
                    )
                    Spacer(Modifier.width(12.dp))
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 1.dp,
                        color = OtpDividerGray
                    )
                }

                Spacer(Modifier.height(22.dp))
                Spacer(Modifier.navigationBarsPadding())
            }
        }
    }

    if (showResendDialog) {
        AlertDialog(
            onDismissRequest = { showResendDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "Didn't receive code?",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = OtpNavy
                )
            },
            text = {
                Text(
                    text = "Please verify your mobile number ($formattedPhone) or wait ${countdownSec}s to request a new 6-digit code.",
                    fontFamily = InterFont,
                    fontSize = 13.5.sp,
                    color = OtpBodyGray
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
                        Text("Use Biometrics", color = OtpPurplePrimary, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    TextButton(
                        onClick = {
                            showResendDialog = false
                            handleResend()
                        }
                    ) {
                        Text("Resend Now", color = OtpPurplePrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showResendDialog = false }) {
                    Text("Close", color = OtpSubtitleGray)
                }
            }
        )
    }

    if (showSupportDialog) {
        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = "SafeHer Support",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = OtpNavy
                )
            },
            text = {
                Text(
                    text = "Having trouble verifying your number? You can dial Women's Helpline (181) or National Emergency (112) immediately, or email SafeHer support.",
                    fontFamily = InterFont,
                    fontSize = 13.5.sp,
                    color = OtpBodyGray
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSupportDialog = false
                        try {
                            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:support@safeher.app?subject=SafeHer%20OTP%20Verification%20Help")
                            }
                            context.startActivity(emailIntent)
                        } catch (_: Exception) {
                            localNotice = "Support email: support@safeher.app"
                        }
                    }
                ) {
                    Text("Email Support", color = OtpPurplePrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showSupportDialog = false
                            try {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:181")))
                            } catch (_: Exception) {
                            }
                        }
                    ) {
                        Text("Call 181", color = OtpPurplePrimary)
                    }
                    TextButton(onClick = { showSupportDialog = false }) {
                        Text("Close", color = OtpSubtitleGray)
                    }
                }
            }
        )
    }
}

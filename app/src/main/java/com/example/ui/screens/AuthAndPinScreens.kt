package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.data.local.SecurityPrefsStore
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCalloutBanner
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerIconSquareButton
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.CardBorderLavender
import com.example.ui.theme.CardWhite
import com.example.ui.theme.InputBorderLavender
import com.example.ui.theme.InterFont
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.LavenderSurfaceTint
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SlateLavender
import com.example.ui.theme.SosCrimson
import com.example.ui.theme.VioletGlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Reference-exact login screen palette tokens matching image_2929752d.png
private val LoginTopBg = Color(0xFFFAF8FD)
private val LoginTopBlob = Color(0xFFEFE7FA)
private val LoginHeadingNavy = Color(0xFF1D173A)
private val LoginSubtitleGray = Color(0xFF7B788E)
private val LoginPlaceholderGray = Color(0xFF9C98AE)
private val LoginPurplePrimary = Color(0xFF8B45D8)
private val LoginPurpleGradTop = Color(0xFFB37BF6)
private val LoginPurpleGradMid = Color(0xFF9B56EA)
private val LoginPurpleGradBot = Color(0xFF863FD9)
private val LoginInputBorder = Color(0xFFC5A8F3)
private val LoginDividerGray = Color(0xFFE7E4F0)
private val LoginGoogleBorder = Color(0xFFE2E0EA)
private val LoginBadgeBg = Color(0xFFF4F0FC)
private val LoginPillBarGray = Color(0xFF5A5D68)

@Composable
fun SafeHerAuthScreen(
    onAuthSuccess: () -> Unit,
    onEmergency112Click: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val prefsStore = remember(context) { SecurityPrefsStore(context.applicationContext) }

    var countryCode by remember { mutableStateOf("+91") }
    var countryMenuExpanded by remember { mutableStateOf(false) }
    var mobileNumber by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var showRecoveryDialog by remember { mutableStateOf(false) }
    var showOtpScreen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    fun launchGoogleAuth() {
        feedbackMessage = null
        isLoading = true
        if (mobileNumber.length >= 6) {
            scope.launch {
                prefsStore.setCachedPhone("$countryCode $mobileNumber")
            }
        }
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                feedbackMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    if (showOtpScreen) {
        val formattedNumber = if (mobileNumber.length >= 10) {
            "$countryCode ${mobileNumber.take(5)} ${mobileNumber.drop(5)}"
        } else if (mobileNumber.isNotBlank()) {
            "$countryCode $mobileNumber"
        } else {
            "+91 XXXXXX XXXXX"
        }
        IdentityPinVerificationScreen(
            mode = PinVerificationMode.OTP_LOGIN,
            phoneNumberDisplay = formattedNumber,
            biometricEnabled = false,
            errorText = feedbackMessage,
            onVerifyPin = { _ ->
                showOtpScreen = false
                launchGoogleAuth()
            },
            onDismiss = {
                showOtpScreen = false
            }
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top seamless light lavender band behind system status bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LoginTopBg)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                ) {
                    drawCircle(
                        color = LoginTopBlob,
                        radius = size.width * 0.30f,
                        center = Offset(size.width * 0.04f, size.height * 0.35f)
                    )
                }
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                )
            }

            // SafeHer Hero Illustration with the custom SafeHer shield logo centered in the crest
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_safeher_login_hero),
                    contentDescription = "SafeHer - Your Safety. Your Journey. Always Protected.",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(851f / 680f)
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFFDF5FD),
                    shadowElevation = 6.dp,
                    border = BorderStroke(1.dp, CardBorderLavender),
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .size(66.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_safeher_logo_shield),
                        contentDescription = "SafeHer Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(5.dp)
                    )
                }
            }

            // Main White Login Card Body (continues seamlessly from hero's curved white card top)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .background(Color.White)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(14.dp))

                Text(
                    text = "Welcome Back",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 27.sp,
                    lineHeight = 33.sp,
                    letterSpacing = (-0.3).sp,
                    color = LoginHeadingNavy,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "Sign in to continue your protected journey",
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = LoginSubtitleGray,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(24.dp))

                // Single Horizontal Mobile Number Input Field matching reference exactly
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .shadow(
                            elevation = 6.dp,
                            shape = RoundedCornerShape(16.dp),
                            ambientColor = LoginPurplePrimary.copy(alpha = 0.28f),
                            spotColor = LoginPurplePrimary.copy(alpha = 0.32f)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .border(1.2.dp, LoginInputBorder, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = "Mobile Number",
                            tint = LoginPurplePrimary,
                            modifier = Modifier.size(22.dp)
                        )

                        Spacer(Modifier.width(14.dp))

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(LoginDividerGray)
                        )

                        Spacer(Modifier.width(12.dp))

                        Box {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { countryMenuExpanded = true }
                                    .padding(vertical = 6.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = countryCode,
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.5.sp,
                                    color = LoginHeadingNavy
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Country Code",
                                    tint = LoginHeadingNavy,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = countryMenuExpanded,
                                onDismissRequest = { countryMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                listOf("+91", "+1", "+44", "+61", "+971").forEach { code ->
                                    DropdownMenuItem(
                                        text = { Text(code, color = LoginHeadingNavy) },
                                        onClick = {
                                            countryCode = code
                                            countryMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.width(10.dp))

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(LoginDividerGray)
                        )

                        Spacer(Modifier.width(14.dp))

                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (mobileNumber.isEmpty()) {
                                Text(
                                    text = "Enter mobile number",
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 15.sp,
                                    color = LoginPlaceholderGray
                                )
                            }
                            BasicTextField(
                                value = mobileNumber,
                                onValueChange = { raw ->
                                    mobileNumber = raw.filter { it.isDigit() }.take(12)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                textStyle = TextStyle(
                                    fontFamily = InterFont,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 15.5.sp,
                                    color = LoginHeadingNavy
                                ),
                                cursorBrush = SolidColor(LoginPurplePrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_mobile_input")
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Large Purple Gradient "Send OTP" Button matching reference exactly
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(16.dp),
                            ambientColor = LoginPurplePrimary,
                            spotColor = LoginPurplePrimary
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    LoginPurpleGradTop,
                                    LoginPurpleGradMid,
                                    LoginPurpleGradBot
                                )
                            )
                        )
                        .clickable(enabled = !isLoading) {
                            feedbackMessage = null
                            if (mobileNumber.length >= 6) {
                                scope.launch {
                                    prefsStore.setCachedPhone("$countryCode $mobileNumber")
                                }
                            }
                            showOtpScreen = true
                        }
                        .testTag("send_otp_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .size(22.dp)
                                .align(Alignment.Center),
                            color = Color.White,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = "Send OTP",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.5.sp,
                            color = Color.White,
                            modifier = Modifier.align(Alignment.Center)
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 22.dp)
                                .size(22.dp)
                        )
                    }
                }

                if (!feedbackMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = feedbackMessage.orEmpty(),
                        fontFamily = InterFont,
                        fontSize = 12.sp,
                        color = SosCrimson,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(22.dp))

                // Alternative Login Divider ("or continue with")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 1.dp,
                        color = LoginDividerGray
                    )
                    Text(
                        text = "or continue with",
                        fontFamily = InterFont,
                        fontWeight = FontWeight.Normal,
                        fontSize = 13.5.sp,
                        color = Color(0xFF6E6A80),
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 1.dp,
                        color = LoginDividerGray
                    )
                }

                Spacer(Modifier.height(20.dp))

                // White Google Login Button matching reference exactly
                Surface(
                    onClick = { if (!isLoading) launchGoogleAuth() },
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, LoginGoogleBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("google_sign_in_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GoogleGLogo(modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Continue with Google",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.5.sp,
                            color = LoginHeadingNavy
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = "Need help signing in or recovering account?",
                    fontFamily = InterFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp,
                    color = LoginPurplePrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showRecoveryDialog = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("login_account_recovery_link")
                )

                Spacer(Modifier.height(16.dp))

                // Security Features 3-Column Section with Vertical Separators matching reference exactly
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Column 1: End-to-End Protected
                    LoginSecurityColumn(
                        labelTop = "End-to-End",
                        labelBottom = "Protected",
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = "End-to-End Protected",
                            tint = LoginPurplePrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(74.dp)
                            .background(LoginDividerGray)
                    )

                    // Column 2: Emergency SOS Ready (Purple bell with white SOS inside)
                    LoginSecurityColumn(
                        labelTop = "Emergency",
                        labelBottom = "SOS Ready",
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = "Emergency SOS Ready",
                                tint = LoginPurplePrimary,
                                modifier = Modifier.size(27.dp)
                            )
                            Text(
                                text = "SOS",
                                color = Color.White,
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 6.5.sp,
                                modifier = Modifier.offset(y = (-1).dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(74.dp)
                            .background(LoginDividerGray)
                    )

                    // Column 3: Guardian Connected
                    LoginSecurityColumn(
                        labelTop = "Guardian",
                        labelBottom = "Connected",
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.People,
                            contentDescription = "Guardian Connected",
                            tint = LoginPurplePrimary,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                // Terms & Privacy Policy Footer matching reference exactly
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = LoginSubtitleGray)) {
                            append("By continuing, you agree to our ")
                        }
                        withStyle(SpanStyle(color = LoginPurplePrimary, fontWeight = FontWeight.Medium)) {
                            append("Terms & Privacy Policy")
                        }
                    },
                    fontFamily = InterFont,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showTermsDialog = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )

                Spacer(Modifier.height(14.dp))

                // Centered dark gray bottom indicator bar matching screenshot
                Box(
                    modifier = Modifier
                        .width(134.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .background(LoginPillBarGray)
                )

                Spacer(
                    modifier = Modifier
                        .height(10.dp)
                        .navigationBarsPadding()
                )
            }
        }
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            containerColor = Color.White,
            title = { Text("Terms & Privacy Policy", color = LoginHeadingNavy) },
            text = {
                Text(
                    text = "SafeHer encrypts your Evidence Vault locally with AES-256 and syncs your profile, trusted guardians, and emergency alerts securely with your Google account. You can export or permanently delete your data anytime from Profile.",
                    color = LoginSubtitleGray,
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showTermsDialog = false }) {
                    Text("Close", color = LoginPurplePrimary)
                }
            }
        )
    }

    if (showRecoveryDialog) {
        AlertDialog(
            onDismissRequest = { showRecoveryDialog = false },
            containerColor = Color.White,
            title = { Text("Account Recovery & Emergency Help", color = LoginHeadingNavy) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "• SafeHer uses your Google Account for passwordless zero-trust sign-in. If you lost access to your Google Account, recover it via Google Account Recovery on your device Settings.",
                        color = LoginSubtitleGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "• Forgot your 6-digit Safety PIN? Once signed in, you can reset your Safety PIN anytime from Profile → Security & Privacy.",
                        color = LoginSubtitleGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "• In an immediate emergency, you never need to sign in to call 112.",
                        color = SosCrimson,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRecoveryDialog = false
                        onEmergency112Click()
                    }
                ) {
                    Text("Call 112 Now", color = SosCrimson, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecoveryDialog = false }) {
                    Text("Close", color = LoginPurplePrimary)
                }
            }
        )
    }
}

@Composable
private fun LoginSecurityColumn(
    labelTop: String,
    labelBottom: String,
    modifier: Modifier = Modifier,
    iconContent: @Composable () -> Unit
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(LoginBadgeBg),
            contentAlignment = Alignment.Center
        ) {
            iconContent()
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "$labelTop\n$labelBottom",
            fontFamily = InterFont,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = LoginHeadingNavy,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Icon(
            imageVector = Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = LoginPurplePrimary,
            modifier = Modifier.size(17.dp)
        )
    }
}

/**
 * Crisp authentic 4-color Google "G" mark matching the reference button.
 */
@Composable
private fun GoogleGLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.21f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Red top-left arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 135f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green bottom arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 40f,
            sweepAngle = 98f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue right-bottom arc
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue horizontal crossbar
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width * 0.94f, size.height * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}

// PinVerificationMode and IdentityPinVerificationScreen now reside in OtpVerificationScreen.kt

/**
 * Blocks unverified email-based accounts from accessing protected screens or Firestore writes
 * until email verification is confirmed with Firebase Auth.
 */
@Composable
fun EmailVerificationRequiredScreen(
    emailDisplay: String,
    statusMessage: String?,
    isRefreshing: Boolean,
    onResendVerificationEmail: () -> Unit,
    onRefreshVerificationStatus: () -> Unit,
    onSignOut: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LavenderCanvas)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        SafeHerCard(
            modifier = Modifier
                .padding(24.dp)
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SafeHerBrandMark(compact = true)
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(LavenderSurfaceTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = "Verify Email",
                        tint = RoyalViolet,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "Verify Your Email",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = MidnightIndigo,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Please verify your email address ($emailDisplay) to unlock your SafeHer profile, guardians, and cloud safety sync.",
                    fontFamily = InterFont,
                    fontSize = 14.sp,
                    color = SlateLavender,
                    textAlign = TextAlign.Center
                )
                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        fontFamily = InterFont,
                        fontSize = 13.sp,
                        color = RoyalViolet,
                        textAlign = TextAlign.Center
                    )
                }
                VioletGradientButton(
                    text = if (isRefreshing) "Checking..." else "I've Verified — Continue",
                    enabled = !isRefreshing,
                    onClick = onRefreshVerificationStatus,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_email_refresh_button")
                )
                SafeHerOutlinedButton(
                    text = "Resend Verification Email",
                    onClick = onResendVerificationEmail,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_email_resend_button")
                )
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("verify_email_sign_out_button")
                ) {
                    Text("Sign Out", color = SlateLavender)
                }
            }
        }
    }
}



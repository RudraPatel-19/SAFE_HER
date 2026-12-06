package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.auth.EmailAuthResult
import com.example.auth.registerWithEmailPassword
import com.example.auth.sendPasswordResetEmailSafe
import com.example.auth.signInWithEmailPassword
import com.example.data.local.SecurityPrefsStore
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandEmergencySoft
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandSecondary
import kotlinx.coroutines.launch

private enum class AuthTab(val label: String, val tag: String) {
    EMAIL_SIGN_IN("Sign In", "auth_tab_sign_in"),
    EMAIL_REGISTER("Create Account", "auth_tab_register")
}

@Composable
fun SafeHerAuthScreen(
    onAuthSuccess: () -> Unit,
    onEmergency112Click: () -> Unit,
    onLocalOfflineAuth: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember(context) { SecurityPrefsStore(context.applicationContext) }

    var selectedTab by remember { mutableStateOf(AuthTab.EMAIL_SIGN_IN) }

    // Email/Password form state
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    // Optional mobile field for registration
    var countryCode by remember { mutableStateOf("+91") }
    var countryMenuExpanded by remember { mutableStateOf(false) }
    var mobileNumber by remember { mutableStateOf("") }

    // Operation & modal states
    var isLoading by remember { mutableStateOf(false) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }
    var showOfflineModeOption by remember { mutableStateOf(false) }
    var validatedIdentifier by remember { mutableStateOf("") }

    var showTermsDialog by remember { mutableStateOf(false) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var resetEmailInput by remember { mutableStateOf("") }
    var resetFeedback by remember { mutableStateOf<String?>(null) }

    fun submitEmailSignIn() {
        feedbackMessage = null
        showOfflineModeOption = false
        isLoading = true
        signInWithEmailPassword(
            email = email,
            password = password,
            scope = scope,
            onResult = { result ->
                isLoading = false
                when (result) {
                    is EmailAuthResult.SignedIn -> {
                        password = ""
                        onAuthSuccess()
                    }
                    is EmailAuthResult.ProviderUnavailable -> {
                        validatedIdentifier = email.trim()
                        feedbackMessage = result.userMessage
                        showOfflineModeOption = true
                    }
                    is EmailAuthResult.Failed -> {
                        feedbackMessage = result.userMessage
                    }
                    is EmailAuthResult.RegisteredVerificationSent -> {
                        password = ""
                        onAuthSuccess()
                    }
                }
            }
        )
    }

    fun submitEmailRegistration() {
        feedbackMessage = null
        showOfflineModeOption = false
        isLoading = true
        registerWithEmailPassword(
            fullName = fullName,
            email = email,
            password = password,
            confirmPassword = confirmPassword,
            countryCode = countryCode,
            optionalMobile = mobileNumber,
            scope = scope,
            onResult = { result ->
                isLoading = false
                when (result) {
                    is EmailAuthResult.RegisteredVerificationSent -> {
                        password = ""
                        confirmPassword = ""
                        if (result.optionalE164Phone.isNotBlank()) {
                            scope.launch { prefsStore.setCachedPhone(result.optionalE164Phone) }
                        }
                        onAuthSuccess()
                    }
                    is EmailAuthResult.SignedIn -> {
                        password = ""
                        confirmPassword = ""
                        onAuthSuccess()
                    }
                    is EmailAuthResult.ProviderUnavailable -> {
                        validatedIdentifier = email.trim()
                        feedbackMessage = result.userMessage
                        showOfflineModeOption = true
                    }
                    is EmailAuthResult.Failed -> {
                        feedbackMessage = result.userMessage
                    }
                }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SafeHerSoftBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Brand + Direct Emergency 112 pill (accessible without sign-in)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SafeHerBrandMark(compact = true)
                Surface(
                    onClick = onEmergency112Click,
                    shape = RoundedCornerShape(999.dp),
                    color = BrandEmergencySoft,
                    border = BorderStroke(1.dp, BrandEmergency.copy(alpha = 0.25f)),
                    modifier = Modifier.testTag("login_emergency_112_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Emergency Dial 112",
                            tint = BrandEmergency,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "SOS 112",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrandEmergency,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Fintech-grade hero emblem & heading
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(BrandPrimary, BrandSecondary)))
                    .padding(2.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_safeher_logo_shield),
                        contentDescription = "SafeHer Shield",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = when (selectedTab) {
                    AuthTab.EMAIL_SIGN_IN -> "Welcome back"
                    AuthTab.EMAIL_REGISTER -> "Create your account"
                },
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = when (selectedTab) {
                    AuthTab.EMAIL_SIGN_IN -> "Sign in to access live journeys, guardians, and encrypted safety tools."
                    AuthTab.EMAIL_REGISTER -> "Set up your protected SafeHer profile with end-to-end encryption."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 380.dp)
            )

            Spacer(Modifier.height(22.dp))

            // Elevated Form Card
            SafeHerCard(
                modifier = Modifier.widthIn(max = 520.dp),
                cornerRadius = 22.dp,
                elevation = 3.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Segmented Tab Switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuthTab.entries.forEach { tab ->
                            val active = selectedTab == tab
                            val bg by animateColorAsState(
                                targetValue = if (active) MaterialTheme.colorScheme.surface else Color.Transparent,
                                animationSpec = tween(180),
                                label = "auth_tab_bg"
                            )
                            val fg by animateColorAsState(
                                targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = tween(180),
                                label = "auth_tab_fg"
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(bg)
                                    .then(
                                        if (active) Modifier.border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(10.dp)
                                        ) else Modifier
                                    )
                                    .clickable {
                                        selectedTab = tab
                                        feedbackMessage = null
                                        showOfflineModeOption = false
                                    }
                                    .testTag(tab.tag),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    when (selectedTab) {
                        AuthTab.EMAIL_SIGN_IN -> {
                            AuthOutlinedField(
                                value = email,
                                onValueChange = { email = it },
                                label = "Email address",
                                leadingIcon = Icons.Outlined.Email,
                                keyboardType = KeyboardType.Email,
                                testTag = "login_email_input"
                            )

                            Spacer(Modifier.height(12.dp))

                            AuthOutlinedField(
                                value = password,
                                onValueChange = { password = it },
                                label = "Password",
                                leadingIcon = Icons.Outlined.Lock,
                                keyboardType = KeyboardType.Password,
                                isPassword = true,
                                passwordVisible = passwordVisible,
                                onTogglePasswordVisible = { passwordVisible = !passwordVisible },
                                testTag = "login_password_input"
                            )

                            Spacer(Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(
                                    onClick = {
                                        resetEmailInput = email
                                        resetFeedback = null
                                        showForgotPasswordDialog = true
                                    },
                                    modifier = Modifier.testTag("forgot_password_link")
                                ) {
                                    Text(
                                        text = "Forgot password?",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))

                            if (isLoading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(26.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            } else {
                                VioletGradientButton(
                                    text = "Sign In",
                                    trailingArrow = true,
                                    onClick = { submitEmailSignIn() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("email_login_button")
                                )
                            }
                        }

                        AuthTab.EMAIL_REGISTER -> {
                            AuthOutlinedField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = "Full name",
                                leadingIcon = Icons.Outlined.Person,
                                keyboardType = KeyboardType.Text,
                                testTag = "register_name_input"
                            )

                            Spacer(Modifier.height(12.dp))

                            AuthOutlinedField(
                                value = email,
                                onValueChange = { email = it },
                                label = "Email address",
                                leadingIcon = Icons.Outlined.Email,
                                keyboardType = KeyboardType.Email,
                                testTag = "register_email_input"
                            )

                            Spacer(Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box {
                                    Surface(
                                        onClick = { countryMenuExpanded = true },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier.height(56.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = countryCode,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Icon(
                                                imageVector = Icons.Filled.KeyboardArrowDown,
                                                contentDescription = "Select country code",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = countryMenuExpanded,
                                        onDismissRequest = { countryMenuExpanded = false }
                                    ) {
                                        listOf("+91", "+1", "+44", "+61", "+971").forEach { code ->
                                            DropdownMenuItem(
                                                text = { Text(code) },
                                                onClick = {
                                                    countryCode = code
                                                    countryMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                AuthOutlinedField(
                                    value = mobileNumber,
                                    onValueChange = { raw -> mobileNumber = raw.filter { it.isDigit() }.take(12) },
                                    label = "Mobile (optional)",
                                    leadingIcon = Icons.Outlined.Call,
                                    keyboardType = KeyboardType.Phone,
                                    testTag = "register_mobile_input",
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Spacer(Modifier.height(12.dp))

                            AuthOutlinedField(
                                value = password,
                                onValueChange = { password = it },
                                label = "Create password",
                                leadingIcon = Icons.Outlined.Lock,
                                keyboardType = KeyboardType.Password,
                                isPassword = true,
                                passwordVisible = passwordVisible,
                                onTogglePasswordVisible = { passwordVisible = !passwordVisible },
                                testTag = "register_password_input"
                            )

                            Spacer(Modifier.height(4.dp))

                            Text(
                                text = "Minimum 12 characters with uppercase, lowercase, number, and symbol.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(Modifier.height(10.dp))

                            AuthOutlinedField(
                                value = confirmPassword,
                                onValueChange = { confirmPassword = it },
                                label = "Confirm password",
                                leadingIcon = Icons.Outlined.Lock,
                                keyboardType = KeyboardType.Password,
                                isPassword = true,
                                passwordVisible = confirmPasswordVisible,
                                onTogglePasswordVisible = { confirmPasswordVisible = !confirmPasswordVisible },
                                testTag = "register_confirm_password_input"
                            )

                            Spacer(Modifier.height(18.dp))

                            if (isLoading) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(26.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 2.5.dp
                                    )
                                }
                            } else {
                                VioletGradientButton(
                                    text = "Create Account",
                                    trailingArrow = true,
                                    onClick = { submitEmailRegistration() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("email_register_button")
                                )
                            }
                        }
                    }

                    if (!feedbackMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = feedbackMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    SafeHerOutlinedButton(
                        text = if (showOfflineModeOption) {
                            "Continue in Local Offline Safety Mode"
                        } else {
                            "Use Offline Safety Mode (No Internet)"
                        },
                        icon = Icons.Outlined.Lock,
                        onClick = {
                            val fallbackId = validatedIdentifier.ifBlank { email.trim() }
                            onLocalOfflineAuth(fallbackId)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offline_safety_mode_button")
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Clean 3-column security trust strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AuthTrustChip(
                    icon = Icons.Filled.VerifiedUser,
                    title = "AES-256 Vault",
                    modifier = Modifier.weight(1f)
                )
                AuthTrustChip(
                    icon = Icons.Filled.Notifications,
                    title = "Instant SOS",
                    modifier = Modifier.weight(1f)
                )
                AuthTrustChip(
                    icon = Icons.Filled.People,
                    title = "Guardians",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                        append("By continuing, you agree to our ")
                    }
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)) {
                        append("Terms & Privacy Policy")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showTermsDialog = true }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text("Terms & Privacy Policy") },
            text = {
                Text(
                    text = "SafeHer encrypts your Evidence Vault locally with AES-256-GCM and protects your profile, trusted guardians, and emergency alerts with verified email and password authentication. You can delete your data anytime from Profile.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showTermsDialog = false }) {
                    Text("Close")
                }
            }
        )
    }

    if (showForgotPasswordDialog) {
        AlertDialog(
            onDismissRequest = { showForgotPasswordDialog = false },
            title = { Text("Reset Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your registered email address and we will send a password reset link.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = resetEmailInput,
                        onValueChange = { resetEmailInput = it },
                        singleLine = true,
                        label = { Text("Email address") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_password_email_input")
                    )
                    if (!resetFeedback.isNullOrBlank()) {
                        Text(
                            text = resetFeedback.orEmpty(),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        sendPasswordResetEmailSafe(
                            rawEmail = resetEmailInput,
                            scope = scope,
                            onComplete = { message -> resetFeedback = message }
                        )
                    },
                    modifier = Modifier.testTag("send_reset_link_button")
                ) {
                    Text("Send Reset Link", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showForgotPasswordDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun AuthOutlinedField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    leadingIcon: ImageVector,
    keyboardType: KeyboardType,
    testTag: String,
    modifier: Modifier = Modifier,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePasswordVisible: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.bodySmall) },
        leadingIcon = {
            Icon(
                imageVector = leadingIcon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = if (isPassword && onTogglePasswordVisible != null) {
            {
                IconButton(onClick = onTogglePasswordVisible) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (passwordVisible) "Hide password" else "Show password",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else null,
        singleLine = true,
        visualTransformation = if (isPassword && !passwordVisible) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            cursorColor = MaterialTheme.colorScheme.primary
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag(testTag)
    )
}

@Composable
private fun AuthTrustChip(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
    }
}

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
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        SafeHerSoftBackdrop()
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
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = "Verify Email",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = "Verify your email",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Please verify $emailDisplay to unlock your SafeHer profile, guardians, and cloud safety sync.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (!statusMessage.isNullOrBlank()) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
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
                    Text("Sign Out", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

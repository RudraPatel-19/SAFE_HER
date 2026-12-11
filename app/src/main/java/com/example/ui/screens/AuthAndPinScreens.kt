package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.EmailAuthResult
import com.example.auth.GoogleAuthResult
import com.example.auth.PasswordResetResult
import com.example.data.cloud.SafeHerCloudRepository
import com.example.data.local.SecurityPrefsStore
import com.example.data.repository.AuthOperationState
import com.example.data.repository.AuthRepository
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandEmergencySoft
import com.example.ui.theme.BrandPrimary
import com.example.viewmodel.resolveDisplayName
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class AuthTab(val label: String, val tag: String) {
    EMAIL_SIGN_IN("Sign In", "auth_tab_sign_in"),
    EMAIL_REGISTER("Create Account", "auth_tab_register")
}

@Composable
fun SafeHerAuthScreen(
    onAuthSuccess: (EmailAuthResult) -> Unit,
    onEmergency112Click: () -> Unit,
    onLocalOfflineAuth: (String) -> Unit = {},
    onAuthInFlightChange: (Boolean) -> Unit = {},
    authRepository: AuthRepository = remember { AuthRepository() }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsStore = remember(context) { SecurityPrefsStore(context.applicationContext) }
    val cloudRepo = remember(context) {
        runCatching { SafeHerCloudRepository(context.applicationContext) }.getOrNull()
    }
    androidx.compose.runtime.LaunchedEffect(context) {
        com.example.auth.ensureEmailAuthThrottlePersistence(context.applicationContext)
    }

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

    // Operation & modal states backed by AuthRepository
    val authState by authRepository.authState.collectAsStateWithLifecycle()
    var validatedIdentifier by remember { mutableStateOf("") }

    val isLoading = authState is AuthOperationState.Loading
    val errorState = authState as? AuthOperationState.Error
    val showOfflineModeOption = errorState?.providerUnavailable == true
    val showGoogleRecoveryOption = errorState?.isProviderDisabled == true

    var showTermsDialog by remember { mutableStateOf(false) }
    var activeLegalTab by remember { mutableStateOf(LegalDocumentTab.PRIVACY_POLICY) }
    var showForgotPasswordDialog by remember { mutableStateOf(false) }
    var resetEmailInput by remember { mutableStateOf("") }
    var resetInProgress by remember { mutableStateOf(false) }
    var resetResult by remember { mutableStateOf<PasswordResetResult?>(null) }

    fun submitGoogleSignIn() {
        if (isLoading) return
        scope.launch {
            onAuthInFlightChange(true)
            try {
                when (
                    val result = authRepository.signInWithGoogle(
                        context = context,
                        onSyncProfile = { _, displayName, mail, photoUrl ->
                            cloudRepo?.ensureUserProfile(
                                fullName = displayName,
                                email = mail,
                                photoUri = photoUrl,
                                authProvider = "google.com",
                                emailVerified = true
                            ) ?: Result.failure(IllegalStateException("Cloud profile service unavailable."))
                        }
                    )
                ) {
                    is GoogleAuthResult.SignedIn -> {
                        password = ""
                        onAuthInFlightChange(false)
                        onAuthSuccess(
                            EmailAuthResult.SignedIn(
                                email = result.email,
                                emailVerified = true,
                                userId = result.uid
                            )
                        )
                    }
                    GoogleAuthResult.Cancelled -> {
                        onAuthInFlightChange(false)
                    }
                    is GoogleAuthResult.NetworkUnavailable,
                    is GoogleAuthResult.Misconfigured -> {
                        validatedIdentifier = email.trim()
                        onAuthInFlightChange(false)
                    }
                    is GoogleAuthResult.NoGoogleAccount,
                    is GoogleAuthResult.DuplicateAccountRequiresLinking,
                    is GoogleAuthResult.InvalidCredentials,
                    is GoogleAuthResult.Failed -> {
                        onAuthInFlightChange(false)
                    }
                }
            } finally {
                onAuthInFlightChange(false)
            }
        }
    }

    fun submitEmailSignIn() {
        if (isLoading) return
        scope.launch {
            onAuthInFlightChange(true)
            try {
                when (
                    val result = authRepository.login(
                        email = email,
                        password = password,
                        onEnsureProfile = { _, mail, verified ->
                            val fbUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                            val displayName = resolveDisplayName(
                                explicitName = fbUser?.displayName.orEmpty(),
                                email = mail,
                                isCloudSignedIn = true
                            )
                            cloudRepo?.ensureUserProfile(
                                fullName = displayName,
                                email = mail,
                                photoUri = fbUser?.photoUrl?.toString().orEmpty(),
                                authProvider = "password",
                                emailVerified = verified
                            ) ?: Result.success(Unit)
                        }
                    )
                ) {
                    is EmailAuthResult.SignedIn -> {
                        password = ""
                        onAuthInFlightChange(false)
                        onAuthSuccess(result)
                    }
                    is EmailAuthResult.RegisteredVerificationSent -> {
                        password = ""
                        onAuthInFlightChange(false)
                        onAuthSuccess(result)
                    }
                    is EmailAuthResult.ProviderUnavailable -> {
                        validatedIdentifier = email.trim()
                        onAuthInFlightChange(false)
                    }
                    is EmailAuthResult.Failed -> {
                        onAuthInFlightChange(false)
                    }
                }
            } finally {
                onAuthInFlightChange(false)
            }
        }
    }

    fun submitEmailRegistration() {
        if (isLoading) return
        scope.launch {
            onAuthInFlightChange(true)
            try {
                val result = authRepository.register(
                    fullName = fullName,
                    email = email,
                    password = password,
                    confirmPassword = confirmPassword,
                    countryCode = countryCode,
                    optionalMobile = mobileNumber,
                    onPhoneSaved = { e164Phone ->
                        prefsStore.setCachedPhone(e164Phone)
                    },
                    onCreateProfile = { _, name, mail, phone ->
                        cloudRepo?.ensureUserProfile(
                            fullName = name,
                            email = mail,
                            phone = phone,
                            authProvider = "password",
                            emailVerified = false
                        ) ?: Result.failure(IllegalStateException("Cloud profile service unavailable."))
                    }
                )
                when (result) {
                    is EmailAuthResult.RegisteredVerificationSent,
                    is EmailAuthResult.SignedIn -> {
                        password = ""
                        confirmPassword = ""
                        onAuthInFlightChange(false)
                        onAuthSuccess(result)
                    }
                    is EmailAuthResult.ProviderUnavailable -> {
                        validatedIdentifier = email.trim()
                        onAuthInFlightChange(false)
                    }
                    is EmailAuthResult.Failed -> {
                        onAuthInFlightChange(false)
                    }
                }
            } finally {
                onAuthInFlightChange(false)
            }
        }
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

            Spacer(Modifier.height(14.dp))

            // SafeHer Purple-Lavender Hero Banner
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_safeher_login_hero),
                    contentDescription = "SafeHer — Your Safety. Your Journey. Always Protected.",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(14.dp))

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
                    // Modern Jetpack Credential Manager Google Sign-In
                    ContinueWithGoogleButton(
                        isLoading = isLoading && (authState as? AuthOperationState.Loading)?.message?.contains("Google") == true,
                        enabled = !isLoading,
                        onClick = { submitGoogleSignIn() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("continue_with_google_button")
                    )

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outline
                        )
                        Text(
                            text = "or continue with email",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }

                    Spacer(Modifier.height(14.dp))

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
                                    .clickable(enabled = !isLoading) {
                                        selectedTab = tab
                                        authRepository.resetState()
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
                                enabled = !isLoading,
                                testTag = "login_email_input"
                            )

                            Spacer(Modifier.height(12.dp))

                            AuthOutlinedField(
                                value = password,
                                onValueChange = { password = it },
                                label = "Password",
                                leadingIcon = Icons.Outlined.Lock,
                                keyboardType = KeyboardType.Password,
                                enabled = !isLoading,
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
                                    enabled = !isLoading,
                                    onClick = {
                                        resetEmailInput = email
                                        resetResult = null
                                        resetInProgress = false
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

                            val loadingState = authState as? AuthOperationState.Loading
                            if (loadingState != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_loading_indicator"),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = loadingState.message,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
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
                                enabled = !isLoading,
                                testTag = "register_name_input"
                            )

                            Spacer(Modifier.height(12.dp))

                            AuthOutlinedField(
                                value = email,
                                onValueChange = { email = it },
                                label = "Email address",
                                leadingIcon = Icons.Outlined.Email,
                                keyboardType = KeyboardType.Email,
                                enabled = !isLoading,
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
                                        onClick = { if (!isLoading) countryMenuExpanded = true },
                                        enabled = !isLoading,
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
                                    enabled = !isLoading,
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
                                enabled = !isLoading,
                                isPassword = true,
                                passwordVisible = passwordVisible,
                                onTogglePasswordVisible = { passwordVisible = !passwordVisible },
                                testTag = "register_password_input"
                            )

                            Spacer(Modifier.height(4.dp))

                            Text(
                                text = "Minimum 8 characters with letters and numbers.",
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
                                enabled = !isLoading,
                                isPassword = true,
                                passwordVisible = confirmPasswordVisible,
                                onTogglePasswordVisible = { confirmPasswordVisible = !confirmPasswordVisible },
                                testTag = "register_confirm_password_input"
                            )

                            Spacer(Modifier.height(18.dp))

                            val loadingState = authState as? AuthOperationState.Loading
                            if (loadingState != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("auth_loading_indicator"),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        strokeWidth = 2.5.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = loadingState.message,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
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

                    when (val state = authState) {
                        is AuthOperationState.Success -> {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_success_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Success",
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        is AuthOperationState.Error -> {
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_error_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ErrorOutline,
                                        contentDescription = "Error",
                                        tint = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                        AuthOperationState.Idle, is AuthOperationState.Loading -> Unit
                    }

                    if (showGoogleRecoveryOption && !isLoading) {
                        Spacer(Modifier.height(10.dp))
                        VioletGradientButton(
                            text = "Continue with Google",
                            trailingArrow = true,
                            onClick = { submitGoogleSignIn() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("provider_disabled_google_signin_button")
                        )
                    }

                    if (showOfflineModeOption && !isLoading) {
                        Spacer(Modifier.height(10.dp))
                        SafeHerOutlinedButton(
                            text = if (selectedTab == AuthTab.EMAIL_SIGN_IN) {
                                "Retry Online Sign-In"
                            } else {
                                "Retry Creating Account"
                            },
                            icon = Icons.Outlined.Email,
                            onClick = {
                                if (selectedTab == AuthTab.EMAIL_SIGN_IN) {
                                    submitEmailSignIn()
                                } else {
                                    submitEmailRegistration()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("retry_online_auth_button")
                        )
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
                    if (showOfflineModeOption) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Offline Safety Mode works on-device without a Firebase account. Cloud sync and remote contact delivery stay paused until you sign in online.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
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

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
            ) {
                Text(
                    text = "Privacy Policy",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            activeLegalTab = LegalDocumentTab.PRIVACY_POLICY
                            showTermsDialog = true
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("login_privacy_policy_link")
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Terms & Conditions",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            activeLegalTab = LegalDocumentTab.TERMS_AND_CONDITIONS
                            showTermsDialog = true
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("login_terms_link")
                )
            }
        }
    }

    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = {
                Text(
                    if (activeLegalTab == LegalDocumentTab.PRIVACY_POLICY) {
                        "SafeHer Privacy Policy"
                    } else {
                        "SafeHer Terms & Conditions"
                    }
                )
            },
            text = {
                Text(
                    text = if (activeLegalTab == LegalDocumentTab.PRIVACY_POLICY) {
                        "SafeHer stores only essential safety profile metadata in your private Supabase profile row (protected by Firebase Auth + PostgreSQL RLS), encrypts Evidence Vault media locally with AES-256-GCM, never stores passwords or auth tokens in Supabase, and lets you permanently delete your account and cloud records anytime from Profile."
                    } else {
                        "SafeHer is a personal safety companion that supports emergency SOS alerts, live location sharing, and community safety reports. Emergency dispatch depends on cellular/internet connectivity and device GPS; always dial 112 or your local emergency number directly when possible."
                    },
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
            onDismissRequest = { if (!resetInProgress) showForgotPasswordDialog = false },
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
                        enabled = !resetInProgress,
                        singleLine = true,
                        label = { Text("Email address") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_password_email_input")
                    )
                    if (resetInProgress) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Text(
                                text = "Sending reset link...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        when (val currentReset = resetResult) {
                            is PasswordResetResult.Sent -> {
                                Text(
                                    text = currentReset.message,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            is PasswordResetResult.Failed -> {
                                Text(
                                    text = currentReset.message,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            null -> Unit
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !resetInProgress,
                    onClick = {
                        resetInProgress = true
                        resetResult = null
                        scope.launch {
                            val result = authRepository.sendPasswordReset(resetEmailInput)
                            resetInProgress = false
                            resetResult = result
                        }
                    },
                    modifier = Modifier.testTag("send_reset_link_button")
                ) {
                    Text(
                        text = if (resetInProgress) "Sending..." else "Send Reset Link",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !resetInProgress,
                    onClick = { showForgotPasswordDialog = false }
                ) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun ContinueWithGoogleButton(
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 1.dp,
        modifier = modifier.height(52.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.2.dp
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Signing in with Google...",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                GoogleGMark(modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "Continue with Google",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun GoogleGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.21f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

        // Official 4-color Google G arcs
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -15f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 90f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 185f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 245f,
            sweepAngle = 80f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width * 0.96f, size.height * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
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
    enabled: Boolean = true,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePasswordVisible: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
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
                IconButton(onClick = onTogglePasswordVisible, enabled = enabled) {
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
    statusIsError: Boolean = false,
    isRefreshing: Boolean,
    isResending: Boolean = false,
    onResendVerificationEmail: () -> Unit,
    onRefreshVerificationStatus: () -> Unit,
    onSignOut: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) {
        androidx.activity.compose.BackHandler(onBack = onBack)
    }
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
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (statusIsError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (statusIsError) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            },
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                VioletGradientButton(
                    text = if (isRefreshing) "Checking..." else "I've Verified — Continue",
                    enabled = !isRefreshing && !isResending,
                    onClick = onRefreshVerificationStatus,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_email_refresh_button")
                )
                SafeHerOutlinedButton(
                    text = if (isResending) "Sending Email..." else "Resend Verification Email",
                    enabled = !isResending && !isRefreshing,
                    onClick = onResendVerificationEmail,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("verify_email_resend_button")
                )
                TextButton(
                    enabled = !isRefreshing && !isResending,
                    onClick = onSignOut,
                    modifier = Modifier.testTag("verify_email_sign_out_button")
                ) {
                    Text("Sign Out", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (onBack != null) {
                    TextButton(
                        enabled = !isRefreshing && !isResending,
                        onClick = onBack,
                        modifier = Modifier.testTag("verify_email_back_button")
                    ) {
                        Text("Return to SafeHer", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

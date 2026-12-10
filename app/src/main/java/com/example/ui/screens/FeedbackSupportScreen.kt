package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.theme.BrandPrimaryDark
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandWarning
import com.example.ui.theme.SosCrimson
import com.safeher.shared.maintenance.AppVersionPolicy
import com.safeher.shared.maintenance.FeedbackCategory
import com.safeher.shared.maintenance.FeedbackType
import com.safeher.shared.maintenance.FeedbackValidationResult
import com.safeher.shared.maintenance.FeedbackValidator
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedbackSupportScreen(
    isSignedIn: Boolean,
    onSubmitFeedback: suspend (
        type: FeedbackType,
        category: FeedbackCategory,
        rating: Int,
        message: String
    ) -> Result<String>,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var selectedType by remember { mutableStateOf(FeedbackType.FEEDBACK) }
    var selectedCategory by remember { mutableStateOf(FeedbackCategory.UI_UX) }
    var rating by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("feedback_support_screen")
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
                    title = "Feedback & Support",
                    onBack = onBack
                )
            }

            item {
                SafeHerCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    Text(
                        text = "Submit Feedback, Report a Bug, or Suggest a Feature",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Stored securely under your private SafeHer account. Do not include passwords, PINs, or private emergency contact numbers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))

                    // Submission type selector
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FeedbackType.entries.forEach { type ->
                            val selected = selectedType == type
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) BrandPrimaryDark else colors.surfaceVariant,
                                border = BorderStroke(1.dp, if (selected) BrandPrimaryDark else colors.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { selectedType = type }
                                    .testTag("feedback_type_${type.wireValue.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = when (type) {
                                            FeedbackType.FEEDBACK -> Icons.Filled.Feedback
                                            FeedbackType.BUG_REPORT -> Icons.Filled.BugReport
                                            FeedbackType.FEATURE_REQUEST -> Icons.Filled.Lightbulb
                                        },
                                        contentDescription = type.displayLabel,
                                        tint = if (selected) Color.White else BrandPrimaryDark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = when (type) {
                                            FeedbackType.FEEDBACK -> "Feedback"
                                            FeedbackType.BUG_REPORT -> "Bug"
                                            FeedbackType.FEATURE_REQUEST -> "Feature"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) Color.White else colors.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FeedbackCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category.displayLabel) },
                                modifier = Modifier.testTag("feedback_category_${category.wireValue.lowercase()}")
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Rate SafeHer (Optional)",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        (1..5).forEach { star ->
                            IconButton(
                                onClick = { rating = if (rating == star) 0 else star },
                                modifier = Modifier.testTag("feedback_star_$star")
                            ) {
                                Icon(
                                    imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "Rate $star stars",
                                    tint = if (star <= rating) BrandWarning else colors.onSurfaceVariant
                                )
                            }
                        }
                        if (rating > 0) {
                            Text(
                                text = "$rating / 5",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = message,
                        onValueChange = { if (it.length <= 1200) message = it },
                        label = { Text("Describe your feedback or issue") },
                        placeholder = { Text("Include steps to reproduce if reporting a bug (min 10 chars)...") },
                        minLines = 4,
                        maxLines = 7,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feedback_message_input")
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${message.length} / 1200 characters",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )

                    if (statusMessage != null) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (statusIsError) Icons.Filled.Info else Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (statusIsError) SosCrimson else BrandSuccess,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = statusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (statusIsError) SosCrimson else BrandSuccess,
                                modifier = Modifier.testTag("feedback_status_banner")
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            if (!isSignedIn) {
                                statusIsError = true
                                statusMessage = "Sign in to submit feedback securely to Firebase."
                                return@Button
                            }
                            when (
                                val validation = FeedbackValidator.validate(
                                    type = selectedType,
                                    category = selectedCategory,
                                    rating = rating,
                                    rawMessage = message,
                                    platform = "ANDROID",
                                    appVersion = BuildConfig.VERSION_NAME
                                )
                            ) {
                                is FeedbackValidationResult.Invalid -> {
                                    statusIsError = true
                                    statusMessage = validation.reason
                                }

                                is FeedbackValidationResult.Valid -> {
                                    submitting = true
                                    statusMessage = null
                                    scope.launch {
                                        val res = onSubmitFeedback(
                                            validation.type,
                                            validation.category,
                                            validation.rating,
                                            validation.message
                                        )
                                        submitting = false
                                        if (res.isSuccess) {
                                            statusIsError = false
                                            statusMessage = "Thank you! Feedback saved (Ref: ${res.getOrNull()?.take(8) ?: "OK"})."
                                            message = ""
                                            rating = 0
                                        } else {
                                            statusIsError = true
                                            statusMessage = res.exceptionOrNull()?.message
                                                ?: "Could not submit feedback right now. Please check your connection and try again."
                                        }
                                    }
                                }
                            }
                        },
                        enabled = !submitting,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPrimaryDark),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("feedback_submit_button")
                    ) {
                        if (submitting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (submitting) "Submitting..." else "Submit to SafeHer Support",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item {
                SafeHerCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Email,
                            contentDescription = "Contact Support",
                            tint = BrandPrimaryDark,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Support & Version Information",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "• Support Email: support@safeher.app (placeholder — replace with published production support address before store launch)\n" +
                            "• Emergency Notice: SafeHer Support is not an emergency dispatch desk. Always dial 112 / 911 in immediate danger.\n" +
                            "• Installed Version: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})\n" +
                            "• Minimum Supported Version Policy: v${AppVersionPolicy.MIN_SUPPORTED_VERSION}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

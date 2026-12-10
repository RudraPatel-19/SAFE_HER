package com.example.features.sos.pin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.PoppinsFont

/**
 * Clean 4-digit PIN verification dialog used for SOS cancellation or ending a discreet emergency.
 * Intentionally neutral in copy so entering a Duress PIN looks identical to a normal check.
 */
@Composable
fun FourDigitEmergencyPinDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    errorText: String?,
    onSubmitPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var pinDigits by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.background,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                FourDigitPinBoxes(
                    value = pinDigits,
                    onValueChange = { incoming ->
                        pinDigits = incoming.filter { it.isDigit() }.take(4)
                    },
                    isError = !errorText.isNullOrBlank(),
                    testTag = "four_digit_pin_verify_input"
                )

                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandEmergency,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            VioletGradientButton(
                text = confirmLabel,
                onClick = { onSubmitPin(pinDigits) },
                enabled = pinDigits.length == 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("four_digit_pin_confirm_btn")
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cancel", color = colors.onSurfaceVariant)
            }
        }
    )
}

/**
 * 4-digit Normal PIN + Duress PIN configuration dialog.
 * Requires current Normal PIN authentication when changing existing PINs and explicit confirmation
 * for the Duress PIN.
 */
@Composable
fun DualPinSetupDialog(
    hasExistingPins: Boolean,
    errorText: String?,
    onSavePins: (currentNormalPin: String, newNormalPin: String, newDuressPin: String, confirmDuressPin: String) -> Unit,
    onDismiss: () -> Unit,
    onRecoverPins: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    var currentPin by remember { mutableStateOf("") }
    var normalPin by remember { mutableStateOf("") }
    var duressPin by remember { mutableStateOf("") }
    var confirmDuressPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    var showRecoveryConfirm by remember { mutableStateOf(false) }

    val displayError = localError ?: errorText

    if (showRecoveryConfirm && onRecoverPins != null) {
        AlertDialog(
            onDismissRequest = { showRecoveryConfirm = false },
            containerColor = colors.background,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Reset 4-Digit Safety PINs?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This uses your authenticated SafeHer account session to clear forgotten local PIN hashes so you can configure new Normal and Duress PINs. Any active SOS emergency remains unaffected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRecoveryConfirm = false
                        onRecoverPins()
                    },
                    modifier = Modifier.testTag("dual_pin_recovery_confirm_btn")
                ) {
                    Text("Reset PINs", color = BrandEmergency, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecoveryConfirm = false }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.background,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = if (hasExistingPins) "Update 4-Digit Safety PINs" else "Set Up 4-Digit Safety PINs",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onBackground,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceVariant,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Text(
                        text = "Normal PIN cancels SOS normally. Duress PIN shows a calm standby screen while keeping an encrypted background emergency alert active. Both PINs are stored only as Android Keystore-protected hashes on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                if (hasExistingPins) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Current Normal PIN",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onBackground,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (onRecoverPins != null) {
                            TextButton(
                                onClick = { showRecoveryConfirm = true },
                                modifier = Modifier.testTag("dual_pin_forgot_recovery_btn")
                            ) {
                                Text(
                                    text = "Forgot PIN?",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    FourDigitPinBoxes(
                        value = currentPin,
                        onValueChange = { currentPin = it.filter { c -> c.isDigit() }.take(4); localError = null },
                        isError = false,
                        testTag = "dual_pin_current_input"
                    )
                }

                Text(
                    text = "Normal 4-Digit PIN (Cancels SOS)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onBackground,
                    fontWeight = FontWeight.SemiBold
                )
                FourDigitPinBoxes(
                    value = normalPin,
                    onValueChange = { normalPin = it.filter { c -> c.isDigit() }.take(4); localError = null },
                    isError = false,
                    testTag = "dual_pin_normal_input"
                )

                Text(
                    text = "Duress 4-Digit PIN (Discreet Emergency)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onBackground,
                    fontWeight = FontWeight.SemiBold
                )
                FourDigitPinBoxes(
                    value = duressPin,
                    onValueChange = { duressPin = it.filter { c -> c.isDigit() }.take(4); localError = null },
                    isError = false,
                    testTag = "dual_pin_duress_input"
                )

                Text(
                    text = "Confirm Duress 4-Digit PIN",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onBackground,
                    fontWeight = FontWeight.SemiBold
                )
                FourDigitPinBoxes(
                    value = confirmDuressPin,
                    onValueChange = { confirmDuressPin = it.filter { c -> c.isDigit() }.take(4); localError = null },
                    isError = false,
                    testTag = "dual_pin_duress_confirm_input"
                )

                if (!displayError.isNullOrBlank()) {
                    Text(
                        text = displayError,
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandEmergency,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            VioletGradientButton(
                text = "Save 4-Digit PINs",
                onClick = {
                    if (hasExistingPins && currentPin.length != 4) {
                        localError = "Enter your current 4-digit Normal PIN first."
                        return@VioletGradientButton
                    }
                    if (normalPin.length != 4 || duressPin.length != 4 || confirmDuressPin.length != 4) {
                        localError = "All 4-digit PIN fields are required."
                        return@VioletGradientButton
                    }
                    localError = null
                    onSavePins(currentPin, normalPin, duressPin, confirmDuressPin)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dual_pin_save_btn")
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cancel", color = colors.onSurfaceVariant)
            }
        }
    )
}

@Composable
private fun FourDigitPinBoxes(
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    testTag: String
) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        cursorBrush = SolidColor(Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        decorationBox = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) { index ->
                    val filled = index < value.length
                    val active = index == value.length && value.length < 4
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (filled) colors.primaryContainer.copy(alpha = 0.55f)
                                else colors.surfaceVariant
                            )
                            .border(
                                width = if (active || isError) 1.8.dp else 1.dp,
                                color = when {
                                    isError -> BrandEmergency
                                    active -> colors.primary
                                    filled -> colors.primary.copy(alpha = 0.55f)
                                    else -> colors.outline
                                },
                                shape = RoundedCornerShape(14.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (filled) {
                            Text(
                                text = "●",
                                fontFamily = PoppinsFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = colors.onBackground
                            )
                        }
                    }
                }
            }
        }
    )
}

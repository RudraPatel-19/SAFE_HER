package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.HardwareStatus
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerIconSquareButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.SafeHerTextField
import com.example.ui.components.StatusPill
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandSecondary
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandWarning
import com.example.viewmodel.AiAssistantMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AiSafetyAssistantScreen(
    isHindi: Boolean,
    hardware: HardwareStatus,
    messages: List<AiAssistantMessage>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onSendQuestion: (String) -> Unit,
    onClearChat: () -> Unit,
    onSpeakText: (String) -> Unit,
    onDialEmergency: (String) -> Unit,
    languageCode: String = if (isHindi) "hi" else "en"
) {
    BackHandler(onBack = onBack)

    val isGujarati = languageCode == "gu"
    val colors = MaterialTheme.colorScheme
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val quickPrompts = remember(languageCode) {
        when {
            isHindi -> listOf(
                "रात में अकेले चलते समय सुरक्षा उपाय",
                "कैब ड्राइवर ने गलत रास्ता ले लिया",
                "कोई पीछा कर रहा हो तो क्या करें?",
                "ज़ीरो FIR और महिला कानूनी अधिकार"
            )
            isGujarati -> listOf(
                "રાત્રે એકલા ચાલતી વખતે સુરક્ષા ઉપાયો",
                "કેબ ડ્રાઇવરે અજાણ્યો રસ્તો લીધો છે",
                "કોઈ પીછો કરી રહ્યું હોય તો શું કરવું?",
                "ઝીરો FIR અને મહિલા કાનૂની અધિકારો"
            )
            else -> listOf(
                "Walking home alone at night",
                "Cab driver took an unfamiliar route",
                "Someone is following me in public",
                "Zero FIR & women's legal rights"
            )
        }
    }

    val timeFormat = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        SafeHerSoftBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    SafeHerIconSquareButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        modifier = Modifier.testTag("ai_assistant_back_btn")
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when {
                                isHindi -> "AI सुरक्षा सहायक"
                                isGujarati -> "AI સુરક્ષા સહાયક"
                                else -> "AI Safety Assistant"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        StatusPill(
                            text = if (hardware.online) "Gemini AI Online" else "Offline Safety Guide",
                            containerColor = if (hardware.online) BrandSuccess.copy(alpha = 0.14f) else BrandWarning.copy(alpha = 0.15f),
                            contentColor = if (hardware.online) BrandSuccess else BrandWarning,
                            icon = if (hardware.online) Icons.Filled.AutoAwesome else Icons.Filled.WifiOff
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SafeHerIconSquareButton(
                        icon = Icons.Filled.DeleteSweep,
                        contentDescription = "Clear conversation",
                        onClick = onClearChat,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.testTag("ai_assistant_clear_btn")
                    )
                    SafeHerIconSquareButton(
                        icon = Icons.Filled.Call,
                        contentDescription = "Call 112 Emergency",
                        onClick = { onDialEmergency("112") },
                        tint = BrandEmergency,
                        modifier = Modifier.testTag("ai_assistant_call112_btn")
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPrompts.forEachIndexed { idx, prompt ->
                    Surface(
                        onClick = {
                            if (!isLoading) onSendQuestion(prompt)
                        },
                        shape = RoundedCornerShape(50),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier.testTag("ai_quick_prompt_$idx")
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                    ) {
                        if (msg.fromUser) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 300.dp)
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 18.dp,
                                            topEnd = 4.dp,
                                            bottomStart = 18.dp,
                                            bottomEnd = 18.dp
                                        )
                                    )
                                    .background(
                                        Brush.linearGradient(
                                            listOf(BrandPrimary, BrandSecondary)
                                        )
                                    )
                            ) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = timeFormat.format(Date(msg.timestampMillis)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.78f)
                                    )
                                }
                            }
                        } else {
                            SafeHerCard(
                                modifier = Modifier.widthIn(max = 330.dp),
                                cornerRadius = 18.dp
                            ) {
                                Column(Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            LavenderIconBadge(
                                                icon = Icons.Filled.AutoAwesome,
                                                sizeDp = 28,
                                                cornerRadiusDp = 9
                                            )
                                            Text(
                                                text = if (msg.offlineGenerated) "SafeHer Offline Guide" else "SafeHer AI Assistant",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        IconButton(
                                            onClick = { onSpeakText(msg.text) },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = "Read safety advice aloud",
                                                tint = colors.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurface
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = timeFormat.format(Date(msg.timestampMillis)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                if (isLoading) {
                    item(key = "ai_loading") {
                        SafeHerCard(
                            modifier = Modifier.widthIn(max = 260.dp),
                            cornerRadius = 16.dp
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.primary
                                )
                                Text(
                                    text = when {
                                        isHindi -> "सुरक्षा मार्गदर्शन तैयार हो रहा है..."
                                        isGujarati -> "સુરક્ષા માર્ગદર્શન તૈયાર થઈ રહ્યું છે..."
                                        else -> "Preparing safety guidance..."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outline),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SafeHerTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        placeholder = when {
                            isHindi -> "अपना सुरक्षा सवाल लिखें..."
                            isGujarati -> "તમારો સુરક્ષા પ્રશ્ન લખો..."
                            else -> "Ask a safety question..."
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_assistant_input")
                    )
                    val canSend = draft.isNotBlank() && !isLoading
                    Surface(
                        onClick = {
                            val trimmed = draft.trim()
                            if (trimmed.isNotEmpty() && !isLoading) {
                                onSendQuestion(trimmed)
                                draft = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (canSend) colors.primary else colors.surfaceVariant,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("ai_assistant_send_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send question",
                                tint = if (canSend) Color.White else colors.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.HardwareStatus
import com.example.ui.components.LavenderIconBadge
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerIconSquareButton
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.SafeHerTextField
import com.example.ui.components.StatusPill
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.CardBorderLavender
import com.example.ui.theme.CardWhite
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.LavenderSurfaceTint
import com.example.ui.theme.MidnightIndigo
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.RoyalVioletLight
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldSoft
import com.example.ui.theme.SlateLavender
import com.example.ui.theme.SosCrimson
import com.example.ui.theme.SosCrimsonSoft
import com.example.ui.theme.VioletGlow
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AmberWarnSoft
import com.example.viewmodel.AiAssistantMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class OnboardingPageData(
    val badge: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val highlights: List<String>
)

@Composable
fun SafeHerOnboardingScreen(
    selectedLanguage: String,
    onSelectLanguage: (String) -> Unit,
    onFinishOnboarding: () -> Unit,
    onEmergency112Click: () -> Unit,
    isReplay: Boolean = false
) {
    if (isReplay) {
        BackHandler(onBack = onFinishOnboarding)
    }

    var currentPage by remember { mutableIntStateOf(0) }
    val isHindi = selectedLanguage == "hi"
    val isGujarati = selectedLanguage == "gu"

    val pages = remember(selectedLanguage) {
        when {
            isHindi -> listOf(
                OnboardingPageData(
                    badge = "चरण 1 / 3 • AI सुरक्षित मार्ग",
                    title = "हर यात्रा पर स्मार्ट सुरक्षा",
                    subtitle = "AI के साथ सबसे सुरक्षित और प्रकाशित मार्ग चुनें, लाइव चेक-इन चालू रखें और तुरंत सुरक्षित स्थानों को देखें।",
                    icon = Icons.Filled.Route,
                    highlights = listOf(
                        "0–100 सुरक्षा स्कोर और सुरक्षित मार्ग तुलना",
                        "पुलिस स्टेशन, अस्पताल और 24x7 सुरक्षित ज़ोन",
                        "मार्ग भटकने या देर होने पर तुरंत अलर्ट"
                    )
                ),
                OnboardingPageData(
                    badge = "चरण 2 / 3 • विश्वसनीय गार्जियन",
                    title = "अपना सुरक्षा नेटवर्क बनाएं",
                    subtitle = "परिवार और दोस्तों को Trusted Guardians के रूप में जोड़ें ताकि एक टैप में लाइव लोकेशन और SOS पहुंच सके।",
                    icon = Icons.Filled.Diversity3,
                    highlights = listOf(
                        "प्राथमिकता के साथ 5 तक विश्वसनीय संपर्क",
                        "वन-टैप SOS कॉल (112), SMS और लाइव GPS लिंक",
                        "AES-GCM एन्क्रिप्टेड ऑडियो व फोटो Evidence Vault"
                    )
                ),
                OnboardingPageData(
                    badge = "चरण 3 / 3 • शून्य-सिग्नल सुरक्षा",
                    title = "बिना इंटरनेट के भी SOS सुरक्षा",
                    subtitle = "नेटवर्क न होने पर भी Bluetooth LE, Wi-Fi Direct मेश और ऑफ़लाइन स्टोर-एंड-फॉरवर्ड पैकेट आपकी मदद करते हैं।",
                    icon = Icons.Filled.BluetoothConnected,
                    highlights = listOf(
                        "शेक, साइलेंट या वॉइस कमांड से तुरंत SOS",
                        "ऑफ़लाइन मेश रिले और ऑटो क्लाउड सिंक",
                        "24x7 AI सुरक्षा सहायक और ज़ीरो FIR गाइड"
                    )
                )
            )

            isGujarati -> listOf(
                OnboardingPageData(
                    badge = "પગલું 1 / 3 • AI સુરક્ષિત માર્ગ",
                    title = "દરેક મુસાફરીમાં સ્માર્ટ સુરક્ષા",
                    subtitle = "AI ની મદદથી સૌથી સુરક્ષિત અને પ્રકાશિત માર્ગ પસંદ કરો અને લાઇવ જર્ની ચેક-ઇન ચાલુ રાખો.",
                    icon = Icons.Filled.Route,
                    highlights = listOf(
                        "0–100 સેફ્ટી સ્કોર સાથે સુરક્ષિત માર્ગ પસંદગી",
                        "નજીકના પોલીસ સ્ટેશન, હોસ્પિટલ અને સેફ ઝોન",
                        "રૂટ બદલાય અથવા વિલંબ થાય ત્યારે તરત એલર્ટ"
                    )
                ),
                OnboardingPageData(
                    badge = "પગલું 2 / 3 • વિશ્વસનીય ગાર્ડિયન",
                    title = "તમારું સુરક્ષા નેટવર્ક બનાવો",
                    subtitle = "પરિવાર અને મિત્રોને Trusted Guardians તરીકે ઉમેરો જેથી તાત્કાલિક SOS અને લાઇવ લોકેશન પહોંચે.",
                    icon = Icons.Filled.Diversity3,
                    highlights = listOf(
                        "5 સુધી વિશ્વસનીય ઇમરજન્સી સંપર્કો",
                        "વન-ટેપ 112 કૉલ, SMS અને લાઇવ GPS શેર",
                        "AES-GCM એન્ક્રિપ્ટેડ Evidence Vault સુરક્ષા"
                    )
                ),
                OnboardingPageData(
                    badge = "પગલું 3 / 3 • ઓફલાઇન SOS મેશ",
                    title = "નેટવર્ક વગર પણ સુરક્ષા",
                    subtitle = "ઇન્ટરનેટ ન હોય ત્યારે પણ Bluetooth LE, Wi-Fi Direct અને લોકલ ક્યુ દ્વારા SOS સંદેશ સુરક્ષિત રહે છે.",
                    icon = Icons.Filled.BluetoothConnected,
                    highlights = listOf(
                        "શેક, સાયલન્ટ અને વોઇસ SOS ટ્રિગર",
                        "ઓફલાઇન પીઅર રિલે અને ઓટો ક્લાઉડ સિંક",
                        "24x7 AI સુરક્ષા સહાયક અને હેલ્પલાઇન ગાઇડ"
                    )
                )
            )

            else -> listOf(
                OnboardingPageData(
                    badge = "Step 1 of 3 • AI Safe Navigation",
                    title = "Travel Safer on Every Route",
                    subtitle = "Compare routes by real-time safety score, street lighting, nearby police desks, and active guardian check-ins.",
                    icon = Icons.Filled.Route,
                    highlights = listOf(
                        "AI-scored Safest, Fastest & Balanced route choices",
                        "Cached offline map with Police, Hospitals & Safe Zones",
                        "Automatic route deviation & long-stop alerts"
                    )
                ),
                OnboardingPageData(
                    badge = "Step 2 of 3 • Trusted Guardians",
                    title = "Your Protection Network, One Tap Away",
                    subtitle = "Keep family and verified community helpers connected with instant SOS alerts, live GPS links, and encrypted evidence.",
                    icon = Icons.Filled.Diversity3,
                    highlights = listOf(
                        "Up to 5 prioritized Trusted Guardians with live sharing",
                        "Instant 112 emergency dial & pre-filled guardian SMS",
                        "PIN-locked AES-256-GCM encrypted Evidence Vault"
                    )
                ),
                OnboardingPageData(
                    badge = "Step 3 of 3 • Zero-Signal Mesh SOS",
                    title = "Protected Even Without Internet",
                    subtitle = "When cellular signal drops, SafeHer broadcasts via Bluetooth LE & Wi-Fi Direct mesh and queues SOS packets for auto-sync.",
                    icon = Icons.Filled.BluetoothConnected,
                    highlights = listOf(
                        "One-tap, Shake, Silent & Voice distress SOS triggers",
                        "Store-and-forward Room queue with automatic cloud sync",
                        "24x7 Gemini AI Safety Assistant & Indian legal guides"
                    )
                )
            )
        }
    }

    val page = pages[currentPage]

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LavenderCanvas)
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
                    .widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header row with SafeHer brand mark + Skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SafeHerBrandMark(compact = true)
                    TextButton(
                        onClick = onFinishOnboarding,
                        modifier = Modifier.testTag("onboarding_skip_btn")
                    ) {
                        Text(
                            text = if (isReplay) "Done" else if (isHindi) "छोड़ें" else if (isGujarati) "છોડો" else "Skip",
                            color = RoyalViolet,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Multilingual selector chips right in onboarding (English / Hindi / Gujarati)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    listOf("en" to "English", "hi" to "हिन्दी", "gu" to "ગુજરાતી").forEach { (code, label) ->
                        FilterChip(
                            selected = selectedLanguage == code,
                            onClick = { onSelectLanguage(code) },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = if (selectedLanguage == code) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = LavenderSurfaceTint,
                                selectedLabelColor = RoyalViolet
                            ),
                            modifier = Modifier.testTag("onboarding_lang_$code")
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Hero illustration medallion
                Box(
                    modifier = Modifier
                        .size(128.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(LavenderSurfaceTint, Color.White)
                            )
                        )
                        .border(1.5.dp, VioletGlow, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(86.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(RoyalVioletLight, RoyalViolet)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = page.icon,
                            contentDescription = page.title,
                            tint = Color.White,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                StatusPill(
                    text = page.badge,
                    containerColor = LavenderSurfaceTint,
                    contentColor = RoyalViolet,
                    icon = Icons.Filled.Shield
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = page.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MidnightIndigo,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(8.dp))

                Text(
                    text = page.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateLavender,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )

                Spacer(Modifier.height(18.dp))

                // Feature highlights card
                SafeHerCard {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        page.highlights.forEach { bullet ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = SafeEmerald,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = bullet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MidnightIndigo,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Step progress indicators
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pages.indices.forEach { idx ->
                        val active = idx == currentPage
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(if (active) 28.dp else 8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) RoyalViolet else VioletGlow)
                                .clickable { currentPage = idx }
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Navigation CTA row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (currentPage > 0) {
                        SafeHerOutlinedButton(
                            text = if (isHindi) "पीछे" else if (isGujarati) "પાછળ" else "Back",
                            onClick = { currentPage-- },
                            modifier = Modifier
                                .weight(0.42f)
                                .testTag("onboarding_back_btn")
                        )
                    }
                    val isLast = currentPage == pages.lastIndex
                    VioletGradientButton(
                        text = when {
                            isLast && isReplay -> "Return to App"
                            isLast && isHindi -> "शुरू करें"
                            isLast && isGujarati -> "શરૂ કરો"
                            isLast -> "Get Started"
                            isHindi -> "आगे बढ़ें"
                            isGujarati -> "આગળ વધો"
                            else -> "Next"
                        },
                        onClick = {
                            if (isLast) onFinishOnboarding() else currentPage++
                        },
                        trailingArrow = true,
                        modifier = Modifier
                            .weight(if (currentPage > 0) 0.58f else 1f)
                            .testTag("onboarding_next_btn")
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Always-available emergency 112 dial shortcut even before sign-in
                Surface(
                    onClick = onEmergency112Click,
                    shape = RoundedCornerShape(14.dp),
                    color = SosCrimsonSoft,
                    border = BorderStroke(1.dp, SosCrimson.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_emergency_112_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Emergency 112",
                            tint = SosCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Immediate Emergency? Dial 112 directly",
                            style = MaterialTheme.typography.labelLarge,
                            color = SosCrimson,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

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
    onDialEmergency: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size, isLoading) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val quickPrompts = remember(isHindi) {
        if (isHindi) {
            listOf(
                "रात में अकेले चलते समय सुरक्षा उपाय",
                "कैब ड्राइवर ने गलत रास्ता ले लिया",
                "कोई पीछा कर रहा हो तो क्या करें?",
                "ज़ीरो FIR और महिला कानूनी अधिकार"
            )
        } else {
            listOf(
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
            .background(LavenderCanvas)
    ) {
        SafeHerSoftBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // Top Header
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
                    Column {
                        Text(
                            text = if (isHindi) "AI सुरक्षा सहायक" else "AI Safety Assistant",
                            style = MaterialTheme.typography.titleLarge,
                            color = MidnightIndigo,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                text = if (hardware.online) "Gemini AI Online" else "Offline Safety Guide",
                                containerColor = if (hardware.online) SafeEmeraldSoft else AmberWarnSoft,
                                contentColor = if (hardware.online) SafeEmerald else AmberWarn,
                                icon = if (hardware.online) Icons.Filled.AutoAwesome else Icons.Filled.WifiOff
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SafeHerIconSquareButton(
                        icon = Icons.Filled.DeleteSweep,
                        contentDescription = "Clear conversation",
                        onClick = onClearChat,
                        tint = SlateLavender,
                        modifier = Modifier.testTag("ai_assistant_clear_btn")
                    )
                    SafeHerIconSquareButton(
                        icon = Icons.Filled.Call,
                        contentDescription = "Call 112 Emergency",
                        onClick = { onDialEmergency("112") },
                        tint = SosCrimson,
                        modifier = Modifier.testTag("ai_assistant_call112_btn")
                    )
                }
            }

            // Quick Prompt Chips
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
                        color = CardWhite,
                        border = BorderStroke(1.dp, CardBorderLavender),
                        modifier = Modifier.testTag("ai_quick_prompt_$idx")
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = RoyalViolet,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            // Chat Messages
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
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 4.dp,
                                    bottomStart = 18.dp,
                                    bottomEnd = 18.dp
                                ),
                                color = RoyalViolet,
                                modifier = Modifier.widthIn(max = 300.dp)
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
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            LavenderIconBadge(
                                                icon = Icons.Filled.AutoAwesome,
                                                sizeDp = 28,
                                                cornerRadiusDp = 9
                                            )
                                            Text(
                                                text = if (msg.offlineGenerated) "SafeHer Offline Guide" else "SafeHer AI Assistant",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = RoyalViolet,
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
                                                tint = RoyalViolet,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = msg.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MidnightIndigo
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = timeFormat.format(Date(msg.timestampMillis)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateLavender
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
                                    color = RoyalViolet
                                )
                                Text(
                                    text = if (isHindi) "सुरक्षा मार्गदर्शन तैयार हो रहा है..." else "Preparing safety guidance...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateLavender
                                )
                            }
                        }
                    }
                }
            }

            // Bottom composer bar
            Surface(
                color = CardWhite,
                border = BorderStroke(1.dp, CardBorderLavender),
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
                        placeholder = if (isHindi) "अपना सुरक्षा सवाल लिखें..." else "Ask a safety question...",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_assistant_input")
                    )
                    Surface(
                        onClick = {
                            val trimmed = draft.trim()
                            if (trimmed.isNotEmpty() && !isLoading) {
                                onSendQuestion(trimmed)
                                draft = ""
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (draft.isNotBlank() && !isLoading) RoyalViolet else VioletGlow,
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("ai_assistant_send_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send question",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

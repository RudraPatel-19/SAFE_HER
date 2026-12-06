package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.SafeHerBrandMark
import com.example.ui.components.SafeHerCard
import com.example.ui.components.SafeHerOutlinedButton
import com.example.ui.components.SafeHerSoftBackdrop
import com.example.ui.components.StatusPill
import com.example.ui.components.VioletGradientButton
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandSecondary
import com.example.ui.theme.BrandSuccess

private data class OnboardingPageData(
    val badge: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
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

    val colors = MaterialTheme.colorScheme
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
                    accent = BrandPrimary,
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
                    accent = BrandSecondary,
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
                    accent = BrandSuccess,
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
                    accent = BrandPrimary,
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
                    accent = BrandSecondary,
                    highlights = listOf(
                        "5 સુધી વિશ્વસનીય ઇમરજન્સી સંપર્કો",
                        "વન-टैप 112 કૉલ, SMS અને લાઇવ GPS શેર",
                        "AES-GCM એન્ક્રિપ્ટેડ Evidence Vault સુરક્ષા"
                    )
                ),
                OnboardingPageData(
                    badge = "પગલું 3 / 3 • ઓફલાઇન SOS મેશ",
                    title = "નેટવર્ક વગર પણ સુરક્ષા",
                    subtitle = "ઇન્ટરનેટ ન હોય ત્યારે પણ Bluetooth LE, Wi-Fi Direct અને લોકલ ક્યુ દ્વારા SOS સંદેશ સુરક્ષિત રહે છે.",
                    icon = Icons.Filled.BluetoothConnected,
                    accent = BrandSuccess,
                    highlights = listOf(
                        "શેક, સાયલન્ટ અને વોઇસ SOS ટ્રિગર",
                        "ઓફલાઇન પીઅર રિલે અને ઓટો ક્લાઉડ સિંક",
                        "24x7 AI સુરક્ષા સહાયક અને હેલ્પલાઇન ગાઇડ"
                    )
                )
            )

            else -> listOf(
                OnboardingPageData(
                    badge = "Step 1 of 3 • Safe Navigation",
                    title = "Travel Safer on Every Route",
                    subtitle = "Compare routes by real-time safety score, street lighting, nearby police desks, and active guardian check-ins.",
                    icon = Icons.Filled.Route,
                    accent = BrandPrimary,
                    highlights = listOf(
                        "AI-scored Safest, Fastest & Balanced route choices",
                        "Cached offline map with Police, Hospitals & Safe Zones",
                        "Automatic route deviation & long-stop alerts"
                    )
                ),
                OnboardingPageData(
                    badge = "Step 2 of 3 • Trusted Guardians",
                    title = "Your Protection Network, One Tap Away",
                    subtitle = "Keep family and verified helpers connected with instant SOS alerts, live GPS links, and encrypted evidence.",
                    icon = Icons.Filled.Diversity3,
                    accent = BrandSecondary,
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
                    accent = BrandSuccess,
                    highlights = listOf(
                        "One-tap, Shake, Silent & Voice distress SOS triggers",
                        "Store-and-forward local queue with automatic cloud sync",
                        "24x7 AI Safety Assistant & verified legal guides"
                    )
                )
            )
        }
    }

    val page = pages[currentPage]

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
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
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
                            color = colors.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    listOf("en" to "English", "hi" to "हिन्दी", "gu" to "ગુજરાતી").forEach { (code, label) ->
                        val selected = selectedLanguage == code
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectLanguage(code) },
                            label = {
                                Text(
                                    text = label,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.surface,
                                labelColor = colors.onSurfaceVariant,
                                selectedContainerColor = colors.primaryContainer,
                                selectedLabelColor = colors.primary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = colors.outline,
                                selectedBorderColor = colors.primary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.testTag("onboarding_lang_$code")
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                AnimatedContent(
                    targetState = page,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "onboarding_page_transition"
                ) { activePage ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(124.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            activePage.accent.copy(alpha = 0.22f),
                                            colors.surface.copy(alpha = 0.55f)
                                        )
                                    )
                                )
                                .border(1.5.dp, activePage.accent.copy(alpha = 0.30f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(84.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(BrandPrimary, BrandSecondary)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = activePage.icon,
                                    contentDescription = activePage.title,
                                    tint = Color.White,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        StatusPill(
                            text = activePage.badge,
                            containerColor = colors.primaryContainer,
                            contentColor = colors.primary,
                            icon = Icons.Filled.Shield
                        )

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = activePage.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onBackground,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = activePage.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )

                        Spacer(Modifier.height(18.dp))

                        SafeHerCard(cornerRadius = 22.dp) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                activePage.highlights.forEach { bullet ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(BrandSuccess.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = BrandSuccess,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = bullet,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.onSurface,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    pages.indices.forEach { idx ->
                        val active = idx == currentPage
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 28.dp else 8.dp,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
                            label = "onboarding_dot"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(dotWidth)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) colors.primary else colors.outline)
                                .clickable { currentPage = idx }
                        )
                    }
                }

                Spacer(Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (currentPage > 0) {
                        SafeHerOutlinedButton(
                            text = if (isHindi) "पीछे" else if (isGujarati) "પાછળ" else "Back",
                            onClick = { currentPage-- },
                            modifier = Modifier
                                .weight(0.40f)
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
                            .weight(if (currentPage > 0) 0.60f else 1f)
                            .testTag("onboarding_next_btn")
                    )
                }

                Spacer(Modifier.height(14.dp))

                Surface(
                    onClick = onEmergency112Click,
                    shape = RoundedCornerShape(16.dp),
                    color = BrandEmergency.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, BrandEmergency.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("onboarding_emergency_112_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Emergency 112",
                            tint = BrandEmergency,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Immediate Emergency? Dial 112 directly",
                            style = MaterialTheme.typography.labelLarge,
                            color = BrandEmergency,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

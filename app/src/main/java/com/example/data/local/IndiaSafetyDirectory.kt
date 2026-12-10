package com.example.data.local

import com.example.core.FragmentCacheKey
import com.example.core.RenderedFragmentCache

data class RenderedHelplineItem(
    val number: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val isPrimaryEmergency: Boolean
)

data class RenderedGuideItem(
    val id: String,
    val category: String,
    val title: String,
    val summary: String,
    val bulletPoints: List<String>
)

data class RenderedSafetyGuidesFragment(
    val locale: String,
    val screenTitle: String,
    val directoryHeading: String,
    val helplines: List<RenderedHelplineItem>,
    val guides: List<RenderedGuideItem>
)

data class EmergencyHelpline(
    val number: String,
    val titleEn: String,
    val titleHi: String,
    val subtitleEn: String,
    val subtitleHi: String,
    val category: String
)

data class SafetyGuideArticle(
    val id: String,
    val category: String,
    val titleEn: String,
    val titleHi: String,
    val summaryEn: String,
    val summaryHi: String,
    val bulletPointsEn: List<String>,
    val bulletPointsHi: List<String>
)

object IndiaSafetyDirectory {

    val helplines: List<EmergencyHelpline> = listOf(
        EmergencyHelpline(
            number = "112",
            titleEn = "National Emergency (ERSS)",
            titleHi = "राष्ट्रीय आपातकालीन सेवा",
            subtitleEn = "Police, Fire & Ambulance — Works offline via emergency network",
            subtitleHi = "पुलिस, अग्निशमन और एम्बुलेंस — 24x7 आपातकालीन सहायता",
            category = "PRIMARY"
        ),
        EmergencyHelpline(
            number = "181",
            titleEn = "Women Helpline (All India)",
            titleHi = "महिला हेल्पलाइन (अखिल भारतीय)",
            subtitleEn = "24x7 crisis response, shelter & counseling support",
            subtitleHi = "24x7 संकट सहायता, आश्रय और परामर्श",
            category = "WOMEN"
        ),
        EmergencyHelpline(
            number = "1091",
            titleEn = "Women in Distress (Police)",
            titleHi = "महिला सुरक्षा पुलिस हेल्पलाइन",
            subtitleEn = "Direct women's police control room response",
            subtitleHi = "महिला पुलिस नियंत्रण कक्ष त्वरित सहायता",
            category = "WOMEN"
        ),
        EmergencyHelpline(
            number = "100",
            titleEn = "Police Control Room",
            titleHi = "पुलिस नियंत्रण कक्ष",
            subtitleEn = "Immediate local police dispatch",
            subtitleHi = "तत्काल स्थानीय पुलिस सहायता",
            category = "POLICE"
        ),
        EmergencyHelpline(
            number = "108",
            titleEn = "Emergency Ambulance",
            titleHi = "आपातकालीन एम्बुलेंस",
            subtitleEn = "Free 24x7 medical & trauma response",
            subtitleHi = "निःशुल्क 24x7 चिकित्सा और एम्बुलेंस सेवा",
            category = "MEDICAL"
        ),
        EmergencyHelpline(
            number = "101",
            titleEn = "Fire & Rescue Service",
            titleHi = "अग्निशमन एवं बचाव सेवा",
            subtitleEn = "Immediate fire & emergency rescue dispatch",
            subtitleHi = "तत्काल अग्निशमन और बचाव सहायता",
            category = "FIRE"
        ),
        EmergencyHelpline(
            number = "1930",
            titleEn = "Cyber Crime Helpline",
            titleHi = "साइबर क्राइम हेल्पलाइन",
            subtitleEn = "Report online harassment, stalking, or financial fraud",
            subtitleHi = "ऑनलाइन उत्पीड़न या धोखाधड़ी की रिपोर्ट करें",
            category = "DIGITAL"
        )
    )

    private val helplineTitlesGu: Map<String, Pair<String, String>> = mapOf(
        "112" to ("રાષ્ટ્રીય કટોકટી સેવા (ERSS)" to "પોલીસ, ફાયર અને એમ્બ્યુલન્સ — 24x7 કટોકટી સહાય"),
        "181" to ("મહિલા હેલ્પલાઇન (અખિલ ભારતીય)" to "24x7 સંકટ સહાય, આશ્રય અને પરામર્શ"),
        "1091" to ("મહિલા સુરક્ષા પોલીસ હેલ્પલાઇન" to "મહિલા પોલીસ કંટ્રોલ રૂમ તાત્કાલિક મદદ"),
        "100" to ("પોલીસ કંટ્રોલ રૂમ" to "તાત્કાલિક સ્થાનિક પોલીસ સહાય"),
        "108" to ("કટોકટી એમ્બ્યુલન્સ" to "મફત 24x7 તબીબી અને એમ્બ્યુલન્સ સેવા"),
        "101" to ("ફાયર અને બચાવ સેવા" to "તાત્કાલિક અગ્નિશમન અને બચાવ સહાય"),
        "1930" to ("સાયબર ક્રાઇમ હેલ્પલાઇન" to "ઓનલાઇન પજવણી અથવા છેતરપિંડીની ફરિયાદ કરો")
    )

    fun getRenderedSafetyGuidesFragment(
        locale: String,
        cache: RenderedFragmentCache = RenderedFragmentCache.shared
    ): RenderedSafetyGuidesFragment {
        val normalizedLocale = when (locale.trim().lowercase()) {
            "hi" -> "hi"
            "gu" -> "gu"
            else -> "en"
        }
        val key = FragmentCacheKey(
            fragmentId = RenderedFragmentCache.FRAGMENT_SAFETY_GUIDES,
            locale = normalizedLocale
        )
        return cache.getOrRender(key = key, ttlMs = 30 * 60_000L) {
            val isHindi = normalizedLocale == "hi"
            val isGujarati = normalizedLocale == "gu"
            RenderedSafetyGuidesFragment(
                locale = normalizedLocale,
                screenTitle = when {
                    isHindi -> "सुरक्षा गाइड व हेल्पलाइन"
                    isGujarati -> "સુરક્ષા માર્ગદર્શિકા અને હેલ્પલાઇન"
                    else -> "Safety Guides & Helplines"
                },
                directoryHeading = when {
                    isHindi -> "भारत आपातकालीन हेल्पलाइन (ऑफ़लाइन)"
                    isGujarati -> "ભારત કટોકટી હેલ્પલાઇન (ઓફલાઇન)"
                    else -> "India Emergency Directory (Offline)"
                },
                helplines = helplines.map { h ->
                    val guPair = helplineTitlesGu[h.number]
                    RenderedHelplineItem(
                        number = h.number,
                        title = when {
                            isHindi -> h.titleHi
                            isGujarati -> guPair?.first ?: h.titleEn
                            else -> h.titleEn
                        },
                        subtitle = when {
                            isHindi -> h.subtitleHi
                            isGujarati -> guPair?.second ?: h.subtitleEn
                            else -> h.subtitleEn
                        },
                        category = h.category,
                        isPrimaryEmergency = h.number == "112"
                    )
                },
                guides = safetyGuides.map { g ->
                    RenderedGuideItem(
                        id = g.id,
                        category = g.category,
                        title = if (isHindi) g.titleHi else g.titleEn,
                        summary = if (isHindi) g.summaryHi else g.summaryEn,
                        bulletPoints = if (isHindi) g.bulletPointsHi else g.bulletPointsEn
                    )
                }
            )
        }
    }

    val safetyGuides: List<SafetyGuideArticle> = listOf(
        SafetyGuideArticle(
            id = "offline_sos_prep",
            category = "Emergency Preparedness",
            titleEn = "How Offline SOS Mesh Protects You",
            titleHi = "ऑफ़लाइन SOS मेश आपकी सुरक्षा कैसे करता है",
            summaryEn = "Keep Bluetooth and Wi-Fi enabled so SafeHer can relay encrypted alerts through nearby devices even with zero SIM signal.",
            summaryHi = "ब्लूटूथ और वाई-फ़ाई चालू रखें ताकि बिना नेटवर्क के भी पास के उपकरणों से संदेश भेजा जा सके।",
            bulletPointsEn = listOf(
                "Add at least 3 trusted guardians with priority order (1 = immediate).",
                "Enable Shake-to-SOS and consent-based Audio Vault recording before late travel.",
                "Even with zero cellular network, dialing 112 uses any available emergency tower.",
                "Disable aggressive battery optimization for SafeHer in Android Settings."
            ),
            bulletPointsHi = listOf(
                "प्राथमिकता क्रम में कम से कम 3 विश्वसनीय अभिभावक जोड़ें।",
                "रात की यात्रा से पहले शेक-टू-SOS और ऑडियो रिकॉर्डिंग सक्षम करें।",
                "सिग्नल न होने पर भी 112 किसी भी उपलब्ध नेटवर्क से कॉल जोड़ सकता है।",
                "एंड्रॉइड सेटिंग्स में SafeHer के लिए बैटरी ऑप्टिमाइज़ेशन बंद रखें।"
            )
        ),
        SafetyGuideArticle(
            id = "legal_rights_india",
            category = "Legal Rights (India)",
            titleEn = "Know Your Essential Legal Rights",
            titleHi = "अपने महत्वपूर्ण कानूनी अधिकार जानें",
            summaryEn = "Key protections every woman in India can invoke immediately at any police station.",
            summaryHi = "भारत में प्रत्येक महिला के लिए आवश्यक कानूनी सुरक्षा अधिकार।",
            bulletPointsEn = listOf(
                "Zero FIR: Any police station must register your complaint regardless of jurisdiction.",
                "No Arrest After Sunset: Women cannot be arrested between sunset and sunrise without a Magistrate's written order.",
                "Right to Free Legal Aid: Free counsel is guaranteed via Legal Services Authorities.",
                "Right to Privacy in Statement: Record statements privately before a woman police officer or magistrate."
            ),
            bulletPointsHi = listOf(
                "ज़ीरो FIR: किसी भी थाने में क्षेत्राधिकार की परवाह किए बिना शिकायत दर्ज कराई जा सकती है।",
                "सूर्यास्त के बाद गिरफ्तारी नहीं: मजिस्ट्रेट के आदेश के बिना रात में गिरफ्तारी वर्जित है।",
                "निःशुल्क कानूनी सहायता का अधिकार हर महिला को प्राप्त है।",
                "महिला पुलिस अधिकारी या मजिस्ट्रेट के समक्ष गोपनीय बयान दर्ज कराने का अधिकार।"
            )
        ),
        SafetyGuideArticle(
            id = "self_protection_commute",
            category = "Self-Protection",
            titleEn = "Solo Commute & De-Escalation Checklist",
            titleHi = "अकेले सफर और आत्मरक्षा चेकलिस्ट",
            summaryEn = "Practical situational awareness habits for cabs, autos, trains, and late evening walks.",
            summaryHi = "कैब, ऑटो, ट्रेन और शाम के समय पैदल यात्रा के लिए व्यावहारिक सुरक्षा आदतें।",
            bulletPointsEn = listOf(
                "Start Safe Journey in SafeHer before boarding and share ETA with Priority-1 guardian.",
                "Verify vehicle plate and child-lock before getting into a cab or auto.",
                "If followed, step into a lit pharmacy, metro security desk, or police outpost.",
                "Use Silent SOS + Evidence Vault audio capture to preserve timestamped proof safely."
            ),
            bulletPointsHi = listOf(
                "सफर शुरू करने से पहले SafeHer में सेफ़ जर्नी चालू करें।",
                "कैब में बैठने से पहले नंबर प्लेट और चाइल्ड-लॉक जांचें।",
                "संदेह होने पर किसी प्रकाशित दुकान या पुलिस चौकी में रुकें।",
                "साइलेंट SOS और एविडेंस वॉल्ट से सुरक्षित रूप से साक्ष्य रिकॉर्ड करें।"
            )
        ),
        SafetyGuideArticle(
            id = "digital_safety",
            category = "Digital Safety",
            titleEn = "Protecting Location & Digital Privacy",
            titleHi = "लोकेशन और डिजिटल गोपनीयता सुरक्षा",
            summaryEn = "Prevent unauthorized tracking, cyber harassment, and account takeover.",
            summaryHi = "अनधिकृत ट्रैकिंग और साइबर उत्पीड़न से बचाव के उपाय।",
            bulletPointsEn = listOf(
                "Enable SafeHer's 6-digit App PIN so nobody can silently cancel your SOS or inspect Evidence Vault.",
                "Review app permissions monthly and revoke location access for untrusted apps.",
                "Save screenshots and URLs immediately and report cyber harassment to 1930 or cybercrime.gov.in.",
                "Avoid posting live check-ins publicly until after you leave a venue."
            ),
            bulletPointsHi = listOf(
                "SafeHer का 6-अंकीय पिन लॉक सक्रिय रखें ताकि कोई आपका SOS रद्द न कर सके।",
                "संदिग्ध ऐप्स की लोकेशन अनुमति समय-समय पर जांचें।",
                "ऑनलाइन उत्पीड़न की सूचना तुरंत 1930 या cybercrime.gov.in पर दें।",
                "किसी स्थान से निकलने के बाद ही सोशल मीडिया पर लोकेशन साझा करें।"
            )
        )
    )
}

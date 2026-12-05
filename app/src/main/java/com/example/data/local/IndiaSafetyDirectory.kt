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

data class NearbySafePlace(
    val id: String,
    val name: String,
    val type: String, // POLICE, HOSPITAL, PHARMACY, FIRE_STATION, METRO, BUS_STATION, WOMEN_HELP, SHELTER
    val phone: String,
    val distanceLabel: String,
    val etaMin: Int = 5,
    val address: String,
    val mapX: Float,
    val mapY: Float,
    val open24x7: Boolean = true
)

data class VectorRouteOption(
    val id: String,
    val routeType: String, // SAFEST_LIT, BALANCED, FASTEST, SHORTEST
    val titleEn: String,
    val titleHi: String,
    val titleGu: String = titleEn,
    val etaMinutes: Int,
    val distanceKm: Double,
    val safetyScore: Int, // 0..100
    val aiConfidenceScore: Int = 92, // 0..100
    val lightingLabel: String,
    val hotspotWarnings: Int,
    val nightRecommended: Boolean = false,
    val streetLightingScore: Int = 90,
    val crowdScore: Int = 85,
    val trafficScore: Int = 82,
    val weatherRiskLabel: String = "Clear • Low Risk",
    val roadConditionLabel: String = "Paved Main Arterial",
    val nearbyPoliceCount: Int = 2,
    val nearbyHospitalCount: Int = 2,
    val riskExplanation: String = "High street lighting coverage, active pedestrian presence, and direct proximity to police and medical hubs.",
    val turnByTurnSteps: List<String> = emptyList(),
    val waypoints: List<Pair<Float, Float>>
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

    // Complete 8-category Safe Zone Finder directory
    val nearbySafePlaces: List<NearbySafePlace> = listOf(
        NearbySafePlace(
            id = "police_sector7",
            name = "Sector 7 Women's Police Station",
            type = "POLICE",
            phone = "112",
            distanceLabel = "0.6 km • 4 min walk",
            etaMin = 4,
            address = "CH Road, Sector 7, Gandhinagar",
            mapX = 0.28f,
            mapY = 0.30f
        ),
        NearbySafePlace(
            id = "hospital_civil",
            name = "Civil General Hospital Emergency",
            type = "HOSPITAL",
            phone = "108",
            distanceLabel = "1.1 km • 6 min",
            etaMin = 6,
            address = "Sector 12, Civil Hospital Campus",
            mapX = 0.74f,
            mapY = 0.27f
        ),
        NearbySafePlace(
            id = "pharmacy_apollo",
            name = "Apollo 24x7 MedPlus Pharmacy",
            type = "PHARMACY",
            phone = "108",
            distanceLabel = "0.4 km • 3 min walk",
            etaMin = 3,
            address = "GH-3 Market Arcade, Sector 7",
            mapX = 0.36f,
            mapY = 0.44f
        ),
        NearbySafePlace(
            id = "fire_central",
            name = "Gandhinagar Central Fire Station",
            type = "FIRE_STATION",
            phone = "101",
            distanceLabel = "1.4 km • 7 min",
            etaMin = 7,
            address = "Sector 17 Fire Brigade Road",
            mapX = 0.62f,
            mapY = 0.38f
        ),
        NearbySafePlace(
            id = "metro_infocity",
            name = "Infocity Metro Security Concourse",
            type = "METRO",
            phone = "181",
            distanceLabel = "0.9 km • 5 min",
            etaMin = 5,
            address = "Central Transit Concourse, Infocity",
            mapX = 0.48f,
            mapY = 0.56f
        ),
        NearbySafePlace(
            id = "bus_sector11",
            name = "Sector 11 Central Bus Terminal",
            type = "BUS_STATION",
            phone = "112",
            distanceLabel = "1.2 km • 6 min",
            etaMin = 6,
            address = "Pathikashram Bus Depot, Sector 11",
            mapX = 0.78f,
            mapY = 0.66f
        ),
        NearbySafePlace(
            id = "women_sakhi",
            name = "Sakhi One-Stop Women Help Centre",
            type = "WOMEN_HELP",
            phone = "181",
            distanceLabel = "0.8 km • 5 min",
            etaMin = 5,
            address = "Civil Campus Block C, Sector 12",
            mapX = 0.22f,
            mapY = 0.68f
        ),
        NearbySafePlace(
            id = "shelter_swadhar",
            name = "Swadhar Verified Emergency Shelter",
            type = "SHELTER",
            phone = "181",
            distanceLabel = "1.6 km • 8 min",
            etaMin = 8,
            address = "Sector 16 Civic Welfare Complex",
            mapX = 0.58f,
            mapY = 0.78f
        )
    )

    val sampleDestinations: List<String> = listOf(
        "Infocity Metro Station",
        "Sector 11 Bus Stand",
        "Civil Hospital Main Gate",
        "University Hostel Block B",
        "Central Market Square"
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
            RenderedSafetyGuidesFragment(
                locale = normalizedLocale,
                screenTitle = if (isHindi) "सुरक्षा गाइड व हेल्पलाइन" else "Safety Guides & Helplines",
                directoryHeading = if (isHindi) "भारत आपातकालीन हेल्पलाइन (ऑफ़लाइन)" else "India Emergency Directory (Offline)",
                helplines = helplines.map { h ->
                    RenderedHelplineItem(
                        number = h.number,
                        title = if (isHindi) h.titleHi else h.titleEn,
                        subtitle = if (isHindi) h.subtitleHi else h.subtitleEn,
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

    fun buildRoutesForDestination(
        destination: String,
        locale: String = "en",
        cache: RenderedFragmentCache = RenderedFragmentCache.shared
    ): List<VectorRouteOption> {
        val cleanDest = destination.trim().ifBlank { "Infocity Metro Station" }
        val key = FragmentCacheKey(
            fragmentId = RenderedFragmentCache.FRAGMENT_VECTOR_ROUTES,
            locale = locale,
            variant = cleanDest
        )
        return cache.getOrRender(key = key, ttlMs = 10 * 60_000L) {
            computeRoutesForDestination(cleanDest)
        }
    }

    private fun computeRoutesForDestination(cleanDest: String): List<VectorRouteOption> {
        val hashOffset = (cleanDest.hashCode().and(0xFF) % 10) / 100f
        return listOf(
            VectorRouteOption(
                id = "route_safest",
                routeType = "SAFEST_LIT",
                titleEn = "AI Safest Well-Lit Route",
                titleHi = "AI सबसे सुरक्षित प्रकाशित मार्ग",
                titleGu = "AI સૌથી સુરક્ષિત પ્રકાશિત માર્ગ",
                etaMinutes = 18,
                distanceKm = 2.4,
                safetyScore = 94,
                aiConfidenceScore = 95,
                lightingLabel = "96% Streetlit • Passes Police & Sakhi Centre",
                hotspotWarnings = 0,
                nightRecommended = true,
                streetLightingScore = 96,
                crowdScore = 90,
                trafficScore = 88,
                weatherRiskLabel = "Clear Visibility • Dry Roads",
                roadConditionLabel = "Smooth Lit Boulevard + Sidewalks",
                nearbyPoliceCount = 2,
                nearbyHospitalCount = 2,
                riskExplanation = "Recommended by AI for day & night travel: 96% LED street lighting, active pedestrian footfall, zero high-risk reports, and passes within 180m of Sector 7 Women's Police Station.",
                turnByTurnSteps = listOf(
                    "Head north on well-lit CH Road past Apollo 24x7 Pharmacy (400m)",
                    "Pass Sector 7 Women's Police Station on your left (600m)",
                    "Turn right onto Central Lit Boulevard with active CCTV coverage (900m)",
                    "Continue straight past Metro Security Concourse to $cleanDest (500m)"
                ),
                waypoints = listOf(
                    0.18f to 0.80f,
                    0.26f to 0.62f,
                    0.28f to 0.34f,
                    0.48f to 0.32f,
                    (0.76f - hashOffset * 0.4f) to 0.24f
                )
            ),
            VectorRouteOption(
                id = "route_balanced",
                routeType = "BALANCED",
                titleEn = "Balanced Safety & Speed",
                titleHi = "संतुलित सुरक्षा व समय मार्ग",
                titleGu = "સંતુલિત સુરક્ષા અને ઝડપ માર્ગ",
                etaMinutes = 15,
                distanceKm = 2.1,
                safetyScore = 86,
                aiConfidenceScore = 91,
                lightingLabel = "84% Streetlit • Open Shops & Transit",
                hotspotWarnings = 1,
                nightRecommended = true,
                streetLightingScore = 84,
                crowdScore = 86,
                trafficScore = 84,
                weatherRiskLabel = "Clear • Mild Breeze",
                roadConditionLabel = "Main Commercial Avenue",
                nearbyPoliceCount = 1,
                nearbyHospitalCount = 2,
                riskExplanation = "Balances 3-minute time savings with busy commercial storefronts and steady transit traffic; 1 moderate lighting gap near sector crossing.",
                turnByTurnSteps = listOf(
                    "Walk northeast onto GH-3 Market Avenue (550m)",
                    "Cross Metro Transit Plaza using the lit pedestrian signal (650m)",
                    "Continue on Sector 12 Avenue past Civil Hospital link (500m)",
                    "Arrive at $cleanDest (400m)"
                ),
                waypoints = listOf(
                    0.18f to 0.80f,
                    0.38f to 0.66f,
                    0.48f to 0.54f,
                    0.64f to 0.40f,
                    (0.76f - hashOffset * 0.4f) to 0.24f
                )
            ),
            VectorRouteOption(
                id = "route_fastest",
                routeType = "FASTEST",
                titleEn = "Fastest Traffic Corridor",
                titleHi = "सबसे तेज़ मार्ग",
                titleGu = "સૌથી ઝડપી માર્ગ",
                etaMinutes = 13,
                distanceKm = 2.0,
                safetyScore = 76,
                aiConfidenceScore = 87,
                lightingLabel = "72% Streetlit • Faster Arterial Road",
                hotspotWarnings = 1,
                nightRecommended = false,
                streetLightingScore = 72,
                crowdScore = 68,
                trafficScore = 79,
                weatherRiskLabel = "Clear • Low Risk",
                roadConditionLabel = "Fast Arterial • Narrow Shoulder",
                nearbyPoliceCount = 1,
                nearbyHospitalCount = 1,
                riskExplanation = "Fastest ETA via outer link road, but lower pedestrian density after 8 PM and one community-reported dim stretch.",
                turnByTurnSteps = listOf(
                    "Take Express Link Road eastbound for 800m",
                    "Merge left at Fire Station roundabout (700m)",
                    "Turn north into $cleanDest approach road (500m)"
                ),
                waypoints = listOf(
                    0.18f to 0.80f,
                    0.46f to 0.72f,
                    0.66f to 0.52f,
                    (0.76f - hashOffset * 0.4f) to 0.24f
                )
            ),
            VectorRouteOption(
                id = "route_shortest",
                routeType = "SHORTEST",
                titleEn = "Shortest Shortcut (Caution)",
                titleHi = "सबसे छोटा मार्ग (सावधानी)",
                titleGu = "સૌથી ટૂંકો રસ્તો (સાવચેતી)",
                etaMinutes = 11,
                distanceKm = 1.6,
                safetyScore = 54,
                aiConfidenceScore = 89,
                lightingLabel = "Low Lighting • Isolated Service Lane",
                hotspotWarnings = 2,
                nightRecommended = false,
                streetLightingScore = 44,
                crowdScore = 38,
                trafficScore = 52,
                weatherRiskLabel = "Low Visibility Segment",
                roadConditionLabel = "Unpaved Service Alley • Dim",
                nearbyPoliceCount = 0,
                nearbyHospitalCount = 1,
                riskExplanation = "Not recommended after dusk: passes 2 community-reported dim/isolated lane alerts with minimal pedestrian presence.",
                turnByTurnSteps = listOf(
                    "Enter Sector 7 Rear Service Lane (600m — Caution: dim lighting)",
                    "Cross industrial cut-through toward Bus Terminal (600m)",
                    "Exit onto $cleanDest south gate (400m)"
                ),
                waypoints = listOf(
                    0.18f to 0.80f,
                    0.54f to 0.79f,
                    0.75f to 0.58f,
                    (0.76f - hashOffset * 0.4f) to 0.24f
                )
            )
        )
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

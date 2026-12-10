import Foundation

/// Centralized multilingual strings for iOS supporting English (`en`), Hindi (`hi`), and Gujarati (`gu`),
/// synchronized with Android's SafeHer multilingual labels.
enum SafeHerLocalization {
    static func tabHome(_ lang: SupportedLanguage) -> String {
        switch lang {
        case .en: return "Home"
        case .hi: return "होम"
        case .gu: return "હોમ"
        }
    }

    static func tabRoutes(_ lang: SupportedLanguage) -> String {
        switch lang {
        case .en: return "Routes"
        case .hi: return "सुरक्षित मार्ग"
        case .gu: return "સુરક્ષિત માર્ગ"
        }
    }

    static func tabSos(_ lang: SupportedLanguage) -> String {
        return "SOS"
    }

    static func tabCommunity(_ lang: SupportedLanguage) -> String {
        switch lang {
        case .en: return "Community"
        case .hi: return "समुदाय"
        case .gu: return "સમુદાય"
        }
    }

    static func tabProfile(_ lang: SupportedLanguage) -> String {
        switch lang {
        case .en: return "Profile"
        case .hi: return "प्रोफ़ाइल"
        case .gu: return "પ્રોફાઇલ"
        }
    }

    static func greeting(_ lang: SupportedLanguage, name: String) -> String {
        let display = name.isEmpty ? "SafeHer Member" : name
        switch lang {
        case .en: return "Hello, \(display)"
        case .hi: return "नमस्ते, \(display)"
        case .gu: return "નમસ્તે, \(display)"
        }
    }

    static func onlineStatus(_ lang: SupportedLanguage, isOnline: Bool) -> String {
        switch (lang, isOnline) {
        case (.en, true): return "Online"
        case (.en, false): return "Offline"
        case (.hi, true): return "ऑनलाइन"
        case (.hi, false): return "ऑफ़लाइन"
        case (.gu, true): return "ઓનલાઇન"
        case (.gu, false): return "ઓફલાઇન"
        }
    }

    static func emergencyHeading(_ lang: SupportedLanguage, isActive: Bool) -> String {
        switch (lang, isActive) {
        case (.en, true): return "Emergency Active"
        case (.en, false): return "Emergency SOS Ready"
        case (.hi, true): return "आपातकालीन अलर्ट सक्रिय"
        case (.hi, false): return "आपातकालीन SOS तैयार"
        case (.gu, true): return "કટોકટી એલર્ટ સક્રિય"
        case (.gu, false): return "કટોકટી SOS તૈયાર"
        }
    }

    static func emergencyCta(_ lang: SupportedLanguage, isActive: Bool) -> String {
        switch (lang, isActive) {
        case (.en, true): return "Open Active Emergency"
        case (.en, false): return "Open Emergency SOS"
        case (.hi, true): return "सक्रिय आपातकालीन SOS खोलें"
        case (.hi, false): return "आपातकालीन SOS खोलें"
        case (.gu, true): return "સક્રિય કટોકટી SOS ખોલો"
        case (.gu, false): return "કટોકટી SOS ખોલો"
        }
    }
}

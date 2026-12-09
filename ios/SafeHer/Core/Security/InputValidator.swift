import Foundation

/// Mirrors Android `SecurityInputValidator` & `firestore.rules` safe-string constraints.
enum InputValidator {
    private static let emailPattern = #"^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$"#
    private static let safeFileNamePattern = #"^[a-zA-Z0-9._\-]+$"#
    private static let phoneAllowedSet = CharacterSet(charactersIn: "0123456789+-() ")

    static func sanitizePlainText(_ value: String, maxLength: Int) -> String {
        let collapsed = value
            .replacingOccurrences(of: "\u{0000}", with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        if collapsed.count <= maxLength {
            return collapsed
        }
        return String(collapsed.prefix(maxLength))
    }

    static func containsDisallowedMarkup(_ value: String) -> Bool {
        let lower = value.lowercased()
        return value.contains("<")
            || value.contains(">")
            || lower.contains("javascript:")
            || lower.contains("data:text/html")
            || lower.contains("vbscript:")
    }

    static func validateEmail(_ email: String) -> String? {
        let trimmed = email.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, trimmed.count <= 254 else {
            return "Please enter a valid email address."
        }
        guard !containsDisallowedMarkup(trimmed) else {
            return "Email contains invalid characters."
        }
        let predicate = NSPredicate(format: "SELF MATCHES %@", emailPattern)
        return predicate.evaluate(with: trimmed) ? nil : "Please enter a valid email address."
    }

    static func validatePasswordForSignUp(_ password: String) -> String? {
        guard password.count >= 8 else {
            return "Password must be at least 8 characters."
        }
        guard password.count <= 128 else {
            return "Password must be 128 characters or fewer."
        }
        let hasUpper = password.contains(where: \.isUppercase)
        let hasLower = password.contains(where: \.isLowercase)
        let hasDigit = password.contains(where: \.isNumber)
        guard hasUpper && hasLower && hasDigit else {
            return "Password must include uppercase, lowercase, and a number."
        }
        return nil
    }

    static func validateFullName(_ name: String) -> String? {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.count >= 2 && trimmed.count <= 100 else {
            return "Full name must be between 2 and 100 characters."
        }
        guard !containsDisallowedMarkup(trimmed) else {
            return "Full name cannot contain HTML or script characters."
        }
        return nil
    }

    static func validatePhone(_ phone: String, required: Bool) -> String? {
        let trimmed = phone.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            return required ? "Phone number is required." : nil
        }
        guard trimmed.count >= 6 && trimmed.count <= 30 else {
            return "Enter a valid phone number."
        }
        guard trimmed.unicodeScalars.allSatisfy({ phoneAllowedSet.contains($0) }) else {
            return "Phone number contains unsupported characters."
        }
        let digitCount = trimmed.filter(\.isNumber).count
        return digitCount >= 6 ? nil : "Enter a valid phone number."
    }

    static func validateSafeText(
        _ value: String,
        fieldLabel: String,
        minLength: Int,
        maxLength: Int
    ) -> String? {
        let trimmed = value.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.count >= minLength && trimmed.count <= maxLength else {
            return "\(fieldLabel) must be between \(minLength) and \(maxLength) characters."
        }
        guard !containsDisallowedMarkup(trimmed) else {
            return "\(fieldLabel) cannot contain HTML or script syntax."
        }
        return nil
    }

    static func isValidFourDigitPin(_ pin: String) -> Bool {
        pin.count == 4 && pin.allSatisfy(\.isNumber)
    }

    static func isValidLocalFileName(_ name: String) -> Bool {
        guard !name.isEmpty && name.count <= 180 else { return false }
        let predicate = NSPredicate(format: "SELF MATCHES %@", safeFileNamePattern)
        return predicate.evaluate(with: name)
    }
}

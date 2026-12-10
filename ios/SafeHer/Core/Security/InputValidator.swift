import Foundation

struct RejectedSubmissionEvent: Equatable {
    let timestampEpochSec: TimeInterval
    let context: String
    let fieldName: String
    let reason: String
}

/// Logs rejected input metadata (never raw passwords, PINs, or tokens) so attack attempts can be audited.
enum SecurityAuditLogger {
    private static let lock = NSLock()
    private static var events: [RejectedSubmissionEvent] = []

    static func recordRejectedSubmission(context: String, fieldName: String, reason: String) {
        lock.lock()
        defer { lock.unlock() }
        if events.count >= 200 {
            events.removeFirst()
        }
        events.append(
            RejectedSubmissionEvent(
                timestampEpochSec: Date().timeIntervalSince1970,
                context: context,
                fieldName: fieldName,
                reason: reason
            )
        )
        NSLog("[SafeHerSecurityAudit] Rejected input context=%@ field=%@ reason=%@", context, fieldName, reason)
    }

    static func recentRejections() -> [RejectedSubmissionEvent] {
        lock.lock()
        defer { lock.unlock() }
        return events
    }

    static func clearForTest() {
        lock.lock()
        defer { lock.unlock() }
        events.removeAll()
    }
}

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
        if value.unicodeScalars.contains(where: { CharacterSet.controlCharacters.contains($0) && $0 != "\n" && $0 != "\t" }) {
            return true
        }
        if value.range(of: #"on[a-z]+\s*="#, options: [.regularExpression, .caseInsensitive]) != nil {
            return true
        }
        return value.contains("<")
            || value.contains(">")
            || lower.contains("javascript:")
            || lower.contains("data:text/html")
            || lower.contains("vbscript:")
    }

    static func validateEmail(_ email: String, context: String = "auth") -> String? {
        let trimmed = email.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, trimmed.count <= 254 else {
            SecurityAuditLogger.recordRejectedSubmission(context: context, fieldName: "email", reason: "empty_or_oversized")
            return "Unable to verify details."
        }
        guard !containsDisallowedMarkup(trimmed) else {
            SecurityAuditLogger.recordRejectedSubmission(context: context, fieldName: "email", reason: "html_or_control_chars")
            return "Unable to verify details."
        }
        let predicate = NSPredicate(format: "SELF MATCHES %@", emailPattern)
        if predicate.evaluate(with: trimmed) {
            return nil
        }
        SecurityAuditLogger.recordRejectedSubmission(context: context, fieldName: "email", reason: "malformed_email")
        return "Unable to verify details."
    }

    static func validatePasswordForSignUp(_ password: String, context: String = "signup") -> String? {
        guard password.count >= 8 else {
            SecurityAuditLogger.recordRejectedSubmission(context: context, fieldName: "password", reason: "below_min_length_8")
            return "Password must be at least 8 characters."
        }
        guard password.count <= 128 else {
            SecurityAuditLogger.recordRejectedSubmission(context: context, fieldName: "password", reason: "exceeds_max_length_128")
            return "Password must be 128 characters or fewer."
        }
        let hasUpper = password.contains(where: \.isUppercase)
        let hasLower = password.contains(where: \.isLowercase)
        let hasDigit = password.contains(where: \.isNumber)
        guard hasUpper && hasLower && hasDigit else {
            SecurityAuditLogger.recordRejectedSubmission(context: context, fieldName: "password", reason: "insufficient_complexity")
            return "Password must include uppercase, lowercase, and a number."
        }
        return nil
    }

    static func validateFullName(_ name: String, context: String = "signup") -> String? {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.count >= 2 && trimmed.count <= 100 else {
            SecurityAuditLogger.recordRejectedSubmission(context: context, fieldName: "fullName", reason: "length_out_of_bounds")
            return "Full name must be between 2 and 100 characters."
        }
        guard !containsDisallowedMarkup(trimmed) else {
            SecurityAuditLogger.recordRejectedSubmission(context: context, fieldName: "fullName", reason: "html_or_script_rejected")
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
            SecurityAuditLogger.recordRejectedSubmission(context: "form", fieldName: fieldLabel, reason: "length_out_of_bounds")
            return "\(fieldLabel) must be between \(minLength) and \(maxLength) characters."
        }
        guard !containsDisallowedMarkup(trimmed) else {
            SecurityAuditLogger.recordRejectedSubmission(context: "form", fieldName: fieldLabel, reason: "html_or_script_rejected")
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

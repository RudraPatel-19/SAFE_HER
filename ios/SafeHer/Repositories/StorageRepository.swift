import Foundation
import Supabase

enum StorageUploadError: LocalizedError {
    case unauthenticated
    case fileTooLarge(maxMegabytes: Int)
    case unsupportedMediaType
    case uploadFailed(String)

    var errorDescription: String? {
        switch self {
        case .unauthenticated:
            return "Sign in to upload media to SafeHer cloud storage."
        case .fileTooLarge(let mb):
            return "File exceeds the \(mb) MB upload limit."
        case .unsupportedMediaType:
            return "Only JPEG, PNG, WebP images or MP4/MOV videos are supported."
        case .uploadFailed(let msg):
            return msg
        }
    }
}

/// Supabase Storage repository for iOS user avatars and community report attachments.
/// Authenticated via Firebase ID token through `SafeHerSupabaseConfig` (never Firebase Storage).
/// Enforces magic-byte file inspection, blocks disguised HTML/SVG/scripts/executables, and
/// matches Supabase `safeher-media` bucket RLS policies (`avatars/{uid}/...` and `community_reports/{uid}/...`).
final class StorageRepository {
    private let supabaseConfig: SafeHerSupabaseConfig
    private let maxAvatarBytes = 5 * 1024 * 1024
    private let maxReportMediaBytes = 25 * 1024 * 1024

    init(supabaseConfig: SafeHerSupabaseConfig = .shared) {
        self.supabaseConfig = supabaseConfig
    }

    private struct VerifiedMedia {
        let mimeType: String
        let fileExtension: String
        let isVideo: Bool
    }

    func uploadAvatar(uid: String, data: Data, contentType: String = "image/jpeg") async throws -> URL {
        guard isSafePathSegment(uid) else { throw StorageUploadError.unauthenticated }
        guard !data.isEmpty && data.count <= maxAvatarBytes else {
            throw StorageUploadError.fileTooLarge(maxMegabytes: 5)
        }
        let verified = try inspectUploadBytes(data, declaredContentType: contentType, allowVideo: false)
        let storagePath = "avatars/\(uid)/profile.\(verified.fileExtension)"
        let bucket = try supabaseConfig.client().storage.from(SafeHerSupabaseConfig.mediaBucket)
        _ = try await bucket.upload(
            storagePath,
            data: data,
            options: FileOptions(contentType: verified.mimeType, upsert: true)
        )
        return try await bucket.createSignedURL(path: storagePath, expiresIn: 60 * 60 * 24 * 7)
    }

    func uploadCommunityReportMedia(
        uid: String,
        reportId: String,
        data: Data,
        contentType: String
    ) async throws -> URL {
        guard isSafePathSegment(uid) else { throw StorageUploadError.unauthenticated }
        let safeReportId = sanitizePathSegment(reportId)
        guard !safeReportId.isEmpty else {
            throw StorageUploadError.uploadFailed("Invalid report identifier.")
        }
        guard !data.isEmpty && data.count <= maxReportMediaBytes else {
            throw StorageUploadError.fileTooLarge(maxMegabytes: 25)
        }
        let verified = try inspectUploadBytes(data, declaredContentType: contentType, allowVideo: true)
        let storagePath = "community_reports/\(uid)/\(safeReportId)/attachment.\(verified.fileExtension)"
        let bucket = try supabaseConfig.client().storage.from(SafeHerSupabaseConfig.mediaBucket)
        _ = try await bucket.upload(
            storagePath,
            data: data,
            options: FileOptions(contentType: verified.mimeType, upsert: true)
        )
        return try await bucket.createSignedURL(path: storagePath, expiresIn: 60 * 60 * 24 * 7)
    }

    private func isSafePathSegment(_ raw: String) -> Bool {
        raw.range(of: "^[A-Za-z0-9_-]{1,128}$", options: .regularExpression) != nil
    }

    private func sanitizePathSegment(_ raw: String) -> String {
        let allowed = CharacterSet.alphanumerics.union(CharacterSet(charactersIn: "_-"))
        let scalars = raw.unicodeScalars.filter { allowed.contains($0) }
        return String(String.UnicodeScalarView(scalars).prefix(64))
    }

    private func inspectUploadBytes(
        _ data: Data,
        declaredContentType: String,
        allowVideo: Bool
    ) throws -> VerifiedMedia {
        let normalizedDeclared = declaredContentType.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if normalizedDeclared.contains("svg") || normalizedDeclared.contains("html") || normalizedDeclared.contains("javascript") {
            throw StorageUploadError.unsupportedMediaType
        }
        guard data.count >= 12 else {
            throw StorageUploadError.unsupportedMediaType
        }

        let head = [UInt8](data.prefix(256))
        if let headAscii = String(bytes: head, encoding: .utf8)?.lowercased() {
            let trimmed = headAscii.trimmingCharacters(in: .whitespacesAndNewlines)
            if trimmed.hasPrefix("<html") || trimmed.hasPrefix("<!doctype") ||
                trimmed.hasPrefix("<svg") || trimmed.hasPrefix("<?xml") ||
                trimmed.contains("<script") || trimmed.hasPrefix("#!") ||
                trimmed.hasPrefix("<?php") {
                throw StorageUploadError.unsupportedMediaType
            }
        }
        // Block ELF, PE/MZ, and ZIP/JAR/APK executables
        if (head[0] == 0x7F && head[1] == 0x45 && head[2] == 0x4C && head[3] == 0x46) ||
            (head[0] == 0x4D && head[1] == 0x5A) ||
            (head[0] == 0x50 && head[1] == 0x4B) {
            throw StorageUploadError.unsupportedMediaType
        }

        // JPEG: FF D8 FF
        if head[0] == 0xFF && head[1] == 0xD8 && head[2] == 0xFF {
            return VerifiedMedia(mimeType: "image/jpeg", fileExtension: "jpg", isVideo: false)
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if head[0] == 0x89 && head[1] == 0x50 && head[2] == 0x4E && head[3] == 0x47 {
            return VerifiedMedia(mimeType: "image/png", fileExtension: "png", isVideo: false)
        }
        // WebP: RIFF .... WEBP
        if head[0] == 0x52 && head[1] == 0x49 && head[2] == 0x46 && head[3] == 0x46 &&
            head[8] == 0x57 && head[9] == 0x45 && head[10] == 0x42 && head[11] == 0x50 {
            return VerifiedMedia(mimeType: "image/webp", fileExtension: "webp", isVideo: false)
        }
        // MP4 / QuickTime MOV: ftyp box at bytes 4..7
        if allowVideo && head[4] == 0x66 && head[5] == 0x74 && head[6] == 0x79 && head[7] == 0x70 {
            let isQt = normalizedDeclared == "video/quicktime"
            return VerifiedMedia(
                mimeType: isQt ? "video/quicktime" : "video/mp4",
                fileExtension: isQt ? "mov" : "mp4",
                isVideo: true
            )
        }

        throw StorageUploadError.unsupportedMediaType
    }
}

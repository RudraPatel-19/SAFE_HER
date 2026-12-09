import FirebaseStorage
import Foundation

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

/// Real Firebase Storage repository for iOS user avatars and community report attachments.
/// Strictly matches `/storage.rules` path & size constraints.
final class StorageRepository {
    private let maxAvatarBytes = 5 * 1024 * 1024
    private let maxReportMediaBytes = 25 * 1024 * 1024

    func uploadAvatar(uid: String, data: Data, contentType: String = "image/jpeg") async throws -> URL {
        guard !uid.isEmpty else { throw StorageUploadError.unauthenticated }
        guard contentType.hasPrefix("image/") else { throw StorageUploadError.unsupportedMediaType }
        guard data.count <= maxAvatarBytes else { throw StorageUploadError.fileTooLarge(maxMegabytes: 5) }

        let ext = contentType == "image/png" ? "png" : "jpg"
        let ref = Storage.storage().reference().child("users/\(uid)/avatar/profile.\(ext)")
        let metadata = StorageMetadata()
        metadata.contentType = contentType
        _ = try await ref.putDataAsync(data, metadata: metadata)
        return try await ref.downloadURL()
    }

    func uploadCommunityReportMedia(
        uid: String,
        reportId: String,
        data: Data,
        contentType: String
    ) async throws -> URL {
        guard !uid.isEmpty else { throw StorageUploadError.unauthenticated }
        let isImage = contentType.hasPrefix("image/")
        let isVideo = contentType.hasPrefix("video/")
        guard isImage || isVideo else { throw StorageUploadError.unsupportedMediaType }
        guard data.count <= maxReportMediaBytes else { throw StorageUploadError.fileTooLarge(maxMegabytes: 25) }

        let ext = isVideo ? "mp4" : (contentType == "image/png" ? "png" : "jpg")
        let ref = Storage.storage().reference().child("community_reports/\(uid)/\(reportId)/attachment.\(ext)")
        let metadata = StorageMetadata()
        metadata.contentType = contentType
        _ = try await ref.putDataAsync(data, metadata: metadata)
        return try await ref.downloadURL()
    }
}

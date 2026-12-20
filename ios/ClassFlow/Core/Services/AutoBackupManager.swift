import Foundation
import zlib

public enum AutoBackupError: Error, LocalizedError {
    case compressionFailed(Int32)
    case emptyPayload
    case customFolderBookmarkInvalid
    case customFolderMirrorFailed(underlying: Error)

    public var errorDescription: String? {
        switch self {
        case .compressionFailed(let code):
            return "Failed to compress backup data (zlib status \(code))."
        case .emptyPayload:
            return "Backup payload is empty."
        case .customFolderBookmarkInvalid:
            return "Saved auto-backup folder permission expired. Please re-select the backup folder."
        case .customFolderMirrorFailed(let underlying):
            return "Local backup saved, but mirroring to your selected folder failed: \(underlying.localizedDescription)"
        }
    }
}

public enum AutoBackupManager {
    private static let localDirName = "AutoBackups"
    private static let maxRotatingCount = 3

    /// Compresses a UTF-8 JSON string into an RFC 1952 GZIP `CF1:` URL-safe Base64 payload.
    /// Throws on any zlib error rather than falling back to uncompressed raw JSON.
    public static func compressCF1(_ rawJson: String) throws -> String {
        let input = Data(rawJson.utf8)
        guard !input.isEmpty else { throw AutoBackupError.emptyPayload }
        let compressed = try gzip(input)
        let encoded = compressed.base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
        return "CF1:\(encoded)"
    }

    public static func gzip(_ input: Data) throws -> Data {
        var stream = z_stream()
        let initStatus = deflateInit2_(
            &stream,
            Z_DEFAULT_COMPRESSION,
            Z_DEFLATED,
            31,
            8,
            Z_DEFAULT_STRATEGY,
            ZLIB_VERSION,
            Int32(MemoryLayout<z_stream>.size)
        )
        guard initStatus == Z_OK else {
            throw AutoBackupError.compressionFailed(initStatus)
        }
        defer { deflateEnd(&stream) }

        let bound = Int(deflateBound(&stream, uLong(input.count)))
        var output = Data(count: max(bound, 64))
        let status: Int32 = input.withUnsafeBytes { source in
            output.withUnsafeMutableBytes { buffer in
                stream.next_in = UnsafeMutablePointer(mutating: source.bindMemory(to: UInt8.self).baseAddress)
                stream.avail_in = uInt(source.count)
                stream.next_out = buffer.bindMemory(to: UInt8.self).baseAddress
                stream.avail_out = uInt(buffer.count)
                return deflate(&stream, Z_FINISH)
            }
        }
        guard status == Z_STREAM_END else {
            throw AutoBackupError.compressionFailed(status)
        }
        return output.prefix(Int(stream.total_out))
    }

    private static var fileWriteOptions: Data.WritingOptions {
        #if os(iOS)
        return [.atomic, .completeFileProtectionUntilFirstUserAuthentication]
        #else
        return [.atomic]
        #endif
    }

    /// Writes a rotating `.cf1` backup snapshot locally and optionally mirrors it to a user-chosen folder.
    /// Returns the local `classflow_latest.cf1` URL on success, or `nil` if local backup writing fails.
    /// Preserves the public contract used across ClassFlow.
    @discardableResult
    public static func writeSnapshot(cf1Payload: String, customFolderBookmarkBase64: String?) -> URL? {
        do {
            return try writeSnapshotDetailed(
                cf1Payload: cf1Payload,
                customFolderBookmarkBase64: customFolderBookmarkBase64
            ).localURL
        } catch {
            print("[AutoBackupManager] Failed writing snapshot: \(error.localizedDescription)")
            return nil
        }
    }

    /// Detailed variant that surfaces custom-folder mirror errors instead of silently swallowing them.
    public static func writeSnapshotDetailed(
        cf1Payload: String,
        customFolderBookmarkBase64: String?,
        storageDirectory: URL? = nil
    ) throws -> (localURL: URL, mirrorError: Error?) {
        let baseDir = storageDirectory ?? TimetableDatabase.defaultStorageDirectory()
        let dir = baseDir.appendingPathComponent(localDirName, isDirectory: true)
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)

        let payloadData = Data(cf1Payload.utf8)
        let latestURL = dir.appendingPathComponent("classflow_latest.cf1")
        let fmt = DateFormatter()
        fmt.calendar = Calendar(identifier: .gregorian)
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "yyyyMMdd_HHmmss"
        let datedURL = dir.appendingPathComponent("classflow_backup_\(fmt.string(from: Date())).cf1")

        try payloadData.write(to: latestURL, options: fileWriteOptions)
        try payloadData.write(to: datedURL, options: fileWriteOptions)

        let existing = (try? FileManager.default.contentsOfDirectory(
            at: dir,
            includingPropertiesForKeys: [.contentModificationDateKey]
        ))?.filter { $0.lastPathComponent.hasPrefix("classflow_backup_") && $0.pathExtension == "cf1" } ?? []

        let sorted = existing.sorted { a, b in
            let d1 = (try? a.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate) ?? .distantPast
            let d2 = (try? b.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate) ?? .distantPast
            return d1 > d2
        }
        for stale in sorted.dropFirst(maxRotatingCount) {
            do {
                try FileManager.default.removeItem(at: stale)
            } catch {
                print("[AutoBackupManager] Failed removing old backup \(stale.lastPathComponent): \(error.localizedDescription)")
            }
        }

        var mirrorError: Error? = nil
        if let b64 = customFolderBookmarkBase64, !b64.isEmpty {
            guard let bookmarkData = Data(base64Encoded: b64) else {
                mirrorError = AutoBackupError.customFolderBookmarkInvalid
                print("[AutoBackupManager] Custom folder bookmark is not valid Base64.")
                return (latestURL, mirrorError)
            }
            do {
                var stale = false
                #if os(macOS)
                let resolveOptions: URL.BookmarkResolutionOptions = [.withSecurityScope]
                #else
                let resolveOptions: URL.BookmarkResolutionOptions = []
                #endif
                let folderURL = try URL(
                    resolvingBookmarkData: bookmarkData,
                    options: resolveOptions,
                    relativeTo: nil,
                    bookmarkDataIsStale: &stale
                )
                let accessed = folderURL.startAccessingSecurityScopedResource()
                defer { if accessed { folderURL.stopAccessingSecurityScopedResource() } }
                let mirrorURL = folderURL.appendingPathComponent("classflow_auto_latest.cf1")
                try payloadData.write(to: mirrorURL, options: fileWriteOptions)
                if stale {
                    print("[AutoBackupManager] Custom folder bookmark is stale; user should re-select folder.")
                }
            } catch {
                mirrorError = AutoBackupError.customFolderMirrorFailed(underlying: error)
                print("[AutoBackupManager] Custom folder mirror failed: \(error.localizedDescription)")
            }
        }
        return (latestURL, mirrorError)
    }
}

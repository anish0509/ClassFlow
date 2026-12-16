import Foundation
import CryptoKit
import CommonCrypto
import Network
import Combine
#if canImport(UIKit)
import UIKit
#endif

public struct LanSyncPairingEndpoint: Equatable, Sendable {
    public let host: String
    public let port: UInt16
    public let code: String
}

public struct LanSyncEnvelope: Codable, Equatable, Sendable {
    public let senderDevice: String
    public let semestersCount: Int
    public let coursesCount: Int
    public let classesCount: Int
    public let tasksCount: Int
    public let examsCount: Int
    public let topicsCount: Int
    public let backupPayload: String

    public init(
        senderDevice: String,
        semestersCount: Int,
        coursesCount: Int,
        classesCount: Int,
        tasksCount: Int,
        examsCount: Int,
        topicsCount: Int,
        backupPayload: String
    ) {
        self.senderDevice = senderDevice
        self.semestersCount = semestersCount
        self.coursesCount = coursesCount
        self.classesCount = classesCount
        self.tasksCount = tasksCount
        self.examsCount = examsCount
        self.topicsCount = topicsCount
        self.backupPayload = backupPayload
    }
}

public enum LanSyncCryptoError: Error, LocalizedError {
    case emptyCode
    case packetTooSmall
    case invalidHeader
    case keyDerivationFailed

    public var errorDescription: String? {
        switch self {
        case .emptyCode: return "Sync code cannot be empty."
        case .packetTooSmall: return "Encrypted sync packet is truncated."
        case .invalidHeader: return "Unrecognized ClassFlow Sync packet header."
        case .keyDerivationFailed: return "Could not derive encryption key."
        }
    }
}

/// Cross-platform AES-256-GCM authenticated encryption matching Android LanSyncCrypto.kt:
///   [4B "CFS1"] [16B salt] [12B IV/nonce] [ciphertext + 16B GCM tag]
public enum LanSyncCrypto {
    private static let magic = Data("CFS1".utf8)
    private static let saltLen = 16
    private static let ivLen = 12
    private static let pbkdf2Iterations: UInt32 = 100_000
    public static let maxFrameBytes = 16 * 1024 * 1024

    public static func generateSyncCode() -> String {
        String(Int.random(in: 100_000...999_999))
    }

    public static func deriveKey(syncCode: String, salt: Data) throws -> SymmetricKey {
        let trimmed = syncCode.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { throw LanSyncCryptoError.emptyCode }
        let passwordBytes = Array(trimmed.utf8)
        let saltBytes = Array(salt)
        var derived = [UInt8](repeating: 0, count: 32)
        let status = CCKeyDerivationPBKDF(
            CCPBKDFAlgorithm(kCCPBKDF2),
            trimmed,
            passwordBytes.count,
            saltBytes,
            saltBytes.count,
            CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256),
            pbkdf2Iterations,
            &derived,
            32
        )
        guard status == kCCSuccess else {
            throw LanSyncCryptoError.keyDerivationFailed
        }
        return SymmetricKey(data: Data(derived))
    }

    public static func encryptPacket(_ plaintext: Data, syncCode: String) throws -> Data {
        let salt = randomBytes(count: saltLen)
        let ivBytes = randomBytes(count: ivLen)
        let key = try deriveKey(syncCode: syncCode, salt: salt)
        let nonce = try AES.GCM.Nonce(data: ivBytes)
        let sealed = try AES.GCM.seal(plaintext, using: key, nonce: nonce, authenticating: magic)

        var output = Data(capacity: magic.count + saltLen + ivLen + sealed.ciphertext.count + sealed.tag.count)
        output.append(magic)
        output.append(salt)
        output.append(ivBytes)
        output.append(sealed.ciphertext)
        output.append(sealed.tag)
        return output
    }

    public static func decryptPacket(_ packet: Data, syncCode: String) throws -> Data {
        let minSize = magic.count + saltLen + ivLen + 16
        guard packet.count >= minSize else { throw LanSyncCryptoError.packetTooSmall }
        guard packet.prefix(magic.count) == magic else { throw LanSyncCryptoError.invalidHeader }

        let saltStart = magic.count
        let ivStart = saltStart + saltLen
        let cipherStart = ivStart + ivLen
        let tagStart = packet.count - 16

        let salt = packet.subdata(in: saltStart..<ivStart)
        let iv = packet.subdata(in: ivStart..<cipherStart)
        let ciphertext = packet.subdata(in: cipherStart..<tagStart)
        let tag = packet.subdata(in: tagStart..<packet.count)

        let key = try deriveKey(syncCode: syncCode, salt: salt)
        let nonce = try AES.GCM.Nonce(data: iv)
        let box = try AES.GCM.SealedBox(nonce: nonce, ciphertext: ciphertext, tag: tag)
        return try AES.GCM.open(box, using: key, authenticating: magic)
    }

    public static func buildPairingURI(host: String, port: UInt16, syncCode: String) -> String {
        "classflow://sync?host=\(host)&port=\(port)&code=\(syncCode)"
    }

    public static func parsePairingURI(_ raw: String) -> LanSyncPairingEndpoint? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let url = URL(string: trimmed),
              url.scheme?.lowercased() == "classflow",
              url.host?.lowercased() == "sync",
              let comps = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems else {
            return nil
        }
        let map = Dictionary(uniqueKeysWithValues: comps.compactMap { item in
            item.value.map { (item.name, $0) }
        })
        guard let host = map["host"], !host.isEmpty,
              let portStr = map["port"], let port = UInt16(portStr), port > 0,
              let code = map["code"], !code.isEmpty else {
            return nil
        }
        return LanSyncPairingEndpoint(host: host, port: port, code: code)
    }

    private static func randomBytes(count: Int) -> Data {
        var bytes = [UInt8](repeating: 0, count: count)
        _ = SecRandomCopyBytes(kSecRandomDefault, count, &bytes)
        return Data(bytes)
    }
}

public enum AutoBackupManager {
    private static let localDirName = "AutoBackups"
    private static let maxRotatingCount = 3

    @discardableResult
    public static func writeSnapshot(cf1Payload: String, customFolderBookmarkBase64: String?) -> URL? {
        let dir = TimetableDatabase.defaultStorageDirectory().appendingPathComponent(localDirName, isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)

        let latestURL = dir.appendingPathComponent("classflow_latest.cf1")
        let fmt = DateFormatter()
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "yyyyMMdd_HHmmss"
        let datedURL = dir.appendingPathComponent("classflow_backup_\(fmt.string(from: Date())).cf1")

        do {
            try cf1Payload.write(to: latestURL, atomically: true, encoding: .utf8)
            try cf1Payload.write(to: datedURL, atomically: true, encoding: .utf8)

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
                try? FileManager.default.removeItem(at: stale)
            }

            if let b64 = customFolderBookmarkBase64,
               let bookmarkData = Data(base64Encoded: b64) {
                var stale = false
                if let folderURL = try? URL(
                    resolvingBookmarkData: bookmarkData,
                    options: [],
                    relativeTo: nil,
                    bookmarkDataIsStale: &stale
                ) {
                    let accessed = folderURL.startAccessingSecurityScopedResource()
                    defer { if accessed { folderURL.stopAccessingSecurityScopedResource() } }
                    let mirrorURL = folderURL.appendingPathComponent("classflow_auto_latest.cf1")
                    try? cf1Payload.write(to: mirrorURL, atomically: true, encoding: .utf8)
                }
            }
            return latestURL
        } catch {
            print("[AutoBackupManager] Failed writing snapshot: \(error)")
            return nil
        }
    }
}

@MainActor
public final class LanSyncService: ObservableObject {
    public static let shared = LanSyncService()

    @Published public var isHosting: Bool = false
    @Published public var isReceiving: Bool = false
    @Published public var host: String = ""
    @Published public var port: UInt16 = 0
    @Published public var syncCode: String = ""
    @Published public var pairingURI: String = ""
    @Published public var statusMessage: String? = nil
    @Published public var errorMessage: String? = nil
    @Published public var pendingEnvelope: LanSyncEnvelope? = nil

    private var listener: NWListener?

    private init() {}

    public func startHosting(store: TimetableStore) {
        stopHosting()
        errorMessage = nil
        statusMessage = "Starting encrypted LAN listener..."

        do {
            let params = NWParameters.tcp
            let listener = try NWListener(using: params, on: .any)
            self.listener = listener

            let code = LanSyncCrypto.generateSyncCode()
            let json = store.exportJSON()
            let payload = TimetableQR.compressCF1(json)
            let envelope = LanSyncEnvelope(
                senderDevice: Self.deviceName(),
                semestersCount: store.semesters.count,
                coursesCount: store.courses.count,
                classesCount: store.classes.count,
                tasksCount: store.allTasks.count,
                examsCount: store.allExams.count,
                topicsCount: store.syllabusTopics.count,
                backupPayload: payload
            )
            let envelopeData = try JSONEncoder().encode(envelope)
            let encryptedPacket = try LanSyncCrypto.encryptPacket(envelopeData, syncCode: code)

            listener.stateUpdateHandler = { [weak self] state in
                Task { @MainActor [weak self] in
                    guard let self else { return }
                    switch state {
                    case .ready:
                        let assignedPort = listener.port?.rawValue ?? 0
                        let ip = Self.localIPv4Address() ?? "127.0.0.1"
                        self.host = ip
                        self.port = assignedPort
                        self.syncCode = code
                        self.pairingURI = LanSyncCrypto.buildPairingURI(host: ip, port: assignedPort, syncCode: code)
                        self.isHosting = true
                        self.statusMessage = "Waiting on \(ip):\(assignedPort) • Code \(code)"
                    case .failed(let error):
                        self.isHosting = false
                        self.errorMessage = error.localizedDescription
                    default:
                        break
                    }
                }
            }

            listener.newConnectionHandler = { [weak self] connection in
                connection.start(queue: .global(qos: .userInitiated))
                var header = UInt32(encryptedPacket.count).bigEndian
                let lenData = Data(bytes: &header, count: 4)
                var frame = Data(capacity: 4 + encryptedPacket.count)
                frame.append(lenData)
                frame.append(encryptedPacket)

                connection.send(content: frame, completion: .contentProcessed { sendErr in
                    connection.cancel()
                    Task { @MainActor [weak self] in
                        if let sendErr {
                            self?.errorMessage = sendErr.localizedDescription
                        } else {
                            self?.statusMessage = "Sent encrypted backup successfully."
                            self?.stopHosting()
                        }
                    }
                })
            }

            listener.start(queue: .global(qos: .userInitiated))
        } catch {
            isHosting = false
            errorMessage = error.localizedDescription
        }
    }

    public func stopHosting() {
        listener?.cancel()
        listener = nil
        isHosting = false
    }

    public func receive(host: String, port: UInt16, syncCode: String) {
        let cleanHost = host.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanCode = syncCode.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleanHost.isEmpty, port > 0, !cleanCode.isEmpty else {
            errorMessage = "Enter sender IP, port, and 6-digit sync code."
            return
        }

        isReceiving = true
        errorMessage = nil
        pendingEnvelope = nil
        statusMessage = "Connecting securely to \(cleanHost):\(port)..."

        let nwHost = NWEndpoint.Host(cleanHost)
        guard let nwPort = NWEndpoint.Port(rawValue: port) else {
            isReceiving = false
            errorMessage = "Invalid port number."
            return
        }

        let conn = NWConnection(host: nwHost, port: nwPort, using: .tcp)
        conn.stateUpdateHandler = { [weak self] state in
            switch state {
            case .ready:
                Self.readExact(connection: conn, length: 4) { lenResult in
                    switch lenResult {
                    case .failure(let err):
                        conn.cancel()
                        Task { @MainActor [weak self] in
                            self?.isReceiving = false
                            self?.errorMessage = err.localizedDescription
                        }
                    case .success(let lenData):
                        let rawLen = lenData.withUnsafeBytes { $0.load(as: UInt32.self) }
                        let frameLen = Int(UInt32(bigEndian: rawLen))
                        guard frameLen >= 32 && frameLen <= LanSyncCrypto.maxFrameBytes else {
                            conn.cancel()
                            Task { @MainActor [weak self] in
                                self?.isReceiving = false
                                self?.errorMessage = "Invalid sync packet length (\(frameLen))."
                            }
                            return
                        }
                        Self.readExact(connection: conn, length: frameLen) { payloadResult in
                            conn.cancel()
                            Task { @MainActor [weak self] in
                                guard let self else { return }
                                self.isReceiving = false
                                switch payloadResult {
                                case .failure(let err):
                                    self.errorMessage = err.localizedDescription
                                case .success(let encrypted):
                                    do {
                                        let decrypted = try LanSyncCrypto.decryptPacket(encrypted, syncCode: cleanCode)
                                        let env = try JSONDecoder().decode(LanSyncEnvelope.self, from: decrypted)
                                        self.pendingEnvelope = env
                                        self.statusMessage = "Decrypted backup from \(env.senderDevice)."
                                    } catch {
                                        self.errorMessage = "Decryption failed — check your 6-digit Sync Code."
                                    }
                                }
                            }
                        }
                    }
                }
            case .failed(let err):
                conn.cancel()
                Task { @MainActor [weak self] in
                    self?.isReceiving = false
                    self?.errorMessage = err.localizedDescription
                }
            default:
                break
            }
        }
        conn.start(queue: .global(qos: .userInitiated))
    }

    public func confirmApply(into store: TimetableStore) -> Bool {
        guard let env = pendingEnvelope else { return false }
        let ok = store.importJSON(env.backupPayload, sharedSemesterOnly: false)
        if ok {
            pendingEnvelope = nil
            statusMessage = "Synced data from \(env.senderDevice)."
            errorMessage = nil
        } else {
            errorMessage = store.lastErrorMessage ?? "Could not import synced payload."
        }
        return ok
    }

    public func dismissPreview() {
        pendingEnvelope = nil
        errorMessage = nil
        statusMessage = nil
    }

    private nonisolated static func readExact(
        connection: NWConnection,
        length: Int,
        completion: @escaping (Result<Data, Error>) -> Void
    ) {
        connection.receive(minimumIncompleteLength: length, maximumLength: length) { data, _, _, error in
            if let error {
                completion(.failure(error))
            } else if let data, data.count == length {
                completion(.success(data))
            } else {
                completion(.failure(LanSyncCryptoError.packetTooSmall))
            }
        }
    }

    public static func localIPv4Address() -> String? {
        var address: String?
        var ifaddr: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&ifaddr) == 0, let firstAddr = ifaddr else { return nil }
        defer { freeifaddrs(ifaddr) }

        for ptr in sequence(first: firstAddr, next: { $0.pointee.ifa_next }) {
            let interface = ptr.pointee
            let addrFamily = interface.ifa_addr.pointee.sa_family
            if addrFamily == UInt8(AF_INET) {
                let name = String(cString: interface.ifa_name)
                if name == "en0" || name == "en1" || name.hasPrefix("bridge") || name.hasPrefix("ap") {
                    var hostname = [CChar](repeating: 0, count: Int(NI_MAXHOST))
                    getnameinfo(
                        interface.ifa_addr,
                        socklen_t(interface.ifa_addr.pointee.sa_len),
                        &hostname,
                        socklen_t(hostname.count),
                        nil,
                        0,
                        NI_NUMERICHOST
                    )
                    let ip = String(cString: hostname)
                    if !ip.hasPrefix("127.") {
                        address = ip
                        if name == "en0" { break }
                    }
                }
            }
        }
        return address
    }

    private static func deviceName() -> String {
        #if canImport(UIKit)
        UIDevice.current.name
        #else
        "Apple Device"
        #endif
    }
}

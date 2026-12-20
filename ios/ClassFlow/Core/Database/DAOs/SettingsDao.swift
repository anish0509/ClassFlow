import Foundation
import Security

public enum KeychainError: Error, LocalizedError {
    case unexpectedStatus(OSStatus)

    public var errorDescription: String? {
        switch self {
        case .unexpectedStatus(let status):
            return "Keychain operation failed with status \(status)."
        }
    }
}

public enum KeychainStore {
    private static let defaultService = "com.anish18.classflow.ios"
    private static let lock = NSLock()
    private nonisolated(unsafe) static var fallbackSecrets: [String: String] = [:]
    nonisolated(unsafe) static var serviceOverride: String? = nil
    nonisolated(unsafe) static var forceInMemoryForTesting: Bool = false

    private static var activeService: String {
        lock.lock()
        defer { lock.unlock() }
        return serviceOverride ?? defaultService
    }

    private static func isInMemoryOnly() -> Bool {
        lock.lock()
        defer { lock.unlock() }
        return forceInMemoryForTesting
    }

    public static func setString(_ value: String, forKey key: String) {
        do {
            try setStringThrowing(value, forKey: key)
        } catch {
            print("[KeychainStore] Failed writing key '\(key)': \(error.localizedDescription)")
        }
    }

    public static func setStringThrowing(_ value: String, forKey key: String) throws {
        if isInMemoryOnly() {
            lock.lock()
            fallbackSecrets[key] = value
            lock.unlock()
            return
        }

        let data = Data(value.utf8)
        let matchQuery: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: activeService,
            kSecAttrAccount as String: key
        ]
        let updateAttrs: [String: Any] = [
            kSecValueData as String: data,
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        ]

        // Prefer atomic SecItemUpdate before falling back to SecItemAdd so existing secrets aren't dropped on failure.
        var status = SecItemUpdate(matchQuery as CFDictionary, updateAttrs as CFDictionary)
        if status == errSecItemNotFound {
            var addQuery = matchQuery
            addQuery[kSecValueData as String] = data
            addQuery[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
            status = SecItemAdd(addQuery as CFDictionary, nil)
        }

        if status == errSecSuccess {
            lock.lock()
            fallbackSecrets[key] = nil
            lock.unlock()
            return
        }

        // Only keep in-memory fallback when runner genuinely lacks Keychain entitlements (-34018).
        if status == errSecMissingEntitlement {
            lock.lock()
            fallbackSecrets[key] = value
            lock.unlock()
            return
        }

        throw KeychainError.unexpectedStatus(status)
    }

    public static func getString(forKey key: String) -> String? {
        if isInMemoryOnly() {
            lock.lock()
            defer { lock.unlock() }
            return fallbackSecrets[key]
        }

        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: activeService,
            kSecAttrAccount as String: key,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: AnyObject?
        let status = SecItemCopyMatching(query as CFDictionary, &result)
        if status == errSecSuccess,
           let data = result as? Data,
           let str = String(data: data, encoding: .utf8) {
            return str
        }
        if status == errSecMissingEntitlement {
            lock.lock()
            defer { lock.unlock() }
            return fallbackSecrets[key]
        }
        if status != errSecItemNotFound {
            print("[KeychainStore] Failed reading key '\(key)': OSStatus \(status)")
        }
        return nil
    }

    public static func remove(forKey key: String) {
        if isInMemoryOnly() {
            lock.lock()
            fallbackSecrets[key] = nil
            lock.unlock()
            return
        }

        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: activeService,
            kSecAttrAccount as String: key
        ]
        let status = SecItemDelete(query as CFDictionary)
        if status != errSecSuccess && status != errSecItemNotFound && status != errSecMissingEntitlement {
            print("[KeychainStore] Failed deleting key '\(key)': OSStatus \(status)")
        }
        lock.lock()
        defer { lock.unlock() }
        fallbackSecrets[key] = nil
    }
}

public struct SettingsDao: Sendable {
    public enum Keys {
        public static let hasInitializedDB = "has_initialized_db"
        public static let minAttendanceGoal = "min_attendance_goal"
        public static let isDarkMode = "is_dark_mode"
        public static let notificationsEnabled = "notifications_enabled"
        public static let classReminderBuffer = "class_reminder_buffer"
        public static let taskReminderEnabled = "task_reminder_enabled"
        public static let taskReminderBuffer = "task_reminder_buffer"
        public static let examReminderEnabled = "exam_reminder_enabled"
        public static let dailyDigestEnabled = "daily_digest_enabled"
        public static let dailyDigestHour = "daily_digest_hour"
        public static let dailyDigestMinute = "daily_digest_minute"
        public static let geminiApiKey = "gemini_api_key"
        public static let geminiModel = "gemini_model"
        public static let recentRooms = "recent_rooms"
        public static let liveActivityEnabled = "live_activity_enabled"
        public static let autoBackupEnabled = "auto_backup_enabled"
        public static let autoBackupFolderBookmark = "auto_backup_folder_bookmark"
        public static let autoBackupFolderName = "auto_backup_folder_name"
        public static let lastAutoBackupAt = "last_auto_backup_at"
    }
    
    private let engine: SQLiteEngine
    
    public init(engine: SQLiteEngine) {
        self.engine = engine
    }
    
    public func getString(_ key: String) throws -> String? {
        try engine.queryOne(
            "SELECT value FROM app_settings WHERE key = ? LIMIT 1;",
            bindings: [.text(key)]
        ) { row in
            row.string("value")
        }
    }
    
    public func setString(_ key: String, value: String) throws {
        try engine.execute(
            """
            INSERT INTO app_settings (key, value)
            VALUES (?, ?)
            ON CONFLICT(key) DO UPDATE SET value = excluded.value;
            """,
            bindings: [.text(key), .text(value)]
        )
    }
    
    public func remove(_ key: String) throws {
        try engine.execute("DELETE FROM app_settings WHERE key = ?;", bindings: [.text(key)])
    }
    
    public func getInt(_ key: String, default fallback: Int) throws -> Int {
        guard let raw = try getString(key), let value = Int(raw) else { return fallback }
        return value
    }
    
    public func setInt(_ key: String, value: Int) throws {
        try setString(key, value: String(value))
    }
    
    public func getBool(_ key: String, default fallback: Bool) throws -> Bool {
        guard let raw = try getString(key) else { return fallback }
        return raw == "1" || raw.lowercased() == "true"
    }
    
    public func setBool(_ key: String, value: Bool) throws {
        try setString(key, value: value ? "1" : "0")
    }
    
    public func getStringList(_ key: String) throws -> [String] {
        guard let raw = try getString(key), let data = raw.data(using: .utf8) else { return [] }
        return (try? JSONDecoder().decode([String].self, from: data)) ?? []
    }
    
    public func setStringList(_ key: String, value: [String]) throws {
        let data = try JSONEncoder().encode(value)
        if let str = String(data: data, encoding: .utf8) {
            try setString(key, value: str)
        }
    }
}

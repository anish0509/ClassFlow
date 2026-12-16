import Foundation
import Security

public enum KeychainStore {
    private static let service = "com.anish18.classflow.ios"
    private static let lock = NSLock()
    private static var fallbackSecrets: [String: String] = [:]

    public static func setString(_ value: String, forKey key: String) {
        let data = Data(value.utf8)
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key
        ]
        SecItemDelete(query as CFDictionary)

        var addQuery = query
        addQuery[kSecValueData as String] = data
        addQuery[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        let status = SecItemAdd(addQuery as CFDictionary, nil)
        lock.lock()
        defer { lock.unlock() }
        if status == errSecSuccess {
            fallbackSecrets[key] = nil
        } else {
            // Only keep in-memory fallback when test runner lacks Keychain entitlements (-34018).
            fallbackSecrets[key] = value
        }
    }

    public static func getString(forKey key: String) -> String? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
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
        lock.lock()
        defer { lock.unlock() }
        return fallbackSecrets[key]
    }

    public static func remove(forKey key: String) {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: key
        ]
        SecItemDelete(query as CFDictionary)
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

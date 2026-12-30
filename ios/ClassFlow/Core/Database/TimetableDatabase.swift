import Foundation

/// Serializable snapshot of the database (compatible with legacy JSON & iOS backup export)
public struct DatabaseSnapshot: Codable, Equatable, Sendable {
    public var semesters: [SemesterItem]
    public var courses: [Course]
    public var classes: [ClassSession]
    public var attendances: [Attendance]
    public var tasks: [TaskItem]
    public var exams: [ExamItem]
    public var holidays: [HolidayItem]
    public var attachments: [CourseAttachment]?
    public var syllabusTopics: [SyllabusTopic]?
    public var minAttendanceGoal: Int
    
    enum CodingKeys: String, CodingKey {
        case semesters, courses, classes, attendances, tasks, exams, holidays, attachments, syllabusTopics, minAttendanceGoal
    }
    
    public init(
        semesters: [SemesterItem],
        courses: [Course],
        classes: [ClassSession],
        attendances: [Attendance],
        tasks: [TaskItem],
        exams: [ExamItem],
        holidays: [HolidayItem],
        attachments: [CourseAttachment]? = nil,
        syllabusTopics: [SyllabusTopic]? = nil,
        minAttendanceGoal: Int = 75
    ) {
        self.semesters = semesters
        self.courses = courses
        self.classes = classes
        self.attendances = attendances
        self.tasks = tasks
        self.exams = exams
        self.holidays = holidays
        self.attachments = attachments
        self.syllabusTopics = syllabusTopics
        self.minAttendanceGoal = minAttendanceGoal
    }
    
    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        semesters = try container.decodeIfPresent([SemesterItem].self, forKey: .semesters) ?? []
        courses = try container.decodeIfPresent([Course].self, forKey: .courses) ?? []
        classes = try container.decodeIfPresent([ClassSession].self, forKey: .classes) ?? []
        attendances = try container.decodeIfPresent([Attendance].self, forKey: .attendances) ?? []
        tasks = try container.decodeIfPresent([TaskItem].self, forKey: .tasks) ?? []
        exams = try container.decodeIfPresent([ExamItem].self, forKey: .exams) ?? []
        holidays = try container.decodeIfPresent([HolidayItem].self, forKey: .holidays) ?? []
        attachments = try container.decodeIfPresent([CourseAttachment].self, forKey: .attachments)
        syllabusTopics = try container.decodeIfPresent([SyllabusTopic].self, forKey: .syllabusTopics)
        minAttendanceGoal = try container.decodeIfPresent(Int.self, forKey: .minAttendanceGoal) ?? 75
    }
}

public enum BackupImportError: Error, LocalizedError {
    case invalidEncoding
    case invalidBase64
    case corruptedCompressedPayload
    case payloadTooLarge
    case unrecognizedFormat
    case checksumMismatch
    
    public var errorDescription: String? {
        switch self {
        case .invalidEncoding: return "The backup text could not be decoded as UTF-8."
        case .invalidBase64: return "The compressed CF1 backup contains invalid Base64 data."
        case .corruptedCompressedPayload: return "The compressed CF1 backup failed integrity verification."
        case .payloadTooLarge: return "The backup exceeds the maximum allowed decompressed size (16 MB)."
        case .unrecognizedFormat: return "The backup payload does not match any supported ClassFlow format."
        case .checksumMismatch: return "Backup checksum verification failed. The payload may be corrupted or modified."
        }
    }
}

public final class TimetableDatabase: @unchecked Sendable {
    public static let shared: TimetableDatabase = {
        let primaryURL = defaultDatabaseURL()
        do {
            let db = try TimetableDatabase(url: primaryURL, migrateLegacyJSONIfNeeded: true)
            return db
        } catch {
            let isCorruption = (error as? SQLiteError)?.isCorruption == true
            if isCorruption {
                // Only quarantine the database file on genuine SQLite corruption (SQLITE_CORRUPT / SQLITE_NOTADB).
                let stamp = Int(Date().timeIntervalSince1970)
                for suffix in ["", "-wal", "-shm"] {
                    let srcURL = URL(fileURLWithPath: primaryURL.path + suffix)
                    if FileManager.default.fileExists(atPath: srcURL.path) {
                        let backupName = "classflow_corrupt_\(stamp).sqlite\(suffix)"
                        let backupURL = defaultStorageDirectory().appendingPathComponent(backupName)
                        try? FileManager.default.moveItem(at: srcURL, to: backupURL)
                    }
                }
                if let recreated = try? TimetableDatabase(url: primaryURL, migrateLegacyJSONIfNeeded: true) {
                    recreated.startupWarningMessage = "Database was repaired after detecting file corruption (\(error.localizedDescription)). The original file was quarantined for inspection."
                    return recreated
                }
            }
            // For non-corruption errors (SQLITE_BUSY, disk full, permissions, migration failures),
            // preserve the user's database file untouched and report the error via startupWarningMessage.
            if let fallbackMemory = try? TimetableDatabase(inMemory: true) {
                fallbackMemory.startupWarningMessage = "Using temporary in-memory storage because local database could not be opened (original file preserved): \(error.localizedDescription)"
                return fallbackMemory
            }
            preconditionFailure("Unable to initialize ClassFlow database or in-memory fallback: \(error)")
        }
    }()
    
    public private(set) var startupWarningMessage: String? = nil
    public let engine: SQLiteEngine
    public let semesterDao: SemesterDao
    public let courseDao: CourseDao
    public let classSessionDao: ClassSessionDao
    public let attendanceDao: AttendanceDao
    public let taskDao: TaskDao
    public let examDao: ExamDao
    public let holidayDao: HolidayDao
    public let attachmentDao: CourseAttachmentDao
    public let syllabusTopicDao: SyllabusTopicDao
    public let settingsDao: SettingsDao
    
    private static let legacyJSONFileName = "classflow_database.json"
    private static let legacyUserDefaultsKey = "classflow_db_backup"
    private static let sqliteFileName = "classflow.sqlite"
    
    public static func defaultStorageDirectory() -> URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let dir = base.appendingPathComponent("ClassFlow", isDirectory: true)
        if !FileManager.default.fileExists(atPath: dir.path) {
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        }
        return dir
    }
    
    public static func defaultDatabaseURL() -> URL {
        defaultStorageDirectory().appendingPathComponent(sqliteFileName)
    }
    
    public init(url: URL, migrateLegacyJSONIfNeeded: Bool = false) throws {
        self.engine = try SQLiteEngine(path: url.path)
        self.semesterDao = SemesterDao(engine: engine)
        self.courseDao = CourseDao(engine: engine)
        self.classSessionDao = ClassSessionDao(engine: engine)
        self.attendanceDao = AttendanceDao(engine: engine)
        self.taskDao = TaskDao(engine: engine)
        self.examDao = ExamDao(engine: engine)
        self.holidayDao = HolidayDao(engine: engine)
        self.attachmentDao = CourseAttachmentDao(engine: engine)
        self.syllabusTopicDao = SyllabusTopicDao(engine: engine)
        self.settingsDao = SettingsDao(engine: engine)
        
        try TimetableSchema.migrate(engine: engine)
        if migrateLegacyJSONIfNeeded {
            try performFirstLaunchBootstrapIfNeeded()
        }
    }
    
    public init(inMemory: Bool = true) throws {
        self.engine = try SQLiteEngine(path: inMemory ? ":memory:" : Self.defaultDatabaseURL().path)
        self.semesterDao = SemesterDao(engine: engine)
        self.courseDao = CourseDao(engine: engine)
        self.classSessionDao = ClassSessionDao(engine: engine)
        self.attendanceDao = AttendanceDao(engine: engine)
        self.taskDao = TaskDao(engine: engine)
        self.examDao = ExamDao(engine: engine)
        self.holidayDao = HolidayDao(engine: engine)
        self.attachmentDao = CourseAttachmentDao(engine: engine)
        self.syllabusTopicDao = SyllabusTopicDao(engine: engine)
        self.settingsDao = SettingsDao(engine: engine)
        
        try TimetableSchema.migrate(engine: engine)
    }
    
    // MARK: - First Launch Migration & Seeding
    
    public func performFirstLaunchBootstrapIfNeeded() throws {
        let initialized = try settingsDao.getBool(SettingsDao.Keys.hasInitializedDB, default: false)
        if initialized {
            return
        }
        
        // Check if database already has rows (e.g., opened existing sqlite without flag)
        let existingSemesters = try semesterDao.getAll()
        let existingCourses = try courseDao.getAll()
        if !existingSemesters.isEmpty || !existingCourses.isEmpty {
            try settingsDao.setBool(SettingsDao.Keys.hasInitializedDB, value: true)
            return
        }
        
        // Migrate legacy JSON file or UserDefaults backup if present
        if try migrateLegacyJSONSnapshot() {
            try settingsDao.setBool(SettingsDao.Keys.hasInitializedDB, value: true)
            return
        }
        
        // Otherwise seed fresh demo data once
        try seedDemoData()
    }
    
    @discardableResult
    public func migrateLegacyJSONSnapshot(fromLegacyData explicitData: Data? = nil) throws -> Bool {
        var candidateData = explicitData
        
        if candidateData == nil {
            let legacyURL = Self.defaultStorageDirectory().appendingPathComponent(Self.legacyJSONFileName)
            if FileManager.default.fileExists(atPath: legacyURL.path) {
                do {
                    candidateData = try Data(contentsOf: legacyURL)
                } catch {
                    print("[TimetableDatabase] Failed reading legacy JSON snapshot at \(legacyURL.path): \(error.localizedDescription)")
                    startupWarningMessage = "Could not read legacy backup file: \(error.localizedDescription)"
                }
            }
        }
        
        if candidateData == nil {
            candidateData = UserDefaults.standard.data(forKey: Self.legacyUserDefaultsKey)
        }
        
        guard let data = candidateData else { return false }
        let snapshot: DatabaseSnapshot
        do {
            snapshot = try JSONDecoder().decode(DatabaseSnapshot.self, from: data)
        } catch {
            print("[TimetableDatabase] Failed decoding legacy JSON snapshot: \(error.localizedDescription)")
            startupWarningMessage = "Legacy backup file could not be decoded: \(error.localizedDescription)"
            return false
        }
        
        let hasContent = !snapshot.semesters.isEmpty
            || !snapshot.courses.isEmpty
            || !snapshot.tasks.isEmpty
            || !snapshot.exams.isEmpty
            || !snapshot.holidays.isEmpty
        
        guard hasContent else { return false }
        
        try restoreBackup(
            semesters: snapshot.semesters,
            courses: snapshot.courses,
            classes: snapshot.classes,
            attendances: snapshot.attendances,
            tasks: snapshot.tasks,
            holidays: snapshot.holidays,
            exams: snapshot.exams,
            attachments: snapshot.attachments ?? [],
            syllabusTopics: snapshot.syllabusTopics ?? [],
            minAttendanceGoal: snapshot.minAttendanceGoal
        )
        return true
    }
    
    public func clearAllData() throws {
        try engine.transaction {
            try clearDomainTablesInTransaction()
            try settingsDao.setBool(SettingsDao.Keys.hasInitializedDB, value: true)
        }
    }
    
    func clearDomainTablesInTransaction() throws {
        // Delete child tables before parent tables (safe regardless of deferred triggers)
        try engine.execute("DELETE FROM syllabus_topics;")
        try engine.execute("DELETE FROM course_attachments;")
        try engine.execute("DELETE FROM attendance;")
        try engine.execute("DELETE FROM exams;")
        try engine.execute("DELETE FROM tasks;")
        try engine.execute("DELETE FROM classes;")
        try engine.execute("DELETE FROM holidays;")
        try engine.execute("DELETE FROM courses;")
        try engine.execute("DELETE FROM semesters;")
    }
}

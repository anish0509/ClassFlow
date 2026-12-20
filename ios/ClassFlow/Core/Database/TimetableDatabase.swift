import Foundation
import CryptoKit
import zlib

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
    
    private func clearDomainTablesInTransaction() throws {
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
    
    public func seedDemoData() throws {
        try engine.transaction {
            try clearDomainTablesInTransaction()
            
            let sem5 = SemesterItem(
                id: "sem-5",
                name: "Semester 5",
                startDate: "2026-08-01",
                endDate: "2026-12-20",
                isActive: true
            )
            try semesterDao.upsert(sem5)
            
            let c1 = Course(
                id: "c-cs305",
                name: "Artificial Intelligence",
                shortName: "CS-305",
                professor: "Varun Dutt",
                credits: 4,
                room: "A13-1A",
                colorHex: "#00BFA5",
                semesterId: sem5.id,
                minAttendanceRequirement: 75,
                professorEmail: "varun.dutt@univ.edu",
                notes: "Lectures cover search, probabilistic reasoning, ML models and neural representations."
            )
            let c2 = Course(
                id: "c-ep302",
                name: "Computational Methods for Engineering",
                shortName: "EP-302",
                professor: "Arko Roy",
                credits: 3,
                room: "A17-1C",
                colorHex: "#E91E63",
                semesterId: sem5.id,
                minAttendanceRequirement: 75,
                professorEmail: "arko.roy@univ.edu"
            )
            let c3 = Course(
                id: "c-cs212",
                name: "Design of Algorithms",
                shortName: "CS-212",
                professor: "Gaurav Sood",
                credits: 4,
                room: "A13-1A",
                colorHex: "#00BCD4",
                semesterId: sem5.id,
                minAttendanceRequirement: 75,
                professorEmail: "gaurav.sood@univ.edu"
            )
            let c4 = Course(
                id: "c-ee311",
                name: "Device Electronics For Integrated Circuits",
                shortName: "EE-311",
                professor: "Robin Khosla",
                credits: 3,
                room: "A17-1B",
                colorHex: "#FF9800",
                semesterId: sem5.id,
                minAttendanceRequirement: 75,
                professorEmail: "robin.khosla@univ.edu"
            )
            let c5 = Course(
                id: "c-ep402",
                name: "Engineering Physics Practicum",
                shortName: "EP-402",
                professor: "Ajay Soni",
                credits: 2,
                room: "Physics Lab",
                colorHex: "#7C4DFF",
                semesterId: sem5.id,
                minAttendanceRequirement: 75,
                professorEmail: "ajay.soni@univ.edu"
            )
            let c6 = Course(
                id: "c-ds404",
                name: "Information Security and Privacy",
                shortName: "DS-404",
                professor: "Riya Tapwal",
                credits: 3,
                room: "A13-1A",
                colorHex: "#F44336",
                semesterId: sem5.id,
                minAttendanceRequirement: 75,
                professorEmail: "riya.tapwal@univ.edu"
            )
            
            for course in [c1, c2, c3, c4, c5, c6] {
                try courseDao.upsert(course)
            }
            
            let sessions: [ClassSession] = [
                // Monday
                ClassSession(id: "s-mon-1", courseId: c2.id, dayOfWeek: "monday", startTime: "08:00", endTime: "08:50", room: "A17-1C", semesterId: sem5.id),
                ClassSession(id: "s-mon-2", courseId: c3.id, dayOfWeek: "monday", startTime: "09:00", endTime: "09:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-mon-3", courseId: c3.id, dayOfWeek: "monday", startTime: "10:00", endTime: "10:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-mon-4", courseId: c1.id, dayOfWeek: "monday", startTime: "11:00", endTime: "11:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-mon-5", courseId: c4.id, dayOfWeek: "monday", startTime: "12:00", endTime: "12:50", room: "A17-1B", semesterId: sem5.id),
                
                // Tuesday
                ClassSession(id: "s-tue-1", courseId: c6.id, dayOfWeek: "tuesday", startTime: "09:00", endTime: "09:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-tue-2", courseId: c2.id, dayOfWeek: "tuesday", startTime: "11:00", endTime: "11:50", room: "A17-1C", semesterId: sem5.id),
                
                // Wednesday
                ClassSession(id: "s-wed-1", courseId: c3.id, dayOfWeek: "wednesday", startTime: "08:00", endTime: "08:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-wed-2", courseId: c1.id, dayOfWeek: "wednesday", startTime: "09:00", endTime: "09:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-wed-3", courseId: c4.id, dayOfWeek: "wednesday", startTime: "11:00", endTime: "11:50", room: "A17-1B", semesterId: sem5.id),
                ClassSession(id: "s-wed-4", courseId: c1.id, dayOfWeek: "wednesday", startTime: "12:00", endTime: "12:50", room: "A13-1A", semesterId: sem5.id),
                
                // Thursday
                ClassSession(id: "s-thu-1", courseId: c6.id, dayOfWeek: "thursday", startTime: "08:00", endTime: "08:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-thu-2", courseId: c2.id, dayOfWeek: "thursday", startTime: "09:00", endTime: "09:50", room: "A17-1C", semesterId: sem5.id),
                ClassSession(id: "s-thu-3", courseId: c3.id, dayOfWeek: "thursday", startTime: "11:00", endTime: "11:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-thu-4", courseId: c1.id, dayOfWeek: "thursday", startTime: "12:00", endTime: "12:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-thu-5", courseId: c5.id, dayOfWeek: "thursday", startTime: "14:00", endTime: "17:00", room: "Physics Lab", semesterId: sem5.id),
                
                // Friday
                ClassSession(id: "s-fri-1", courseId: c4.id, dayOfWeek: "friday", startTime: "09:00", endTime: "09:50", room: "A17-1B", semesterId: sem5.id),
                ClassSession(id: "s-fri-2", courseId: c6.id, dayOfWeek: "friday", startTime: "10:00", endTime: "10:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-fri-3", courseId: c3.id, dayOfWeek: "friday", startTime: "11:00", endTime: "11:50", room: "A13-1A", semesterId: sem5.id),
                ClassSession(id: "s-fri-4", courseId: c1.id, dayOfWeek: "friday", startTime: "12:00", endTime: "12:50", room: "A13-1A", semesterId: sem5.id)
            ]
            for session in sessions {
                try classSessionDao.upsert(session)
            }
            
            // Real historical attendance records backed by foreign keys to actual sessions & courses
            let seedAttendances: [Attendance] = [
                // CS-305 (AI): 4 present, 1 absent = 80%
                Attendance(id: "att-1", classId: "s-mon-4", courseId: c1.id, date: "2026-11-16", status: .present),
                Attendance(id: "att-2", classId: "s-wed-2", courseId: c1.id, date: "2026-11-18", status: .present),
                Attendance(id: "att-3", classId: "s-wed-4", courseId: c1.id, date: "2026-11-18", status: .present),
                Attendance(id: "att-4", classId: "s-thu-4", courseId: c1.id, date: "2026-11-19", status: .absent),
                Attendance(id: "att-5", classId: "s-fri-4", courseId: c1.id, date: "2026-11-20", status: .present),
                
                // EP-302 (Comp Methods): 3 present, 1 absent = 75%
                Attendance(id: "att-6", classId: "s-mon-1", courseId: c2.id, date: "2026-11-16", status: .present),
                Attendance(id: "att-7", classId: "s-tue-2", courseId: c2.id, date: "2026-11-17", status: .absent),
                Attendance(id: "att-8", classId: "s-thu-2", courseId: c2.id, date: "2026-11-19", status: .present),
                Attendance(id: "att-9", classId: "s-mon-1", courseId: c2.id, date: "2026-11-23", status: .present),
                
                // CS-212 (Algorithms): 4 present = 100%
                Attendance(id: "att-10", classId: "s-mon-2", courseId: c3.id, date: "2026-11-16", status: .present),
                Attendance(id: "att-11", classId: "s-wed-1", courseId: c3.id, date: "2026-11-18", status: .present),
                Attendance(id: "att-12", classId: "s-thu-3", courseId: c3.id, date: "2026-11-19", status: .present),
                Attendance(id: "att-13", classId: "s-fri-3", courseId: c3.id, date: "2026-11-20", status: .present),
                
                // EE-311 (Device Electronics): 2 present, 1 absent = 67%
                Attendance(id: "att-14", classId: "s-mon-5", courseId: c4.id, date: "2026-11-16", status: .present),
                Attendance(id: "att-15", classId: "s-wed-3", courseId: c4.id, date: "2026-11-18", status: .absent),
                Attendance(id: "att-16", classId: "s-fri-1", courseId: c4.id, date: "2026-11-20", status: .present),
                
                // EP-402 (Physics Lab): 1 present, 1 absent = 50%
                Attendance(id: "att-17", classId: "s-thu-5", courseId: c5.id, date: "2026-11-12", status: .absent),
                Attendance(id: "att-18", classId: "s-thu-5", courseId: c5.id, date: "2026-11-19", status: .present),
                
                // DS-404 (Info Security): 3 present = 100%
                Attendance(id: "att-19", classId: "s-tue-1", courseId: c6.id, date: "2026-11-17", status: .present),
                Attendance(id: "att-20", classId: "s-thu-1", courseId: c6.id, date: "2026-11-19", status: .present),
                Attendance(id: "att-21", classId: "s-fri-2", courseId: c6.id, date: "2026-11-20", status: .present)
            ]
            for att in seedAttendances {
                try attendanceDao.upsert(att)
            }
            
            let todayStr = ClassSession.dateString(for: Date())
            let seedTasks: [TaskItem] = [
                TaskItem(
                    id: "task-today",
                    courseId: c1.id,
                    semesterId: sem5.id,
                    title: "Review Heuristic Search Notes",
                    description: "Summarize A* and CSP lecture slides before quiz",
                    dueDate: todayStr,
                    dueTime: "17:30",
                    priority: .medium,
                    status: .pending
                ),
                TaskItem(
                    id: "task-1",
                    courseId: c3.id,
                    semesterId: sem5.id,
                    title: "Algorithm Assignment 3: Dynamic Programming",
                    description: "Solve knapsack and edit distance problems",
                    dueDate: "2026-12-06",
                    dueTime: "18:00",
                    priority: .high,
                    status: .pending
                ),
                TaskItem(
                    id: "task-2",
                    courseId: c1.id,
                    semesterId: sem5.id,
                    title: "AI Project Phase 2 Submission",
                    description: "Upload model checkpoint and evaluation report",
                    dueDate: "2026-12-09",
                    dueTime: "23:59",
                    priority: .high,
                    status: .pending
                ),
                TaskItem(
                    id: "task-3",
                    courseId: c2.id,
                    semesterId: sem5.id,
                    title: "Numerical Analysis Lab 5",
                    description: "Run Runge-Kutta 4th order ODE simulations",
                    dueDate: "2026-12-04",
                    dueTime: "16:30",
                    priority: .medium,
                    status: .pending
                )
            ]
            for task in seedTasks {
                try taskDao.upsert(task)
            }
            
            let seedExams: [ExamItem] = [
                ExamItem(
                    id: "exam-1",
                    title: "Mid-Term Examination",
                    examType: "Midterm",
                    courseId: c3.id,
                    examDate: "2026-12-05",
                    examTime: "10:00 AM",
                    location: "Auditorium Hall 2",
                    notes: "Chapters 1-6: Divide & Conquer, Greedy, DP",
                    semesterId: sem5.id
                ),
                ExamItem(
                    id: "exam-2",
                    title: "End-Semester Examination",
                    examType: "Final",
                    courseId: c1.id,
                    examDate: "2026-12-14",
                    examTime: "02:00 PM",
                    location: "Hall A17",
                    notes: "Search, Heuristics, Reinforcement Learning, Neural Nets",
                    semesterId: sem5.id
                )
            ]
            for exam in seedExams {
                try examDao.upsert(exam)
            }
            
            let christmas = HolidayItem(id: "hol-1", date: "2026-12-25", reason: "Christmas Holiday", isAcademic: true)
            try holidayDao.upsert(christmas)
            
            try settingsDao.setInt(SettingsDao.Keys.minAttendanceGoal, value: 75)
            try settingsDao.setBool(SettingsDao.Keys.hasInitializedDB, value: true)
        }
    }
    
    // MARK: - Domain Operations & Relational Integrity
    
    public func checkClash(
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        semesterId: String?,
        excludeClassId: String? = nil,
        isExtra: Bool = false,
        repeatMode: String = "weekly",
        onDate: String? = nil
    ) throws -> ClassSession? {
        let normalizedTarget = ClassSession.normalizeDay(dayOfWeek)
        let targetMode = repeatMode.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let normalizedDate = onDate?.trimmingCharacters(in: .whitespacesAndNewlines)
        let targetDateObj = (normalizedDate?.isEmpty == false) ? ClassSession.parseDate(normalizedDate!) : nil
        let candidateSessions = try semesterId.map { try classSessionDao.getBySemester($0) }
            ?? classSessionDao.getAll()
        
        let start1 = timeToMinutes(startTime)
        let end1 = timeToMinutes(endTime)
        guard start1 < end1 else { return nil }
        
        for session in candidateSessions {
            if session.id == excludeClassId { continue }
            let start2 = session.startMinutes
            let end2 = session.endMinutes
            guard start1 < end2 && start2 < end1 else { continue }

            let sessionMode = session.repeatMode.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()

            // When a concrete date is supplied (e.g. one-off / extra / anchored recurring), check exact date activity.
            if let targetDateObj {
                if session.isActive(on: targetDateObj) {
                    return session
                }
                continue
            }

            // One-off or dated extra sessions without a target date do not clash with recurring slots.
            if targetMode == "once" || isExtra {
                if sessionMode == "once" || session.isExtra == true {
                    if let d1 = normalizedDate, !d1.isEmpty, d1 == session.extraDate {
                        return session
                    }
                }
                continue
            }

            if sessionMode == "once" || (session.isExtra == true && (session.extraDate?.isEmpty == false)) {
                continue
            }

            // Recurring mode overlap checks (weekly / bi-weekly / monthly / yearly)
            if (targetMode == "monthly" || targetMode == "yearly") && sessionMode == targetMode {
                if let existingExtra = session.extraDate, let anchor = ClassSession.parseDate(existingExtra) {
                    let cal = Calendar(identifier: .gregorian)
                    if let targetAnchor = normalizedDate.flatMap(ClassSession.parseDate) {
                        if targetMode == "monthly" && cal.component(.day, from: anchor) != cal.component(.day, from: targetAnchor) {
                            continue
                        }
                        if targetMode == "yearly" &&
                            (cal.component(.month, from: anchor) != cal.component(.month, from: targetAnchor) ||
                             cal.component(.day, from: anchor) != cal.component(.day, from: targetAnchor)) {
                            continue
                        }
                        return session
                    }
                }
            }

            if ClassSession.normalizeDay(session.dayOfWeek) == normalizedTarget {
                if (targetMode == "bi-weekly" || targetMode == "biweekly"),
                   (sessionMode == "bi-weekly" || sessionMode == "biweekly"),
                   let anchorStr1 = normalizedDate, let anchor1 = ClassSession.parseDate(anchorStr1),
                   let anchorStr2 = session.extraDate, let anchor2 = ClassSession.parseDate(anchorStr2) {
                    let cal = Calendar(identifier: .gregorian)
                    let days = abs(cal.dateComponents([.day], from: cal.startOfDay(for: anchor1), to: cal.startOfDay(for: anchor2)).day ?? 0)
                    if (days / 7) % 2 != 0 {
                        continue // Alternating weeks do not clash
                    }
                }
                return session
            }
        }
        return nil
    }
    
    private func timeToMinutes(_ timeStr: String) -> Int {
        ClassSession.parseTimeMinutes(timeStr) ?? 0
    }
    
    @discardableResult
    public func importSharedSemester(
        semester: SemesterItem,
        courses: [Course],
        classes: [ClassSession]
    ) throws -> SemesterItem {
        try engine.transaction {
            let existing = try semesterDao.getAll()
            let existingNames = Set(existing.map { $0.name.lowercased().trimmingCharacters(in: .whitespacesAndNewlines) })
            var existingSemIds = Set(existing.map(\.id))
            var existingCourseIds = Set(try courseDao.getAll().map(\.id))
            var existingClassIds = Set(try classSessionDao.getAll().map(\.id))
            
            var finalName = semester.name.trimmingCharacters(in: .whitespacesAndNewlines)
            if finalName.isEmpty { finalName = "Imported Semester" }
            if existingNames.contains(finalName.lowercased()) {
                var suffix = 1
                var candidate = "\(finalName) (Imported)"
                while existingNames.contains(candidate.lowercased()) {
                    suffix += 1
                    candidate = "\(finalName) (Imported \(suffix))"
                }
                finalName = candidate
            }
            
            try semesterDao.deactivateAll()
            var finalSemester = semester
            if existingSemIds.contains(finalSemester.id) {
                finalSemester.id = UUID().uuidString
            }
            existingSemIds.insert(finalSemester.id)
            finalSemester.name = finalName
            finalSemester.isActive = true
            try semesterDao.upsert(finalSemester)
            
            var courseIdMap: [String: String] = [:]
            for var course in courses {
                let originalId = course.id
                if existingCourseIds.contains(course.id) {
                    course.id = UUID().uuidString
                }
                existingCourseIds.insert(course.id)
                courseIdMap[originalId] = course.id
                course.semesterId = finalSemester.id
                try courseDao.upsert(course)
            }
            
            for var session in classes {
                guard let mappedCourseId = courseIdMap[session.courseId] else { continue }
                if existingClassIds.contains(session.id) {
                    session.id = UUID().uuidString
                }
                existingClassIds.insert(session.id)
                session.courseId = mappedCourseId
                session.semesterId = finalSemester.id
                try classSessionDao.upsert(session)
            }
            
            try settingsDao.setBool(SettingsDao.Keys.hasInitializedDB, value: true)
            return finalSemester
        }
    }
    
    public func restoreBackup(
        semesters: [SemesterItem],
        courses: [Course],
        classes: [ClassSession],
        attendances: [Attendance],
        tasks: [TaskItem],
        holidays: [HolidayItem] = [],
        exams: [ExamItem] = [],
        attachments: [CourseAttachment] = [],
        syllabusTopics: [SyllabusTopic] = [],
        minAttendanceGoal: Int? = nil
    ) throws {
        try engine.transaction {
            try clearDomainTablesInTransaction()
            
            let validSemesterIds = Set(semesters.map { $0.id })
            for sem in semesters {
                try semesterDao.upsert(sem)
            }
            
            var validCourseIds = Set<String>()
            for var course in courses {
                if let sid = course.semesterId, !validSemesterIds.contains(sid) {
                    course.semesterId = nil
                }
                try courseDao.upsert(course)
                validCourseIds.insert(course.id)
            }
            
            let courseSemesters = Dictionary(
                courses.compactMap { c in c.semesterId.map { (c.id, $0) } },
                uniquingKeysWith: { first, _ in first }
            )
            var validClassIds = Set<String>()
            for var session in classes {
                guard validCourseIds.contains(session.courseId) else { continue }
                if let sid = session.semesterId, !validSemesterIds.contains(sid) {
                    session.semesterId = nil
                }
                if session.semesterId == nil {
                    session.semesterId = courseSemesters[session.courseId]
                }
                try classSessionDao.upsert(session)
                validClassIds.insert(session.id)
            }
            
            for var att in attendances {
                guard validCourseIds.contains(att.courseId) else { continue }
                if !validClassIds.contains(att.classId) {
                    att.classId = "manual"
                }
                let trimmedTs = att.markedAt.trimmingCharacters(in: .whitespacesAndNewlines)
                if let numeric = Double(trimmedTs), !trimmedTs.isEmpty {
                    let secs = numeric > 10_000_000_000 ? numeric / 1000.0 : numeric
                    att.markedAt = ClassSession.isoTimestamp(for: Date(timeIntervalSince1970: secs))
                } else if trimmedTs.isEmpty {
                    att.markedAt = ClassSession.isoTimestamp()
                }
                try attendanceDao.insert(att)
            }
            
            for var task in tasks {
                if let cid = task.courseId, !validCourseIds.contains(cid) {
                    task.courseId = nil
                }
                if let sid = task.semesterId, !validSemesterIds.contains(sid) {
                    task.semesterId = nil
                }
                if task.semesterId == nil, let cid = task.courseId {
                    task.semesterId = courseSemesters[cid]
                }
                try taskDao.upsert(task)
            }
            
            for holiday in holidays {
                try holidayDao.upsert(holiday)
            }
            
            for var exam in exams {
                if let cid = exam.courseId, !validCourseIds.contains(cid) {
                    exam.courseId = nil
                }
                if let sid = exam.semesterId, !validSemesterIds.contains(sid) {
                    exam.semesterId = nil
                }
                if exam.semesterId == nil, let cid = exam.courseId {
                    exam.semesterId = courseSemesters[cid]
                }
                try examDao.upsert(exam)
            }
            
            for att in attachments {
                guard validCourseIds.contains(att.courseId) else { continue }
                try attachmentDao.upsert(att)
            }

            for topic in syllabusTopics {
                guard validCourseIds.contains(topic.courseId) else { continue }
                try syllabusTopicDao.upsert(topic)
            }
            
            if let goal = minAttendanceGoal {
                try settingsDao.setInt(SettingsDao.Keys.minAttendanceGoal, value: goal)
            }
            try settingsDao.setBool(SettingsDao.Keys.hasInitializedDB, value: true)
        }
    }
    
    // MARK: - Unified Backup & Export (iOS + Android Interoperable)
    
    public func exportSnapshot() throws -> DatabaseSnapshot {
        DatabaseSnapshot(
            semesters: try semesterDao.getAll(),
            courses: try courseDao.getAll(),
            classes: try classSessionDao.getAll(),
            attendances: try attendanceDao.getAll(),
            tasks: try taskDao.getAll(),
            exams: try examDao.getAll(),
            holidays: try holidayDao.getAll(),
            attachments: try attachmentDao.getAll(),
            syllabusTopics: try syllabusTopicDao.getAll(),
            minAttendanceGoal: try settingsDao.getInt(SettingsDao.Keys.minAttendanceGoal, default: 75)
        )
    }
    
    public func exportJSON() throws -> String {
        let snapshot = try exportSnapshot()
        let payload = AndroidMinifiedBackupData(
            sem: snapshot.semesters,
            crs: snapshot.courses,
            cls: snapshot.classes,
            att: snapshot.attendances,
            tsk: snapshot.tasks,
            hol: snapshot.holidays,
            exm: snapshot.exams,
            syl: snapshot.syllabusTopics ?? [],
            attachments: snapshot.attachments ?? [],
            minAttendanceGoal: snapshot.minAttendanceGoal
        )
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys]
        let payloadData = try encoder.encode(payload)
        guard let dataObj = try JSONSerialization.jsonObject(with: payloadData) as? [String: Any] else {
            throw BackupImportError.invalidEncoding
        }
        let normalized = Self.canonicalJSONString(dataObj)
        let checksum = Self.sha256Hex(normalized)
        let wrapper: [String: Any] = [
            "metadata": [
                "schemaVersion": "1.0",
                "appVersion": "1.0.0",
                "exportedAt": Int64(Date().timeIntervalSince1970 * 1000)
            ],
            "checksum": checksum,
            "data": dataObj
        ]
        let data = try JSONSerialization.data(withJSONObject: wrapper, options: [.prettyPrinted, .sortedKeys])
        guard let text = String(data: data, encoding: .utf8) else {
            throw BackupImportError.invalidEncoding
        }
        return text
    }
    
    public func importJSON(_ input: String, sharedSemesterOnly: Bool = false) throws {
        let rawText = try decompressQRPayloadIfNeeded(input)
        guard let data = rawText.data(using: .utf8) else {
            throw BackupImportError.invalidEncoding
        }
        
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw BackupImportError.unrecognizedFormat
        }
        
        let decoder = JSONDecoder()
        
        // 1. Android Unified Backup format: { metadata, checksum, data: { sem, crs, cls, att, tsk, hol, exm, syl, ... } }
        if root["metadata"] != nil, let checksum = root["checksum"] as? String, let dataObj = root["data"] {
            guard !sharedSemesterOnly else { throw BackupImportError.unrecognizedFormat }
            let normalized = Self.canonicalJSONString(dataObj)
            let calculated = Self.sha256Hex(normalized)
            guard checksum.lowercased() == calculated.lowercased() else {
                throw BackupImportError.checksumMismatch
            }
            let payloadData = try JSONSerialization.data(withJSONObject: dataObj)
            let payload = try decoder.decode(AndroidMinifiedBackupData.self, from: payloadData)
            try restoreBackup(
                semesters: payload.sem,
                courses: payload.crs,
                classes: payload.cls,
                attendances: payload.att,
                tasks: payload.tsk,
                holidays: payload.hol ?? [],
                exams: payload.exm ?? [],
                attachments: payload.attachments ?? [],
                syllabusTopics: payload.syl ?? [],
                minAttendanceGoal: payload.minAttendanceGoal
            )
            return
        }
        
        // 2. Android V2 Compact QR Array Format: { v: 2, s: [...], c: [...], cl: [...] }
        if let version = root["v"] as? Int, version == 2,
           let sArr = root["s"] as? [Any],
           let cArr = root["c"] as? [[Any]],
           let clArr = root["cl"] as? [[Any]] {
            let semId = UUID().uuidString
            let semName = (sArr.count > 0 ? sArr[0] as? String : nil) ?? "Imported Semester"
            let semStart = (sArr.count > 1 ? sArr[1] as? String : nil) ?? ClassSession.dateString(for: Date())
            let semEnd = (sArr.count > 2 ? sArr[2] as? String : nil)
                ?? ClassSession.dateString(for: Calendar.current.date(byAdding: .month, value: 4, to: Date()) ?? Date())
            let semester = SemesterItem(id: semId, name: semName, startDate: semStart, endDate: semEnd, isActive: true)
            
            var courses: [Course] = []
            for (idx, item) in cArr.enumerated() {
                let cId = UUID().uuidString
                let name = (item.count > 0 ? item[0] as? String : nil) ?? "Course \(idx + 1)"
                let short = (item.count > 1 ? item[1] as? String : nil) ?? ""
                let prof = (item.count > 2 ? item[2] as? String : nil) ?? ""
                let credits = (item.count > 3 ? (item[3] as? NSNumber)?.intValue : nil) ?? 3
                let room = (item.count > 4 ? item[4] as? String : nil) ?? ""
                let color = (item.count > 5 ? item[5] as? String : nil) ?? "#0088FF"
                courses.append(Course(id: cId, name: name, shortName: short, professor: prof, credits: credits, room: room, colorHex: color, semesterId: semId))
            }
            
            var sessions: [ClassSession] = []
            for item in clArr {
                let cIdx = (item.count > 0 ? (item[0] as? NSNumber)?.intValue : nil) ?? 0
                guard courses.indices.contains(cIdx) else { continue }
                let targetCourseId = courses[cIdx].id
                let day = (item.count > 1 ? item[1] as? String : nil) ?? "monday"
                let start = (item.count > 2 ? item[2] as? String : nil) ?? "09:00"
                let end = (item.count > 3 ? item[3] as? String : nil) ?? "10:00"
                let rawRoom = item.count > 4 ? (item[4] as? String) : nil
                let room = (rawRoom?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty == false) ? rawRoom : nil
                sessions.append(ClassSession(id: UUID().uuidString, courseId: targetCourseId, dayOfWeek: day, startTime: start, endTime: end, room: room, semesterId: semId))
            }
            
            _ = try importSharedSemester(semester: semester, courses: courses, classes: sessions)
            return
        }
        
        // 3. Android V1 Compact Object QR Format: { s: {...}, c: [...], cl: [...] }
        if let sObj = root["s"] as? [String: Any],
           let cArr = root["c"] as? [[String: Any]],
           let clArr = root["cl"] as? [[String: Any]] {
            let semId = UUID().uuidString
            let semName = (sObj["n"] as? String) ?? "Imported Semester"
            let semStart = (sObj["sd"] as? String) ?? ClassSession.dateString(for: Date())
            let semEnd = (sObj["ed"] as? String) ?? ClassSession.dateString(for: Calendar.current.date(byAdding: .month, value: 4, to: Date()) ?? Date())
            let semester = SemesterItem(id: semId, name: semName, startDate: semStart, endDate: semEnd, isActive: true)
            
            var idMap: [String: String] = [:]
            var courses: [Course] = []
            for item in cArr {
                let oldId = (item["id"] as? String) ?? UUID().uuidString
                let newId = UUID().uuidString
                idMap[oldId] = newId
                courses.append(Course(
                    id: newId,
                    name: (item["n"] as? String) ?? "Course",
                    shortName: (item["sn"] as? String) ?? "",
                    professor: (item["p"] as? String) ?? "",
                    credits: (item["cr"] as? NSNumber)?.intValue ?? 3,
                    room: (item["r"] as? String) ?? "",
                    colorHex: (item["co"] as? String) ?? "#0088FF",
                    semesterId: semId
                ))
            }
            
            var sessions: [ClassSession] = []
            for item in clArr {
                let oldCourseId = (item["ci"] as? String) ?? ""
                guard let mappedId = idMap[oldCourseId], !mappedId.isEmpty else { continue }
                let rawRoom = item["r"] as? String
                let room = (rawRoom?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty == false) ? rawRoom : nil
                sessions.append(ClassSession(
                    id: UUID().uuidString,
                    courseId: mappedId,
                    dayOfWeek: (item["d"] as? String) ?? "monday",
                    startTime: (item["st"] as? String) ?? "09:00",
                    endTime: (item["et"] as? String) ?? "10:00",
                    room: room,
                    semesterId: semId
                ))
            }
            
            _ = try importSharedSemester(semester: semester, courses: courses, classes: sessions)
            return
        }
        
        // 4. Native iOS DatabaseSnapshot JSON
        if root["courses"] != nil || root["semesters"] != nil || root["classes"] != nil || root["tasks"] != nil || root["exams"] != nil {
            guard !sharedSemesterOnly else { throw BackupImportError.unrecognizedFormat }
            let snapshot = try decoder.decode(DatabaseSnapshot.self, from: data)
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
            return
        }
        
        throw BackupImportError.unrecognizedFormat
    }
    
    // MARK: - Canonical JSON & Checksum / QR Decompression
    
    public static func sha256Hex(_ string: String) -> String {
        let digest = SHA256.hash(data: Data(string.utf8))
        return digest.map { String(format: "%02x", $0) }.joined()
    }
    
    static func canonicalJSONString(_ value: Any) -> String {
        if let dict = value as? [String: Any] {
            let keys = dict.keys.sorted()
            let pairs = keys.map { key -> String in
                let escapedKey = escapeJSONString(key)
                return "\"\(escapedKey)\":\(canonicalJSONString(dict[key] ?? NSNull()))"
            }
            return "{\(pairs.joined(separator: ","))}"
        } else if let arr = value as? [Any] {
            return "[\(arr.map { canonicalJSONString($0) }.joined(separator: ","))]"
        } else if let str = value as? String {
            return "\"\(escapeJSONString(str))\""
        } else if let num = value as? NSNumber {
            if CFGetTypeID(num) == CFBooleanGetTypeID() {
                return num.boolValue ? "true" : "false"
            }
            return canonicalizeNumber(num)
        } else {
            return "null"
        }
    }

    /// Formats numbers matching Android BigDecimal.stripTrailingZeros() semantics without Double truncation for >2^53 ints.
    private static func canonicalizeNumber(_ num: NSNumber) -> String {
        if !CFNumberIsFloatType(num) {
            let objCType = UInt8(bitPattern: num.objCType.pointee)
            if objCType == UInt8(ascii: "Q") || objCType == UInt8(ascii: "I") || objCType == UInt8(ascii: "S") || objCType == UInt8(ascii: "C") || objCType == UInt8(ascii: "L") {
                if num.uint64Value > UInt64(Int64.max) {
                    return String(num.uint64Value)
                }
            }
            return String(num.int64Value)
        }
        let dec = num.decimalValue
        if dec.isNaN { return "null" }
        var rounded = Decimal()
        var copy = dec
        NSDecimalRound(&rounded, &copy, 0, .plain)
        if rounded == dec {
            return NSDecimalNumber(decimal: rounded).stringValue
        }
        return num.stringValue
    }
    
    private static func escapeJSONString(_ s: String) -> String {
        var result = ""
        result.reserveCapacity(s.count)
        for scalar in s.unicodeScalars {
            switch scalar.value {
            case 0x5C: result += "\\\\"
            case 0x22: result += "\\\""
            case 0x08: result += "\\b"
            case 0x0C: result += "\\f"
            case 0x0A: result += "\\n"
            case 0x0D: result += "\\r"
            case 0x09: result += "\\t"
            case 0x00...0x1F:
                result += String(format: "\\u%04x", scalar.value)
            default:
                result.unicodeScalars.append(scalar)
            }
        }
        return result
    }
    
    private func decompressQRPayloadIfNeeded(_ payload: String) throws -> String {
        let trimmed = payload.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.hasPrefix("CF1:") else {
            return trimmed
        }
        let encoded = String(trimmed.dropFirst(4))
            .replacingOccurrences(of: "-", with: "+")
            .replacingOccurrences(of: "_", with: "/")
        let remainder = encoded.count % 4
        let padded = remainder == 0 ? encoded : encoded + String(repeating: "=", count: 4 - remainder)
        guard let compressed = Data(base64Encoded: padded) else {
            throw BackupImportError.invalidBase64
        }
        let decompressed = try Self.gunzip(compressed)
        guard let text = String(data: decompressed, encoding: .utf8) else {
            throw BackupImportError.invalidEncoding
        }
        return text
    }
    
    /// RFC 1952 GZIP decompression via zlib (`windowBits = 31`), verifying CRC32 & ISIZE trailers with a 16 MB cap.
    private static func gunzip(_ data: Data) throws -> Data {
        guard data.count >= 18,
              data[data.startIndex] == 0x1f,
              data[data.index(after: data.startIndex)] == 0x8b else {
            throw BackupImportError.corruptedCompressedPayload
        }

        var stream = z_stream()
        let initRc = inflateInit2_(&stream, 31, ZLIB_VERSION, Int32(MemoryLayout<z_stream>.size))
        guard initRc == Z_OK else {
            throw BackupImportError.corruptedCompressedPayload
        }
        defer { inflateEnd(&stream) }

        let chunkSize = 65_536
        let maxOutputBytes = 16 * 1024 * 1024
        var chunk = [UInt8](repeating: 0, count: chunkSize)
        var output = Data()

        try data.withUnsafeBytes { rawBuffer in
            guard let baseAddress = rawBuffer.bindMemory(to: UInt8.self).baseAddress else {
                throw BackupImportError.corruptedCompressedPayload
            }
            guard data.count <= Int(UInt32.max) else {
                throw BackupImportError.payloadTooLarge
            }
            stream.next_in = UnsafeMutablePointer(mutating: baseAddress)
            stream.avail_in = uInt(data.count)

            while true {
                var produced = 0
                let status: Int32 = chunk.withUnsafeMutableBufferPointer { dst in
                    stream.next_out = dst.baseAddress
                    stream.avail_out = uInt(chunkSize)
                    let rc = inflate(&stream, Z_NO_FLUSH)
                    produced = chunkSize - Int(stream.avail_out)
                    return rc
                }

                if produced > 0 {
                    if output.count + produced > maxOutputBytes {
                        throw BackupImportError.payloadTooLarge
                    }
                    output.append(contentsOf: chunk[0..<produced])
                }

                if status == Z_STREAM_END {
                    return
                }
                if status != Z_OK {
                    throw BackupImportError.corruptedCompressedPayload
                }
                if produced == 0 && stream.avail_in == 0 {
                    throw BackupImportError.corruptedCompressedPayload
                }
            }
        }

        guard !output.isEmpty else {
            throw BackupImportError.corruptedCompressedPayload
        }
        return output
    }
}

private struct AndroidMinifiedBackupData: Codable {
    let sem: [SemesterItem]
    let crs: [Course]
    let cls: [ClassSession]
    let att: [Attendance]
    let tsk: [TaskItem]
    let hol: [HolidayItem]?
    let exm: [ExamItem]?
    let syl: [SyllabusTopic]?
    let attachments: [CourseAttachment]?
    let minAttendanceGoal: Int?
}

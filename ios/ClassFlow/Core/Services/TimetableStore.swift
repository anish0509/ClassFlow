import Foundation
import SwiftUI

@MainActor
public final class TimetableStore: ObservableObject {
    public static let shared = TimetableStore(syncSystemIntegrations: true, preloadAsync: true)
    
    public let database: TimetableDatabase
    let syncSystemIntegrations: Bool
    var hasCompletedInit: Bool = false
    var syncDebounceTask: Task<Void, Never>? = nil
    var autoBackupTask: Task<Void, Never>? = nil
    var hasLoadedGeminiKey: Bool = false
    @Published public private(set) var isInitialLoadComplete: Bool = false
    
    @Published public var semesters: [SemesterItem] = []
    @Published public var allCourses: [Course] = []
    @Published public var courses: [Course] = []
    @Published public var allClasses: [ClassSession] = []
    @Published public var classes: [ClassSession] = []
    @Published public var attendances: [Attendance] = []
    @Published public var allTasks: [TaskItem] = []
    @Published public var tasks: [TaskItem] = []
    @Published public var allExams: [ExamItem] = []
    @Published public var exams: [ExamItem] = []
    @Published public var holidays: [HolidayItem] = []
    @Published public var attachments: [CourseAttachment] = []
    @Published public var syllabusTopics: [SyllabusTopic] = []
    
    @Published public var minAttendanceGoal: Int = 75
    @Published public var notificationsEnabled: Bool = true
    @Published public var classReminderBuffer: Int = 10
    @Published public var taskReminderEnabled: Bool = true
    @Published public var taskReminderBuffer: Int = 30
    @Published public var examReminderEnabled: Bool = true
    @Published public var dailyDigestEnabled: Bool = false
    @Published public var dailyDigestHour: Int = 7
    @Published public var dailyDigestMinute: Int = 30
    @Published public var liveActivityEnabled: Bool = true
    @Published public var autoBackupEnabled: Bool = true
    @Published public var autoBackupFolderName: String? = nil
    @Published public var lastAutoBackupAt: TimeInterval = 0
    @Published public var recentRooms: [String] = []
    @Published public var geminiApiKey: String? = nil
    @Published public var geminiModel: String = "gemini-2.5-flash"
    @Published public var lastErrorMessage: String? = nil
    
    private struct DatabaseHydrationSnapshot: Sendable {
        let semesters: [SemesterItem]
        let allCourses: [Course]
        let courses: [Course]
        let allClasses: [ClassSession]
        let classes: [ClassSession]
        let attendances: [Attendance]
        let allTasks: [TaskItem]
        let tasks: [TaskItem]
        let allExams: [ExamItem]
        let exams: [ExamItem]
        let holidays: [HolidayItem]
        let attachments: [CourseAttachment]
        let syllabusTopics: [SyllabusTopic]
        let minAttendanceGoal: Int
        let notificationsEnabled: Bool
        let classReminderBuffer: Int
        let taskReminderEnabled: Bool
        let taskReminderBuffer: Int
        let examReminderEnabled: Bool
        let dailyDigestEnabled: Bool
        let dailyDigestHour: Int
        let dailyDigestMinute: Int
        let liveActivityEnabled: Bool
        let autoBackupEnabled: Bool
        let autoBackupFolderName: String?
        let lastAutoBackupAt: TimeInterval
        let recentRooms: [String]
        let loadedGeminiKey: Bool
        let geminiApiKey: String?
        let geminiModel: String
        let startupWarningMessage: String?
    }

    public init(
        database: TimetableDatabase = .shared,
        syncSystemIntegrations: Bool = false,
        preloadAsync: Bool = false
    ) {
        self.database = database
        self.syncSystemIntegrations = syncSystemIntegrations
        if preloadAsync {
            let db = database
            Task.detached(priority: .userInitiated) { [weak self] in
                do {
                    let snapshot = try Self.fetchHydrationSnapshot(from: db, loadGeminiKey: true)
                    await MainActor.run { [weak self] in
                        guard let self else { return }
                        self.applyHydrationSnapshot(snapshot)
                        self.hasCompletedInit = true
                        self.isInitialLoadComplete = true
                        if self.syncSystemIntegrations {
                            self.syncExternalIntegrations()
                        }
                    }
                } catch {
                    await MainActor.run { [weak self] in
                        guard let self else { return }
                        self.lastErrorMessage = error.localizedDescription
                        self.hasCompletedInit = true
                        self.isInitialLoadComplete = true
                        print("ClassFlow SQLite Async Init Error: \(error)")
                    }
                }
            }
        } else {
            reloadFromDatabase()
            self.hasCompletedInit = true
            self.isInitialLoadComplete = true
            if syncSystemIntegrations {
                DispatchQueue.main.async { [weak self] in
                    self?.syncExternalIntegrations()
                }
            }
        }
    }
    
    // MARK: - Reload & Sync From SQLite

    private nonisolated static func fetchHydrationSnapshot(
        from database: TimetableDatabase,
        loadGeminiKey: Bool
    ) throws -> DatabaseHydrationSnapshot {
        let loadedSemesters = try database.semesterDao.getAll()
        let activeSemId = loadedSemesters.first(where: { $0.isActive })?.id ?? loadedSemesters.first?.id

        let loadedCourses = try database.courseDao.getAll()
        let courseSemesterById = Dictionary(
            loadedCourses.compactMap { c in c.semesterId.map { (c.id, $0) } },
            uniquingKeysWith: { first, _ in first }
        )
        let loadedClasses = try database.classSessionDao.getAll()
        let loadedAttendances = try database.attendanceDao.getAll()
        let loadedTasks = try database.taskDao.getAll()
        let loadedExams = try database.examDao.getAll()

        let activeCourses = activeSemId.map { semId in
            loadedCourses.filter { $0.semesterId == semId }
        } ?? loadedCourses

        let activeClasses = activeSemId.map { semId in
            loadedClasses.filter { cl in
                cl.semesterId == semId || (cl.semesterId == nil && courseSemesterById[cl.courseId] == semId)
            }
        } ?? loadedClasses

        let activeTasks = activeSemId.map { semId in
            loadedTasks.filter { t in
                t.semesterId == semId || (t.semesterId == nil && (t.courseId == nil || t.courseId.flatMap { courseSemesterById[$0] } == semId))
            }
        } ?? loadedTasks

        let activeExams = activeSemId.map { semId in
            loadedExams.filter { e in
                e.semesterId == semId || (e.semesterId == nil && (e.courseId == nil || e.courseId.flatMap { courseSemesterById[$0] } == semId))
            }
        } ?? loadedExams

        let holidays = try database.holidayDao.getAll()
        let attachments = try database.attachmentDao.getAll()
        let syllabusTopics = try database.syllabusTopicDao.getAll()

        let minAttendanceGoal = try database.settingsDao.getInt(SettingsDao.Keys.minAttendanceGoal, default: 75)
        let notificationsEnabled = try database.settingsDao.getBool(SettingsDao.Keys.notificationsEnabled, default: true)
        let classReminderBuffer = try database.settingsDao.getInt(SettingsDao.Keys.classReminderBuffer, default: 10)
        let taskReminderEnabled = try database.settingsDao.getBool(SettingsDao.Keys.taskReminderEnabled, default: true)
        let taskReminderBuffer = try database.settingsDao.getInt(SettingsDao.Keys.taskReminderBuffer, default: 30)
        let examReminderEnabled = try database.settingsDao.getBool(SettingsDao.Keys.examReminderEnabled, default: true)
        let dailyDigestEnabled = try database.settingsDao.getBool(SettingsDao.Keys.dailyDigestEnabled, default: false)
        let dailyDigestHour = try database.settingsDao.getInt(SettingsDao.Keys.dailyDigestHour, default: 7)
        let dailyDigestMinute = try database.settingsDao.getInt(SettingsDao.Keys.dailyDigestMinute, default: 30)
        let liveActivityEnabled = try database.settingsDao.getBool(SettingsDao.Keys.liveActivityEnabled, default: true)
        let autoBackupEnabled = try database.settingsDao.getBool(SettingsDao.Keys.autoBackupEnabled, default: true)
        let autoBackupFolderName = try database.settingsDao.getString(SettingsDao.Keys.autoBackupFolderName)
        let lastBackupTs: TimeInterval
        if let lastTsStr = try database.settingsDao.getString(SettingsDao.Keys.lastAutoBackupAt),
           let ts = TimeInterval(lastTsStr) {
            lastBackupTs = ts
        } else {
            lastBackupTs = 0
        }
        let recentRooms = try database.settingsDao.getStringList(SettingsDao.Keys.recentRooms)

        var resolvedKey: String? = nil
        if loadGeminiKey {
            if let keychainKey = KeychainStore.getString(forKey: SettingsDao.Keys.geminiApiKey), !keychainKey.isEmpty {
                resolvedKey = keychainKey
                try? database.settingsDao.remove(SettingsDao.Keys.geminiApiKey)
            } else if let legacySqlKey = try database.settingsDao.getString(SettingsDao.Keys.geminiApiKey), !legacySqlKey.isEmpty {
                KeychainStore.setString(legacySqlKey, forKey: SettingsDao.Keys.geminiApiKey)
                try? database.settingsDao.remove(SettingsDao.Keys.geminiApiKey)
                resolvedKey = legacySqlKey
            }
        }

        let geminiModel = (try database.settingsDao.getString(SettingsDao.Keys.geminiModel)) ?? "gemini-2.5-flash"

        return DatabaseHydrationSnapshot(
            semesters: loadedSemesters,
            allCourses: loadedCourses,
            courses: activeCourses,
            allClasses: loadedClasses,
            classes: activeClasses,
            attendances: loadedAttendances,
            allTasks: loadedTasks,
            tasks: activeTasks,
            allExams: loadedExams,
            exams: activeExams,
            holidays: holidays,
            attachments: attachments,
            syllabusTopics: syllabusTopics,
            minAttendanceGoal: minAttendanceGoal,
            notificationsEnabled: notificationsEnabled,
            classReminderBuffer: classReminderBuffer,
            taskReminderEnabled: taskReminderEnabled,
            taskReminderBuffer: taskReminderBuffer,
            examReminderEnabled: examReminderEnabled,
            dailyDigestEnabled: dailyDigestEnabled,
            dailyDigestHour: dailyDigestHour,
            dailyDigestMinute: dailyDigestMinute,
            liveActivityEnabled: liveActivityEnabled,
            autoBackupEnabled: autoBackupEnabled,
            autoBackupFolderName: autoBackupFolderName,
            lastAutoBackupAt: lastBackupTs,
            recentRooms: recentRooms,
            loadedGeminiKey: loadGeminiKey,
            geminiApiKey: resolvedKey,
            geminiModel: geminiModel,
            startupWarningMessage: database.startupWarningMessage
        )
    }

    private func applyHydrationSnapshot(_ snapshot: DatabaseHydrationSnapshot) {
        self.semesters = snapshot.semesters
        self.allCourses = snapshot.allCourses
        self.courses = snapshot.courses
        self.allClasses = snapshot.allClasses
        self.classes = snapshot.classes
        self.attendances = snapshot.attendances
        self.allTasks = snapshot.allTasks
        self.tasks = snapshot.tasks
        self.allExams = snapshot.allExams
        self.exams = snapshot.exams
        self.holidays = snapshot.holidays
        self.attachments = snapshot.attachments
        self.syllabusTopics = snapshot.syllabusTopics
        self.minAttendanceGoal = snapshot.minAttendanceGoal
        self.notificationsEnabled = snapshot.notificationsEnabled
        self.classReminderBuffer = snapshot.classReminderBuffer
        self.taskReminderEnabled = snapshot.taskReminderEnabled
        self.taskReminderBuffer = snapshot.taskReminderBuffer
        self.examReminderEnabled = snapshot.examReminderEnabled
        self.dailyDigestEnabled = snapshot.dailyDigestEnabled
        self.dailyDigestHour = snapshot.dailyDigestHour
        self.dailyDigestMinute = snapshot.dailyDigestMinute
        self.liveActivityEnabled = snapshot.liveActivityEnabled
        self.autoBackupEnabled = snapshot.autoBackupEnabled
        self.autoBackupFolderName = snapshot.autoBackupFolderName
        self.lastAutoBackupAt = snapshot.lastAutoBackupAt
        self.recentRooms = snapshot.recentRooms
        if snapshot.loadedGeminiKey {
            self.hasLoadedGeminiKey = true
            self.geminiApiKey = snapshot.geminiApiKey
        }
        self.geminiModel = snapshot.geminiModel
        self.lastErrorMessage = snapshot.startupWarningMessage
    }

    public func reloadFromDatabase() {
        do {
            let snapshot = try Self.fetchHydrationSnapshot(from: database, loadGeminiKey: !hasLoadedGeminiKey)
            applyHydrationSnapshot(snapshot)
            if syncSystemIntegrations && hasCompletedInit {
                scheduleDebouncedSync()
            }
        } catch {
            self.lastErrorMessage = error.localizedDescription
            print("ClassFlow SQLite Reload Error: \(error)")
        }
    }
    
    /// Persists current preference values directly to SQLite (kept for API compatibility with callers).
    public func saveToDisk() {
        do {
            try database.settingsDao.setInt(SettingsDao.Keys.minAttendanceGoal, value: minAttendanceGoal)
            try database.settingsDao.setBool(SettingsDao.Keys.notificationsEnabled, value: notificationsEnabled)
            try database.settingsDao.setInt(SettingsDao.Keys.classReminderBuffer, value: classReminderBuffer)
            try database.settingsDao.setBool(SettingsDao.Keys.taskReminderEnabled, value: taskReminderEnabled)
            try database.settingsDao.setInt(SettingsDao.Keys.taskReminderBuffer, value: taskReminderBuffer)
            try database.settingsDao.setBool(SettingsDao.Keys.examReminderEnabled, value: examReminderEnabled)
            try database.settingsDao.setBool(SettingsDao.Keys.dailyDigestEnabled, value: dailyDigestEnabled)
            try database.settingsDao.setInt(SettingsDao.Keys.dailyDigestHour, value: dailyDigestHour)
            try database.settingsDao.setInt(SettingsDao.Keys.dailyDigestMinute, value: dailyDigestMinute)
            try database.settingsDao.setBool(SettingsDao.Keys.liveActivityEnabled, value: liveActivityEnabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            self.lastErrorMessage = error.localizedDescription
        }
    }
}

import Foundation
import SwiftUI

@MainActor
public final class TimetableStore: ObservableObject {
    public static let shared = TimetableStore(syncSystemIntegrations: true, preloadAsync: true)
    
    public let database: TimetableDatabase
    private let syncSystemIntegrations: Bool
    private var hasCompletedInit: Bool = false
    private var syncDebounceTask: Task<Void, Never>? = nil
    private var autoBackupTask: Task<Void, Never>? = nil
    private var hasLoadedGeminiKey: Bool = false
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
    
    // MARK: - Query Methods
    
    public func course(for id: String) -> Course? {
        allCourses.first(where: { $0.id == id }) ?? (try? database.courseDao.getById(id))
    }
    
    public func sessions(for day: String) -> [ClassSession] {
        let normalized = ClassSession.normalizeDay(day)
        return classes.filter { ClassSession.normalizeDay($0.dayOfWeek) == normalized }
            .sorted { $0.startMinutes < $1.startMinutes }
    }
    
    public func sessions(forDate date: Date) -> [ClassSession] {
        let dateStr = ClassSession.dateString(for: date)
        let targetDayName = ClassSession.dayName(for: date)
        
        let shiftedAwayClassIds = Set(
            attendances
                .filter { $0.date == dateStr && ($0.status == .shifted || $0.shiftedToDate != nil) }
                .map { $0.classId }
        )
        
        let regularSessions = classes.filter { session in
            guard !shiftedAwayClassIds.contains(session.id) else { return false }
            return session.isActive(on: date)
        }
        
        var seenShiftedIds = Set<String>()
        let shiftedToSessions: [ClassSession] = attendances
            .sorted { $0.markedAt > $1.markedAt }
            .compactMap { att in
                guard att.shiftedToDate == dateStr,
                      (att.status == .shifted || att.date == dateStr) else { return nil }
                guard seenShiftedIds.insert(att.classId).inserted else { return nil }
                guard let original = classes.first(where: { $0.id == att.classId }) else { return nil }
                return ClassSession(
                    id: original.id,
                    courseId: original.courseId,
                    dayOfWeek: targetDayName,
                    startTime: att.shiftedStartTime ?? original.startTime,
                    endTime: att.shiftedEndTime ?? original.endTime,
                    room: att.shiftedRoom ?? original.room,
                    semesterId: original.semesterId,
                    buildingBlock: original.buildingBlock,
                    floor: original.floor,
                    isExtra: true,
                    extraDate: dateStr,
                    repeatMode: "once"
                )
            }
        
        var dedupedById: [String: ClassSession] = [:]
        for s in regularSessions {
            dedupedById[s.id] = s
        }
        for s in shiftedToSessions {
            dedupedById[s.id] = s
        }
        return dedupedById.values.sorted { $0.startMinutes < $1.startMinutes }
    }
    
    /// Original scheduled sessions that have been shifted away from `date` to another date.
    public func shiftedAwayRecords(forDate date: Date) -> [(session: ClassSession, record: Attendance)] {
        let dateStr = ClassSession.dateString(for: date)
        return attendances.compactMap { att in
            guard att.date == dateStr,
                  att.status == .shifted,
                  let destination = att.shiftedToDate,
                  destination != dateStr,
                  let original = classes.first(where: { $0.id == att.classId }) else {
                return nil
            }
            return (original, att)
        }
        .sorted { $0.session.startMinutes < $1.session.startMinutes }
    }
    
    /// Returns the originating shift record if `classId` was shifted TO `dateStr`.
    public func shiftInRecord(for classId: String, onDate dateStr: String) -> Attendance? {
        attendances.first {
            $0.classId == classId &&
            $0.shiftedToDate == dateStr &&
            ($0.status == .shifted || $0.date == dateStr)
        }
    }
    
    public func activeSemester() -> SemesterItem? {
        semesters.first(where: { $0.isActive }) ?? semesters.first
    }
    
    public func holiday(for date: String) -> HolidayItem? {
        holidays.first(where: { $0.date == date })
    }
    
    public func isAcademicHoliday(date: String) -> Bool {
        holidays.contains(where: { $0.date == date && $0.isAcademic })
    }
    
    public func attendanceRecord(for classId: String, courseId: String? = nil, date: String) -> Attendance? {
        if classId == "manual" || classId == "unknown" || classId.isEmpty {
            if let courseId {
                return attendances.first(where: { $0.classId == "manual" && $0.courseId == courseId && $0.date == date })
            }
            return attendances.first(where: { $0.classId == "manual" && $0.date == date })
        }
        return attendances.first(where: { $0.classId == classId && $0.date == date })
    }
    
    public func attendanceRecords(for courseId: String) -> [Attendance] {
        attendances.filter { $0.courseId == courseId }
    }
    
    public func attachments(for courseId: String) -> [CourseAttachment] {
        attachments.filter { $0.courseId == courseId }
    }
    
    public func tasks(for courseId: String) -> [TaskItem] {
        tasks.filter { $0.courseId == courseId }
    }
    
    public func exams(for courseId: String) -> [ExamItem] {
        exams.filter { $0.courseId == courseId }
    }

    public func syllabusTopics(for courseId: String) -> [SyllabusTopic] {
        syllabusTopics
            .filter { $0.courseId == courseId }
            .sorted { lhs, rhs in
                if lhs.sortOrder != rhs.sortOrder { return lhs.sortOrder < rhs.sortOrder }
                if lhs.unitTitle != rhs.unitTitle { return lhs.unitTitle < rhs.unitTitle }
                return lhs.topicTitle < rhs.topicTitle
            }
    }

    public func syllabusCompletion(for courseId: String) -> (completed: Int, total: Int, percentage: Double) {
        let items = syllabusTopics(for: courseId)
        guard !items.isEmpty else { return (0, 0, 0) }
        let done = items.filter { $0.isCompleted }.count
        return (done, items.count, (Double(done) / Double(items.count)) * 100.0)
    }

    public func tasks(forDate date: Date) -> [TaskItem] {
        let dateStr = ClassSession.dateString(for: date)
        return tasks
            .filter { $0.dueDate == dateStr }
            .sorted { lhs, rhs in
                if lhs.status != rhs.status {
                    return lhs.status == .pending
                }
                let lhsMins = lhs.dueMinutes ?? Int.max
                let rhsMins = rhs.dueMinutes ?? Int.max
                if lhsMins != rhsMins {
                    return lhsMins < rhsMins
                }
                let lhsPri = Self.priorityWeight(lhs.priority)
                let rhsPri = Self.priorityWeight(rhs.priority)
                if lhsPri != rhsPri {
                    return lhsPri > rhsPri
                }
                return lhs.title.localizedCaseInsensitiveCompare(rhs.title) == .orderedAscending
            }
    }

    public func exams(forDate date: Date) -> [ExamItem] {
        let dateStr = ClassSession.dateString(for: date)
        return exams
            .filter { $0.examDate == dateStr }
            .sorted { lhs, rhs in
                if lhs.isCompleted != rhs.isCompleted {
                    return !lhs.isCompleted
                }
                if lhs.startMinutes != rhs.startMinutes {
                    return lhs.startMinutes < rhs.startMinutes
                }
                return lhs.title.localizedCaseInsensitiveCompare(rhs.title) == .orderedAscending
            }
    }

    private static func priorityWeight(_ priority: TaskPriority) -> Int {
        switch priority {
        case .high: return 3
        case .medium: return 2
        case .low: return 1
        }
    }
    
    // MARK: - Attendance Statistics & Bunk Calculator
    
    public func attendancePercentage(for courseId: String) -> Double {
        let breakdown = attendanceBreakdown(for: courseId)
        guard breakdown.totalHeld > 0 else { return 100.0 }
        return (Double(breakdown.attended) / Double(breakdown.totalHeld)) * 100.0
    }
    
    public func attendanceBreakdown(for courseId: String) -> (attended: Int, missed: Int, cancelled: Int, totalHeld: Int) {
        let records = attendances.filter { $0.courseId == courseId }
        let attended = records.filter { $0.status == .present }.count
        let missed = records.filter { $0.status == .absent }.count
        let cancelled = records.filter { $0.status == .cancelled || $0.status == .holiday }.count
        return (attended, missed, cancelled, attended + missed)
    }
    
    /// Bunk Calculator (ClassFlow Signature Feature) using exact integer arithmetic to avoid floating-point drift.
    public func bunkForecast(for courseId: String, customTargetGoal: Int? = nil) -> (canBunk: Bool, count: Int, message: String) {
        let rawTarget = customTargetGoal ?? course(for: courseId)?.minAttendanceRequirement ?? minAttendanceGoal
        let targetPct = min(100, max(0, rawTarget))
        let breakdown = attendanceBreakdown(for: courseId)
        let attended = breakdown.attended
        let totalHeld = breakdown.totalHeld
        
        if totalHeld == 0 {
            return (true, 1, "No classes held yet. You are at 100% attendance.")
        }
        
        let currentPct = (Double(attended) / Double(totalHeld)) * 100.0
        
        if attended * 100 >= targetPct * totalHeld {
            let maxBunks = targetPct > 0 ? ((100 * attended - targetPct * totalHeld) / targetPct) : 99
            let safeBunks = max(0, maxBunks)
            let msg = safeBunks > 0
                ? "You can safely miss the next \(safeBunks) class\(safeBunks == 1 ? "" : "es") and remain at or above \(targetPct)%."
                : "You are currently at \(Int(round(currentPct)))%. You cannot miss the next class without falling below \(targetPct)%."
            return (true, safeBunks, msg)
        } else if targetPct >= 100 {
            return (false, 0, "100% requires perfect attendance. No missed classes can recover 100%.")
        } else {
            let numerator = targetPct * totalHeld - 100 * attended
            let denominator = 100 - targetPct
            let needed = denominator > 0 ? ((numerator + denominator - 1) / denominator) : 1
            let safeNeeded = max(1, needed)
            let msg = "Attendance shortage! You must attend the next \(safeNeeded) class\(safeNeeded == 1 ? "" : "es") in a row to reach \(targetPct)%."
            return (false, safeNeeded, msg)
        }
    }
    
    // MARK: - Next Upcoming Class Countdown
    
    public func nextUpcomingClass(for date: Date = Date()) -> (session: ClassSession, course: Course, minutesUntil: Int, isOngoing: Bool)? {
        let calendar = Calendar.current
        let daySessions = sessions(forDate: date)
        let dateStr = ClassSession.dateString(for: date)
        guard !daySessions.isEmpty, !isAcademicHoliday(date: dateStr) else { return nil }
        
        let now = Date()
        let isToday = calendar.isDateInToday(date)
        let currentHour = calendar.component(.hour, from: now)
        let currentMinute = calendar.component(.minute, from: now)
        let currentTotalMins = isToday ? (currentHour * 60 + currentMinute) : -1
        
        for session in daySessions {
            guard session.endMinutes > session.startMinutes else { continue }
            // Skip cancelled, holiday, or shifted-away classes when picking next upcoming class
            if let existing = attendanceRecord(for: session.id, courseId: session.courseId, date: dateStr) {
                if existing.status == .cancelled || existing.status == .holiday {
                    continue
                }
                if existing.status == .shifted && existing.shiftedToDate != dateStr {
                    continue
                }
            }
            if currentTotalMins < session.endMinutes {
                if let course = course(for: session.courseId) {
                    let isOngoing = isToday && currentTotalMins >= session.startMinutes && currentTotalMins < session.endMinutes
                    let diff: Int
                    if isToday {
                        diff = max(0, session.startMinutes - currentTotalMins)
                    } else {
                        let dayStart = calendar.startOfDay(for: date)
                        let sessionStart = calendar.date(byAdding: .minute, value: session.startMinutes, to: dayStart) ?? date
                        diff = max(0, Int(sessionStart.timeIntervalSince(now) / 60.0))
                    }
                    return (session, course, diff, isOngoing)
                }
            }
        }
        return nil
    }
    
    public func nextUpcomingClassToday() -> (session: ClassSession, course: Course, minutesUntil: Int)? {
        if let upcoming = nextUpcomingClass(for: Date()) {
            return (upcoming.session, upcoming.course, upcoming.minutesUntil)
        }
        return nil
    }
    
    // MARK: - CRUD Mutations (SQLite Backed)
    
    public func markAttendance(classId: String, courseId: String, date: String? = nil, status: AttendanceStatus, notes: String? = nil) {
        let targetDate = date ?? ClassSession.dateString(for: Date())
        let resolvedCourseId: String
        if let knownCourse = course(for: courseId) {
            resolvedCourseId = knownCourse.id
        } else if let session = allClasses.first(where: { $0.id == classId }) {
            resolvedCourseId = session.courseId
        } else {
            lastErrorMessage = "Cannot mark attendance: course or class session not found."
            return
        }
        
        let existing = try? database.attendanceDao.getForClassAndDate(
            classId: classId,
            courseId: resolvedCourseId,
            date: targetDate
        )
        let preserveSameDayShift = status != .shifted &&
            existing?.date == targetDate &&
            existing?.shiftedToDate == targetDate
        
        let att = Attendance(
            id: existing?.id ?? UUID().uuidString,
            classId: classId,
            courseId: resolvedCourseId,
            date: targetDate,
            status: status,
            notes: notes,
            shiftedToDate: preserveSameDayShift ? existing?.shiftedToDate : nil,
            shiftedStartTime: preserveSameDayShift ? existing?.shiftedStartTime : nil,
            shiftedEndTime: preserveSameDayShift ? existing?.shiftedEndTime : nil,
            shiftedRoom: preserveSameDayShift ? existing?.shiftedRoom : nil
        )
        do {
            try database.attendanceDao.upsert(att)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func shiftClassSession(
        session: ClassSession,
        originalDate: Date,
        newDate: Date,
        startTime: String,
        endTime: String,
        room: String
    ) {
        guard let newStartMins = Self.parseTimeMinutes(startTime),
              let newEndMins = Self.parseTimeMinutes(endTime),
              newEndMins > newStartMins else {
            lastErrorMessage = "Shifted class end time must be after start time."
            return
        }
        let originalDateStr = ClassSession.dateString(for: originalDate)
        let newDateStr = ClassSession.dateString(for: newDate)
        let trimmedRoom = room.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedRoom = trimmedRoom.isEmpty ? nil : trimmedRoom
        
        do {
            try database.engine.transaction {
                let courseAttendance = try database.attendanceDao.getForCourse(session.courseId)
                // If originalDate was itself the target of a prior shift, update or restore that parent record.
                if let parentRecord = courseAttendance.first(where: {
                    $0.classId == session.id && $0.shiftedToDate == originalDateStr && $0.status == .shifted
                }) {
                    if newDateStr == parentRecord.date &&
                        newStartMins == session.startMinutes &&
                        newEndMins == session.endMinutes &&
                        (resolvedRoom ?? "") == (session.room ?? "") {
                        try database.attendanceDao.delete(id: parentRecord.id)
                    } else {
                        var updatedParent = parentRecord
                        updatedParent.shiftedToDate = newDateStr
                        updatedParent.shiftedStartTime = startTime
                        updatedParent.shiftedEndTime = endTime
                        updatedParent.shiftedRoom = resolvedRoom
                        updatedParent.markedAt = ClassSession.isoTimestamp()
                        try database.attendanceDao.upsert(updatedParent)
                    }
                    
                    if parentRecord.date != originalDateStr,
                       let strayRecord = courseAttendance.first(where: {
                           $0.classId == session.id && $0.date == originalDateStr && $0.status != .shifted
                       }) {
                        try database.attendanceDao.delete(id: strayRecord.id)
                    }
                } else {
                    let existing = try database.attendanceDao.getForClassAndDate(
                        classId: session.id,
                        courseId: session.courseId,
                        date: originalDateStr
                    )
                    let record = Attendance(
                        id: existing?.id ?? UUID().uuidString,
                        classId: session.id,
                        courseId: session.courseId,
                        date: originalDateStr,
                        status: .shifted,
                        notes: existing?.notes,
                        shiftedToDate: newDateStr,
                        shiftedStartTime: startTime,
                        shiftedEndTime: endTime,
                        shiftedRoom: resolvedRoom
                    )
                    try database.attendanceDao.upsert(record)
                }
            }
            if let resolvedRoom {
                addRecentRoom(resolvedRoom)
            } else {
                reloadFromDatabase()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func restoreShift(classId: String, courseId: String? = nil, onDate date: Date) {
        let dateStr = ClassSession.dateString(for: date)
        do {
            try database.engine.transaction {
                let candidateRecords: [Attendance]
                if let courseId {
                    candidateRecords = try database.attendanceDao.getForCourse(courseId)
                } else {
                    candidateRecords = try database.attendanceDao.getAll()
                }
                let toDelete = candidateRecords.filter {
                    $0.classId == classId &&
                    ($0.status == .shifted || $0.shiftedToDate != nil) &&
                    ($0.date == dateStr || $0.shiftedToDate == dateStr)
                }
                for item in toDelete {
                    try database.attendanceDao.delete(id: item.id)
                }
            }
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func checkDateClash(
        date: Date,
        startTime: String,
        endTime: String,
        excludeClassId: String? = nil
    ) -> ClassSession? {
        guard let startMins = Self.parseTimeMinutes(startTime),
              let endMins = Self.parseTimeMinutes(endTime),
              endMins > startMins else { return nil }
        return sessions(forDate: date).first { session in
            if let excludeClassId, session.id == excludeClassId { return false }
            return session.startMinutes < endMins && session.endMinutes > startMins
        }
    }
    
    public static func shortDateLabel(from dateStr: String?) -> String? {
        guard let dateStr else { return nil }
        return ClassSession.shortDateLabel(from: dateStr) ?? dateStr
    }
    
    private static func parseTimeMinutes(_ value: String) -> Int? {
        ClassSession.parseTimeMinutes(value)
    }
    
    public func logManualAttendance(courseId: String, date: String? = nil, status: AttendanceStatus, notes: String? = nil) {
        let targetDate = date ?? ClassSession.dateString(for: Date())
        guard course(for: courseId) != nil else { return }
        let att = Attendance(
            id: UUID().uuidString,
            classId: "manual",
            courseId: courseId,
            date: targetDate,
            status: status,
            notes: notes ?? "Manual Log"
        )
        do {
            try database.attendanceDao.insert(att)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func removeAttendance(id: String) {
        do {
            try database.attendanceDao.delete(id: id)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func removeAttendance(classId: String, courseId: String? = nil, date: String) {
        do {
            if let existing = try database.attendanceDao.getForClassAndDate(classId: classId, courseId: courseId, date: date) {
                try database.attendanceDao.delete(id: existing.id)
                reloadFromDatabase()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func addCourse(_ course: Course) {
        var toSave = course
        if toSave.semesterId == nil {
            toSave.semesterId = activeSemester()?.id
        }
        do {
            try database.courseDao.upsert(toSave)
            if !toSave.room.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                addRecentRoom(toSave.room)
            } else {
                reloadFromDatabase()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func updateCourse(_ course: Course) {
        do {
            try database.courseDao.update(course)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    private static func removeAttachmentFileIfContained(at localPath: String) {
        let attachmentsDir = TimetableDatabase.defaultStorageDirectory()
            .appendingPathComponent("Attachments", isDirectory: true)
            .standardizedFileURL
            .resolvingSymlinksInPath()
        let candidateURL = URL(fileURLWithPath: localPath)
            .standardizedFileURL
            .resolvingSymlinksInPath()
        let dirPrefix = attachmentsDir.path.hasSuffix("/") ? attachmentsDir.path : attachmentsDir.path + "/"
        guard candidateURL.path.hasPrefix(dirPrefix) else {
            print("[TimetableStore] Refusing to delete attachment outside Attachments dir: \(candidateURL.path)")
            return
        }
        if FileManager.default.fileExists(atPath: candidateURL.path) {
            do {
                try FileManager.default.removeItem(at: candidateURL)
            } catch {
                print("[TimetableStore] Failed removing attachment file \(candidateURL.lastPathComponent): \(error.localizedDescription)")
            }
        }
    }

    public func deleteCourse(id: String) {
        do {
            // Capture attachment paths and delete DB rows first so failed DB deletes never leave broken file links.
            let courseAttachments = try database.attachmentDao.getForCourse(id)
            try database.courseDao.delete(id: id)
            for attachment in courseAttachments {
                Self.removeAttachmentFileIfContained(at: attachment.localPath)
            }
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func addClassSession(_ session: ClassSession) {
        var toSave = session
        if toSave.semesterId == nil {
            toSave.semesterId = course(for: session.courseId)?.semesterId ?? activeSemester()?.id
        }
        do {
            try database.classSessionDao.upsert(toSave)
            if let room = toSave.room, !room.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                addRecentRoom(room)
            } else {
                reloadFromDatabase()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func updateClassSession(_ session: ClassSession) {
        do {
            try database.classSessionDao.update(session)
            if let room = session.room, !room.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                addRecentRoom(room)
            } else {
                reloadFromDatabase()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func deleteClassSession(id: String) {
        do {
            try database.classSessionDao.delete(id: id)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func checkClash(
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        semesterId: String? = nil,
        excludeClassId: String? = nil,
        isExtra: Bool = false,
        repeatMode: String = "weekly",
        onDate: String? = nil
    ) -> ClassSession? {
        let targetSemId = semesterId ?? activeSemester()?.id
        return try? database.checkClash(
            dayOfWeek: dayOfWeek,
            startTime: startTime,
            endTime: endTime,
            semesterId: targetSemId,
            excludeClassId: excludeClassId,
            isExtra: isExtra,
            repeatMode: repeatMode,
            onDate: onDate
        )
    }
    
    public func addTask(_ task: TaskItem) {
        var toSave = task
        if toSave.semesterId == nil {
            if let cid = toSave.courseId, let courseSem = course(for: cid)?.semesterId {
                toSave.semesterId = courseSem
            } else {
                toSave.semesterId = activeSemester()?.id
            }
        }
        do {
            try database.taskDao.upsert(toSave)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func updateTask(_ task: TaskItem) {
        do {
            try database.taskDao.update(task)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func toggleTask(id: String) {
        do {
            try database.taskDao.toggleStatus(id: id)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func deleteTask(id: String) {
        do {
            try database.taskDao.delete(id: id)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func addExam(_ exam: ExamItem) {
        var toSave = exam
        if toSave.semesterId == nil {
            if let courseId = exam.courseId, let courseSem = course(for: courseId)?.semesterId {
                toSave.semesterId = courseSem
            } else {
                toSave.semesterId = activeSemester()?.id
            }
        }
        do {
            try database.examDao.upsert(toSave)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func updateExam(_ exam: ExamItem) {
        do {
            try database.examDao.update(exam)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func toggleExamCompleted(id: String) {
        do {
            try database.examDao.toggleCompleted(id: id)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func deleteExam(id: String) {
        do {
            try database.engine.transaction {
                try database.syllabusTopicDao.clearLinkedExamId(id)
                try database.examDao.delete(id: id)
            }
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    // MARK: - Syllabus Checklist & AI Revision Plan

    public func addSyllabusTopic(_ topic: SyllabusTopic) {
        do {
            try database.syllabusTopicDao.upsert(topic)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    @discardableResult
    public func saveSyllabusTopics(
        courseId: String,
        entries: [(unitTitle: String, topicTitle: String, estimatedMinutes: Int)],
        linkedExamId: String? = nil
    ) -> [SyllabusTopic] {
        let existing = syllabusTopics(for: courseId)
        var existingKeys = Set(existing.map { "\($0.unitTitle.lowercased())|\($0.topicTitle.lowercased())" })
        var nextOrder = (existing.map(\.sortOrder).max() ?? -1) + 1
        var created: [SyllabusTopic] = []

        for entry in entries {
            let unit = entry.unitTitle.trimmingCharacters(in: .whitespacesAndNewlines)
            let title = entry.topicTitle.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !title.isEmpty else { continue }
            let resolvedUnit = unit.isEmpty ? "Unit 1" : unit
            let key = "\(resolvedUnit.lowercased())|\(title.lowercased())"
            guard existingKeys.insert(key).inserted else { continue }

            let item = SyllabusTopic(
                courseId: courseId,
                unitTitle: resolvedUnit,
                topicTitle: title,
                linkedExamId: linkedExamId,
                estimatedMinutes: max(15, min(180, entry.estimatedMinutes)),
                sortOrder: nextOrder
            )
            created.append(item)
            nextOrder += 1
        }

        guard !created.isEmpty else { return [] }
        do {
            try database.engine.transaction {
                try database.syllabusTopicDao.upsertBatch(created)
            }
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
        return created
    }

    public func toggleSyllabusTopic(id: String) {
        guard var topic = syllabusTopics.first(where: { $0.id == id }) else { return }
        topic.isCompleted.toggle()
        do {
            try database.syllabusTopicDao.upsert(topic)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    public func linkSyllabusTopic(id: String, examId: String?) {
        guard var topic = syllabusTopics.first(where: { $0.id == id }) else { return }
        topic.linkedExamId = examId
        do {
            try database.syllabusTopicDao.upsert(topic)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    public func deleteSyllabusTopic(id: String) {
        do {
            try database.syllabusTopicDao.delete(id: id)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    @discardableResult
    public func generateRevisionPlan(
        forCourseId courseId: String,
        targetExamId: String? = nil,
        now: Date = Date()
    ) -> [TaskItem] {
        guard let course = course(for: courseId) else { return [] }
        let generated = Self.planRevisionTasks(
            now: now,
            course: course,
            topics: syllabusTopics(for: courseId),
            courseExams: exams(for: courseId),
            allClasses: allClasses,
            allAttendances: attendances,
            existingTasks: allTasks,
            holidays: holidays,
            targetExamId: targetExamId
        )
        guard !generated.isEmpty else { return [] }
        do {
            try database.engine.transaction {
                for task in generated {
                    try database.taskDao.upsert(task)
                }
            }
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
        return generated
    }

    public static func planRevisionTasks(
        now: Date = Date(),
        course: Course,
        topics: [SyllabusTopic],
        courseExams: [ExamItem],
        allClasses: [ClassSession],
        allAttendances: [Attendance],
        existingTasks: [TaskItem],
        holidays: [HolidayItem],
        targetExamId: String? = nil,
        calendar: Calendar = .current
    ) -> [TaskItem] {
        let incomplete = topics.filter { !$0.isCompleted }.sorted {
            if $0.sortOrder != $1.sortOrder { return $0.sortOrder < $1.sortOrder }
            if $0.unitTitle != $1.unitTitle { return $0.unitTitle < $1.unitTitle }
            return $0.topicTitle < $1.topicTitle
        }
        let targeted: [SyllabusTopic] = {
            if let targetExamId {
                let matching = incomplete.filter { $0.linkedExamId == targetExamId }
                if !matching.isEmpty { return matching }
            }
            return incomplete
        }()

        let courseLabel = course.shortName.isEmpty ? course.name : course.shortName
        let existingPendingTitles = Set(
            existingTasks
                .filter { $0.status != .completed }
                .map { $0.title.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }
        )
        let candidates = targeted.filter { topic in
            let key = "revise \(courseLabel): \(topic.topicTitle)".trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            return !existingPendingTitles.contains(key)
        }.prefix(12)

        guard !candidates.isEmpty else { return [] }

        let today = calendar.startOfDay(for: now)
        let todayStr = ClassSession.dateString(for: today)
        let selectedExam: ExamItem? = {
            if let targetExamId, let match = courseExams.first(where: { $0.id == targetExamId }) {
                return match
            }
            return courseExams
                .filter { !$0.isCompleted && $0.examDate >= todayStr }
                .sorted { $0.examDate < $1.examDate }
                .first
        }()

        let examDate = selectedExam.flatMap { ClassSession.parseDate($0.examDate) }.map { calendar.startOfDay(for: $0) }
        let horizonDays: Int = {
            guard let examDate, examDate >= today else { return 7 }
            let diff = calendar.dateComponents([.day], from: today, to: examDate).day ?? 6
            let studyEnd = diff >= 1 ? diff - 1 : 0
            return max(1, min(21, studyEnd + 1))
        }()

        let academicHolidays = Set(holidays.filter { $0.isAcademic }.map(\.date))
        let sessionById = Dictionary(allClasses.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let nowComps = calendar.dateComponents([.hour, .minute], from: now)
        let nowMinutes = (nowComps.hour ?? 0) * 60 + (nowComps.minute ?? 0)

        struct TimeRange { var start: Int; var end: Int }
        var dayBuckets: [(dateStr: String, freeSlots: [TimeRange])] = []

        for offset in 0..<horizonDays {
            guard let day = calendar.date(byAdding: .day, value: offset, to: today) else { continue }
            let dateStr = ClassSession.dateString(for: day)
            guard !academicHolidays.contains(dateStr) else { continue }

            var busy: [TimeRange] = []
            let dayAtt = Dictionary(
                allAttendances.filter { $0.date == dateStr }.map { ($0.classId, $0) },
                uniquingKeysWith: { first, second in first.markedAt >= second.markedAt ? first : second }
            )

            for session in allClasses where session.isActive(on: day) {
                if let att = dayAtt[session.id],
                   att.status == .cancelled || att.status == .holiday || att.status == .shifted || att.shiftedToDate != nil {
                    continue
                }
                if session.endMinutes > session.startMinutes {
                    busy.append(TimeRange(start: session.startMinutes, end: session.endMinutes))
                }
            }

            for att in allAttendances where att.shiftedToDate == dateStr && (att.status == .shifted || att.date == dateStr) {
                guard let session = sessionById[att.classId] else { continue }
                let s = ClassSession.parseTimeMinutes(att.shiftedStartTime ?? session.startTime) ?? session.startMinutes
                let e = ClassSession.parseTimeMinutes(att.shiftedEndTime ?? session.endTime) ?? session.endMinutes
                if e > s { busy.append(TimeRange(start: s, end: e)) }
            }

            for task in existingTasks where task.status != .completed && task.dueDate == dateStr {
                if let s = task.dueMinutes {
                    busy.append(TimeRange(start: s, end: min(23 * 60 + 50, s + 45)))
                }
            }

            let windowStart = offset == 0 ? max(8 * 60, nowMinutes + 15) : (8 * 60)
            let windowEnd = 21 * 60 + 30
            guard windowStart < windowEnd else { continue }

            let clipped = busy.compactMap { b -> TimeRange? in
                let s = max(windowStart, min(windowEnd, b.start))
                let e = max(windowStart, min(windowEnd, b.end))
                return e > s ? TimeRange(start: s, end: e) : nil
            }.sorted { $0.start < $1.start }

            var merged: [TimeRange] = []
            for block in clipped {
                if let last = merged.last, block.start <= last.end {
                    merged[merged.count - 1].end = max(last.end, block.end)
                } else {
                    merged.append(block)
                }
            }

            var free: [TimeRange] = []
            var cursor = windowStart
            for block in merged {
                if block.start - cursor >= 30 {
                    free.append(TimeRange(start: cursor, end: block.start))
                }
                cursor = max(cursor, block.end)
            }
            if windowEnd - cursor >= 30 {
                free.append(TimeRange(start: cursor, end: windowEnd))
            }

            if !free.isEmpty {
                dayBuckets.append((dateStr, free))
            }
        }

        guard !dayBuckets.isEmpty else { return [] }

        let dayStrings = Set(dayBuckets.map(\.dateStr))
        var scheduledPerDay: [String: Int] = [:]
        for t in existingTasks where t.status != .completed {
            if let d = t.dueDate, dayStrings.contains(d) {
                scheduledPerDay[d, default: 0] += 1
            }
        }

        let perDayCap = max(2, Int(ceil(Double(candidates.count) / Double(dayBuckets.count))))
        let isNearExam: Bool = {
            guard let examDate else { return false }
            let diff = calendar.dateComponents([.day], from: today, to: examDate).day ?? 99
            return diff >= 0 && diff <= 5
        }()
        let priority: TaskPriority = isNearExam ? .high : .medium
        let examNote = selectedExam.map { " • Prep for \($0.title) (\($0.examDate))" } ?? ""

        var tasks: [TaskItem] = []
        var cursorIdx = 0

        for topic in candidates {
            let blockLen = max(30, min(60, topic.estimatedMinutes))
            var placed = false

            for attempt in 0..<dayBuckets.count {
                let idx = (cursorIdx + attempt) % dayBuckets.count
                let dayKey = dayBuckets[idx].dateStr
                guard scheduledPerDay[dayKey, default: 0] < perDayCap else { continue }
                if let slotIdx = dayBuckets[idx].freeSlots.firstIndex(where: { ($0.end - $0.start) >= blockLen })
                    ?? dayBuckets[idx].freeSlots.firstIndex(where: { ($0.end - $0.start) >= 30 }) {
                    let chosen = dayBuckets[idx].freeSlots[slotIdx]
                    let usedEnd = min(chosen.end, chosen.start + blockLen + 10)
                    if chosen.end - usedEnd >= 30 {
                        dayBuckets[idx].freeSlots[slotIdx].start = usedEnd
                    } else {
                        dayBuckets[idx].freeSlots.remove(at: slotIdx)
                    }
                    tasks.append(
                        TaskItem(
                            courseId: course.id,
                            semesterId: course.semesterId,
                            title: "Revise \(courseLabel): \(topic.topicTitle)",
                            description: "\(topic.unitTitle) (\(topic.estimatedMinutes) min)\(examNote)",
                            dueDate: dayKey,
                            dueTime: ClassSession.format24Hour(chosen.start),
                            priority: priority
                        )
                    )
                    scheduledPerDay[dayKey, default: 0] += 1
                    cursorIdx = (idx + 1) % dayBuckets.count
                    placed = true
                    break
                }
            }

            if !placed {
                let orderedIndices = dayBuckets.indices.sorted {
                    scheduledPerDay[dayBuckets[$0].dateStr, default: 0] < scheduledPerDay[dayBuckets[$1].dateStr, default: 0]
                }
                for idx in orderedIndices {
                    if let slotIdx = dayBuckets[idx].freeSlots.firstIndex(where: { ($0.end - $0.start) >= blockLen })
                        ?? dayBuckets[idx].freeSlots.firstIndex(where: { ($0.end - $0.start) >= 30 }) {
                        let chosen = dayBuckets[idx].freeSlots[slotIdx]
                        let usedEnd = min(chosen.end, chosen.start + blockLen + 10)
                        if chosen.end - usedEnd >= 30 {
                            dayBuckets[idx].freeSlots[slotIdx].start = usedEnd
                        } else {
                            dayBuckets[idx].freeSlots.remove(at: slotIdx)
                        }
                        let dayKey = dayBuckets[idx].dateStr
                        tasks.append(
                            TaskItem(
                                courseId: course.id,
                                semesterId: course.semesterId,
                                title: "Revise \(courseLabel): \(topic.topicTitle)",
                                description: "\(topic.unitTitle) (\(topic.estimatedMinutes) min)\(examNote)",
                                dueDate: dayKey,
                                dueTime: ClassSession.format24Hour(chosen.start),
                                priority: priority
                            )
                        )
                        scheduledPerDay[dayKey, default: 0] += 1
                        break
                    }
                }
            }
        }

        return tasks
    }
    
    public func addSemester(_ semester: SemesterItem) {
        do {
            try database.engine.transaction {
                if semester.isActive || semesters.isEmpty {
                    try database.semesterDao.deactivateAll()
                    var activeCopy = semester
                    activeCopy.isActive = true
                    try database.semesterDao.upsert(activeCopy)
                } else {
                    try database.semesterDao.upsert(semester)
                }
            }
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setActiveSemester(id: String) {
        do {
            try database.semesterDao.setActive(id: id)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    public func updateSemester(_ semester: SemesterItem) {
        do {
            try database.engine.transaction {
                if semester.isActive {
                    try database.semesterDao.deactivateAll()
                }
                try database.semesterDao.update(semester)
            }
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func deleteSemester(id: String) {
        do {
            try database.engine.transaction {
                let target = try database.semesterDao.getById(id)
                try database.semesterDao.delete(id: id)
                if target?.isActive == true, let replacement = try database.semesterDao.getAll().first {
                    try database.semesterDao.setActive(id: replacement.id)
                }
            }
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func addHoliday(_ holiday: HolidayItem) {
        // Non-destructive: academic holidays suppress display, live activities, and alarms
        // without deleting historical attendance or shifted-class records.
        do {
            try database.holidayDao.upsert(holiday)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    public func updateHoliday(_ holiday: HolidayItem) {
        addHoliday(holiday)
    }
    
    public func deleteHoliday(id: String) {
        do {
            try database.holidayDao.delete(id: id)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func addAttachment(_ attachment: CourseAttachment) {
        do {
            try database.attachmentDao.upsert(attachment)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func deleteAttachment(id: String) {
        do {
            let existing = try database.attachmentDao.getById(id)
            try database.attachmentDao.delete(id: id)
            if let existing {
                Self.removeAttachmentFileIfContained(at: existing.localPath)
            }
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    // MARK: - Persistent Settings
    
    public func setMinAttendanceGoal(_ goal: Int) {
        let clamped = min(100, max(60, goal))
        minAttendanceGoal = clamped
        do {
            try database.settingsDao.setInt(SettingsDao.Keys.minAttendanceGoal, value: clamped)
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setNotificationsEnabled(_ enabled: Bool) {
        notificationsEnabled = enabled
        do {
            try database.settingsDao.setBool(SettingsDao.Keys.notificationsEnabled, value: enabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setClassReminderBuffer(_ minutes: Int) {
        let valid = max(0, min(120, minutes))
        classReminderBuffer = valid
        do {
            try database.settingsDao.setInt(SettingsDao.Keys.classReminderBuffer, value: valid)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setTaskReminderEnabled(_ enabled: Bool) {
        taskReminderEnabled = enabled
        do {
            try database.settingsDao.setBool(SettingsDao.Keys.taskReminderEnabled, value: enabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setTaskReminderBuffer(_ minutes: Int) {
        let valid = max(5, min(1440, minutes))
        taskReminderBuffer = valid
        do {
            try database.settingsDao.setInt(SettingsDao.Keys.taskReminderBuffer, value: valid)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setExamReminderEnabled(_ enabled: Bool) {
        examReminderEnabled = enabled
        do {
            try database.settingsDao.setBool(SettingsDao.Keys.examReminderEnabled, value: enabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setDailyDigestEnabled(_ enabled: Bool) {
        dailyDigestEnabled = enabled
        do {
            try database.settingsDao.setBool(SettingsDao.Keys.dailyDigestEnabled, value: enabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setDailyDigestTime(hour: Int, minute: Int) {
        let h = max(0, min(23, hour))
        let m = max(0, min(59, minute))
        dailyDigestHour = h
        dailyDigestMinute = m
        do {
            try database.settingsDao.setInt(SettingsDao.Keys.dailyDigestHour, value: h)
            try database.settingsDao.setInt(SettingsDao.Keys.dailyDigestMinute, value: m)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    public func setLiveActivityEnabled(_ enabled: Bool) {
        liveActivityEnabled = enabled
        do {
            try database.settingsDao.setBool(SettingsDao.Keys.liveActivityEnabled, value: enabled)
            if syncSystemIntegrations && hasCompletedInit {
                syncExternalIntegrations()
            }
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }

    public func setAutoBackupEnabled(_ enabled: Bool) {
        autoBackupEnabled = enabled
        try? database.settingsDao.setBool(SettingsDao.Keys.autoBackupEnabled, value: enabled)
        if enabled {
            _ = runAutoBackupNow()
        }
    }

    @discardableResult
    public func setAutoBackupFolder(url: URL?) -> Bool {
        guard let url else {
            try? database.settingsDao.remove(SettingsDao.Keys.autoBackupFolderBookmark)
            try? database.settingsDao.remove(SettingsDao.Keys.autoBackupFolderName)
            autoBackupFolderName = nil
            return true
        }
        let accessed = url.startAccessingSecurityScopedResource()
        defer { if accessed { url.stopAccessingSecurityScopedResource() } }
        do {
            #if os(macOS)
            let bookmarkOptions: URL.BookmarkCreationOptions = [.withSecurityScope]
            #else
            let bookmarkOptions: URL.BookmarkCreationOptions = .minimalBookmark
            #endif
            let bookmark = try url.bookmarkData(
                options: bookmarkOptions,
                includingResourceValuesForKeys: nil,
                relativeTo: nil
            )
            let b64 = bookmark.base64EncodedString()
            try database.settingsDao.setString(SettingsDao.Keys.autoBackupFolderBookmark, value: b64)
            try database.settingsDao.setString(SettingsDao.Keys.autoBackupFolderName, value: url.lastPathComponent)
            autoBackupFolderName = url.lastPathComponent
            lastErrorMessage = nil
            _ = runAutoBackupNow()
            return true
        } catch {
            lastErrorMessage = "Could not save auto-backup folder permission: \(error.localizedDescription)"
            print("[TimetableStore] setAutoBackupFolder failed: \(error.localizedDescription)")
            return false
        }
    }

    @discardableResult
    public func runAutoBackupNow() -> Bool {
        do {
            let json = try database.exportJSON()
            let cf1 = try AutoBackupManager.compressCF1(json)
            let bookmark = try? database.settingsDao.getString(SettingsDao.Keys.autoBackupFolderBookmark)
            let result = try AutoBackupManager.writeSnapshotDetailed(
                cf1Payload: cf1,
                customFolderBookmarkBase64: bookmark
            )
            let nowTs = Date().timeIntervalSince1970
            lastAutoBackupAt = nowTs
            try? database.settingsDao.setString(SettingsDao.Keys.lastAutoBackupAt, value: String(nowTs))
            if let mirrorError = result.mirrorError {
                lastErrorMessage = mirrorError.localizedDescription
            }
            return true
        } catch {
            lastErrorMessage = "Auto-backup failed: \(error.localizedDescription)"
            print("[TimetableStore] runAutoBackupNow failed: \(error.localizedDescription)")
            return false
        }
    }
    
    private func widgetClassEntries(for date: Date) -> [WidgetClassEntry] {
        let dateStr = ClassSession.dateString(for: date)
        return sessions(forDate: date).map { session in
            let course = self.course(for: session.courseId)
            let record = attendanceRecord(for: session.id, courseId: session.courseId, date: dateStr)
            let shiftIn = shiftInRecord(for: session.id, onDate: dateStr)
            return WidgetClassEntry(
                id: session.id,
                courseId: session.courseId,
                courseName: course?.name ?? "Unknown Course",
                shortName: (course?.shortName.isEmpty == false ? course!.shortName : course?.name) ?? "CLASS",
                professor: course?.professor ?? "",
                startTime: session.startTime,
                endTime: session.endTime,
                room: (session.room?.isEmpty == false ? session.room : course?.room) ?? "",
                colorHex: course?.colorHex ?? "#0088FF",
                attendanceStatus: record?.status.rawValue,
                isShifted: shiftIn != nil || record?.status == .shifted
            )
        }
    }

    public func buildWidgetSnapshot(for date: Date = Date()) -> WidgetSnapshot {
        let cal = Calendar.current
        let anchorDay = cal.startOfDay(for: date)
        let dateStr = ClassSession.dateString(for: anchorDay)
        let todayHoliday = holiday(for: dateStr)
        let classEntries = widgetClassEntries(for: anchorDay)

        let rollingDays: [WidgetDaySchedule] = (0..<7).compactMap { offset in
            guard let dayDate = cal.date(byAdding: .day, value: offset, to: anchorDay) else { return nil }
            let dayStr = ClassSession.dateString(for: dayDate)
            let dayHoliday = holiday(for: dayStr)
            return WidgetDaySchedule(
                dateString: dayStr,
                isHoliday: dayHoliday?.isAcademic == true,
                holidayReason: dayHoliday?.reason,
                classes: widgetClassEntries(for: dayDate)
            )
        }
        
        let taskEntries: [WidgetTaskEntry] = tasks
            .filter { $0.status == .pending }
            .sorted { lhs, rhs in
                let d1 = lhs.dueDate ?? "9999-99-99"
                let d2 = rhs.dueDate ?? "9999-99-99"
                if d1 != d2 { return d1 < d2 }
                let m1 = lhs.dueMinutes ?? Int.max
                let m2 = rhs.dueMinutes ?? Int.max
                if m1 != m2 { return m1 < m2 }
                let p1 = Self.priorityWeight(lhs.priority)
                let p2 = Self.priorityWeight(rhs.priority)
                if p1 != p2 { return p1 > p2 }
                return lhs.title.localizedCaseInsensitiveCompare(rhs.title) == .orderedAscending
            }
            .prefix(12)
            .map { task in
                let course = task.courseId.flatMap { self.course(for: $0) }
                return WidgetTaskEntry(
                    id: task.id,
                    title: task.title,
                    courseShortName: course.map { $0.shortName.isEmpty ? String($0.name.prefix(6)) : $0.shortName },
                    courseColorHex: course?.colorHex,
                    dueDate: task.dueDate,
                    dueTime: task.dueTime,
                    priority: task.priority.rawValue,
                    isOverdue: task.isOverdue
                )
            }
        
        return WidgetSnapshot(
            updatedAt: date,
            dateString: dateStr,
            semesterName: activeSemester()?.name ?? "All Semesters",
            isHolidayToday: todayHoliday?.isAcademic == true,
            holidayReason: todayHoliday?.reason,
            todayClasses: classEntries,
            pendingTasks: taskEntries,
            rollingDays: rollingDays
        )
    }

    private func scheduleDebouncedSync() {
        syncDebounceTask?.cancel()
        syncDebounceTask = Task { @MainActor [weak self] in
            try? await Task.sleep(for: .milliseconds(150))
            guard !Task.isCancelled, let self else { return }
            self.syncExternalIntegrations()
        }
    }
    
    public func syncExternalIntegrations() {
        syncDebounceTask?.cancel()
        let snapshot = buildWidgetSnapshot(for: Date())
        WidgetSnapshotStore.save(snapshot, reloadTimelines: true)
        Task { @MainActor in
            await NotificationManager.shared.syncFromStore(self)
            await LiveClassActivityManager.shared.sync(with: self)
        }
        if autoBackupEnabled && (!courses.isEmpty || !semesters.isEmpty) {
            let nowTs = Date().timeIntervalSince1970
            if nowTs - lastAutoBackupAt >= 300 {
                let db = self.database
                autoBackupTask?.cancel()
                autoBackupTask = Task.detached(priority: .utility) { [weak self] in
                    guard !Task.isCancelled else { return }
                    do {
                        let bookmark = try? db.settingsDao.getString(SettingsDao.Keys.autoBackupFolderBookmark)
                        let json = try db.exportJSON()
                        guard !Task.isCancelled else { return }
                        let cf1 = try AutoBackupManager.compressCF1(json)
                        guard !Task.isCancelled else { return }
                        let result = try AutoBackupManager.writeSnapshotDetailed(
                            cf1Payload: cf1,
                            customFolderBookmarkBase64: bookmark
                        )
                        guard !Task.isCancelled else { return }
                        let completedTs = Date().timeIntervalSince1970
                        try? db.settingsDao.setString(SettingsDao.Keys.lastAutoBackupAt, value: String(completedTs))
                        await MainActor.run { [weak self] in
                            guard let self else { return }
                            self.lastAutoBackupAt = completedTs
                            if let mirrorError = result.mirrorError {
                                self.lastErrorMessage = mirrorError.localizedDescription
                            }
                        }
                    } catch {
                        if !Task.isCancelled {
                            print("[TimetableStore] Background auto-backup failed: \(error.localizedDescription)")
                            await MainActor.run { [weak self] in
                                self?.lastErrorMessage = "Auto-backup failed: \(error.localizedDescription)"
                            }
                        }
                    }
                }
            }
        }
    }
    
    public func addRecentRoom(_ room: String) {
        let trimmed = room.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        let updated = ([trimmed] + recentRooms.filter { $0.caseInsensitiveCompare(trimmed) != .orderedSame }).prefix(5)
        let list = Array(updated)
        do {
            try database.settingsDao.setStringList(SettingsDao.Keys.recentRooms, value: list)
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func setGeminiApiKey(_ key: String?) {
        let cleaned = key?.trimmingCharacters(in: .whitespacesAndNewlines)
        if let cleaned, !cleaned.isEmpty {
            KeychainStore.setString(cleaned, forKey: SettingsDao.Keys.geminiApiKey)
        } else {
            KeychainStore.remove(forKey: SettingsDao.Keys.geminiApiKey)
        }
        try? database.settingsDao.remove(SettingsDao.Keys.geminiApiKey)
        self.hasLoadedGeminiKey = true
        self.geminiApiKey = (cleaned?.isEmpty == false) ? cleaned : nil
    }

    public func setGeminiModel(_ model: String) {
        let cleaned = model.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleaned.isEmpty else { return }
        self.geminiModel = cleaned
        do {
            try database.settingsDao.setString(SettingsDao.Keys.geminiModel, value: cleaned)
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func clearAllData() {
        do {
            try database.clearAllData()
            UserDefaults.standard.removeObject(forKey: "flow_ai_chat_history_v1")
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    public func resetToDemoData() {
        do {
            try database.seedDemoData()
            reloadFromDatabase()
        } catch {
            lastErrorMessage = error.localizedDescription
        }
    }
    
    // MARK: - Search Engine (SQLite Queries)
    
    public func search(query: String) -> (courses: [Course], classes: [ClassSession], tasks: [TaskItem], exams: [ExamItem]) {
        let q = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !q.isEmpty else {
            return (courses, classes, tasks, exams)
        }
        
        let activeSemId = activeSemester()?.id
        do {
            let matchedCourses = try database.courseDao.search(query: q, semesterId: activeSemId)
            let matchedClasses = try database.classSessionDao.search(query: q, semesterId: activeSemId)
            let matchedTasks = try database.taskDao.search(query: q, semesterId: activeSemId)
            let allMatchedExams = try database.examDao.search(query: q)
            let activeCourseIds = Set(courses.map(\.id))
            let matchedExams = activeSemId.map { semId in
                allMatchedExams.filter { exam in
                    exam.semesterId == semId ||
                    (exam.semesterId == nil && (exam.courseId == nil || exam.courseId.map { activeCourseIds.contains($0) } == true))
                }
            } ?? allMatchedExams
            return (matchedCourses, matchedClasses, matchedTasks, matchedExams)
        } catch {
            lastErrorMessage = error.localizedDescription
            return ([], [], [], [])
        }
    }
    
    // MARK: - Data Export & Import (JSON & iCalendar)
    
    public func exportJSON() -> String {
        (try? database.exportJSON()) ?? "{}"
    }
    
    public func importJSON(_ json: String, sharedSemesterOnly: Bool = false) -> Bool {
        do {
            try database.importJSON(json, sharedSemesterOnly: sharedSemesterOnly)
            reloadFromDatabase()
            return true
        } catch {
            lastErrorMessage = error.localizedDescription
            return false
        }
    }
    
    /// Generates RFC 5545 standard .ics calendar for native Apple/Google Calendar sync
    public func exportICS() -> String {
        let activeSem = activeSemester()
        let exportClasses = classes
        let exportExams = exams
        let exportHolidays = holidays
        let exportAttendances = attendances
        let tz = TimeZone.current
        let tzID = tz.identifier

        var cal = Calendar(identifier: .gregorian)
        cal.locale = Locale(identifier: "en_US_POSIX")
        cal.timeZone = tz

        let localDateFmt = DateFormatter()
        localDateFmt.calendar = Calendar(identifier: .gregorian)
        localDateFmt.locale = Locale(identifier: "en_US_POSIX")
        localDateFmt.timeZone = tz
        localDateFmt.dateFormat = "yyyy-MM-dd"

        let semesterStartDate = activeSem.flatMap { localDateFmt.date(from: $0.startDate) } ?? cal.startOfDay(for: Date())
        let semesterEndDate = activeSem.flatMap { localDateFmt.date(from: $0.endDate) }

        let nowUtc = ClassSession.icsUTCTimestamp(for: Date())
        let untilCompact: String? = activeSem.flatMap { sem in
            let compact = sem.endDate.replacingOccurrences(of: "-", with: "")
            return compact.count == 8 ? "\(compact)T235959Z" : nil
        }

        let academicHolidaysParsed: [(date: Date, dateStr: String, compact: String)] = exportHolidays
            .filter { $0.isAcademic }
            .compactMap { h in
                guard let d = localDateFmt.date(from: h.date) else { return nil }
                let compact = h.date.replacingOccurrences(of: "-", with: "")
                guard compact.count == 8 else { return nil }
                return (cal.startOfDay(for: d), h.date, compact)
            }

        var lines: [String] = [
            "BEGIN:VCALENDAR",
            "VERSION:2.0",
            "PRODID:-//ClassFlow//Timetable Calendar 1.0.0//EN",
            "CALSCALE:GREGORIAN",
            "METHOD:PUBLISH",
            "X-WR-TIMEZONE:\(Self.escapeICS(tzID))"
        ]
        lines.append(contentsOf: Self.buildVTimezoneLines(for: tz, referenceDate: semesterStartDate))

        let weekdayNumberMap: [String: Int] = [
            "sunday": 1,
            "monday": 2,
            "tuesday": 3,
            "wednesday": 4,
            "thursday": 5,
            "friday": 6,
            "saturday": 7
        ]
        let weekdayICS: [String: String] = [
            "monday": "MO",
            "tuesday": "TU",
            "wednesday": "WE",
            "thursday": "TH",
            "friday": "FR",
            "saturday": "SA",
            "sunday": "SU"
        ]

        func firstOccurrenceDate(onTargetWeekday weekday: Int, startingFrom anchor: Date) -> Date {
            let anchorWeekday = cal.component(.weekday, from: anchor)
            let delta = (weekday - anchorWeekday + 7) % 7
            return cal.date(byAdding: .day, value: delta, to: anchor) ?? anchor
        }

        func occursInRecurrence(date: Date, mode: String, eventStart: Date, targetWeekday: Int) -> Bool {
            let day = cal.startOfDay(for: date)
            let start = cal.startOfDay(for: eventStart)
            guard day >= start else { return false }
            if let end = semesterEndDate, day > cal.startOfDay(for: end) { return false }
            switch mode {
            case "bi-weekly", "biweekly":
                guard cal.component(.weekday, from: day) == targetWeekday else { return false }
                let days = cal.dateComponents([.day], from: start, to: day).day ?? -1
                return days >= 0 && (days / 7) % 2 == 0
            case "monthly":
                return cal.component(.day, from: day) == cal.component(.day, from: start)
            case "yearly":
                return cal.component(.month, from: day) == cal.component(.month, from: start)
                    && cal.component(.day, from: day) == cal.component(.day, from: start)
            default:
                return cal.component(.weekday, from: day) == targetWeekday
            }
        }

        for session in exportClasses {
            guard let course = course(for: session.courseId) else { continue }
            guard let startMins = ClassSession.parseTimeMinutes(session.startTime),
                  let endMins = ClassSession.parseTimeMinutes(session.endTime),
                  endMins > startMins else { continue }

            let normalizedDay = ClassSession.normalizeDay(session.dayOfWeek)
            let targetWeekday = weekdayNumberMap[normalizedDay] ?? 2
            let rruleDay = weekdayICS[normalizedDay] ?? "MO"
            let startFormatted = String(format: "%02d%02d00", startMins / 60, startMins % 60)
            let endFormatted = String(format: "%02d%02d00", endMins / 60, endMins % 60)
            let mode = session.repeatMode.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()

            let eventStartDate: Date = {
                if let extraStr = session.extraDate, let extraDate = localDateFmt.date(from: extraStr) {
                    if mode == "once" || mode == "monthly" || mode == "yearly" {
                        return cal.startOfDay(for: extraDate)
                    }
                    return firstOccurrenceDate(onTargetWeekday: targetWeekday, startingFrom: cal.startOfDay(for: extraDate))
                }
                return firstOccurrenceDate(onTargetWeekday: targetWeekday, startingFrom: semesterStartDate)
            }()
            let eventStartCompact = localDateFmt.string(from: eventStartDate).replacingOccurrences(of: "-", with: "")

            lines.append("BEGIN:VEVENT")
            lines.append("UID:\(session.id)@classflow.app")
            lines.append("DTSTAMP:\(nowUtc)")
            lines.append("DTSTART;TZID=\(tzID):\(eventStartCompact)T\(startFormatted)")
            lines.append("DTEND;TZID=\(tzID):\(eventStartCompact)T\(endFormatted)")

            if mode != "once" {
                let untilClause = untilCompact.map { ";UNTIL=\($0)" } ?? ""
                switch mode {
                case "bi-weekly", "biweekly":
                    lines.append("RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=\(rruleDay)\(untilClause)")
                case "monthly":
                    lines.append("RRULE:FREQ=MONTHLY\(untilClause)")
                case "yearly":
                    lines.append("RRULE:FREQ=YEARLY\(untilClause)")
                default:
                    lines.append("RRULE:FREQ=WEEKLY;BYDAY=\(rruleDay)\(untilClause)")
                }

                // Recurrence-aware EXDATE: only exclude dates that actually match this session's recurrence.
                var excludedSet = Set<String>()
                for hol in academicHolidaysParsed where occursInRecurrence(date: hol.date, mode: mode, eventStart: eventStartDate, targetWeekday: targetWeekday) {
                    excludedSet.insert(hol.compact)
                }
                for att in exportAttendances where att.classId == session.id &&
                    (att.status == .cancelled || att.status == .holiday || att.status == .shifted || att.shiftedToDate != nil) {
                    if let d = localDateFmt.date(from: att.date),
                       occursInRecurrence(date: d, mode: mode, eventStart: eventStartDate, targetWeekday: targetWeekday) {
                        let compact = att.date.replacingOccurrences(of: "-", with: "")
                        if compact.count == 8 { excludedSet.insert(compact) }
                    }
                }
                for excluded in excludedSet.sorted() {
                    lines.append("EXDATE;TZID=\(tzID):\(excluded)T\(startFormatted)")
                }
            }

            let summaryText = "\(course.shortName): \(course.name)"
            let locationText = (session.room?.isEmpty == false ? session.room : nil) ?? course.room
            let descText = course.professor.isEmpty ? "ClassFlow Scheduled Session" : "Professor: \(course.professor)"
            lines.append("SUMMARY:\(Self.escapeICS(summaryText))")
            if !locationText.isEmpty {
                lines.append("LOCATION:\(Self.escapeICS(locationText))")
            }
            lines.append("DESCRIPTION:\(Self.escapeICS(descText))")
            lines.append("END:VEVENT")
        }

        // Export shifted-in occurrences even if attendance was later marked present/absent on that slot.
        for att in exportAttendances {
            guard let destDate = att.shiftedToDate,
                  att.status == .shifted || (att.date == destDate && att.status != .cancelled && att.status != .holiday),
                  let session = exportClasses.first(where: { $0.id == att.classId }),
                  let course = course(for: session.courseId) else { continue }
            let destCompact = destDate.replacingOccurrences(of: "-", with: "")
            guard destCompact.count == 8 else { continue }
            let sRaw = att.shiftedStartTime ?? session.startTime
            let eRaw = att.shiftedEndTime ?? session.endTime
            guard let sMins = ClassSession.parseTimeMinutes(sRaw),
                  let eMins = ClassSession.parseTimeMinutes(eRaw),
                  eMins > sMins else { continue }
            let startFmt = String(format: "%02d%02d00", sMins / 60, sMins % 60)
            let endFmt = String(format: "%02d%02d00", eMins / 60, eMins % 60)
            let room = (att.shiftedRoom?.isEmpty == false ? att.shiftedRoom : nil) ?? session.room ?? course.room

            lines.append("BEGIN:VEVENT")
            lines.append("UID:shift-\(att.id)@classflow.app")
            lines.append("DTSTAMP:\(nowUtc)")
            lines.append("DTSTART;TZID=\(tzID):\(destCompact)T\(startFmt)")
            lines.append("DTEND;TZID=\(tzID):\(destCompact)T\(endFmt)")
            lines.append("SUMMARY:\(Self.escapeICS("\(course.shortName): \(course.name) (Rescheduled)"))")
            if !room.isEmpty {
                lines.append("LOCATION:\(Self.escapeICS(room))")
            }
            lines.append("END:VEVENT")
        }
        
        for exam in exportExams {
            let course = exam.courseId.flatMap { self.course(for: $0) }
            let cleanDate = exam.examDate.replacingOccurrences(of: "-", with: "")
            guard cleanDate.count == 8 else { continue }
            
            lines.append("BEGIN:VEVENT")
            lines.append("UID:\(exam.id)@classflow.app")
            lines.append("DTSTAMP:\(nowUtc)")
            if let examMins = ClassSession.parseTimeMinutes(exam.examTime) {
                let endMins = min(23 * 60 + 59, examMins + 90)
                if endMins > examMins {
                    let startTimeFmt = String(format: "%02d%02d00", examMins / 60, examMins % 60)
                    let endTimeFmt = String(format: "%02d%02d00", endMins / 60, endMins % 60)
                    lines.append("DTSTART;TZID=\(tzID):\(cleanDate)T\(startTimeFmt)")
                    lines.append("DTEND;TZID=\(tzID):\(cleanDate)T\(endTimeFmt)")
                } else {
                    lines.append("DTSTART;VALUE=DATE:\(cleanDate)")
                }
            } else {
                lines.append("DTSTART;VALUE=DATE:\(cleanDate)")
            }
            lines.append("SUMMARY:\(Self.escapeICS("\(exam.examType): \(exam.title) (\(course?.shortName ?? "Exam"))"))")
            if let loc = exam.location, !loc.isEmpty { lines.append("LOCATION:\(Self.escapeICS(loc))") }
            if let notes = exam.notes, !notes.isEmpty { lines.append("DESCRIPTION:\(Self.escapeICS(notes))") }
            lines.append("END:VEVENT")
        }
        
        for holiday in exportHolidays {
            let cleanDate = holiday.date.replacingOccurrences(of: "-", with: "")
            guard cleanDate.count == 8 else { continue }
            lines.append("BEGIN:VEVENT")
            lines.append("UID:holiday-\(holiday.id)@classflow.app")
            lines.append("DTSTAMP:\(nowUtc)")
            lines.append("DTSTART;VALUE=DATE:\(cleanDate)")
            lines.append("SUMMARY:\(Self.escapeICS("Holiday: \(holiday.reason)"))")
            lines.append("END:VEVENT")
        }
        
        lines.append("END:VCALENDAR")
        return lines.map(Self.foldICSLine).joined(separator: "\r\n") + "\r\n"
    }

    private static func buildVTimezoneLines(for timeZone: TimeZone, referenceDate: Date) -> [String] {
        func formatOffset(_ seconds: Int) -> String {
            let sign = seconds >= 0 ? "+" : "-"
            let absSec = abs(seconds)
            let h = absSec / 3600
            let m = (absSec % 3600) / 60
            return String(format: "%@%02d%02d", sign, h, m)
        }

        let currentOffset = timeZone.secondsFromGMT(for: referenceDate)
        let currentName = timeZone.abbreviation(for: referenceDate) ?? "LOCAL"
        let isCurrentlyDST = timeZone.isDaylightSavingTime(for: referenceDate)
        let nextTransition = timeZone.nextDaylightSavingTimeTransition(after: referenceDate)

        var lines = [
            "BEGIN:VTIMEZONE",
            "TZID:\(timeZone.identifier)"
        ]
        if let transition = nextTransition {
            let afterOffset = timeZone.secondsFromGMT(for: transition.addingTimeInterval(3600))
            let afterName = timeZone.abbreviation(for: transition.addingTimeInterval(3600)) ?? "LOCAL"
            let stdOffset = isCurrentlyDST ? afterOffset : currentOffset
            let dstOffset = isCurrentlyDST ? currentOffset : afterOffset
            let stdName = isCurrentlyDST ? afterName : currentName
            let dstName = isCurrentlyDST ? currentName : afterName

            lines.append(contentsOf: [
                "BEGIN:STANDARD",
                "DTSTART:19700101T000000",
                "TZOFFSETFROM:\(formatOffset(dstOffset))",
                "TZOFFSETTO:\(formatOffset(stdOffset))",
                "TZNAME:\(Self.escapeICS(stdName))",
                "END:STANDARD",
                "BEGIN:DAYLIGHT",
                "DTSTART:19700701T000000",
                "TZOFFSETFROM:\(formatOffset(stdOffset))",
                "TZOFFSETTO:\(formatOffset(dstOffset))",
                "TZNAME:\(Self.escapeICS(dstName))",
                "END:DAYLIGHT"
            ])
        } else {
            lines.append(contentsOf: [
                "BEGIN:STANDARD",
                "DTSTART:19700101T000000",
                "TZOFFSETFROM:\(formatOffset(currentOffset))",
                "TZOFFSETTO:\(formatOffset(currentOffset))",
                "TZNAME:\(Self.escapeICS(currentName))",
                "END:STANDARD"
            ])
        }
        lines.append("END:VTIMEZONE")
        return lines
    }

    /// RFC 5545 §3.1 line folding at 75 UTF-8 octets without splitting multi-byte code points.
    private static func foldICSLine(_ line: String) -> String {
        let utf8 = Array(line.utf8)
        guard utf8.count > 75 else { return line }
        var chunks: [String] = []
        var start = 0
        var isFirst = true
        while start < utf8.count {
            let maxOctets = isFirst ? 75 : 74
            var end = min(start + maxOctets, utf8.count)
            // Back off from UTF-8 continuation bytes (10xxxxxx) so we never split a scalar.
            while end < utf8.count && (utf8[end] & 0xC0) == 0x80 && end > start {
                end -= 1
            }
            if end == start {
                end = min(start + maxOctets, utf8.count)
            }
            chunks.append(String(decoding: utf8[start..<end], as: UTF8.self))
            start = end
            isFirst = false
        }
        return chunks.joined(separator: "\r\n ")
    }

    private static func escapeICS(_ value: String) -> String {
        value
            .replacingOccurrences(of: "\\", with: "\\\\")
            .replacingOccurrences(of: "\r\n", with: "\\n")
            .replacingOccurrences(of: "\r", with: "\\n")
            .replacingOccurrences(of: "\n", with: "\\n")
            .replacingOccurrences(of: ";", with: "\\;")
            .replacingOccurrences(of: ",", with: "\\,")
    }
}

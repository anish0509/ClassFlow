import Foundation

extension TimetableStore {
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

    static func priorityWeight(_ priority: TaskPriority) -> Int {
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
}

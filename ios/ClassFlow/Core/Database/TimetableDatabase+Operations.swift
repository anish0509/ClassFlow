import Foundation

extension TimetableDatabase {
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
}

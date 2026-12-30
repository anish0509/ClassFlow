import Foundation

extension TimetableStore {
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
}

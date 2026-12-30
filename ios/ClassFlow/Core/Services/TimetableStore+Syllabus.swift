import Foundation

extension TimetableStore {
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
}

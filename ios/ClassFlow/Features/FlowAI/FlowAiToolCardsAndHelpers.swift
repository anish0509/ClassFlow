import SwiftUI
import UniformTypeIdentifiers
#if canImport(PhotosUI)
import PhotosUI
#endif
#if canImport(PDFKit)
import PDFKit
#endif
#if canImport(UIKit)
import UIKit
#endif



extension FlowAiView {
    func buildReadinessItems(courseHint: String? = nil) -> [FlowAiReadinessCardItem] {
        let matched = findCourse(matching: courseHint)
        let targets = matched.map { [$0] } ?? store.courses
        let today = Calendar.current.startOfDay(for: Date())
        let todayStr = ClassSession.dateString(for: today)

        return targets.compactMap { course -> FlowAiReadinessCardItem? in
            let nextExam = store.exams(for: course.id).filter { !$0.isCompleted && $0.examDate >= todayStr }
                .min(by: { $0.examDate < $1.examDate })
            let topics = store.syllabusTopics(for: course.id)
            if nextExam == nil && topics.isEmpty && matched == nil { return nil }

            let completed = topics.filter { $0.isCompleted }.count
            let total = topics.count
            let daysUntil = nextExam.flatMap { ClassSession.parseDate($0.examDate) }.map {
                Calendar.current.dateComponents([.day], from: today, to: Calendar.current.startOfDay(for: $0)).day ?? 0
            }
            let scheduledRevs = store.tasks(for: course.id).filter {
                let d = $0.description?.lowercased() ?? ""
                return $0.status == .pending && (
                    $0.title.hasPrefix("Revise ") ||
                    $0.title.hasPrefix("Study:") ||
                    d.contains("revision") ||
                    d.contains("prep for")
                )
            }.count
            let attPct = store.attendancePercentage(for: course.id)
            let cov = total > 0 ? (Double(completed) / Double(total)) * 100.0 : 0
            let planBonus = scheduledRevs > 0 ? 15.0 : 0.0
            let urgencyPenalty: Double = (daysUntil ?? 99) <= 3 && total > 0 && cov < 70 ? -20 : ((daysUntil ?? 99) <= 7 && total == 0 ? -15 : 0)
            let score = total == 0
                ? max(15, min(95, Int(round(55 + planBonus + urgencyPenalty))))
                : max(5, min(100, Int(round(cov * 0.78 + planBonus + attPct * 0.08 + urgencyPenalty))))

            let statusLabel: String
            if total == 0 && nextExam != nil { statusLabel = "No syllabus topics yet" }
            else if score >= 80 { statusLabel = "Exam Ready" }
            else if (daysUntil ?? 99) <= 5 && cov < 60 { statusLabel = "Urgent Revision" }
            else if scheduledRevs == 0 && completed < total { statusLabel = "Needs Study Blocks" }
            else { statusLabel = "On Track" }

            return FlowAiReadinessCardItem(
                courseName: course.name,
                colorHex: course.colorHex,
                examTitle: nextExam?.title,
                daysUntil: daysUntil,
                completedTopics: completed,
                totalTopics: total,
                scheduledRevisions: scheduledRevs,
                readinessScore: score,
                statusLabel: statusLabel
            )
        }
        .sorted { ($0.daysUntil ?? Int.max, $0.readinessScore) < ($1.daysUntil ?? Int.max, $1.readinessScore) }
    }

    func buildWeeklyAudit() -> (totalHours: Double, peakDay: String?, clashes: [String], bestGap: String?, days: [FlowAiDayLoad]) {
        let weekOrder = ["monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"]
        var clashes: [String] = []
        var bestGap: String? = nil
        var bestGapMins = 0

        let loads: [FlowAiDayLoad] = weekOrder.map { day in
            let list = store.sessions(for: day)
                .filter {
                    let mode = $0.repeatMode.lowercased()
                    return mode == "weekly" || mode == "bi-weekly" || mode == "biweekly"
                }
                .sorted { $0.startMinutes < $1.startMinutes }

            for i in 0..<list.count {
                for j in (i + 1)..<list.count {
                    if max(list[i].startMinutes, list[j].startMinutes) < min(list[i].endMinutes, list[j].endMinutes) {
                        let c1 = store.course(for: list[i].courseId)?.shortName ?? "Class"
                        let c2 = store.course(for: list[j].courseId)?.shortName ?? "Class"
                        clashes.append("\(day.capitalized): \(c1) (\(list[i].startTime)) overlaps \(c2) (\(list[j].startTime))")
                    }
                }
            }

            if !list.isEmpty {
                var cursor = 8 * 60
                for s in list {
                    if s.startMinutes > cursor && (s.startMinutes - cursor) > bestGapMins {
                        bestGapMins = s.startMinutes - cursor
                        bestGap = "\(day.prefix(3).capitalized) \(ClassSession.format24Hour(cursor))–\(s.startTime) (\(bestGapMins / 60)h \(bestGapMins % 60)m)"
                    }
                    cursor = max(cursor, s.endMinutes)
                }
                if 20 * 60 > cursor && (20 * 60 - cursor) > bestGapMins {
                    bestGapMins = 20 * 60 - cursor
                    bestGap = "\(day.prefix(3).capitalized) \(ClassSession.format24Hour(cursor))–20:00 (\(bestGapMins / 60)h \(bestGapMins % 60)m)"
                }
            }

            let mins = list.reduce(0) { sum, session in
                let mode = session.repeatMode.lowercased()
                let weighted = (mode == "bi-weekly" || mode == "biweekly") ? (session.durationMinutes / 2) : session.durationMinutes
                return sum + weighted
            }
            return FlowAiDayLoad(dayName: String(day.prefix(3)).capitalized, classCount: list.count, totalMinutes: mins)
        }

        let totalHours = Double(loads.reduce(0) { $0 + $1.totalMinutes }) / 60.0
        let peak = loads.filter { $0.totalMinutes > 0 }.max { $0.totalMinutes < $1.totalMinutes }
            .map { "\($0.dayName) (\(String(format: "%.1f", Double($0.totalMinutes) / 60.0))h)" }
        return (totalHours, peak, clashes, bestGap, loads)
    }

    func buildSyllabusCard(courseHint: String?) -> FlowAiInlineCard? {
        let trimmedHint = courseHint?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let course: Course? = if !trimmedHint.isEmpty {
            findCourse(matching: trimmedHint)
        } else {
            store.courses.first(where: { !store.syllabusTopics(for: $0.id).isEmpty }) ?? store.courses.first
        }
        guard let course else { return nil }
        let topics = store.syllabusTopics(for: course.id)
        let items = topics.prefix(10).map {
            FlowAiSyllabusCardItem(id: $0.id, unitTitle: $0.unitTitle, topicTitle: $0.topicTitle, isCompleted: $0.isCompleted, estimatedMinutes: $0.estimatedMinutes)
        }
        return .syllabus(courseName: course.name, completedCount: topics.filter(\.isCompleted).count, totalCount: topics.count, topics: items)
    }

    func buildExamCardItems(courseHint: String? = nil) -> [FlowAiExamCardItem] {
        let todayStr = ClassSession.dateString(for: Date())
        let matched = findCourse(matching: courseHint)
        return store.exams
            .filter { !$0.isCompleted && $0.examDate >= todayStr && (matched == nil || $0.courseId == matched?.id) }
            .sorted { $0.examDate < $1.examDate }
            .map { e in
                FlowAiExamCardItem(
                    id: e.id,
                    title: e.title,
                    examType: e.examType,
                    examDate: e.examDate,
                    examTime: e.examTime,
                    location: e.location,
                    courseName: e.courseId.flatMap { store.course(for: $0)?.shortName },
                    isCompleted: e.isCompleted
                )
            }
    }

    func buildHolidayCardItems() -> [FlowAiHolidayCardItem] {
        store.holidays
            .sorted { $0.date < $1.date }
            .map { FlowAiHolidayCardItem(id: $0.id, date: $0.date, reason: $0.reason, isAcademic: $0.isAcademic) }
    }

    func resolveExactDateIfDateLike(_ raw: String) -> String? {
        let lower = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !lower.isEmpty else { return nil }
        let dateKeywords = ["today", "tomorrow", "yesterday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"]
        if lower.contains(where: { $0.isNumber }) || dateKeywords.contains(where: { lower.contains($0) }) {
            return ClassSession.dateString(for: resolveDate(from: raw))
        }
        return nil
    }

    func buildGuidance(for rawTopic: String) -> (title: String, steps: [String], tabLabel: String?, targetTabIndex: Int?) {
        let lower = rawTopic.lowercased()
        if lower.contains("backup") || lower.contains("export") || lower.contains("import") || lower.contains("qr") || lower.contains("ics") {
            return ("Share, Import & Backups", ["Open Settings -> Data & Backup.", "Use Share Timetable to export QR or .cf1 backups.", "Use Auto-Backup (.cf1) or Export Calendar (.ics) for external calendars."], "Settings", 3)
        }
        if lower.contains("holiday") || lower.contains("break") {
            return ("Managing Academic Holidays", ["Ask Flow AI directly, e.g. \"Mark tomorrow as holiday\" or \"Show holidays\".", "Or open Settings -> Academic Holidays to add/remove holiday dates without hurting attendance %."], "Settings", 3)
        }
        if lower.contains("goal") || lower.contains("bunk") || lower.contains("attendance") || lower.contains("syllabus") || lower.contains("course") {
            return ("Courses, Attendance & Syllabus", ["Open the Courses tab and tap any course card.", "Adjust its target attendance % (e.g. 75% or 80%), syllabus checklist, or course files.", "Use Flow AI to paste a syllabus or generate a revision plan."], "Courses", 2)
        }
        if lower.contains("week") || lower.contains("timetable") || lower.contains("grid") || lower.contains("clash") {
            return ("Schedule Grid & Views", ["Open the Schedule tab and switch between Week, 3-Day, 1-Day, or Month views.", "Tap any class slot to log attendance directly from the grid."], "Schedule", 1)
        }
        if lower.contains("notif") || lower.contains("widget") || lower.contains("appearance") || lower.contains("theme") || lower.contains("gemini") {
            return ("Preferences, Notifications & Widgets", ["Open Settings to configure notifications, theme appearance, widgets, and your Gemini API key.", "On Home, tap the bottom-right + button anytime to add classes, courses, tasks, or exams."], "Settings", 3)
        }
        return ("ClassFlow Quick Guide", ["Use Home for daily lectures, streak & attendance logging.", "Use Schedule for 24-hour timetable views and Courses for goals & syllabus.", "Use Flow AI to ask questions, scan timetables/syllabi, or make edits in plain English."], "Home", 0)
    }

    func suggestionsForTool(_ toolName: String?) -> [String] {
        switch toolName {
        case "deleteClasses", "rescheduleClass", "swapClasses", "declareHolidayRange", "batchImportTimetable",
             "updateCourseSettings", "removeHoliday", "deleteTask", "markExamDone", "deleteExam":
            return ["Undo", "Today's schedule", "Analyze my week"]
        case "getExamReadiness", "saveSyllabusTopics", "generateRevisionPlan", "getUpcomingExams":
            return ["Due tasks", "When am I free?", "Today's schedule"]
        case "getWeeklyWorkload", "getHolidays":
            return ["Daily briefing", "Today's schedule", "Exam readiness"]
        default:
            return Array(proactiveBaseChips.prefix(4))
        }
    }

    var proactiveBaseChips: [String] {
        var chips: [String] = ["Daily briefing"]
        let hasLow = store.courses.contains { store.attendancePercentage(for: $0.id) < Double($0.minAttendanceRequirement ?? store.minAttendanceGoal) }
        if hasLow { chips.append("Low attendance") }
        let todayStr = ClassSession.dateString(for: Date())
        if store.exams.contains(where: { !$0.isCompleted && $0.examDate >= todayStr }) {
            chips.append("Exam readiness")
        }
        if store.tasks.contains(where: { $0.status == .pending }) {
            chips.append("Due tasks")
        }
        chips.append("Today's schedule")
        chips.append("Analyze my week")
        if !isGeminiConfigured { chips.append("Setup Gemini") }
        return Array(chips.prefix(6))
    }

    private func mutateInlineCards(_ transform: (FlowAiInlineCard) -> FlowAiInlineCard?) {
        for idx in messages.indices {
            if let existing = messages[idx].inlineCard {
                messages[idx].inlineCard = transform(existing)
            }
        }
    }

    private func clearStaleUndoBadges(force: Bool = false) {
        if force || undoStack.isEmpty {
            for idx in messages.indices {
                messages[idx].canUndo = false
            }
        }
    }

    func appendAssistantMessage(
        text: String,
        actionBadge: String? = nil,
        suggestions: [String] = [],
        canUndo: Bool = false,
        retryQuery: String? = nil,
        inlineCard: FlowAiInlineCard? = nil
    ) {
        clearStaleUndoBadges(force: canUndo)
        messages.append(
            FlowAiChatMessage(
                isUser: false,
                text: text,
                actionBadge: actionBadge,
                suggestions: suggestions,
                canUndo: canUndo,
                retryQuery: retryQuery,
                inlineCard: inlineCard
            )
        )
    }

    func triggerUndoFromCard() {
        clearStaleUndoBadges(force: true)
        let res = executeUndoAction()
        let ok = (res.json["ok"] as? Bool) == true
        let text = ok ? "Reverted your last action cleanly." : "Nothing left to undo."
        appendAssistantMessage(text: text, actionBadge: res.badge, suggestions: ["Today's schedule", "Analyze my week"])
    }

    private func markScheduleAttendanceFromCard(_ item: FlowAiScheduleCardItem, status: AttendanceStatus) {
        store.markAttendance(classId: item.classId, courseId: item.courseId, date: item.dateStr, status: status)
        mutateInlineCards { card in
            guard case .schedule(let dateLabel, let reason, var items) = card else { return card }
            for i in items.indices where items[i].id == item.id {
                items[i].status = status.rawValue
            }
            return .schedule(dateLabel: dateLabel, holidayReason: reason, items: items)
        }
        appendAssistantMessage(text: "Marked **\(item.shortName)** \(status.title).", actionBadge: "Marked \(status.title)")
    }

    private func completeTaskFromCard(_ task: FlowAiTaskCardItem) {
        guard let original = store.tasks.first(where: { $0.id == task.id }) else { return }
        undoStack.append(.completedTask(original))
        store.toggleTask(id: task.id)
        mutateInlineCards { card in
            guard case .tasks(let list) = card else { return card }
            let remaining = list.filter { $0.id != task.id }
            return remaining.isEmpty ? nil : .tasks(remaining)
        }
        appendAssistantMessage(text: "Completed **\(task.title)**.", actionBadge: "Task Completed", canUndo: true)
    }

    private func completeExamFromCard(_ exam: FlowAiExamCardItem) {
        guard let original = store.exams.first(where: { $0.id == exam.id }) else { return }
        undoStack.append(.updatedExam(original))
        store.toggleExamCompleted(id: exam.id)
        mutateInlineCards { card in
            guard case .exams(let list) = card else { return card }
            let remaining = list.filter { $0.id != exam.id }
            return remaining.isEmpty ? nil : .exams(remaining)
        }
        appendAssistantMessage(text: "Completed **\(exam.title)**.", actionBadge: "Completed \(exam.title)", canUndo: true)
    }

    func describeToolConfirmation(name: String, args: [String: Any], turnTargetSemesterHint: String? = nil) -> (title: String, detail: String, confirmLabel: String) {
        switch name {
        case "deleteClasses":
            let c = (args["courseQuery"] as? String) ?? (args["courseName"] as? String) ?? "specified course"
            let scope = (args["scope"] as? String) ?? "today"
            return ("Delete Classes?", "Remove classes for \(c) (scope: \(scope)).", "Delete")
        case "deleteTask":
            let q = (args["titleQuery"] as? String) ?? (args["titleHint"] as? String) ?? "matching task"
            return ("Delete Task?", "Delete task matching \"\(q)\".", "Delete")
        case "deleteExam":
            let q = (args["titleQuery"] as? String) ?? (args["titleHint"] as? String) ?? "matching exam"
            return ("Delete Exam?", "Delete exam matching \"\(q)\".", "Delete")
        case "deleteSemester":
            let s = (args["name"] as? String) ?? "semester"
            return ("Delete Semester?", "Permanently delete semester \"\(s)\" and all its courses and classes.", "Delete Semester")
        case "removeHoliday":
            let q = (args["dateOrReason"] as? String) ?? (args["date"] as? String) ?? "matching holiday"
            return ("Remove Holiday?", "Remove holiday matching \"\(q)\".", "Remove")
        case "declareHolidayRange":
            let s = (args["startDate"] as? String) ?? "start"
            let e = (args["endDate"] as? String) ?? s
            let r = (args["reason"] as? String) ?? "Academic Holiday"
            return ("Declare Holiday Range?", "Mark \(r) from \(s) to \(e). Attendance history is preserved.", "Declare")
        case "batchImportTimetable":
            let targetArg = ((args["targetSemesterName"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)).flatMap { $0.isEmpty ? nil : $0 } ?? turnTargetSemesterHint
            let createIfMissing = (args["createSemesterIfMissing"] as? Bool) ?? (targetArg != nil)
            let count: Int = {
                guard let raw = args["entriesJson"] as? String,
                      let data = raw.data(using: .utf8),
                      let arr = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] else { return 0 }
                return arr.count
            }()
            if let targetArg {
                if let existing = resolveSemester(matching: targetArg) {
                    return ("Import Timetable?", "Import \(count) class session(s) into '\(existing.name)'.", "Import")
                } else if createIfMissing {
                    return ("Create Semester & Import?", "Create & switch to '\(targetArg)' and import \(count) class session(s).", "Create & Import")
                }
            }
            let active = store.activeSemester()?.name ?? "your active semester"
            return ("Import Timetable?", "Import \(count) extracted class session(s) into '\(active)' (active semester).", "Import")
        case "saveSyllabusTopics":
            let c = (args["courseQuery"] as? String) ?? "course"
            return ("Save Syllabus Topics?", "Add extracted syllabus units/topics to \(c).", "Save Topics")
        case "updateCourseSettings":
            let c = (args["courseQuery"] as? String) ?? "course"
            return ("Update Course Settings?", "Apply updated goal/room/instructor settings to \(c).", "Apply")
        default:
            return ("Confirm Action?", "Apply requested change?", "Confirm")
        }
    }

    private func removeHolidayFromCard(_ holiday: FlowAiHolidayCardItem) {
        guard let original = store.holidays.first(where: { $0.id == holiday.id }) else { return }
        pendingConfirmationQueue.append(
            PendingDestructiveConfirmation(
                title: "Remove Holiday?",
                detail: "Remove \"\(holiday.reason)\" (\(holiday.date)) from your holiday calendar?",
                confirmLabel: "Remove"
            ) {
                undoStack.append(.removedHolidays([original], description: original.reason))
                store.deleteHoliday(id: holiday.id)
                mutateInlineCards { card in
                    guard case .holidays(let list) = card else { return card }
                    let remaining = list.filter { $0.id != holiday.id }
                    return remaining.isEmpty ? nil : .holidays(remaining)
                }
                appendAssistantMessage(text: "Removed holiday **\(holiday.reason)** (\(holiday.date)).", actionBadge: "Removed Holiday", canUndo: true)
            }
        )
    }

    private func toggleSyllabusTopicFromCard(_ topic: FlowAiSyllabusCardItem) {
        store.toggleSyllabusTopic(id: topic.id)
        mutateInlineCards { card in
            guard case .syllabus(let cName, _, let total, var list) = card else { return card }
            guard list.contains(where: { $0.id == topic.id }) else { return card }
            for i in list.indices where list[i].id == topic.id {
                list[i].isCompleted.toggle()
            }
            let completed = store.courses.first(where: { $0.name == cName })
                .map { store.syllabusTopics(for: $0.id).filter(\.isCompleted).count }
                ?? list.filter(\.isCompleted).count
            return .syllabus(courseName: cName, completedCount: completed, totalCount: total, topics: list)
        }
    }

    @ViewBuilder
    func inlineCardView(_ card: FlowAiInlineCard) -> some View {
        switch card {
        case .schedule(let dateLabel, let holidayReason, let items):
            VStack(alignment: .leading, spacing: 8) {
                Text(holidayReason.map { "\(dateLabel) • Holiday: \($0)" } ?? dateLabel.uppercased())
                    .font(.system(size: 11, weight: .bold))
                    .foregroundColor(holidayReason != nil ? .green : .secondary)

                ForEach(items) { item in
                    HStack(spacing: 8) {
                        RoundedRectangle(cornerRadius: 2)
                            .fill(Color(hex: item.colorHex))
                            .frame(width: 3, height: 28)
                        VStack(alignment: .leading, spacing: 1) {
                            Text(item.courseName)
                                .font(.system(size: 13, weight: .semibold))
                                .lineLimit(1)
                            Text("\(item.startTime)–\(item.endTime)\(item.room.isEmpty ? "" : " · \(item.room)")")
                                .font(.system(size: 11))
                                .foregroundColor(.secondary)
                        }
                        Spacer()
                        if item.status != AttendanceStatus.cancelled.rawValue {
                            Button {
                                markScheduleAttendanceFromCard(item, status: .present)
                            } label: {
                                Image(systemName: item.status == AttendanceStatus.present.rawValue ? "checkmark.circle.fill" : "checkmark.circle")
                                    .foregroundColor(.green)
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Mark \(item.courseName) present")

                            Button {
                                markScheduleAttendanceFromCard(item, status: .absent)
                            } label: {
                                Image(systemName: item.status == AttendanceStatus.absent.rawValue ? "xmark.circle.fill" : "xmark.circle")
                                    .foregroundColor(.pink)
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Mark \(item.courseName) absent")
                        }
                    }
                    .padding(8)
                    .background(RoundedRectangle(cornerRadius: 10).fill(.ultraThinMaterial))
                }
            }

        case .tasks(let tasks):
            VStack(alignment: .leading, spacing: 6) {
                ForEach(tasks.prefix(8)) { task in
                    HStack(spacing: 8) {
                        Button {
                            completeTaskFromCard(task)
                        } label: {
                            Image(systemName: "circle")
                                .foregroundColor(task.priority == "high" ? .pink : .orange)
                        }
                        .buttonStyle(.plain)

                        VStack(alignment: .leading, spacing: 1) {
                            Text(task.title).font(.system(size: 13, weight: .medium)).lineLimit(1)
                            if let due = task.dueDate, !due.isEmpty {
                                Text("Due \(due)").font(.system(size: 10.5)).foregroundColor(.secondary)
                            }
                        }
                        Spacer()
                    }
                    .padding(7)
                    .background(RoundedRectangle(cornerRadius: 9).fill(.ultraThinMaterial))
                }
            }

        case .exams(let exams):
            VStack(alignment: .leading, spacing: 6) {
                Text("UPCOMING EXAMS").font(.system(size: 10.5, weight: .bold)).foregroundColor(.secondary)
                ForEach(exams.prefix(8)) { exam in
                    HStack(spacing: 8) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(exam.title)
                                .font(.system(size: 13, weight: .semibold))
                                .lineLimit(1)
                            let locSuffix = exam.location.flatMap { $0.isEmpty ? nil : " · \($0)" } ?? ""
                            Text("\(exam.examDate) · \(exam.examTime)\(exam.courseName.map { " · \($0)" } ?? "")\(locSuffix)")
                                .font(.system(size: 10.5))
                                .foregroundColor(.secondary)
                        }
                        Spacer()
                        Button {
                            completeExamFromCard(exam)
                        } label: {
                            Image(systemName: exam.isCompleted ? "checkmark.circle.fill" : "checkmark.circle")
                                .foregroundColor(.green)
                        }
                        .buttonStyle(.plain)
                    }
                    .padding(7)
                    .background(RoundedRectangle(cornerRadius: 9).fill(.ultraThinMaterial))
                }
            }

        case .holidays(let holidays):
            VStack(alignment: .leading, spacing: 6) {
                Text("ACADEMIC HOLIDAYS").font(.system(size: 10.5, weight: .bold)).foregroundColor(.secondary)
                ForEach(holidays.prefix(10)) { holiday in
                    HStack(spacing: 8) {
                        Image(systemName: "sun.max.fill")
                            .font(.system(size: 13))
                            .foregroundColor(.green)
                        VStack(alignment: .leading, spacing: 1) {
                            Text(holiday.reason).font(.system(size: 13, weight: .semibold)).lineLimit(1)
                            Text(holiday.date).font(.system(size: 10.5)).foregroundColor(.secondary)
                        }
                        Spacer()
                        Button("Remove") {
                            removeHolidayFromCard(holiday)
                        }
                        .font(.system(size: 11, weight: .bold))
                        .foregroundColor(.pink)
                        .buttonStyle(.plain)
                    }
                    .padding(7)
                    .background(RoundedRectangle(cornerRadius: 9).fill(.ultraThinMaterial))
                }
            }

        case .guidance(let title, let steps, let tabLabel, let targetTabIndex):
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text(title).font(.system(size: 12.5, weight: .bold))
                    Spacer()
                    if let tabLabel, let targetTabIndex {
                        Button {
                            NavigationCoordinator.shared.selectedTabIndex = targetTabIndex
                            dismiss()
                        } label: {
                            Label("Open \(tabLabel)", systemImage: "arrow.up.right")
                                .font(.system(size: 11, weight: .bold))
                                .padding(.horizontal, 9)
                                .padding(.vertical, 4)
                                .background(Capsule().fill(Color.blue.opacity(0.16)))
                                .foregroundColor(.blue)
                        }
                        .buttonStyle(.plain)
                    }
                }
                ForEach(Array(steps.enumerated()), id: \.offset) { idx, step in
                    Text("\(idx + 1). \(step)")
                        .font(.system(size: 11.5))
                        .foregroundColor(.secondary)
                }
            }
            .padding(8)
            .background(RoundedRectangle(cornerRadius: 10).fill(.ultraThinMaterial))

        case .readiness(let items):
            VStack(alignment: .leading, spacing: 8) {
                ForEach(items) { item in
                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text(item.courseName).font(.system(size: 13, weight: .semibold)).lineLimit(1)
                            Spacer()
                            Text("\(item.readinessScore)%")
                                .font(.system(size: 12, weight: .bold))
                                .foregroundColor(item.readinessScore >= 80 ? .green : (item.readinessScore >= 55 ? .orange : .pink))
                        }
                        ProgressView(value: Double(item.readinessScore), total: 100)
                            .tint(item.readinessScore >= 80 ? .green : (item.readinessScore >= 55 ? .orange : .pink))
                        HStack {
                            Text("\(item.completedTopics)/\(item.totalTopics) topics · \(item.statusLabel)")
                                .font(.system(size: 10.5))
                                .foregroundColor(.secondary)
                            Spacer()
                            if item.totalTopics > item.completedTopics && item.scheduledRevisions == 0 {
                                Button("Plan Revision") {
                                    let res = executeTool(name: "generateRevisionPlan", args: ["courseQuery": item.courseName])
                                    messages.append(FlowAiChatMessage(isUser: false, text: "Scheduled study blocks for **\(item.courseName)** into free timetable gaps.", actionBadge: res.badge))
                                }
                                .font(.system(size: 10.5, weight: .bold))
                            }
                        }
                    }
                    .padding(8)
                    .background(RoundedRectangle(cornerRadius: 10).fill(.ultraThinMaterial))
                }
            }

        case .weeklyAudit(let totalHours, let peakDay, let clashes, let bestGap, let days):
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Text("WEEKLY AUDIT").font(.system(size: 10.5, weight: .bold)).foregroundColor(.secondary)
                    Spacer()
                    Text("\(String(format: "%.1f", totalHours)) hrs/wk").font(.system(size: 11.5, weight: .bold)).foregroundColor(.blue)
                }
                HStack(alignment: .bottom, spacing: 6) {
                    let maxMins = max(60, days.map(\.totalMinutes).max() ?? 60)
                    ForEach(days) { d in
                        VStack(spacing: 3) {
                            RoundedRectangle(cornerRadius: 4)
                                .fill(d.totalMinutes > 0 ? Color.blue : Color.secondary.opacity(0.2))
                                .frame(height: max(4, CGFloat(d.totalMinutes) / CGFloat(maxMins) * 38))
                            Text(d.dayName).font(.system(size: 9.5, weight: .semibold)).foregroundColor(.secondary)
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
                if !clashes.isEmpty {
                    Text("⚠️ \(clashes.joined(separator: "\n"))")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundColor(.pink)
                } else {
                    Text("✅ Zero clashes\(peakDay.map { " · Peak: \($0)" } ?? "")\(bestGap.map { "\nBest gap: \($0)" } ?? "")")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundColor(.green)
                }
            }
            .padding(8)
            .background(RoundedRectangle(cornerRadius: 10).fill(.ultraThinMaterial))

        case .syllabus(let courseName, let completedCount, let totalCount, let topics):
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    Text(courseName).font(.system(size: 12.5, weight: .bold))
                    Spacer()
                    Text("\(completedCount)/\(totalCount)").font(.system(size: 11, weight: .bold)).foregroundColor(.blue)
                }
                ForEach(topics) { topic in
                    Button {
                        toggleSyllabusTopicFromCard(topic)
                    } label: {
                        HStack(spacing: 8) {
                            Image(systemName: topic.isCompleted ? "checkmark.circle.fill" : "circle")
                                .foregroundColor(topic.isCompleted ? .green : .secondary)
                            Text(topic.topicTitle)
                                .font(.system(size: 12.5))
                                .strikethrough(topic.isCompleted)
                                .foregroundColor(topic.isCompleted ? .secondary : .primary)
                            Spacer()
                        }
                    }
                    .buttonStyle(.plain)
                }
            }
            .padding(8)
            .background(RoundedRectangle(cornerRadius: 10).fill(.ultraThinMaterial))
        }
    }

    func persistMessages(_ items: [FlowAiChatMessage]) {
        let tail = Array(items.suffix(40))
        if let data = try? JSONEncoder().encode(tail) {
            UserDefaults.standard.set(data, forKey: Self.historyStorageKey)
        }
    }

    func loadPersistedMessages() -> [FlowAiChatMessage] {
        guard let data = UserDefaults.standard.data(forKey: Self.historyStorageKey),
              let decoded = try? JSONDecoder().decode([FlowAiChatMessage].self, from: data) else {
            return []
        }
        return decoded.map { msg in
            var copy = msg
            copy.canUndo = false
            return copy
        }
    }

}

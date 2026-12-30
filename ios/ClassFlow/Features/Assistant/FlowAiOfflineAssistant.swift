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
    // MARK: - Free Study Gaps & Rich Offline Assistant

    func freeWindowsText(for date: Date) -> String {
        let sessions = store.sessions(forDate: date).sorted { $0.startMinutes < $1.startMinutes }
        guard sessions.count >= 2 else {
            return sessions.isEmpty ? "Entire day is free (no scheduled classes)." : "Only 1 class today; plenty of open study time around it."
        }
        var gaps: [String] = []
        for idx in 0..<(sessions.count - 1) {
            let currentEnd = sessions[idx].endMinutes
            let nextStart = sessions[idx + 1].startMinutes
            if nextStart - currentEnd >= 20 {
                let mins = nextStart - currentEnd
                gaps.append("\(sessions[idx].endTime)–\(sessions[idx + 1].startTime) (\(mins)m)")
            }
        }
        return gaps.isEmpty ? "Back-to-back schedule with no long gaps between classes." : gaps.joined(separator: ", ")
    }

    private func extractFirstMatch(pattern: String, in text: String) -> String? {
        guard let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) else { return nil }
        let range = NSRange(text.startIndex..<text.endIndex, in: text)
        guard let match = regex.firstMatch(in: text, options: [], range: range),
              let swiftRange = Range(match.range, in: text) else { return nil }
        return String(text[swiftRange])
    }

    private func extractOrderedCourses(in lower: String) -> [Course] {
        var hits: [(offset: String.Index, course: Course)] = []
        for c in store.courses {
            if let r = lower.range(of: c.shortName.lowercased()) ?? lower.range(of: c.name.lowercased()) {
                hits.append((r.lowerBound, c))
            }
        }
        hits.sort { $0.offset < $1.offset }
        var seen: Set<String> = []
        return hits.compactMap { entry in
            seen.insert(entry.course.id).inserted ? entry.course : nil
        }
    }

    func normalizeOfflineShorthand(_ lower: String) -> String {
        var s = lower
        let pairs: [(String, String)] = [
            (#"(?<![a-z0-9\-])(\d+)(?:st|nd|rd|th)\s*(?:sem|semester)(?![a-z0-9\-])"#, "semester $1"),
            (#"(?<![a-z0-9\-])(?:sem|sems)(?![a-z0-9\-])"#, "semester"),
            (#"(?<![a-z0-9\-])attendence(?![a-z0-9\-])"#, "attendance"),
            (#"(?<![a-z0-9\-])att(?![a-z0-9\-])"#, "attendance"),
            (#"(?<![a-z0-9\-])(?:tmrw|tomm|tomorow|tom)(?![a-z0-9\-])"#, "tomorrow"),
            (#"(?<![a-z0-9\-])tdy(?![a-z0-9\-])"#, "today"),
            (#"(?<![a-z0-9\-])tt(?![a-z0-9\-])"#, "timetable"),
            (#"(?<![a-z0-9\-])sched(?![a-z0-9\-])"#, "schedule"),
            (#"(?<![a-z0-9\-])hw(?![a-z0-9\-])"#, "homework"),
            (#"(?<![a-z0-9\-])(?:assgn|asmt)(?![a-z0-9\-])"#, "assignment")
        ]
        for (pat, rep) in pairs {
            s = s.replacingOccurrences(of: pat, with: rep, options: .regularExpression)
        }
        return s
    }

    func extractOfflineSemesterName(from text: String) -> String? {
        if let m = extractFirstMatch(pattern: #"\b(?:sem|semester)\s*[-_]?\s*(\d{1,2})\b"#, in: text) {
            let digits = m.filter { $0.isNumber }
            return digits.isEmpty ? nil : "Semester \(digits)"
        }
        if let m = extractFirstMatch(pattern: #"\b(\d{1,2})(?:st|nd|rd|th)\s*(?:sem|semester)\b"#, in: text) {
            let digits = m.filter { $0.isNumber }
            return digits.isEmpty ? nil : "Semester \(digits)"
        }
        if let m = extractFirstMatch(pattern: #"\b(?:fall|spring|summer|winter|autumn|monsoon)\s+\d{4}\b"#, in: text) {
            return m.capitalized
        }
        return nil
    }

    func processLocally(for trimmed: String) -> (reply: String, actionBadge: String?, suggestions: [String], canUndo: Bool, inlineCard: FlowAiInlineCard?) {
        let lower = normalizeOfflineShorthand(trimmed.lowercased())

        // 0. Undo / Revert last action
        if lower.contains("revert") || lower.contains("undo") || lower.contains("bring back") {
            let res = executeUndoAction()
            let ok = (res.json["ok"] as? Bool) == true
            return (
                ok ? "Restored your timetable and data back to the previous state. 🔄" : "Nothing recent to undo yet.",
                res.badge,
                ["Today's schedule", "Analyze my week"],
                false,
                nil
            )
        }

        // 0.25 Semester Management (list / switch / create — before AddCourse!)
        if lower.contains("show semester") || lower.contains("list semester") || lower.contains("my semester") || lower.contains("which semester") || lower.contains("current semester") || lower == "semesters" {
            let lines = store.semesters.map { "• **\($0.name)** (\($0.startDate) → \($0.endDate))\($0.isActive ? " — **Active**" : "")" }.joined(separator: "\n")
            return (lines.isEmpty ? "No semesters set up yet." : "**Your Semesters:**\n\(lines)", nil, ["Today's schedule", "Attendance status"], false, nil)
        }
        if (lower.contains("switch") || lower.contains("open") || lower.contains("activate") || lower.contains("change")) && lower.contains("semester"),
           let semName = extractOfflineSemesterName(from: trimmed) {
            let res = executeTool(name: "switchSemester", args: ["name": semName])
            let ok = (res.json["ok"] as? Bool) == true
            return (ok ? "Switched to **\(res.json["name"] as? String ?? semName)**." : (res.json["error"] as? String ?? "Semester not found."), res.badge, ["Today's schedule", "Undo"], res.canUndo, nil)
        }
        if (lower.contains("create") || lower.contains("add") || lower.contains("new") || lower.contains("start") || lower.contains("make")) && lower.contains("semester"),
           let semName = extractOfflineSemesterName(from: trimmed) {
            let res = executeTool(name: "createSemester", args: ["name": semName, "makeActive": true])
            let ok = (res.json["ok"] as? Bool) == true
            let wasCreated = (res.json["created"] as? Bool) == true
            let msg = ok
                ? (wasCreated ? "Created **\(semName)** and set it as active." : "**\(semName)** is now your active semester.")
                : (res.json["error"] as? String ?? "Could not create semester.")
            return (msg, res.badge, ["Today's schedule", "Undo"], res.canUndo, nil)
        }

        // 0.5 Toggle syllabus topic (before general attendance/task "mark"/"complete" matching)
        if lower.contains("syllabus topic") || lower.contains("check off") || lower.contains("reopen topic") ||
            (lower.contains("topic") && (lower.contains("complete") || lower.contains("done") || lower.contains("mark"))) {
            let course = findCourse(matching: trimmed)
            let pool = course.map { store.syllabusTopics(for: $0.id) } ?? store.syllabusTopics
            if let topicMatch = pool.first(where: { lower.contains($0.topicTitle.lowercased()) || lower.contains($0.unitTitle.lowercased()) }) {
                let wantDone = !lower.contains("reopen") && !lower.contains("uncheck")
                let res = executeTool(name: "toggleSyllabusTopic", args: [
                    "topicQuery": topicMatch.topicTitle,
                    "courseQuery": course?.shortName as Any,
                    "completed": wantDone
                ])
                return ("Updated **\(topicMatch.topicTitle)**.", res.badge, ["Exam readiness", "Daily briefing"], false, res.card)
            }
        }

        // 0.6 Generate revision plan or save pasted multi-line syllabus topics
        if lower.contains("revision plan") || lower.contains("study plan") || lower.contains("study schedule") {
            if let course = findCourse(matching: trimmed) ?? store.courses.first {
                let res = executeTool(name: "generateRevisionPlan", args: ["courseQuery": course.shortName])
                let count = res.json["scheduledCount"] as? Int ?? 0
                let msg = count > 0
                    ? "Scheduled **\(count) study block(s)** for **\(course.shortName)** into free timetable gaps."
                    : "No incomplete syllabus topics or free gaps found for **\(course.shortName)** yet."
                return (msg, res.badge, ["Exam readiness", "Due tasks"], false, nil)
            }
        }
        let multiLines = trimmed.components(separatedBy: .newlines).map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { $0.count >= 3 }
        if lower.contains("save syllabus") || (multiLines.count >= 2 && (lower.contains("unit ") || lower.contains("syllabus") || lower.contains("chapter") || multiLines.allSatisfy { $0.hasPrefix("-") || $0.hasPrefix("*") || $0.contains(":") })) {
            let course = findCourse(matching: trimmed) ?? store.courses.first
            if let course {
                let filteredLines = multiLines.filter { !$0.lowercased().hasPrefix("save syllabus") }
                let joined = (filteredLines.isEmpty ? [trimmed] : filteredLines).joined(separator: "\n")
                let res = executeTool(name: "saveSyllabusTopics", args: ["courseQuery": course.shortName, "topicsJson": joined])
                let saved = res.json["savedCount"] as? Int ?? 0
                return ("Saved **\(saved) syllabus topics** to **\(course.shortName)**.", res.badge, ["Generate revision plan", "Exam readiness"], false, res.card)
            }
        }

        // 1. Proactive Daily Briefing
        if lower.contains("briefing") || lower.contains("brief me") {
            let todayCard = buildScheduleCard(for: Date())
            let todayCount = store.sessions(forDate: Date()).count
            let nextText = store.nextUpcomingClass(for: Date()).map { "Next: **\($0.course.shortName)** at \($0.session.startTime)" } ?? "All done for today"
            let lowCourses = store.courses.filter { store.attendancePercentage(for: $0.id) < Double($0.minAttendanceRequirement ?? store.minAttendanceGoal) }
            let pendingCount = store.tasks.filter { $0.status == .pending }.count
            let readiness = buildReadinessItems()
            var lines: [String] = ["📅 **Today:** \(todayCount) class(es) · \(nextText)"]
            if !lowCourses.isEmpty {
                lines.append("⚠️ **Low Attendance:** \(lowCourses.map { "\($0.shortName) (\(Int(round(store.attendancePercentage(for: $0.id))))%)" }.joined(separator: ", "))")
            }
            lines.append("📝 **Pending Tasks:** \(pendingCount)")
            if let urgent = readiness.first, let d = urgent.daysUntil, d <= 10 {
                lines.append("🎯 **Exam Soon:** \(urgent.examTitle ?? urgent.courseName) in \(d)d (\(urgent.readinessScore)% ready)")
            }
            return (lines.joined(separator: "\n"), nil, ["Exam readiness", "Analyze my week", "Due tasks"], false, todayCount > 0 ? todayCard : nil)
        }

        // 2. Exam readiness & syllabus progress
        if lower.contains("readiness") || lower.contains("prepared") || lower.contains("am i ready") {
            let course = findCourse(matching: trimmed)
            let items = buildReadinessItems(courseHint: course?.shortName)
            if items.isEmpty {
                return ("No upcoming exams or syllabus topics saved yet. Add an exam or attach a syllabus PDF!", nil, ["Today's schedule", "Due tasks"], false, nil)
            }
            return ("Here is your **Exam Readiness** across **\(items.count) course(s)**:", nil, ["Due tasks", "When am I free?", "Analyze my week"], false, .readiness(items))
        }

        if lower.contains("syllabus") || lower.contains("topics for") {
            if let card = buildSyllabusCard(courseHint: trimmed) {
                return ("Here is your interactive **Syllabus Checklist** — tap any topic to check it off:", nil, ["Exam readiness", "Today's schedule"], false, card)
            }
        }

        // 3. Weekly Workload & Clash Audit
        if lower.contains("analyze") || lower.contains("workload") || lower.contains("clash") || lower.contains("heaviest") || lower.contains("busiest") {
            let audit = buildWeeklyAudit()
            let summary = "Weekly load: **\(String(format: "%.1f", audit.totalHours)) hrs**\(audit.peakDay.map { " · Peak: **\($0)**" } ?? "")\(audit.clashes.isEmpty ? " · ✅ Zero clashes" : " · ⚠️ \(audit.clashes.count) clash(es)")"
            return (summary, nil, ["Daily briefing", "Today's schedule", "Exam readiness"], false, .weeklyAudit(totalHours: audit.totalHours, peakDay: audit.peakDay, clashes: audit.clashes, bestGap: audit.bestGap, days: audit.days))
        }

        // 4. What-If Attendance Simulation
        if lower.contains("what if") || lower.contains("if i skip") || lower.contains("if i miss") || (lower.contains("take") && lower.contains("off")) {
            let course = store.courses.first { lower.contains($0.shortName.lowercased()) || lower.contains($0.name.lowercased()) }
            let res = executeTool(name: "simulateAttendance", args: ["courseQuery": course?.shortName as Any, "scenarioDescription": trimmed])
            let list = (res.json["projections"] as? [[String: Any]]) ?? []
            let lines = list.map { p -> String in
                let name = p["course"] as? String ?? "Course"
                let cur = p["currentPct"] as? Int ?? 100
                let proj = p["projectedPct"] as? Int ?? 100
                let risk = (p["atRisk"] as? Bool) == true ? "⚠️ Below Goal" : "✅ Safe"
                return "• **\(name)**: \(cur)% → **\(proj)%** \(risk)"
            }.joined(separator: "\n")
            return (lines.isEmpty ? "No courses found to simulate." : "**What-If Attendance Projection:**\n\(lines)", nil, ["Attendance status", "Bunk calculator"], false, nil)
        }

        // 5. Sudden Class Cancellation
        if lower.contains("cancelled") || lower.contains("canceled") {
            if let course = store.courses.first(where: { lower.contains($0.shortName.lowercased()) || lower.contains($0.name.lowercased()) }) {
                let res = executeTool(name: "reportClassCancelled", args: ["courseQuery": course.shortName])
                let slot = res.json["openedSlot"] as? String ?? "Today"
                let taskHint = (res.json["suggestedTask"] as? String).flatMap { $0.isEmpty ? nil : "\n💡 Suggested task for this gap: **\($0)**." } ?? ""
                return ("Marked **\(course.shortName)** cancelled for today (\(slot)) with zero penalty.\(taskHint)", res.badge, ["Due tasks", "Undo"], true, nil)
            }
        }

        // 6. Course settings: update attendance goal / room / professor
        if let course = findCourse(matching: trimmed),
           (lower.contains("goal") || lower.contains("requirement") || lower.contains("target") || (lower.contains("set ") && lower.contains("room")) || (lower.contains("change ") && lower.contains("professor"))) {
            var args: [String: Any] = ["courseQuery": course.shortName]
            if let pctMatch = extractFirstMatch(pattern: #"\b(100|[1-9][0-9])\s*%?"#, in: lower),
               let goalVal = Int(pctMatch.replacingOccurrences(of: "%", with: "").trimmingCharacters(in: .whitespaces)) {
                args["minAttendanceGoal"] = goalVal
            }
            if let roomRange = lower.range(of: "room to ") {
                let rVal = String(trimmed[roomRange.upperBound...]).trimmingCharacters(in: .whitespacesAndNewlines)
                if !rVal.isEmpty { args["room"] = rVal }
            }
            if args.count > 1 {
                let res = executeTool(name: "updateCourseSettings", args: args)
                return ("Updated **\(course.shortName)** settings.", res.badge, ["Attendance status", "Undo"], res.canUndo, nil)
            }
        }

        // 7. Holidays CRUD: list, remove, range, or single holiday
        if (lower.contains("holiday") || lower.contains("break")) && (lower.contains("show") || lower.contains("list") || lower.contains("what") || lower.contains("my holiday") || lower == "holidays") {
            let res = executeTool(name: "getHolidays", args: [:])
            let count = res.json["count"] as? Int ?? 0
            return (count == 0 ? "No academic holidays saved yet." : "Saved **Academic Holidays (\(count))** — tap Remove anytime:", res.badge, ["Today's schedule", "Attendance status"], false, res.card)
        }
        if (lower.contains("remove holiday") || lower.contains("delete holiday") || lower.contains("cancel holiday")) {
            let cleaned = trimmed
                .replacingOccurrences(of: "remove holiday", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "delete holiday", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "cancel holiday", with: "", options: .caseInsensitive)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            let arg = cleaned.isEmpty ? "today" : cleaned
            pendingConfirmationQueue.append(
                PendingDestructiveConfirmation(
                    title: "Remove Holiday?",
                    detail: "Remove holiday matching \"\(arg)\".",
                    confirmLabel: "Remove"
                ) {
                    let res = executeTool(name: "removeHoliday", args: ["dateOrReason": arg])
                    let ok = (res.json["ok"] as? Bool) == true
                    appendAssistantMessage(
                        text: ok ? "Removed matching holiday(s)." : (res.json["error"] as? String ?? "No matching holiday found."),
                        actionBadge: res.badge,
                        suggestions: ["Show holidays", "Undo"],
                        canUndo: res.canUndo,
                        inlineCard: res.card
                    )
                }
            )
            return ("Please confirm removing holiday matching **\"\(arg)\"** in the dialog.", nil, ["Show holidays"], false, nil)
        }
        if (lower.contains("add holiday") || lower.contains("mark ") && lower.contains("holiday")) {
            let targetDate = lower.contains("tomorrow") ? "tomorrow" : (extractFirstMatch(pattern: #"\b\d{4}-\d{2}-\d{2}\b"#, in: trimmed) ?? "today")
            let res = executeTool(name: "addHoliday", args: ["date": targetDate, "reason": "Academic Holiday"])
            return ("Marked **\(targetDate)** as an academic holiday.", res.badge, ["Show holidays", "Undo"], res.canUndo, nil)
        }

        // 8. Add Course: "add course <name>"
        if lower.hasPrefix("add course ") || lower.hasPrefix("create course ") {
            let cName = trimmed
                .replacingOccurrences(of: "add course ", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "create course ", with: "", options: .caseInsensitive)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            if !cName.isEmpty {
                let res = executeTool(name: "addCourse", args: ["name": cName])
                return ("Added course **\(cName)** to your active semester.", res.badge, ["Today's schedule", "Attendance status"], false, nil)
            }
        }

        // 9. Tasks CRUD: delete, complete, add
        if lower.hasPrefix("delete task ") || lower.hasPrefix("remove task ") {
            let q = trimmed
                .replacingOccurrences(of: "delete task ", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "remove task ", with: "", options: .caseInsensitive)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            pendingConfirmationQueue.append(
                PendingDestructiveConfirmation(
                    title: "Delete Task?",
                    detail: "Delete task matching \"\(q)\".",
                    confirmLabel: "Delete"
                ) {
                    let res = executeTool(name: "deleteTask", args: ["titleQuery": q])
                    let ok = (res.json["ok"] as? Bool) == true
                    appendAssistantMessage(
                        text: ok ? "Deleted task **\(res.json["deleted"] as? String ?? q)**." : "No matching task found.",
                        actionBadge: res.badge,
                        suggestions: ["Due tasks", "Undo"],
                        canUndo: res.canUndo
                    )
                }
            )
            return ("Please confirm deleting task matching **\"\(q)\"** in the dialog.", nil, ["Due tasks"], false, nil)
        }
        if (lower.contains("complete task") || lower.contains("finish task") || (lower.contains("mark task") && lower.contains("done"))) {
            let q = trimmed
                .replacingOccurrences(of: "complete task", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "finish task", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "mark task", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "done", with: "", options: .caseInsensitive)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            let res = executeTool(name: "markTaskCompleted", args: ["titleQuery": q])
            let ok = (res.json["ok"] as? Bool) == true
            return (ok ? "Marked **\(res.json["title"] as? String ?? q)** completed!" : "No matching pending task found.", res.badge, ["Due tasks", "Undo"], res.canUndo, nil)
        }

        // 10. Quick local task creation: "add task <title>"
        if lower.hasPrefix("add task ") || lower.hasPrefix("remind me to ") {
            let title = trimmed
                .replacingOccurrences(of: "add task ", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "remind me to ", with: "", options: .caseInsensitive)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            if !title.isEmpty {
                let exec = executeTool(name: "addTask", args: ["title": title, "dueDate": "today"])
                return ("Added task **\(title)** for today.", exec.badge, ["Due tasks", "Today's schedule"], exec.canUndo, nil)
            }
        }

        // 11. Exams CRUD: add, complete, delete
        if (lower.hasPrefix("add exam ") || lower.hasPrefix("schedule exam ")) {
            let title = trimmed
                .replacingOccurrences(of: "add exam ", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "schedule exam ", with: "", options: .caseInsensitive)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            if !title.isEmpty {
                let course = findCourse(matching: trimmed)
                let dateHint = lower.contains("tomorrow") ? "tomorrow" : (extractFirstMatch(pattern: #"\b\d{4}-\d{2}-\d{2}\b"#, in: trimmed) ?? "today")
                let timeStr = extractFirstMatch(pattern: #"\b\d{1,2}(?::\d{2})?\s*(?:am|pm)\b|\b\d{1,2}:\d{2}\b"#, in: lower)
                    .flatMap { ClassSession.parseTimeMinutes($0) }
                    .map(ClassSession.format24Hour) ?? "09:00"
                let res = executeTool(name: "addExam", args: ["title": title, "courseQuery": course?.shortName as Any, "examDate": dateHint, "examTime": timeStr])
                return ("Scheduled exam **\(title)** on **\(res.json["date"] as? String ?? dateHint)** at **\(timeStr)**.", res.badge, ["Upcoming exams", "Exam readiness"], false, nil)
            }
        }
        if (lower.contains("complete exam") || (lower.contains("mark exam") && lower.contains("done"))) {
            let q = trimmed
                .replacingOccurrences(of: "complete exam", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "mark exam", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "done", with: "", options: .caseInsensitive)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            let res = executeTool(name: "markExamDone", args: ["titleQuery": q])
            let ok = (res.json["ok"] as? Bool) == true
            return (ok ? "Marked exam **\(res.json["title"] as? String ?? q)** completed!" : "No matching upcoming exam found.", res.badge, ["Exam readiness", "Undo"], res.canUndo, res.card)
        }
        if (lower.contains("delete exam") || lower.contains("remove exam")) {
            let q = trimmed
                .replacingOccurrences(of: "delete exam", with: "", options: .caseInsensitive)
                .replacingOccurrences(of: "remove exam", with: "", options: .caseInsensitive)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            pendingConfirmationQueue.append(
                PendingDestructiveConfirmation(
                    title: "Delete Exam?",
                    detail: "Delete exam matching \"\(q)\".",
                    confirmLabel: "Delete"
                ) {
                    let res = executeTool(name: "deleteExam", args: ["titleQuery": q])
                    let ok = (res.json["ok"] as? Bool) == true
                    appendAssistantMessage(
                        text: ok ? "Deleted exam **\(res.json["deleted"] as? String ?? q)**." : "No matching exam found.",
                        actionBadge: res.badge,
                        suggestions: ["Upcoming exams", "Undo"],
                        canUndo: res.canUndo,
                        inlineCard: res.card
                    )
                }
            )
            return ("Please confirm deleting exam matching **\"\(q)\"** in the dialog.", nil, ["Upcoming exams"], false, nil)
        }

        // 12. Timetable CRUD: swap, reschedule, delete class
        if lower.contains("swap ") {
            let picked = extractOrderedCourses(in: lower)
            if picked.count >= 2 {
                let res = executeTool(name: "swapClasses", args: ["course1Query": picked[0].shortName, "course2Query": picked[1].shortName])
                let ok = (res.json["ok"] as? Bool) == true
                return (ok ? "Swapped **\(picked[0].shortName)** and **\(picked[1].shortName)**." : (res.json["error"] as? String ?? "Could not swap those classes."), res.badge, ["Today's schedule", "Undo"], res.canUndo, nil)
            }
        }
        if (lower.contains("reschedule ") || lower.hasPrefix("move ")) {
            if let course = findCourse(matching: trimmed),
               let rawTime = extractFirstMatch(pattern: #"\b\d{1,2}(?::\d{2})?\s*(?:am|pm)\b|\b\d{1,2}:\d{2}\b"#, in: lower),
               let mins = ClassSession.parseTimeMinutes(rawTime) {
                let hhmm = ClassSession.format24Hour(mins)
                let dayArg = ["monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "tomorrow", "today"].first(where: { lower.contains($0) }) ?? "today"
                let res = executeTool(name: "rescheduleClass", args: ["courseQuery": course.shortName, "targetDateOrDay": dayArg, "newStartTime": hhmm])
                let ok = (res.json["ok"] as? Bool) == true
                return (ok ? "Moved **\(course.shortName)** to **\(hhmm)**." : (res.json["error"] as? String ?? "Could not move class."), res.badge, ["Today's schedule", "Undo"], res.canUndo, nil)
            }
        }
        if (lower.contains("delete class") || lower.contains("remove class")) {
            if let course = findCourse(matching: trimmed) {
                let scope = lower.range(of: #"\ball\b"#, options: .regularExpression) != nil ? "all" : "today"
                pendingConfirmationQueue.append(
                    PendingDestructiveConfirmation(
                        title: "Delete Classes?",
                        detail: "Remove \(course.shortName) classes (scope: \(scope)).",
                        confirmLabel: "Delete"
                    ) {
                        let res = executeTool(name: "deleteClasses", args: ["courseQuery": course.shortName, "scope": scope])
                        let ok = (res.json["ok"] as? Bool) == true
                        appendAssistantMessage(
                            text: ok ? "Updated **\(course.shortName)** class schedule." : (res.json["error"] as? String ?? "No matching classes found."),
                            actionBadge: res.badge,
                            suggestions: ["Today's schedule", "Undo"],
                            canUndo: res.canUndo
                        )
                    }
                )
                return ("Please confirm removing **\(course.shortName)** classes (scope: **\(scope)**) in the dialog.", nil, ["Today's schedule"], false, nil)
            }
        }

        // 7. Quick local attendance marking: "mark <course> present/absent/cancelled"
        if lower.hasPrefix("mark ") {
            let statusWord: String? = lower.contains("absent") || lower.contains("miss")
                ? "absent"
                : (lower.contains("cancel") ? "cancelled" : (lower.contains("present") || lower.contains("attend") ? "present" : nil))
            if let statusWord, let course = store.courses.first(where: {
                lower.contains($0.shortName.lowercased()) || lower.contains($0.name.lowercased())
            }) {
                let exec = executeTool(name: "markAttendance", args: ["courseQuery": course.shortName, "status": statusWord])
                let pct = Int(round(store.attendancePercentage(for: course.id)))
                return ("Marked **\(course.shortName)** as **\(statusWord.capitalized)** today (now **\(pct)%**).", exec.badge, ["Attendance status", "Bunk calculator"], false, nil)
            }
        }

        // 8. Specific day schedule (today, tomorrow, weekdays)
        let weekdayKeywords = ["monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday", "tomorrow", "today"]
        if lower.contains("schedule") || lower.contains("timetable") || lower.contains("classes") || weekdayKeywords.contains(where: { lower.contains($0) && !lower.contains("next") }) {
            let matchedDay = weekdayKeywords.first(where: { lower.contains($0) }) ?? "today"
            let targetDate = resolveDate(from: matchedDay)
            let dateStr = ClassSession.dateString(for: targetDate)
            let dayTitle = ClassSession.headerDateLabel(for: targetDate)

            if let holiday = store.holiday(for: dateStr), holiday.isAcademic {
                return ("**\(dayTitle)** is an Academic Holiday: **\(holiday.reason)**. Enjoy your day off!", nil, ["Upcoming exams", "Due tasks"], false, buildScheduleCard(for: targetDate))
            }
            let sessions = store.sessions(forDate: targetDate)
            if sessions.isEmpty {
                return ("No classes scheduled for **\(dayTitle)**!", nil, ["Upcoming exams", "Due tasks"], false, nil)
            }
            return ("**Schedule for \(dayTitle):**", nil, ["Daily briefing", "When am I free?", "Attendance status"], false, buildScheduleCard(for: targetDate))
        }

        // 9. Free time / breaks
        if lower.contains("free") || lower.contains("gap") || lower.contains("break") {
            let gaps = freeWindowsText(for: Date())
            return ("**Free Time Today:**\n\(gaps)", nil, ["Today's schedule", "Exam readiness"], false, nil)
        }

        // 10. Next class
        if lower.contains("next class") || lower.contains("next") {
            let todayStr = ClassSession.dateString(for: Date())
            if let holiday = store.holiday(for: todayStr), holiday.isAcademic {
                return ("Today is an Academic Holiday (**\(holiday.reason)**), so no upcoming classes!", nil, ["Attendance status", "Upcoming exams"], false, nil)
            }
            if let next = store.nextUpcomingClass(for: Date()) {
                let room = next.session.room ?? next.course.room
                let timing = next.isOngoing
                    ? "happening **right now** until **\(next.session.endTime)**"
                    : "at **\(next.session.startTime)** (in \(next.minutesUntil) min)"
                return ("**\(next.course.name)** (`\(next.course.shortName)`) is \(timing)\(room.isEmpty ? "" : " in **\(room)**").", nil, ["Today's schedule", "Attendance status"], false, nil)
            }
            return ("You have no more classes remaining for today!", nil, ["Tomorrow's schedule", "Due tasks"], false, nil)
        }

        // 11. Bunk calculator
        if lower.contains("bunk") || lower.contains("skip") || lower.contains("miss") {
            if let course = store.courses.first(where: {
                lower.contains($0.shortName.lowercased()) || lower.contains($0.name.lowercased())
            }) {
                let forecast = store.bunkForecast(for: course.id)
                return ("**\(course.shortName) (\(course.name))**: \(forecast.message)", nil, ["Attendance status", "Today's schedule"], false, nil)
            }
            let recs = store.courses.map { c in
                "• **\(c.shortName)**: \(store.bunkForecast(for: c.id).message)"
            }.joined(separator: "\n")
            return (recs.isEmpty ? "No courses found yet." : "**Bunk Summary Across Courses:**\n\(recs)", nil, ["Today's schedule", "Upcoming exams"], false, nil)
        }

        // 12. Attendance summary
        if lower.contains("attendance") || lower.contains("stats") || lower.contains("overview") {
            if store.courses.isEmpty {
                return ("No courses found in your active semester yet.", nil, ["Setup Gemini"], false, nil)
            }
            let lines = store.courses.map { c in
                let pct = Int(round(store.attendancePercentage(for: c.id)))
                let b = store.attendanceBreakdown(for: c.id)
                return "• **\(c.shortName)**: **\(pct)%** (\(b.attended)/\(b.totalHeld)) — \(store.bunkForecast(for: c.id).message)"
            }.joined(separator: "\n")
            return ("**Attendance Overview:**\n\(lines)", nil, ["Daily briefing", "Today's schedule", "Due tasks"], false, nil)
        }

        // 13. Tasks & assignments
        if lower.contains("task") || lower.contains("assignment") || lower.contains("deadline") || lower.contains("todo") {
            let pending = store.tasks.filter { $0.status == .pending }
            if pending.isEmpty {
                return ("Great news! You have no pending tasks or assignments.", nil, ["Today's schedule", "Upcoming exams"], false, nil)
            }
            let cardItems = pending.map { t in
                FlowAiTaskCardItem(
                    id: t.id,
                    title: t.title,
                    dueDate: [t.dueDate, t.dueTime].compactMap { $0 }.joined(separator: " "),
                    priority: t.priority.rawValue,
                    courseName: t.courseId.flatMap { store.course(for: $0)?.shortName }
                )
            }
            return ("**Pending Tasks (\(pending.count))** — tap the circle to check off:", nil, ["Today's schedule", "Exam readiness"], false, .tasks(cardItems))
        }

        // 14. Exams
        if lower.contains("exam") || lower.contains("test") || lower.contains("quiz") {
            let cards = buildExamCardItems()
            if cards.isEmpty {
                return ("No upcoming exams scheduled.", nil, ["Today's schedule", "Due tasks"], false, nil)
            }
            return ("**Upcoming Exams (\(cards.count))** — tap checkmark when done:", nil, ["Exam readiness", "Today's schedule"], false, .exams(cards))
        }

        // 15. Interactive App Guidance
        if lower.contains("how do i") || lower.contains("how to") || lower.contains("where is") ||
            lower.contains("backup") || lower.contains("widget") || lower.contains("export") || lower.contains("notification") {
            let guide = buildGuidance(for: trimmed)
            return ("**\(guide.title)**", nil, ["Daily briefing", "Today's schedule"], false, .guidance(title: guide.title, steps: guide.steps, tabLabel: guide.tabLabel, targetTabIndex: guide.targetTabIndex))
        }

        return (
            "Your active semester has **\(store.courses.count) courses**, **\(store.classes.count) weekly classes**, and **\(store.tasks.filter { $0.status == .pending }.count) pending tasks**.\n\nTry **Daily briefing**, **Exam readiness**, **Analyze my week**, **What if I skip Friday?**, or **Add task Review notes**.",
            nil,
            Array(proactiveBaseChips.prefix(4)),
            false,
            nil
        )
    }

    func handleImportedAttachment(_ result: Result<[URL], Error>) {
        switch result {
        case .failure(let error):
            let nsErr = error as NSError
            if nsErr.domain == NSCocoaErrorDomain && nsErr.code == NSUserCancelledError { return }
            appendAssistantMessage(text: "Could not import attachment: \(error.localizedDescription)")
        case .success(let urls):
            guard let url = urls.first else { return }
            let fileName = url.lastPathComponent
            let ext = url.pathExtension.lowercased()
            let maxBytes = Self.maxAttachmentBytes
            let maxTextPages = Self.maxPdfTextPages
            let maxRenderPages = Self.maxPdfRenderPages
            isLoadingAttachment = true

            Task { @MainActor in
                defer { isLoadingAttachment = false }
                let outcome: Result<FlowAiAttachment, Error> = await Task.detached(priority: .userInitiated) {
                    let accessed = url.startAccessingSecurityScopedResource()
                    defer {
                        if accessed { url.stopAccessingSecurityScopedResource() }
                    }
                    if let size = try? url.resourceValues(forKeys: [.fileSizeKey]).fileSize, size > maxBytes {
                        return .failure(NSError(domain: "FlowAI", code: 413, userInfo: [
                            NSLocalizedDescriptionKey: "Attachment exceeds the 20 MB limit."
                        ]))
                    }
                    let data: Data
                    do {
                        data = try Data(contentsOf: url)
                    } catch {
                        return .failure(error)
                    }
                    if data.count > maxBytes {
                        return .failure(NSError(domain: "FlowAI", code: 413, userInfo: [
                            NSLocalizedDescriptionKey: "Attachment exceeds the 20 MB limit."
                        ]))
                    }

                    if ext == "pdf" {
                        #if canImport(PDFKit)
                        guard let doc = PDFDocument(data: data) else {
                            return .failure(NSError(domain: "FlowAI", code: 422, userInfo: [
                                NSLocalizedDescriptionKey: "This PDF could not be opened. It may be corrupted."
                            ]))
                        }
                        if doc.isLocked {
                            return .failure(NSError(domain: "FlowAI", code: 423, userInfo: [
                                NSLocalizedDescriptionKey: "This PDF is password-protected. Please unlock it first."
                            ]))
                        }
                        var pageImages: [Data] = []
                        var fullText = ""
                        let textLimit = min(doc.pageCount, maxTextPages)
                        let renderLimit = min(doc.pageCount, maxRenderPages)
                        for idx in 0..<textLimit {
                            autoreleasepool {
                                if let pageText = doc.page(at: idx)?.string {
                                    fullText += "\n" + pageText
                                }
                                #if canImport(UIKit)
                                if idx < renderLimit, let page = doc.page(at: idx) {
                                    let bounds = page.bounds(for: .mediaBox)
                                    let scale = bounds.width > 0 ? min(2.0, 1100.0 / bounds.width) : 1.0
                                    let maxHeight: CGFloat = 1800.0
                                    let safeScale = bounds.height > 0 ? min(scale, maxHeight / bounds.height) : scale
                                    let size = CGSize(width: max(1, bounds.width * safeScale), height: max(1, bounds.height * safeScale))
                                    let renderer = UIGraphicsImageRenderer(size: size)
                                    let img = renderer.image { ctx in
                                        UIColor.white.setFill()
                                        ctx.fill(CGRect(origin: .zero, size: size))
                                        ctx.cgContext.translateBy(x: 0, y: size.height)
                                        ctx.cgContext.scaleBy(x: safeScale, y: -safeScale)
                                        page.draw(with: .mediaBox, to: ctx.cgContext)
                                    }
                                    if let jpeg = img.jpegData(compressionQuality: 0.78) {
                                        pageImages.append(jpeg)
                                    }
                                }
                                #endif
                            }
                        }
                        let truncatedNote = doc.pageCount > maxTextPages ? " (first \(maxTextPages) pages scanned)" : ""
                        return .success(FlowAiAttachment(
                            fileName: fileName,
                            mimeType: "application/pdf",
                            imageDataList: pageImages,
                            extractedText: fullText.trimmingCharacters(in: .whitespacesAndNewlines),
                            previewSummary: "\(doc.pageCount) page\(doc.pageCount == 1 ? "" : "s") PDF ready\(truncatedNote)"
                        ))
                        #else
                        return .failure(NSError(domain: "FlowAI", code: 501, userInfo: [
                            NSLocalizedDescriptionKey: "PDF scanning is unavailable on this platform."
                        ]))
                        #endif
                    } else {
                        let jpegData = Self.compressImageDataOffMain(data) ?? data
                        return .success(FlowAiAttachment(
                            fileName: fileName,
                            mimeType: "image/jpeg",
                            imageDataList: [jpegData],
                            extractedText: nil,
                            previewSummary: "Image ready for Gemini syllabus & timetable scanning"
                        ))
                    }
                }.value

                switch outcome {
                case .success(let att):
                    pendingAttachment = att
                case .failure(let err):
                    appendAssistantMessage(text: err.localizedDescription)
                }
            }
        }
    }

    nonisolated static func compressImageDataOffMain(_ rawData: Data) -> Data? {
        #if canImport(UIKit)
        return autoreleasepool {
            guard let image = UIImage(data: rawData) else { return nil }
            let maxDim: CGFloat = 1400
            let scale = max(image.size.width, image.size.height) > maxDim
                ? maxDim / max(image.size.width, image.size.height)
                : 1.0
            let target = CGSize(width: max(1, image.size.width * scale), height: max(1, image.size.height * scale))
            let renderer = UIGraphicsImageRenderer(size: target)
            let resized = renderer.image { _ in
                image.draw(in: CGRect(origin: .zero, size: target))
            }
            return resized.jpegData(compressionQuality: 0.78)
        }
        #else
        return rawData
        #endif
    }

    func compressImageData(_ rawData: Data) -> Data? {
        Self.compressImageDataOffMain(rawData)
    }
}

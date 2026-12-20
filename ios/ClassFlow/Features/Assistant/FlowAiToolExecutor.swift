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
    // MARK: - Local Tool Execution (Shared by Gemini Tool Calls & Offline Intent)

    func resolveDate(from raw: String?) -> Date {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        guard let raw = raw?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(), !raw.isEmpty else {
            return today
        }
        if raw == "today" { return today }
        if raw == "tomorrow" { return cal.date(byAdding: .day, value: 1, to: today) ?? today }
        if raw == "yesterday" { return cal.date(byAdding: .day, value: -1, to: today) ?? today }
        if let parsed = ClassSession.parseDate(raw) { return cal.startOfDay(for: parsed) }

        let targetDay = ClassSession.normalizeDay(raw)
        let weekdays = ["sunday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday"]
        if let targetIdx = weekdays.firstIndex(of: targetDay) {
            let todayIdx = cal.component(.weekday, from: today) - 1
            let diff = (targetIdx - todayIdx + 7) % 7
            return cal.date(byAdding: .day, value: diff, to: today) ?? today
        }
        return today
    }

    func findCourse(matching query: String?) -> Course? {
        guard let q = query?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(), !q.isEmpty else {
            return nil
        }
        let normQ = q.filter { $0.isLetter || $0.isNumber }
        if let exact = store.courses.first(where: {
            $0.shortName.lowercased() == q || $0.name.lowercased() == q ||
            $0.shortName.lowercased().filter { $0.isLetter || $0.isNumber } == normQ
        }) {
            return exact
        }
        // Word-boundary match so short codes like "AI" or "IS" don't falsely match "daily" or "this"
        let wordMatches: (String, String) -> Bool = { haystack, needle in
            let trimmedNeedle = needle.trimmingCharacters(in: .whitespacesAndNewlines)
            guard trimmedNeedle.count >= 2 else { return haystack == trimmedNeedle }
            let pattern = "(?i)\\b\(NSRegularExpression.escapedPattern(for: trimmedNeedle))\\b"
            return haystack.range(of: pattern, options: .regularExpression) != nil
        }
        let matches = store.courses.filter { c in
            let s = c.shortName.lowercased()
            let n = c.name.lowercased()
            return wordMatches(n, q) || wordMatches(s, q) || (s.count >= 3 && wordMatches(q, s)) || (n.count >= 4 && wordMatches(q, n))
        }
        return matches.count == 1 ? matches.first : nil
    }

    func getOrCreateCourse(name: String, shortName: String? = nil, room: String? = nil, professor: String? = nil, credits: Int = 3) -> Course {
        if let existing = findCourse(matching: name) ?? (shortName.flatMap { findCourse(matching: $0) }) {
            return existing
        }
        let palette = ["#0A84FF", "#5E5CE6", "#FF375F", "#30D158", "#FF9F0A", "#BF5AF2", "#64D2FF", "#FF453A"]
        let trimmedShort = shortName?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let code = !trimmedShort.isEmpty
            ? trimmedShort
            : String(name.split(separator: " ").compactMap { $0.first?.uppercased() }.joined().prefix(6))
        let trimmedProf = professor?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let created = Course(
            name: name.trimmingCharacters(in: .whitespacesAndNewlines),
            shortName: code.isEmpty ? String(name.prefix(6)).uppercased() : code,
            professor: trimmedProf.isEmpty ? "TBA" : trimmedProf,
            credits: max(1, min(10, credits)),
            room: room?.trimmingCharacters(in: .whitespacesAndNewlines) ?? "",
            colorHex: palette[store.courses.count % palette.count],
            semesterId: store.activeSemester()?.id,
            minAttendanceRequirement: store.minAttendanceGoal
        )
        store.addCourse(created)
        return created
    }

    func buildScheduleCard(for date: Date) -> FlowAiInlineCard {
        let dateStr = ClassSession.dateString(for: date)
        let label = ClassSession.headerDateLabel(for: date)
        if let holiday = store.holiday(for: dateStr), holiday.isAcademic {
            return .schedule(dateLabel: label, holidayReason: holiday.reason, items: [])
        }
        let items = store.sessions(forDate: date).compactMap { session -> FlowAiScheduleCardItem? in
            guard let course = store.course(for: session.courseId) else { return nil }
            let rec = store.attendanceRecord(for: session.id, courseId: course.id, date: dateStr)
            return FlowAiScheduleCardItem(
                classId: session.id,
                courseId: course.id,
                courseName: course.name,
                shortName: course.shortName,
                colorHex: course.colorHex,
                startTime: session.startTime,
                endTime: session.endTime,
                room: session.room ?? course.room,
                dateStr: dateStr,
                status: rec?.status.rawValue
            )
        }
        return .schedule(dateLabel: label, holidayReason: nil, items: items)
    }

    func executeTool(name: String, args: [String: Any]) -> (json: [String: Any], badge: String?, canUndo: Bool, card: FlowAiInlineCard?) {
        switch name {
        case "getScheduleForDate":
            let rawDay = args["dateOrDay"] as? String
            let date = resolveDate(from: rawDay)
            let dateStr = ClassSession.dateString(for: date)
            let sessions = store.sessions(forDate: date).map { s in
                let c = store.course(for: s.courseId)
                return "\(s.startTime)-\(s.endTime) \(c?.shortName ?? "") \(c?.name ?? "Class") Room \(s.room ?? c?.room ?? "TBA")"
            }
            let tasks = store.tasks(forDate: date).map { $0.title }
            let exams = store.exams(forDate: date).map { "\($0.title) (\($0.examTime))" }
            return ([
                "date": dateStr,
                "holiday": store.holiday(for: dateStr)?.reason as Any,
                "classes": sessions,
                "tasks": tasks,
                "exams": exams
            ], nil, false, buildScheduleCard(for: date))

        case "addClass":
            let query = (args["courseQuery"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard !query.isEmpty else {
                return (["ok": false, "error": "Course name required."], nil, false, nil)
            }
            let course = getOrCreateCourse(name: query, room: args["room"] as? String)
            let date = resolveDate(from: args["dayOfWeek"] as? String)
            let start = ClassSession.format24Hour(ClassSession.parseTimeMinutes(args["startTime"] as? String) ?? 540)
            let defaultEndMins = (ClassSession.parseTimeMinutes(start) ?? 540) + 60
            let end = ClassSession.format24Hour(ClassSession.parseTimeMinutes(args["endTime"] as? String) ?? defaultEndMins)
            let mode = ((args["repeatMode"] as? String)?.lowercased() == "once") ? "once" : "weekly"
            let dayName = ClassSession.dayName(for: date)
            let extraDate = mode == "once" ? ClassSession.dateString(for: date) : nil
            let room = (args["room"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)

            if let clash = store.checkClash(dayOfWeek: dayName, startTime: start, endTime: end) {
                let clashName = store.course(for: clash.courseId)?.shortName ?? "existing class"
                return (["ok": false, "error": "Time clashes with \(clashName) (\(clash.startTime)-\(clash.endTime))."], nil, false, nil)
            }
            let session = ClassSession(
                courseId: course.id,
                dayOfWeek: dayName,
                startTime: start,
                endTime: end,
                room: room?.isEmpty == false ? room : (course.room.isEmpty ? nil : course.room),
                semesterId: course.semesterId,
                isExtra: mode == "once",
                extraDate: extraDate,
                repeatMode: mode
            )
            store.addClassSession(session)
            undoStack.append(.addedClass(session, "\(course.shortName) \(dayName.capitalized) \(start)-\(end)"))
            return (["ok": true, "course": course.name, "day": dayName, "time": "\(start)-\(end)", "repeatMode": mode], "Added \(course.shortName)", true, nil)

        case "batchImportTimetable":
            let raw = (args["entriesJson"] as? String) ?? "[]"
            guard let data = raw.data(using: .utf8),
                  let items = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]], !items.isEmpty else {
                return (["ok": false, "error": "No valid timetable entries provided."], nil, false, nil)
            }
            var inserted: [ClassSession] = []
            var skipped: [String] = []
            for entry in items {
                let cName = (entry["courseName"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
                guard !cName.isEmpty else { continue }
                let shortName = entry["shortName"] as? String
                let prof = entry["professor"] as? String
                let room = entry["room"] as? String
                let course = getOrCreateCourse(name: cName, shortName: shortName, room: room, professor: prof)

                let rawDay = (entry["dayOfWeek"] as? String) ?? "monday"
                let dayName = ClassSession.normalizeDay(rawDay)
                let startMins = ClassSession.parseTimeMinutes(entry["startTime"] as? String) ?? 540
                let endMins = ClassSession.parseTimeMinutes(entry["endTime"] as? String) ?? (startMins + 60)
                let start = ClassSession.format24Hour(startMins)
                let end = ClassSession.format24Hour(endMins)

                if let clash = store.checkClash(dayOfWeek: dayName, startTime: start, endTime: end) {
                    let clashName = store.course(for: clash.courseId)?.shortName ?? "existing class"
                    skipped.append("\(course.shortName) \(dayName.capitalized) \(start) (clashes with \(clashName))")
                    continue
                }
                let rawMode = ((entry["repeatMode"] as? String) ?? "weekly").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                let repeatMode: String = switch rawMode {
                case "once", "weekly", "bi-weekly", "biweekly", "monthly", "yearly": rawMode
                default: "weekly"
                }
                let isOnce = repeatMode == "once"
                let session = ClassSession(
                    courseId: course.id,
                    dayOfWeek: dayName,
                    startTime: start,
                    endTime: end,
                    room: room?.isEmpty == false ? room : (course.room.isEmpty ? nil : course.room),
                    semesterId: course.semesterId,
                    isExtra: isOnce,
                    extraDate: repeatMode == "weekly" ? nil : ClassSession.dateString(for: resolveDate(from: rawDay)),
                    repeatMode: repeatMode
                )
                store.addClassSession(session)
                inserted.append(session)
            }
            if !inserted.isEmpty {
                undoStack.append(.batchAddedClasses(inserted, "\(inserted.count) imported slots"))
            }
            return (
                ["ok": !inserted.isEmpty, "addedCount": inserted.count, "skipped": skipped],
                inserted.isEmpty ? nil : "Imported \(inserted.count) Classes",
                !inserted.isEmpty,
                nil
            )

        case "addCourse":
            let name = (args["name"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard !name.isEmpty else { return (["ok": false, "error": "Course name required."], nil, false, nil) }
            let credits = (args["credits"] as? NSNumber)?.intValue ?? 3
            let course = getOrCreateCourse(
                name: name,
                shortName: args["shortName"] as? String,
                room: args["room"] as? String,
                professor: args["professor"] as? String,
                credits: credits
            )
            return (["ok": true, "course": course.name, "shortName": course.shortName], "Added \(course.shortName)", false, nil)

        case "deleteClasses":
            guard let course = findCourse(matching: args["courseQuery"] as? String) else {
                return (["ok": false, "error": "Please specify which course's classes to remove or cancel."], nil, false, nil)
            }
            let scope = ((args["scope"] as? String) ?? "today").lowercased()
            let allSessions = store.classes.filter { $0.courseId == course.id }
            if scope == "today" || scope == "date" {
                let targetDate = resolveDate(from: args["dateStr"] as? String)
                let dateStr = ClassSession.dateString(for: targetDate)
                let active = allSessions.filter { $0.isActive(on: targetDate) }
                guard !active.isEmpty else {
                    return (["ok": false, "error": "No \(course.shortName) session on \(dateStr)."], nil, false, nil)
                }
                var deletedOneTime: [ClassSession] = []
                for session in active {
                    if session.repeatMode == "once" || session.isExtra == true {
                        store.deleteClassSession(id: session.id)
                        deletedOneTime.append(session)
                    } else {
                        let prev = store.attendanceRecord(for: session.id, courseId: course.id, date: dateStr)?.status
                        store.markAttendance(classId: session.id, courseId: course.id, date: dateStr, status: .cancelled)
                        undoStack.append(.cancelledSession(session, date: dateStr, previousStatus: prev))
                    }
                }
                if !deletedOneTime.isEmpty {
                    undoStack.append(.deletedClasses(deletedOneTime, "\(deletedOneTime.count) \(course.shortName) session(s) on \(dateStr)"))
                }
                return (["ok": true, "course": course.shortName, "date": dateStr], "Cancelled \(course.shortName)", true, nil)
            } else if scope == "after_today" {
                let todayStr = ClassSession.dateString(for: Date())
                let futureOneTime = allSessions.filter {
                    ($0.repeatMode == "once" || $0.isExtra == true) && (($0.extraDate ?? "") > todayStr)
                }
                guard !futureOneTime.isEmpty else {
                    return (["ok": false, "error": "No future one-time \(course.shortName) sessions found after \(todayStr). Use 'all' explicitly to delete recurring weekly sessions."], nil, false, nil)
                }
                for s in futureOneTime { store.deleteClassSession(id: s.id) }
                undoStack.append(.deletedClasses(futureOneTime, "\(futureOneTime.count) future \(course.shortName) session(s)"))
                return (["ok": true, "course": course.shortName, "deletedCount": futureOneTime.count], "Deleted \(futureOneTime.count) Future Classes", true, nil)
            } else if scope == "all" {
                guard !allSessions.isEmpty else {
                    return (["ok": false, "error": "No scheduled sessions found for \(course.shortName)."], nil, false, nil)
                }
                for s in allSessions { store.deleteClassSession(id: s.id) }
                undoStack.append(.deletedClasses(allSessions, "\(allSessions.count) \(course.shortName) session(s)"))
                return (["ok": true, "course": course.shortName, "deletedCount": allSessions.count], "Deleted \(allSessions.count) Classes", true, nil)
            } else {
                return (["ok": false, "error": "Unsupported scope '\(scope)'. Use 'today', 'date', 'after_today', or 'all'."], nil, false, nil)
            }

        case "rescheduleClass":
            guard let course = findCourse(matching: args["courseQuery"] as? String) else {
                return (["ok": false, "error": "Course not found."], nil, false, nil)
            }
            let targetDate = resolveDate(from: args["targetDateOrDay"] as? String)
            let courseSessions = store.classes.filter { $0.courseId == course.id }
            guard let session = courseSessions.first(where: { $0.isActive(on: targetDate) }) ?? courseSessions.first else {
                return (["ok": false, "error": "No class session found for \(course.shortName)."], nil, false, nil)
            }
            let newStart = ClassSession.format24Hour(ClassSession.parseTimeMinutes(args["newStartTime"] as? String) ?? session.startMinutes)
            let newStartMins = ClassSession.parseTimeMinutes(newStart) ?? session.startMinutes
            let newEnd = ClassSession.format24Hour(ClassSession.parseTimeMinutes(args["newEndTime"] as? String) ?? (newStartMins + session.durationMinutes))
            let newRoom = (args["newRoom"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)

            var updated = session
            updated.startTime = newStart
            updated.endTime = newEnd
            if let newRoom, !newRoom.isEmpty { updated.room = newRoom }
            store.updateClassSession(updated)
            undoStack.append(.rescheduledClass(original: session, description: "\(course.shortName) \(session.startTime)-\(session.endTime)"))
            return (["ok": true, "course": course.shortName, "time": "\(newStart)-\(newEnd)"], "Moved \(course.shortName)", true, nil)

        case "revertLastAction":
            return executeUndoAction()

        case "markAttendance":
            guard let course = findCourse(matching: args["courseQuery"] as? String) else {
                return (["ok": false, "error": "Course not found."], nil, false, nil)
            }
            let rawStatus = (args["status"] as? String)?.lowercased() ?? "present"
            let status: AttendanceStatus = rawStatus.contains("abs") || rawStatus.contains("miss") ? .absent : (rawStatus.contains("cancel") ? .cancelled : .present)
            let date = resolveDate(from: args["date"] as? String)
            let dateStr = ClassSession.dateString(for: date)

            if let matchSession = store.sessions(forDate: date).first(where: { $0.courseId == course.id }) {
                store.markAttendance(classId: matchSession.id, courseId: course.id, date: dateStr, status: status)
            } else {
                store.logManualAttendance(courseId: course.id, date: dateStr, status: status)
            }
            let pct = Int(round(store.attendancePercentage(for: course.id)))
            return (["ok": true, "course": course.shortName, "status": status.title, "percentage": pct], "Marked \(course.shortName) \(status.title)", false, nil)

        case "addTask":
            let title = (args["title"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard !title.isEmpty else {
                return (["ok": false, "error": "Task title required."], nil, false, nil)
            }
            let course = findCourse(matching: args["courseQuery"] as? String)
            let dueDate = (args["dueDate"] as? String).map { ClassSession.dateString(for: resolveDate(from: $0)) }
            let dueTime = args["dueTime"] as? String
            let rawPri = (args["priority"] as? String)?.lowercased() ?? "medium"
            let pri: TaskPriority = rawPri == "high" ? .high : (rawPri == "low" ? .low : .medium)
            let item = TaskItem(
                courseId: course?.id,
                title: title,
                dueDate: dueDate ?? ClassSession.dateString(for: Date()),
                dueTime: dueTime,
                priority: pri
            )
            store.addTask(item)
            undoStack.append(.addedTask(item))
            return (["ok": true, "title": title, "dueDate": item.dueDate ?? "none"], "Task Added", true, nil)

        case "markTaskCompleted":
            let q = (args["titleQuery"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() ?? ""
            guard !q.isEmpty, let match = store.tasks.first(where: { $0.status == .pending && $0.title.lowercased().contains(q) }) else {
                return (["ok": false, "error": "Please specify which pending task to mark complete."], nil, false, nil)
            }
            undoStack.append(.completedTask(match))
            store.toggleTask(id: match.id)
            return (["ok": true, "title": match.title], "Completed \(match.title)", true, nil)

        case "addExam":
            let title = (args["title"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard !title.isEmpty else {
                return (["ok": false, "error": "Exam title required."], nil, false, nil)
            }
            let course = findCourse(matching: args["courseQuery"] as? String)
            let dateStr = ClassSession.dateString(for: resolveDate(from: args["examDate"] as? String))
            let time = (args["examTime"] as? String) ?? "09:00"
            let exam = ExamItem(
                title: title,
                examType: (args["examType"] as? String) ?? "Midterm",
                courseId: course?.id,
                examDate: dateStr,
                examTime: time,
                location: args["location"] as? String
            )
            store.addExam(exam)
            return (["ok": true, "title": title, "date": dateStr, "time": time], "Exam Scheduled", false, nil)

        case "addHoliday":
            let dateStr = ClassSession.dateString(for: resolveDate(from: args["date"] as? String))
            let reason = (args["reason"] as? String) ?? "Holiday"
            let holiday = HolidayItem(date: dateStr, reason: reason, isAcademic: true)
            store.addHoliday(holiday)
            undoStack.append(.addedHolidays([holiday], description: "\(reason) (\(dateStr))"))
            return (["ok": true, "date": dateStr, "reason": reason], "Holiday Added", true, nil)

        case "declareHolidayRange":
            let start = resolveDate(from: args["startDate"] as? String)
            let end = resolveDate(from: args["endDate"] as? String)
            let actualStart = min(start, end)
            let actualEnd = max(start, end)
            let trimmedReason = (args["reason"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let reason = trimmedReason.isEmpty ? "Academic Holiday" : trimmedReason
            var created: [HolidayItem] = []
            var cursor = actualStart
            var safety = 0
            while cursor <= actualEnd && safety < 60 {
                let dStr = ClassSession.dateString(for: cursor)
                let h = HolidayItem(date: dStr, reason: reason, isAcademic: true)
                store.addHoliday(h)
                created.append(h)
                cursor = Calendar.current.date(byAdding: .day, value: 1, to: cursor) ?? cursor.addingTimeInterval(86400)
                safety += 1
            }
            undoStack.append(.addedHolidays(created, description: "\(reason) (\(created.count) days)"))
            return (["ok": true, "daysCount": created.count, "reason": reason], "Declared \(created.count) Holidays", true, nil)

        case "getNextClass":
            if let next = store.nextUpcomingClass(for: Date()) {
                return ([
                    "course": next.course.name,
                    "shortName": next.course.shortName,
                    "startTime": next.session.startTime,
                    "endTime": next.session.endTime,
                    "room": next.session.room ?? next.course.room,
                    "isOngoing": next.isOngoing,
                    "minutesUntil": next.minutesUntil
                ], nil, false, nil)
            }
            return (["message": "No more classes remaining today."], nil, false, nil)

        case "getFreeTime":
            let targetDate = resolveDate(from: args["dateOrDay"] as? String)
            return (["date": ClassSession.dateString(for: targetDate), "freeWindows": freeWindowsText(for: targetDate)], nil, false, nil)

        case "getAttendanceSummary":
            let course = findCourse(matching: args["courseQuery"] as? String)
            let targets = course.map { [$0] } ?? store.courses
            let rows = targets.map { c -> [String: Any] in
                let pct = Int(round(store.attendancePercentage(for: c.id)))
                let b = store.attendanceBreakdown(for: c.id)
                let forecast = store.bunkForecast(for: c.id)
                return [
                    "course": c.name,
                    "shortName": c.shortName,
                    "percentage": pct,
                    "attended": b.attended,
                    "totalHeld": b.totalHeld,
                    "bunkAdvice": forecast.message
                ]
            }
            return (["courses": rows], nil, false, nil)

        case "getLowAttendance":
            let low = store.courses.filter { c in
                let req = Double(c.minAttendanceRequirement ?? store.minAttendanceGoal)
                return store.attendancePercentage(for: c.id) < req
            }.map { c -> [String: Any] in
                let pct = Int(round(store.attendancePercentage(for: c.id)))
                return ["course": c.name, "percentage": pct, "target": c.minAttendanceRequirement ?? store.minAttendanceGoal]
            }
            return (["atRiskCount": low.count, "courses": low], nil, false, nil)

        case "getStats":
            let pendingCount = store.tasks.filter { $0.status == .pending }.count
            let upcomingExams = store.exams.filter { !$0.isCompleted }.count
            let avg = store.courses.isEmpty ? 100 : Int(round(store.courses.map { store.attendancePercentage(for: $0.id) }.reduce(0, +) / Double(store.courses.count)))
            return ([
                "totalCourses": store.courses.count,
                "overallAttendance": avg,
                "pendingTasks": pendingCount,
                "upcomingExams": upcomingExams,
                "classesToday": store.sessions(forDate: Date()).count
            ], nil, false, nil)

        case "getUpcomingTasks":
            let pending = store.tasks.filter { $0.status == .pending }
            let cardItems = pending.map { t in
                FlowAiTaskCardItem(
                    id: t.id,
                    title: t.title,
                    dueDate: [t.dueDate, t.dueTime].compactMap { $0 }.joined(separator: " "),
                    priority: t.priority.rawValue,
                    courseName: t.courseId.flatMap { store.course(for: $0)?.shortName }
                )
            }
            let payload = pending.map { t -> [String: Any] in
                ["title": t.title, "dueDate": t.dueDate ?? "", "priority": t.priority.rawValue]
            }
            return (["tasks": payload], nil, false, pending.isEmpty ? nil : .tasks(cardItems))

        case "simulateAttendance":
            let scenario = (args["scenarioDescription"] as? String) ?? "skip 1 class"
            let lowerScenario = scenario.lowercased()
            let mentionsDay = ["tomorrow", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"]
                .contains(where: { lowerScenario.contains($0) })
            let skipDate = mentionsDay ? resolveDate(from: scenario) : nil
            // Only parse skip counts adjacent to skip/miss/class keywords so "CS-305" never becomes 305 skips
            let explicitCount: Int? = {
                let pattern = #"(?i)(?:skip|miss|bunk)\s+(\d{1,2})\b|\b(\d{1,2})\s+(?:classes?|lectures?|sessions?)\b"#
                guard let regex = try? NSRegularExpression(pattern: pattern),
                      let match = regex.firstMatch(in: scenario, range: NSRange(scenario.startIndex..., in: scenario)) else {
                    return nil
                }
                for grp in 1...2 {
                    let r = match.range(at: grp)
                    if r.location != NSNotFound, let range = Range(r, in: scenario) {
                        return Int(scenario[range]).flatMap { $0 > 0 ? $0 : nil }
                    }
                }
                return nil
            }()
            let targetCourse = findCourse(matching: args["courseQuery"] as? String)
            let targets = targetCourse.map { [$0] } ?? store.courses
            let projections = targets.map { c -> [String: Any] in
                let b = store.attendanceBreakdown(for: c.id)
                let skips = explicitCount ?? (skipDate.map { max(1, store.sessions(forDate: $0).filter { $0.courseId == c.id }.count) } ?? 1)
                let curPct = store.attendancePercentage(for: c.id)
                let newTotal = b.totalHeld + skips
                let projPct = newTotal > 0 ? (Double(b.attended) / Double(newTotal) * 100.0) : 100.0
                let target = Double(c.minAttendanceRequirement ?? store.minAttendanceGoal)
                return [
                    "course": c.shortName,
                    "currentPct": Int(round(curPct)),
                    "projectedPct": Int(round(projPct)),
                    "skipsSimulated": skips,
                    "atRisk": projPct < target
                ]
            }
            return (["scenario": scenario, "projections": projections], nil, false, nil)

        case "reportClassCancelled":
            guard let course = findCourse(matching: args["courseQuery"] as? String) else {
                return (["ok": false, "error": "Please specify which course's class was cancelled."], nil, false, nil)
            }
            let today = Date()
            let dateStr = ClassSession.dateString(for: today)
            let session = store.sessions(forDate: today).first(where: { $0.courseId == course.id })
                ?? store.classes.first(where: { $0.courseId == course.id })
            if let session {
                let prev = store.attendanceRecord(for: session.id, courseId: course.id, date: dateStr)?.status
                store.markAttendance(classId: session.id, courseId: course.id, date: dateStr, status: .cancelled)
                undoStack.append(.cancelledSession(session, date: dateStr, previousStatus: prev))
            }
            let suggestedTask = store.tasks.filter { $0.status == .pending }.sorted { ($0.dueDate ?? "9999") < ($1.dueDate ?? "9999") }.first
            return ([
                "ok": true,
                "course": course.name,
                "openedSlot": session.map { "\($0.startTime)-\($0.endTime)" } ?? "Today",
                "suggestedTask": suggestedTask?.title ?? ""
            ], "Marked \(course.shortName) Cancelled", session != nil, nil)

        case "swapClasses":
            guard let c1 = findCourse(matching: args["course1Query"] as? String),
                  let c2 = findCourse(matching: args["course2Query"] as? String) else {
                return (["ok": false, "error": "Could not match both courses to swap."], nil, false, nil)
            }
            let d1 = (args["day1"] as? String).map { ClassSession.normalizeDay($0) }
            let d2 = (args["day2"] as? String).map { ClassSession.normalizeDay($0) }
            let s1List = store.classes.filter { $0.courseId == c1.id }
            let s2List = store.classes.filter { $0.courseId == c2.id }
            guard s1List.count > 0, s2List.count > 0,
                  let s1 = (d1 != nil ? s1List.first { $0.dayOfWeek == d1! } : s1List.first),
                  let s2 = (d2 != nil ? s2List.first { $0.dayOfWeek == d2! } : s2List.first),
                  s1.id != s2.id else {
                return (["ok": false, "error": "Missing matching class sessions to swap."], nil, false, nil)
            }
            var s1Updated = s1
            s1Updated.dayOfWeek = s2.dayOfWeek
            s1Updated.startTime = s2.startTime
            s1Updated.endTime = s2.endTime
            s1Updated.room = s2.room
            s1Updated.isExtra = s2.isExtra
            s1Updated.extraDate = s2.extraDate
            s1Updated.repeatMode = s2.repeatMode

            var s2Updated = s2
            s2Updated.dayOfWeek = s1.dayOfWeek
            s2Updated.startTime = s1.startTime
            s2Updated.endTime = s1.endTime
            s2Updated.room = s1.room
            s2Updated.isExtra = s1.isExtra
            s2Updated.extraDate = s1.extraDate
            s2Updated.repeatMode = s1.repeatMode

            store.updateClassSession(s1Updated)
            store.updateClassSession(s2Updated)
            undoStack.append(.swappedClasses(first: s1, second: s2, description: "\(c1.shortName) ↔ \(c2.shortName)"))
            return (["ok": true, "course1": c1.shortName, "course2": c2.shortName], "Swapped \(c1.shortName) & \(c2.shortName)", true, nil)

        case "saveSyllabusTopics":
            guard let course = findCourse(matching: args["courseQuery"] as? String) else {
                return (["ok": false, "error": "Please specify which course these syllabus topics belong to."], nil, false, nil)
            }
            let rawTopics = (args["topicsJson"] as? String) ?? "[]"
            let examHint = (args["examTitle"] as? String)?.lowercased()
            let linkedExamId = examHint.flatMap { hint in
                store.exams(for: course.id).first(where: { $0.title.lowercased().contains(hint) })?.id
            }
            var parsedEntries: [(unitTitle: String, topicTitle: String, estimatedMinutes: Int)] = []
            if let data = rawTopics.data(using: .utf8),
               let arr = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]] {
                for item in arr {
                    let unit = (item["unitTitle"] as? String) ?? (item["unit"] as? String) ?? "Unit 1"
                    let title = (item["topicTitle"] as? String) ?? (item["topic"] as? String) ?? (item["title"] as? String) ?? ""
                    let mins = (item["estimatedMinutes"] as? NSNumber)?.intValue ?? 45
                    if !title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        parsedEntries.append((unit, title, mins))
                    }
                }
            }
            if parsedEntries.isEmpty {
                for line in rawTopics.components(separatedBy: CharacterSet(charactersIn: "\n;")) {
                    let clean = line.trimmingCharacters(in: .whitespacesAndNewlines)
                    guard clean.count >= 2 else { continue }
                    let parts = clean.split(separator: ":", maxSplits: 1).map(String.init)
                    if parts.count == 2 {
                        parsedEntries.append((parts[0], parts[1], 45))
                    } else {
                        parsedEntries.append(("Unit 1", clean, 45))
                    }
                }
            }
            let saved = store.saveSyllabusTopics(courseId: course.id, entries: parsedEntries, linkedExamId: linkedExamId)
            return (["ok": true, "savedCount": saved.count, "course": course.shortName], "Saved \(saved.count) Topics", false, buildSyllabusCard(courseHint: course.shortName))

        case "generateRevisionPlan":
            guard let course = findCourse(matching: args["courseQuery"] as? String) else {
                return (["ok": false, "error": "Please specify which course to plan revision for."], nil, false, nil)
            }
            let examHint = (args["examTitle"] as? String)?.lowercased()
            let targetExamId = examHint.flatMap { hint in
                store.exams(for: course.id).first(where: { $0.title.lowercased().contains(hint) })?.id
            }
            let created = store.generateRevisionPlan(forCourseId: course.id, targetExamId: targetExamId)
            let slots = created.prefix(4).map { "\($0.dueDate ?? "") \($0.dueTime ?? "")".trimmingCharacters(in: .whitespaces) }
            return (["ok": true, "scheduledCount": created.count, "slots": slots], created.isEmpty ? nil : "Planned \(created.count) Study Blocks", false, nil)

        case "getExamReadiness":
            let items = buildReadinessItems(courseHint: args["courseQuery"] as? String)
            let payload = items.map { item -> [String: Any] in
                [
                    "course": item.courseName,
                    "examTitle": item.examTitle ?? "",
                    "daysUntil": item.daysUntil ?? -1,
                    "completedTopics": item.completedTopics,
                    "totalTopics": item.totalTopics,
                    "readinessScore": item.readinessScore,
                    "status": item.statusLabel
                ]
            }
            return (["courses": payload], nil, false, items.isEmpty ? nil : .readiness(items))

        case "getWeeklyWorkload":
            let audit = buildWeeklyAudit()
            return ([
                "totalHours": audit.totalHours,
                "peakDay": audit.peakDay ?? "",
                "clashes": audit.clashes,
                "bestStudyGap": audit.bestGap ?? ""
            ], nil, false, .weeklyAudit(totalHours: audit.totalHours, peakDay: audit.peakDay, clashes: audit.clashes, bestGap: audit.bestGap, days: audit.days))

        case "getSyllabusStatus":
            let card = buildSyllabusCard(courseHint: args["courseQuery"] as? String)
            return (["cardAvailable": card != nil], nil, false, card)

        case "toggleSyllabusTopic":
            let topicQuery = ((args["topicQuery"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let course = findCourse(matching: args["courseQuery"] as? String)
            let pool = course.map { store.syllabusTopics(for: $0.id) } ?? store.syllabusTopics
            guard !topicQuery.isEmpty, let match = pool.first(where: {
                $0.topicTitle.lowercased().contains(topicQuery) ||
                topicQuery.contains($0.topicTitle.lowercased()) ||
                $0.unitTitle.lowercased().contains(topicQuery)
            }) else {
                return (["ok": false, "error": "Please specify a matching syllabus topic."], nil, false, nil)
            }
            let desired = (args["completed"] as? Bool) ?? !match.isCompleted
            if desired != match.isCompleted {
                store.toggleSyllabusTopic(id: match.id)
            }
            return (["ok": true, "topic": match.topicTitle, "completed": desired], desired ? "Completed Topic" : "Reopened Topic", false, buildSyllabusCard(courseHint: course?.shortName))

        case "getUpcomingExams":
            let cards = buildExamCardItems(courseHint: args["courseQuery"] as? String)
            let payload = cards.map { ["id": $0.id, "title": $0.title, "examDate": $0.examDate, "examTime": $0.examTime, "course": $0.courseName ?? ""] }
            return (["count": cards.count, "exams": payload], nil, false, cards.isEmpty ? nil : .exams(cards))

        case "markExamDone":
            let q = ((args["titleQuery"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let matches = q.isEmpty ? [] : store.exams.filter { !$0.isCompleted && ($0.title.lowercased().contains(q) || ($0.courseId.flatMap { store.course(for: $0)?.shortName.lowercased().contains(q) } == true)) }
            guard let match = matches.first else {
                return (["ok": false, "error": "Please specify which upcoming exam to mark done."], nil, false, nil)
            }
            undoStack.append(.updatedExam(match))
            store.toggleExamCompleted(id: match.id)
            let remaining = buildExamCardItems()
            return (["ok": true, "title": match.title], "Completed \(match.title)", true, remaining.isEmpty ? nil : .exams(remaining))

        case "deleteExam":
            let q = ((args["titleQuery"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            guard !q.isEmpty, let match = store.exams.first(where: { $0.title.lowercased().contains(q) || ($0.courseId.flatMap { store.course(for: $0)?.shortName.lowercased().contains(q) } == true) }) else {
                return (["ok": false, "error": "Please specify which exam to delete."], nil, false, nil)
            }
            undoStack.append(.deletedExam(match))
            store.deleteExam(id: match.id)
            let remaining = buildExamCardItems()
            return (["ok": true, "deleted": match.title], "Deleted \(match.title)", true, remaining.isEmpty ? nil : .exams(remaining))

        case "deleteTask":
            let q = ((args["titleQuery"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let pendingFirst = q.isEmpty ? nil : store.tasks.first(where: { $0.status == .pending && $0.title.lowercased().contains(q) })
            let fallbackMatch = q.isEmpty ? nil : store.tasks.first(where: { $0.title.lowercased().contains(q) })
            guard let match = pendingFirst ?? fallbackMatch else {
                return (["ok": false, "error": "Please specify which task to delete."], nil, false, nil)
            }
            undoStack.append(.deletedTask(match))
            store.deleteTask(id: match.id)
            return (["ok": true, "deleted": match.title], "Deleted \(match.title)", true, nil)

        case "updateCourseSettings":
            guard let course = findCourse(matching: args["courseQuery"] as? String) else {
                return (["ok": false, "error": "Course not found."], nil, false, nil)
            }
            undoStack.append(.updatedCourse(course))
            var updated = course
            if let goal = (args["minAttendanceGoal"] as? NSNumber)?.intValue {
                updated.minAttendanceRequirement = min(100, max(10, goal))
            }
            if let room = (args["room"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines), !room.isEmpty {
                updated.room = room
            }
            if let prof = (args["professor"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines), !prof.isEmpty {
                updated.professor = prof
            }
            store.updateCourse(updated)
            return ([
                "ok": true,
                "course": updated.name,
                "goal": updated.minAttendanceRequirement ?? store.minAttendanceGoal,
                "room": updated.room,
                "professor": updated.professor
            ], "Updated \(updated.shortName)", true, nil)

        case "getHolidays":
            let cards = buildHolidayCardItems()
            let payload = cards.map { ["id": $0.id, "date": $0.date, "reason": $0.reason] }
            return (["count": cards.count, "holidays": payload], nil, false, cards.isEmpty ? nil : .holidays(cards))

        case "removeHoliday":
            let raw = ((args["dateOrReason"] as? String) ?? (args["query"] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
            let resolvedDate = resolveExactDateIfDateLike(raw)
            let lower = raw.lowercased()
            let matches = store.holidays.filter { h in
                guard !lower.isEmpty else { return false }
                return h.date == raw || (resolvedDate != nil && h.date == resolvedDate) || h.reason.lowercased().contains(lower)
            }
            guard !matches.isEmpty else {
                return (["ok": false, "error": "No matching holiday found."], nil, false, nil)
            }
            matches.forEach { store.deleteHoliday(id: $0.id) }
            undoStack.append(.removedHolidays(matches, description: "\(matches.count) holiday(s)"))
            let remaining = buildHolidayCardItems()
            return (["ok": true, "removedCount": matches.count], "Removed Holiday", true, remaining.isEmpty ? nil : .holidays(remaining))

        case "getAppGuidance":
            let guide = buildGuidance(for: (args["topic"] as? String) ?? "")
            return (["title": guide.title, "steps": guide.steps, "tab": guide.tabLabel ?? ""], nil, false, .guidance(title: guide.title, steps: guide.steps, tabLabel: guide.tabLabel, targetTabIndex: guide.targetTabIndex))

        default:
            return (["ok": false, "error": "Unsupported tool"], nil, false, nil)
        }
    }

    private func executeUndoAction() -> (json: [String: Any], badge: String?, canUndo: Bool, card: FlowAiInlineCard?) {
        guard let last = undoStack.popLast() else {
            return (["ok": false, "message": "Nothing to revert."], nil, false, nil)
        }
        switch last {
        case .deletedClasses(let list, let desc):
            list.forEach { store.addClassSession($0) }
            return (["ok": true, "restored": desc], "Restored Schedule", false, nil)
        case .cancelledSession(let session, let date, let previousStatus):
            if let previousStatus {
                store.markAttendance(classId: session.id, courseId: session.courseId, date: date, status: previousStatus)
            } else {
                store.removeAttendance(classId: session.id, courseId: session.courseId, date: date)
            }
            return (["ok": true, "restoredDate": date], "Restored Class", false, nil)
        case .addedClass(let session, let desc):
            store.deleteClassSession(id: session.id)
            return (["ok": true, "removed": desc], "Reverted Addition", false, nil)
        case .batchAddedClasses(let list, let desc):
            list.forEach { store.deleteClassSession(id: $0.id) }
            return (["ok": true, "removedCount": list.count, "desc": desc], "Reverted Batch", false, nil)
        case .rescheduledClass(let original, let desc):
            store.updateClassSession(original)
            return (["ok": true, "reverted": desc], "Reverted Move", false, nil)
        case .swappedClasses(let s1, let s2, let desc):
            store.updateClassSession(s1)
            store.updateClassSession(s2)
            return (["ok": true, "reverted": desc], "Reverted Swap", false, nil)
        case .addedHolidays(let list, let desc):
            list.forEach { store.deleteHoliday(id: $0.id) }
            return (["ok": true, "removedHolidays": desc], "Reverted Holiday", false, nil)
        case .removedHolidays(let list, let desc):
            list.forEach { store.addHoliday($0) }
            return (["ok": true, "restoredHolidays": desc], "Restored Holiday", false, nil)
        case .addedTask(let task):
            store.deleteTask(id: task.id)
            return (["ok": true, "removedTask": task.title], "Reverted Task", false, nil)
        case .completedTask(let task):
            store.updateTask(task)
            return (["ok": true, "reopenedTask": task.title], "Reopened Task", false, nil)
        case .deletedTask(let task):
            store.addTask(task)
            return (["ok": true, "restoredTask": task.title], "Restored Task", false, nil)
        case .updatedCourse(let course):
            store.updateCourse(course)
            return (["ok": true, "restoredCourse": course.shortName], "Restored \(course.shortName)", false, nil)
        case .updatedExam(let exam):
            store.updateExam(exam)
            return (["ok": true, "restoredExam": exam.title], "Reopened Exam", false, nil)
        case .deletedExam(let exam):
            store.addExam(exam)
            return (["ok": true, "restoredExam": exam.title], "Restored Exam", false, nil)
        }
    }

    private func buildReadinessItems(courseHint: String? = nil) -> [FlowAiReadinessCardItem] {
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

    private func buildWeeklyAudit() -> (totalHours: Double, peakDay: String?, clashes: [String], bestGap: String?, days: [FlowAiDayLoad]) {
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

    private func buildSyllabusCard(courseHint: String?) -> FlowAiInlineCard? {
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

    private func buildExamCardItems(courseHint: String? = nil) -> [FlowAiExamCardItem] {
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

    private func buildHolidayCardItems() -> [FlowAiHolidayCardItem] {
        store.holidays
            .sorted { $0.date < $1.date }
            .map { FlowAiHolidayCardItem(id: $0.id, date: $0.date, reason: $0.reason, isAcademic: $0.isAcademic) }
    }

    private func resolveExactDateIfDateLike(_ raw: String) -> String? {
        let lower = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !lower.isEmpty else { return nil }
        let dateKeywords = ["today", "tomorrow", "yesterday", "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"]
        if lower.contains(where: { $0.isNumber }) || dateKeywords.contains(where: { lower.contains($0) }) {
            return ClassSession.dateString(for: resolveDate(from: raw))
        }
        return nil
    }

    private func buildGuidance(for rawTopic: String) -> (title: String, steps: [String], tabLabel: String?, targetTabIndex: Int?) {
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

    func describeToolConfirmation(name: String, args: [String: Any]) -> (title: String, detail: String, confirmLabel: String) {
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
        case "removeHoliday":
            let q = (args["dateOrReason"] as? String) ?? (args["date"] as? String) ?? "matching holiday"
            return ("Remove Holiday?", "Remove holiday matching \"\(q)\".", "Remove")
        case "declareHolidayRange":
            let s = (args["startDate"] as? String) ?? "start"
            let e = (args["endDate"] as? String) ?? s
            let r = (args["reason"] as? String) ?? "Academic Holiday"
            return ("Declare Holiday Range?", "Mark \(r) from \(s) to \(e). Attendance history is preserved.", "Declare")
        case "batchImportTimetable":
            return ("Import Timetable?", "Add multiple extracted class sessions into your active semester.", "Import")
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

    func processLocally(for trimmed: String) -> (reply: String, actionBadge: String?, suggestions: [String], canUndo: Bool, inlineCard: FlowAiInlineCard?) {
        let lower = trimmed.lowercased()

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

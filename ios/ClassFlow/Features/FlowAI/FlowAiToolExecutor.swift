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

    private func normalizeSemesterKey(_ raw: String) -> String {
        let lower = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if let ord = lower.range(of: #"^(\d+)(?:st|nd|rd|th)\s*(?:sem|semester)$"#, options: .regularExpression) {
            let num = String(lower[ord]).filter { $0.isNumber }
            return "semester\(num)"
        }
        if let sh = lower.range(of: #"^(?:sem|semester)\s*[-_]?\s*(\d+)$"#, options: .regularExpression) {
            let num = String(lower[sh]).filter { $0.isNumber }
            return "semester\(num)"
        }
        return lower
            .replacingOccurrences(of: #"\bsem\b"#, with: "semester", options: .regularExpression)
            .filter { $0.isLetter || $0.isNumber }
    }

    func resolveSemester(matching hint: String?) -> SemesterItem? {
        guard let clean = hint?.trimmingCharacters(in: .whitespacesAndNewlines), !clean.isEmpty else { return nil }
        let targetKey = normalizeSemesterKey(clean)
        return store.semesters.first(where: { normalizeSemesterKey($0.name) == targetKey })
            ?? store.semesters.first(where: { $0.name.caseInsensitiveCompare(clean) == .orderedSame })
            ?? store.semesters.first(where: {
                let k = normalizeSemesterKey($0.name)
                return targetKey.count >= 4 && (k.contains(targetKey) || targetKey.contains(k))
            })
    }

    func getOrCreateCourse(
        name: String,
        shortName: String? = nil,
        room: String? = nil,
        professor: String? = nil,
        credits: Int = 3,
        semesterId: String? = nil
    ) -> Course {
        let targetSemId = semesterId ?? store.activeSemester()?.id
        let semCourses = targetSemId.map { id in store.courses.filter { $0.semesterId == id } } ?? store.courses
        let qName = name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let qShort = shortName?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() ?? ""
        let normShort = qShort.filter { $0.isLetter || $0.isNumber }
        if let existing = semCourses.first(where: {
            $0.name.lowercased() == qName ||
            (!qShort.isEmpty && ($0.shortName.lowercased() == qShort || $0.shortName.lowercased().filter { $0.isLetter || $0.isNumber } == normShort))
        }) {
            return existing
        }
        if targetSemId == store.activeSemester()?.id,
           let fuzzy = findCourse(matching: name) ?? (shortName.flatMap { findCourse(matching: $0) }) {
            return fuzzy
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
            colorHex: palette[semCourses.count % palette.count],
            semesterId: targetSemId,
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

    func executeTool(name: String, args: [String: Any], turnTargetSemesterHint: String? = nil) -> (json: [String: Any], badge: String?, canUndo: Bool, card: FlowAiInlineCard?) {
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
            let semArg = ((args["semesterName"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)).flatMap { $0.isEmpty ? nil : $0 } ?? turnTargetSemesterHint
            var targetSemId = store.activeSemester()?.id
            if let semArg {
                guard let resolved = resolveSemester(matching: semArg) else {
                    return (["ok": false, "error": "Semester '\(semArg)' not found. Create it first."], nil, false, nil)
                }
                targetSemId = resolved.id
            }
            let course = getOrCreateCourse(name: query, room: args["room"] as? String, semesterId: targetSemId)
            let date = resolveDate(from: args["dayOfWeek"] as? String)
            let start = ClassSession.format24Hour(ClassSession.parseTimeMinutes(args["startTime"] as? String) ?? 540)
            let defaultEndMins = (ClassSession.parseTimeMinutes(start) ?? 540) + 60
            let end = ClassSession.format24Hour(ClassSession.parseTimeMinutes(args["endTime"] as? String) ?? defaultEndMins)
            let mode = ((args["repeatMode"] as? String)?.lowercased() == "once") ? "once" : "weekly"
            let dayName = ClassSession.dayName(for: date)
            let extraDate = mode == "once" ? ClassSession.dateString(for: date) : nil
            let room = (args["room"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)

            if let clash = store.checkClash(dayOfWeek: dayName, startTime: start, endTime: end, semesterId: targetSemId) {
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

        case "listSemesters":
            let items: [[String: Any]] = store.semesters.map {
                ["name": $0.name, "startDate": $0.startDate, "endDate": $0.endDate, "isActive": $0.isActive]
            }
            return (["ok": true, "count": items.count, "semesters": items], nil, false, nil)

        case "createSemester":
            let rawName = (args["name"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard !rawName.isEmpty else {
                return (["ok": false, "error": "Semester name required."], nil, false, nil)
            }
            let makeActive = (args["makeActive"] as? Bool) ?? true
            let previous = store.activeSemester()
            if let existing = resolveSemester(matching: rawName) {
                if makeActive, previous?.id != existing.id {
                    store.setActiveSemester(id: existing.id)
                    if let previous {
                        undoStack.append(.switchedSemester(previousActiveId: previous.id, previousName: previous.name, newName: existing.name))
                    }
                    return (["ok": true, "name": existing.name, "created": false, "active": true], "Switched to \(existing.name)", previous != nil, nil)
                }
                return (["ok": true, "name": existing.name, "created": false, "active": existing.isActive], "\(existing.name) already exists", false, nil)
            }
            let startDate = (args["startDate"] as? String).flatMap { $0.isEmpty ? nil : $0 } ?? ClassSession.dateString(for: Date())
            let defaultEnd = Calendar.current.date(byAdding: .month, value: 6, to: resolveDate(from: startDate)) ?? Date()
            let endDate = (args["endDate"] as? String).flatMap { $0.isEmpty ? nil : $0 } ?? ClassSession.dateString(for: defaultEnd)
            let sem = SemesterItem(name: rawName, startDate: startDate, endDate: endDate, isActive: makeActive)
            store.addSemester(sem)
            if !makeActive, let previous {
                store.setActiveSemester(id: previous.id)
            }
            undoStack.append(.createdSemester(sem, previousActiveId: previous?.id))
            return (["ok": true, "name": sem.name, "startDate": sem.startDate, "endDate": sem.endDate, "created": true, "active": makeActive], "Created \(sem.name)", true, nil)

        case "switchSemester":
            let rawName = (args["name"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard let target = resolveSemester(matching: rawName) else {
                let avail = store.semesters.map { $0.name }.joined(separator: ", ")
                return (["ok": false, "error": "Semester '\(rawName)' not found. Available: \(avail.isEmpty ? "none" : avail)."], nil, false, nil)
            }
            let previous = store.activeSemester()
            guard previous?.id != target.id else {
                return (["ok": true, "name": target.name, "alreadyActive": true], "\(target.name) active", false, nil)
            }
            store.setActiveSemester(id: target.id)
            if let previous {
                undoStack.append(.switchedSemester(previousActiveId: previous.id, previousName: previous.name, newName: target.name))
            }
            return (["ok": true, "name": target.name, "active": true], "Switched to \(target.name)", previous != nil, nil)

        case "deleteSemester":
            let rawName = (args["name"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard let target = resolveSemester(matching: rawName) else {
                return (["ok": false, "error": "Semester '\(rawName)' not found."], nil, false, nil)
            }
            guard store.semesters.count > 1 else {
                return (["ok": false, "error": "Cannot delete the only remaining semester."], nil, false, nil)
            }
            store.deleteSemester(id: target.id)
            return (["ok": true, "deleted": target.name], "Deleted \(target.name)", false, nil)

        case "batchImportTimetable":
            let raw = (args["entriesJson"] as? String) ?? "[]"
            guard let data = raw.data(using: .utf8),
                  let items = try? JSONSerialization.jsonObject(with: data) as? [[String: Any]], !items.isEmpty else {
                return (["ok": false, "error": "No valid timetable entries provided."], nil, false, nil)
            }
            let targetSemArg = ((args["targetSemesterName"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)).flatMap { $0.isEmpty ? nil : $0 } ?? turnTargetSemesterHint
            let createIfMissing = (args["createSemesterIfMissing"] as? Bool) ?? (targetSemArg != nil)
            let activateSem = (args["activateSemester"] as? Bool) ?? true
            let previousActive = store.activeSemester()
            var createdSemester: SemesterItem? = nil
            var targetSemester: SemesterItem? = previousActive

            if let targetSemArg {
                if let existing = resolveSemester(matching: targetSemArg) {
                    if activateSem && previousActive?.id != existing.id {
                        store.setActiveSemester(id: existing.id)
                    }
                    targetSemester = existing
                } else if createIfMissing {
                    let startDate = (args["startDate"] as? String).flatMap { $0.isEmpty ? nil : $0 } ?? ClassSession.dateString(for: Date())
                    let defaultEnd = Calendar.current.date(byAdding: .month, value: 6, to: resolveDate(from: startDate)) ?? Date()
                    let endDate = (args["endDate"] as? String).flatMap { $0.isEmpty ? nil : $0 } ?? ClassSession.dateString(for: defaultEnd)
                    let newSem = SemesterItem(name: targetSemArg, startDate: startDate, endDate: endDate, isActive: activateSem)
                    store.addSemester(newSem)
                    if !activateSem, let previousActive {
                        store.setActiveSemester(id: previousActive.id)
                    }
                    createdSemester = newSem
                    targetSemester = newSem
                } else {
                    return (["ok": false, "error": "Semester '\(targetSemArg)' does not exist yet."], nil, false, nil)
                }
            }

            let targetSemId = targetSemester?.id
            let existingIds = Set(store.courses.filter { $0.semesterId == targetSemId }.map { $0.id })
            var createdCourses: [Course] = []
            var inserted: [ClassSession] = []
            var skipped: [String] = []
            for entry in items {
                let cName = (entry["courseName"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
                guard !cName.isEmpty else { continue }
                let shortName = entry["shortName"] as? String
                let prof = entry["professor"] as? String
                let room = entry["room"] as? String
                let course = getOrCreateCourse(name: cName, shortName: shortName, room: room, professor: prof, semesterId: targetSemId)
                if !existingIds.contains(course.id) && !createdCourses.contains(where: { $0.id == course.id }) {
                    createdCourses.append(course)
                }

                let rawDay = (entry["dayOfWeek"] as? String) ?? "monday"
                let dayName = ClassSession.normalizeDay(rawDay)
                let startMins = ClassSession.parseTimeMinutes(entry["startTime"] as? String) ?? 540
                let endMins = ClassSession.parseTimeMinutes(entry["endTime"] as? String) ?? (startMins + 60)
                let start = ClassSession.format24Hour(startMins)
                let end = ClassSession.format24Hour(endMins)

                if let clash = store.checkClash(dayOfWeek: dayName, startTime: start, endTime: end, semesterId: targetSemId) {
                    let clashName = store.course(for: clash.courseId)?.shortName ?? "existing class"
                    skipped.append("\(course.shortName) \(dayName.capitalized.prefix(3)) \(start) (clashes with \(clashName))")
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
                    semesterId: targetSemId,
                    isExtra: isOnce,
                    extraDate: repeatMode == "weekly" ? nil : ClassSession.dateString(for: resolveDate(from: rawDay)),
                    repeatMode: repeatMode
                )
                store.addClassSession(session)
                inserted.append(session)
            }
            if !inserted.isEmpty || createdSemester != nil || !createdCourses.isEmpty {
                undoStack.append(.batchAddedClasses(
                    inserted,
                    "\(inserted.count) imported slots in \(targetSemester?.name ?? "semester")",
                    createdCourses: createdCourses,
                    createdSemester: createdSemester,
                    previousActiveId: previousActive?.id
                ))
            }
            let semLabel = targetSemester?.name ?? "active semester"
            let badgeText = inserted.isEmpty
                ? (skipped.isEmpty ? nil : "Skipped \(skipped.count) Conflicts")
                : (createdSemester != nil ? "Created \(semLabel) · Imported \(inserted.count)" : "Imported \(inserted.count) into \(semLabel)")
            return (
                [
                    "ok": !inserted.isEmpty,
                    "targetSemester": semLabel,
                    "createdSemester": createdSemester != nil,
                    "addedCount": inserted.count,
                    "skippedCount": skipped.count,
                    "skipped": skipped
                ],
                badgeText,
                !inserted.isEmpty || createdSemester != nil || !createdCourses.isEmpty,
                nil
            )

        case "addCourse":
            let name = (args["name"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            guard !name.isEmpty else { return (["ok": false, "error": "Course name required."], nil, false, nil) }
            let semArg = ((args["semesterName"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)).flatMap { $0.isEmpty ? nil : $0 } ?? turnTargetSemesterHint
            var targetSemId = store.activeSemester()?.id
            if let semArg {
                guard let resolved = resolveSemester(matching: semArg) else {
                    return (["ok": false, "error": "Semester '\(semArg)' not found. Create it first."], nil, false, nil)
                }
                targetSemId = resolved.id
            }
            let credits = (args["credits"] as? NSNumber)?.intValue ?? 3
            let course = getOrCreateCourse(
                name: name,
                shortName: args["shortName"] as? String,
                room: args["room"] as? String,
                professor: args["professor"] as? String,
                credits: credits,
                semesterId: targetSemId
            )
            return (["ok": true, "course": course.name, "shortName": course.shortName, "semester": semArg ?? store.activeSemester()?.name ?? "active"], "Added \(course.shortName)", false, nil)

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

    func executeUndoAction() -> (json: [String: Any], badge: String?, canUndo: Bool, card: FlowAiInlineCard?) {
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
        case .batchAddedClasses(let list, let desc, let createdCourses, let createdSemester, let previousActiveId):
            list.forEach { store.deleteClassSession(id: $0.id) }
            createdCourses.forEach { store.deleteCourse(id: $0.id) }
            if let createdSemester {
                if let previousActiveId { store.setActiveSemester(id: previousActiveId) }
                store.deleteSemester(id: createdSemester.id)
            }
            return (["ok": true, "removedCount": list.count, "desc": desc], "Reverted Batch", false, nil)
        case .createdSemester(let sem, let previousActiveId):
            if let previousActiveId { store.setActiveSemester(id: previousActiveId) }
            store.deleteSemester(id: sem.id)
            return (["ok": true, "removedSemester": sem.name], "Removed \(sem.name)", false, nil)
        case .switchedSemester(let previousActiveId, let previousName, let newName):
            store.setActiveSemester(id: previousActiveId)
            return (["ok": true, "restoredSemester": previousName, "from": newName], "Back to \(previousName)", false, nil)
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

}

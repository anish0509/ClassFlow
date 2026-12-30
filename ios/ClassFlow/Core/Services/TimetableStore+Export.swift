import Foundation

extension TimetableStore {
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

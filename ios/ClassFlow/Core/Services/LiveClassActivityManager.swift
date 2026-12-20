import Foundation
#if canImport(ActivityKit) && !os(macOS)
import ActivityKit
#endif

public struct LiveClassActivityPayload: Equatable, Sendable {
    public let classId: String
    public let courseId: String
    public let courseCode: String
    public let courseTitle: String
    public let room: String
    public let colorHex: String
    public let startDate: Date
    public let endDate: Date
    public let nextCourseCode: String?
    public let nextRoom: String?
    public let nextStartTime: String?
    public let attendanceStatus: String?
}

@MainActor
public final class LiveClassActivityManager {
    public static let shared = LiveClassActivityManager()

    private var boundaryTask: Task<Void, Never>?

    private init() {}

    public static func computeOngoingPayload(
        now: Date = Date(),
        semester: SemesterItem?,
        daySessions: [ClassSession],
        courses: [Course],
        attendances: [Attendance],
        holidays: [HolidayItem],
        calendar: Calendar = .current
    ) -> LiveClassActivityPayload? {
        let dayStart = calendar.startOfDay(for: now)
        let dateStr = ClassSession.dateString(for: dayStart)

        if let semester {
            if dateStr < semester.startDate || dateStr > semester.endDate {
                return nil
            }
        }
        if holidays.contains(where: { $0.date == dateStr && $0.isAcademic }) {
            return nil
        }

        let courseById = Dictionary(courses.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let attendanceByClass = Dictionary(
            attendances.filter { $0.date == dateStr }.map { ($0.classId, $0) },
            uniquingKeysWith: { first, second in first.markedAt >= second.markedAt ? first : second }
        )

        struct Occurrence {
            let session: ClassSession
            let course: Course?
            let startDate: Date
            let endDate: Date
            let room: String
            let attendanceStatus: String?
        }

        var occurrences: [Occurrence] = []
        for session in daySessions {
            let record = attendanceByClass[session.id]
            if let status = record?.status {
                if status == .cancelled || status == .holiday {
                    continue
                }
                if status == .shifted && record?.shiftedToDate != dateStr {
                    continue
                }
            }
            let effectiveStartMins: Int
            let effectiveEndMins: Int
            if let record, record.shiftedToDate == dateStr {
                effectiveStartMins = ClassSession.parseTimeMinutes(record.shiftedStartTime) ?? session.startMinutes
                effectiveEndMins = ClassSession.parseTimeMinutes(record.shiftedEndTime) ?? session.endMinutes
            } else {
                effectiveStartMins = session.startMinutes
                effectiveEndMins = session.endMinutes
            }
            guard let startDate = calendar.date(byAdding: .minute, value: effectiveStartMins, to: dayStart) else {
                continue
            }
            var endOffsetMins = effectiveEndMins
            if endOffsetMins <= effectiveStartMins {
                if session.isExtra == true {
                    endOffsetMins += 24 * 60
                } else {
                    continue
                }
            }
            guard let endDate = calendar.date(byAdding: .minute, value: endOffsetMins, to: dayStart) else {
                continue
            }
            let course = courseById[session.courseId]
            let resolvedRoom: String
            if let record, record.shiftedToDate == dateStr, let shiftedRoom = record.shiftedRoom, !shiftedRoom.isEmpty {
                resolvedRoom = shiftedRoom
            } else if let sessionRoom = session.room, !sessionRoom.isEmpty {
                resolvedRoom = sessionRoom
            } else {
                resolvedRoom = course?.room ?? ""
            }
            let markedLabel: String? = switch record?.status {
            case .present: "Present"
            case .absent: "Absent"
            default: nil
            }
            occurrences.append(
                Occurrence(
                    session: session,
                    course: course,
                    startDate: startDate,
                    endDate: endDate,
                    room: resolvedRoom,
                    attendanceStatus: markedLabel
                )
            )
        }

        occurrences.sort { $0.startDate < $1.startDate }

        guard let current = occurrences.first(where: { now >= $0.startDate && now < $0.endDate }) else {
            return nil
        }

        let next = occurrences.first(where: {
            $0.startDate >= current.endDate &&
            !($0.session.id == current.session.id && $0.startDate == current.startDate)
        })

        let code = current.course?.shortName.isEmpty == false
            ? current.course!.shortName
            : (current.course?.name ?? "Class")
        let title = current.course?.name.isEmpty == false ? current.course!.name : code
        let nextCode = next.map { item in
            item.course?.shortName.isEmpty == false ? item.course!.shortName : (item.course?.name ?? "Next")
        }

        return LiveClassActivityPayload(
            classId: current.session.id,
            courseId: current.session.courseId,
            courseCode: code,
            courseTitle: title,
            room: current.room,
            colorHex: current.course?.colorHex ?? "#0A84FF",
            startDate: current.startDate,
            endDate: current.endDate,
            nextCourseCode: nextCode,
            nextRoom: next?.room.isEmpty == false ? next?.room : nil,
            nextStartTime: next?.session.startTime,
            attendanceStatus: current.attendanceStatus
        )
    }

    public func sync(with store: TimetableStore) async {
        boundaryTask?.cancel()

        let now = Date()
        let todaySessions = store.sessions(forDate: now)
        let activeSem = store.activeSemester()
        let payload: LiveClassActivityPayload? = store.liveActivityEnabled
            ? Self.computeOngoingPayload(
                now: now,
                semester: activeSem,
                daySessions: todaySessions,
                courses: store.courses,
                attendances: store.attendances,
                holidays: store.holidays
            )
            : nil

        scheduleBoundaryRefresh(
            store: store,
            semester: activeSem,
            todaySessions: todaySessions,
            holidays: store.holidays,
            attendances: store.attendances,
            now: now,
            currentPayload: payload
        )

        #if canImport(ActivityKit) && os(iOS)
        guard ActivityAuthorizationInfo().areActivitiesEnabled else {
            await endAllActivities()
            return
        }

        guard let payload else {
            await endAllActivities()
            return
        }

        let newState = ClassFlowLiveActivityAttributes.ContentState(
            courseCode: payload.courseCode,
            courseTitle: payload.courseTitle,
            room: payload.room,
            colorHex: payload.colorHex,
            startDate: payload.startDate,
            endDate: payload.endDate,
            nextCourseCode: payload.nextCourseCode,
            nextRoom: payload.nextRoom,
            nextStartTime: payload.nextStartTime,
            attendanceStatus: payload.attendanceStatus
        )

        let existingActivities = Activity<ClassFlowLiveActivityAttributes>.activities
        if let matching = existingActivities.first(where: {
            $0.attributes.classId == payload.classId && $0.attributes.courseId == payload.courseId
        }) {
            for extra in existingActivities where extra.id != matching.id {
                await extra.end(nil, dismissalPolicy: .immediate)
            }
            if matching.content.state != newState {
                let updatedContent = ActivityContent(state: newState, staleDate: payload.endDate)
                await matching.update(updatedContent)
            }
        } else {
            await endAllActivities()
            let attributes = ClassFlowLiveActivityAttributes(
                classId: payload.classId,
                courseId: payload.courseId
            )
            let content = ActivityContent(state: newState, staleDate: payload.endDate)
            do {
                _ = try Activity.request(attributes: attributes, content: content, pushType: nil)
            } catch {
                print("[LiveClassActivityManager] Failed starting Live Activity: \(error)")
            }
        }
        #endif
    }

    private func scheduleBoundaryRefresh(
        store: TimetableStore,
        semester: SemesterItem?,
        todaySessions: [ClassSession],
        holidays: [HolidayItem],
        attendances: [Attendance],
        now: Date,
        currentPayload: LiveClassActivityPayload?
    ) {
        guard store.liveActivityEnabled else { return }
        let cal = Calendar.current
        let dayStart = cal.startOfDay(for: now)
        let dateStr = ClassSession.dateString(for: dayStart)
        if let semester, (dateStr < semester.startDate || dateStr > semester.endDate) {
            return
        }
        if holidays.contains(where: { $0.date == dateStr && $0.isAcademic }) {
            return
        }
        let nextBoundary: Date?
        if let currentPayload {
            nextBoundary = currentPayload.endDate.addingTimeInterval(1)
        } else {
            let attendanceByClass = Dictionary(
                attendances.filter { $0.date == dateStr }.map { ($0.classId, $0) },
                uniquingKeysWith: { first, second in first.markedAt >= second.markedAt ? first : second }
            )
            let upcomingStarts = todaySessions.compactMap { session -> Date? in
                let rec = attendanceByClass[session.id]
                if let st = rec?.status, st == .cancelled || st == .holiday || (st == .shifted && rec?.shiftedToDate != dateStr) {
                    return nil
                }
                let startMins = (rec?.shiftedToDate == dateStr ? ClassSession.parseTimeMinutes(rec?.shiftedStartTime) : nil) ?? session.startMinutes
                return cal.date(byAdding: .minute, value: startMins, to: dayStart)
            }.filter { $0 > now }.sorted()
            if let firstStart = upcomingStarts.first {
                nextBoundary = firstStart.addingTimeInterval(1)
            } else {
                // Schedule a midnight wakeup when no classes remain today so tomorrow's Live Activity activates cleanly.
                nextBoundary = cal.date(byAdding: .day, value: 1, to: dayStart)?.addingTimeInterval(1)
            }
        }
        guard let nextBoundary else { return }
        let delay = max(1.0, nextBoundary.timeIntervalSince(now))
        boundaryTask = Task { @MainActor [weak store] in
            try? await Task.sleep(for: .seconds(delay))
            guard !Task.isCancelled, let store else { return }
            await self.sync(with: store)
        }
    }

    #if canImport(ActivityKit) && os(iOS)
    private func endAllActivities() async {
        for activity in Activity<ClassFlowLiveActivityAttributes>.activities {
            await activity.end(nil, dismissalPolicy: .immediate)
        }
    }
    #endif
}

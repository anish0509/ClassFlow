import Foundation
import SwiftUI
#if canImport(UserNotifications)
import UserNotifications
#endif
#if canImport(UIKit)
import UIKit
#endif

public struct NotificationScheduleConfig: Equatable, Sendable {
    public var notificationsEnabled: Bool
    public var classReminderBuffer: Int
    public var taskReminderEnabled: Bool
    public var taskReminderBuffer: Int
    public var examReminderEnabled: Bool
    public var dailyDigestEnabled: Bool
    public var dailyDigestHour: Int
    public var dailyDigestMinute: Int

    public init(
        notificationsEnabled: Bool = true,
        classReminderBuffer: Int = 10,
        taskReminderEnabled: Bool = true,
        taskReminderBuffer: Int = 30,
        examReminderEnabled: Bool = true,
        dailyDigestEnabled: Bool = false,
        dailyDigestHour: Int = 7,
        dailyDigestMinute: Int = 30
    ) {
        self.notificationsEnabled = notificationsEnabled
        self.classReminderBuffer = classReminderBuffer
        self.taskReminderEnabled = taskReminderEnabled
        self.taskReminderBuffer = taskReminderBuffer
        self.examReminderEnabled = examReminderEnabled
        self.dailyDigestEnabled = dailyDigestEnabled
        self.dailyDigestHour = dailyDigestHour
        self.dailyDigestMinute = dailyDigestMinute
    }
}

public struct ScheduledNotificationItem: Equatable, Sendable {
    public let identifier: String
    public let title: String
    public let subtitle: String?
    public let body: String
    public let fireDate: Date
    public let deepLinkURL: String
    public let categoryIdentifier: String
    public let userInfo: [String: String]

    public init(
        identifier: String,
        title: String,
        subtitle: String?,
        body: String,
        fireDate: Date,
        deepLinkURL: String,
        categoryIdentifier: String,
        userInfo: [String: String] = [:]
    ) {
        self.identifier = identifier
        self.title = title
        self.subtitle = subtitle
        self.body = body
        self.fireDate = fireDate
        self.deepLinkURL = deepLinkURL
        self.categoryIdentifier = categoryIdentifier
        self.userInfo = userInfo
    }
}

@MainActor
public final class NotificationManager: NSObject, ObservableObject {
    public static let shared = NotificationManager()

    public static let classReminderCategoryId = "CLASS_REMINDER"
    public static let markPresentActionId = "MARK_PRESENT"
    public static let markAbsentActionId = "MARK_ABSENT"
    public static let markCancelledActionId = "MARK_CANCELLED"

    public static let managedPrefixes = [
        "cf_class_",
        "cf_task_",
        "cf_exam_",
        "cf_digest_"
    ]

    #if canImport(UserNotifications)
    @Published public private(set) var authorizationStatus: UNAuthorizationStatus = .notDetermined
    #endif
    @Published public private(set) var scheduledCount: Int = 0
    @Published public private(set) var lastSyncDate: Date? = nil
    @Published public private(set) var lastTestResultMessage: String? = nil

    private var syncGeneration: UInt64 = 0

    private override init() {
        super.init()
    }

    public func configureDelegate() {
        #if canImport(UserNotifications) && !os(macOS)
        UNUserNotificationCenter.current().delegate = self
        registerNotificationCategories()
        Task {
            await refreshAuthorizationStatus()
        }
        #endif
    }

    private func registerNotificationCategories() {
        #if canImport(UserNotifications) && !os(macOS)
        let present = UNNotificationAction(
            identifier: Self.markPresentActionId,
            title: "Present",
            options: []
        )
        let absent = UNNotificationAction(
            identifier: Self.markAbsentActionId,
            title: "Absent",
            options: [.destructive]
        )
        let cancelled = UNNotificationAction(
            identifier: Self.markCancelledActionId,
            title: "Cancelled",
            options: []
        )
        let classCategory = UNNotificationCategory(
            identifier: Self.classReminderCategoryId,
            actions: [present, absent, cancelled],
            intentIdentifiers: [],
            options: []
        )
        UNUserNotificationCenter.current().setNotificationCategories([classCategory])
        #endif
    }

    public func refreshAuthorizationStatus() async {
        #if canImport(UserNotifications) && !os(macOS)
        let center = UNUserNotificationCenter.current()
        let settings = await center.notificationSettings()
        let pending = await center.pendingNotificationRequests()
        self.authorizationStatus = settings.authorizationStatus
        self.scheduledCount = pending.filter { req in
            Self.managedPrefixes.contains(where: { req.identifier.hasPrefix($0) })
        }.count
        #endif
    }

    @discardableResult
    public func requestAuthorization() async -> Bool {
        #if canImport(UserNotifications) && !os(macOS)
        let center = UNUserNotificationCenter.current()
        do {
            let granted = try await center.requestAuthorization(options: [.alert, .sound, .badge])
            await refreshAuthorizationStatus()
            return granted
        } catch {
            print("[NotificationManager] Authorization request failed: \(error)")
            await refreshAuthorizationStatus()
            return false
        }
        #else
        return false
        #endif
    }

    public func openSystemSettings() {
        #if os(iOS)
        if let url = URL(string: UIApplication.openSettingsURLString) {
            UIApplication.shared.open(url)
        }
        #endif
    }

    // MARK: - Pure Schedule Planner (Deterministic & Unit-Testable)

    public static func planNotifications(
        daysWithSessions: [(date: Date, sessions: [ClassSession])],
        courses: [Course],
        tasks: [TaskItem],
        exams: [ExamItem],
        holidays: [HolidayItem],
        attendances: [Attendance],
        config: NotificationScheduleConfig,
        activeSemester: SemesterItem? = nil,
        now: Date = Date(),
        calendar: Calendar = .current
    ) -> [ScheduledNotificationItem] {
        let courseById = Dictionary(courses.map { ($0.id, $0) }, uniquingKeysWith: { first, _ in first })
        let holidayByDate = Dictionary(
            holidays.map { ($0.date, $0) },
            uniquingKeysWith: { first, second in first.isAcademic ? first : second }
        )
        let attendanceByKey = Dictionary(
            attendances.map { ("\($0.classId)|\($0.date)", $0) },
            uniquingKeysWith: { first, second in first.markedAt >= second.markedAt ? first : second }
        )

        let todayStr = ClassSession.dateString(for: calendar.startOfDay(for: now))
        let semesterEnded = activeSemester.map { todayStr > $0.endDate } ?? false
        func isWithinSemester(_ dateStr: String) -> Bool {
            guard let activeSemester else { return true }
            return dateStr >= activeSemester.startDate && dateStr <= activeSemester.endDate
        }

        var items: [ScheduledNotificationItem] = []

        // 1. Class session reminders (upcoming 7 days, respecting semester dates, holidays, shifts & cancellations)
        if config.notificationsEnabled && !semesterEnded {
            for dayEntry in daysWithSessions {
                let dayStart = calendar.startOfDay(for: dayEntry.date)
                let dateStr = ClassSession.dateString(for: dayStart)
                guard isWithinSemester(dateStr) else { continue }
                if let holiday = holidayByDate[dateStr], holiday.isAcademic {
                    continue
                }

                for session in dayEntry.sessions {
                    let record = attendanceByKey["\(session.id)|\(dateStr)"]
                    if record?.status == .cancelled || record?.status == .holiday {
                        continue
                    }
                    if record?.status == .shifted && record?.shiftedToDate != dateStr {
                        continue
                    }

                    let notifyMinutes = session.startMinutes - max(0, config.classReminderBuffer)
                    guard let fireDate = dateFromDayStart(dayStart, minutes: notifyMinutes, calendar: calendar),
                          fireDate > now else {
                        continue
                    }

                    let course = courseById[session.courseId]
                    let code = course?.shortName.isEmpty == false ? course!.shortName : (course?.name ?? "Class")
                    let courseName = course?.name ?? code
                    let room = (session.room?.isEmpty == false ? session.room : course?.room) ?? ""

                    let title: String
                    if config.classReminderBuffer > 0 {
                        title = "\(code) starts in \(config.classReminderBuffer)m"
                    } else {
                        title = "\(code) starts now"
                    }

                    var body = "\(courseName) • \(session.startTime)–\(session.endTime)"
                    if !room.isEmpty {
                        body += " • \(room)"
                    }

                    items.append(
                        ScheduledNotificationItem(
                            identifier: "cf_class_\(session.id)_\(dateStr)",
                            title: title,
                            subtitle: "Upcoming Class",
                            body: body,
                            fireDate: fireDate,
                            deepLinkURL: "classflow://tab/0",
                            categoryIdentifier: Self.classReminderCategoryId,
                            userInfo: [
                                "classId": session.id,
                                "courseId": session.courseId,
                                "date": dateStr
                            ]
                        )
                    )
                }
            }
        }

        // 2. Task & Assignment reminders (course tasks scoped to active semester bounds)
        if config.taskReminderEnabled {
            for task in tasks where task.status == .pending {
                if let cid = task.courseId, !cid.isEmpty {
                    guard courseById[cid] != nil, !semesterEnded else { continue }
                    if let dueDateStr = task.dueDate, let activeSemester,
                       (dueDateStr < activeSemester.startDate || dueDateStr > activeSemester.endDate) {
                        continue
                    }
                }
                guard let dueDateStr = task.dueDate,
                      let baseDate = ClassSession.parseDate(dueDateStr) else { continue }
                let dueMinutes = parseTimeMinutes(task.dueTime) ?? (9 * 60)
                let fireMinutes = dueMinutes - max(0, config.taskReminderBuffer)
                let dayStart = calendar.startOfDay(for: baseDate)
                guard let fireDate = dateFromDayStart(dayStart, minutes: fireMinutes, calendar: calendar),
                      fireDate > now else { continue }

                let course = task.courseId.flatMap { courseById[$0] }
                let subtitle = course.map { "\($0.shortName) • \(task.priority.title) Priority" }
                    ?? "\(task.priority.title) Priority Task"
                let bufferLabel = formatBuffer(config.taskReminderBuffer)
                let body = task.dueTime.map { "Due at \($0) (\(bufferLabel) reminder)" }
                    ?? "Due today (\(bufferLabel) reminder)"

                items.append(
                    ScheduledNotificationItem(
                        identifier: "cf_task_\(task.id)",
                        title: task.title,
                        subtitle: subtitle,
                        body: body,
                        fireDate: fireDate,
                        deepLinkURL: "classflow://tasks",
                        categoryIdentifier: "TASK_REMINDER"
                    )
                )
            }
        }

        // 3. Exam reminders (scoped to active semester & stops after semester end date)
        if config.examReminderEnabled && !semesterEnded {
            for exam in exams where !exam.isCompleted {
                if let activeSemester {
                    let matchesSem = exam.semesterId == activeSemester.id
                    let matchesCourseInSem = exam.semesterId == nil && exam.courseId.map { courseById[$0] != nil } == true
                    guard matchesSem || matchesCourseInSem else { continue }
                }
                guard let examDate = ClassSession.parseDate(exam.examDate) else { continue }
                let examMinutes = parseTimeMinutes(exam.examTime) ?? (9 * 60)
                let buffer = max(0, exam.reminderMinutesBefore)
                let dayStart = calendar.startOfDay(for: examDate)
                guard let fireDate = dateFromDayStart(dayStart, minutes: examMinutes - buffer, calendar: calendar),
                      fireDate > now else { continue }

                let course = exam.courseId.flatMap { courseById[$0] }
                let code = course?.shortName ?? exam.examType
                let locSuffix = (exam.location?.isEmpty == false) ? " • \(exam.location!)" : ""
                items.append(
                    ScheduledNotificationItem(
                        identifier: "cf_exam_\(exam.id)",
                        title: "\(code): \(exam.title)",
                        subtitle: "Exam Reminder",
                        body: "\(exam.examTime)\(locSuffix) • In \(formatBuffer(buffer))",
                        fireDate: fireDate,
                        deepLinkURL: "classflow://tab/2",
                        categoryIdentifier: "EXAM_REMINDER"
                    )
                )
            }
        }

        // 4. Daily Morning Digest (up to 7 concrete days within active semester)
        if config.dailyDigestEnabled && !semesterEnded {
            let pendingCount = tasks.filter { $0.status == .pending }.count
            for dayEntry in daysWithSessions.prefix(7) {
                let dayStart = calendar.startOfDay(for: dayEntry.date)
                let dateStr = ClassSession.dateString(for: dayStart)
                guard isWithinSemester(dateStr) else { continue }
                let digestMinutes = (config.dailyDigestHour * 60) + config.dailyDigestMinute
                guard let fireDate = dateFromDayStart(dayStart, minutes: digestMinutes, calendar: calendar),
                      fireDate > now else { continue }

                if let holiday = holidayByDate[dateStr], holiday.isAcademic {
                    items.append(
                        ScheduledNotificationItem(
                            identifier: "cf_digest_\(dateStr)",
                            title: "Morning Digest • Holiday",
                            subtitle: holiday.reason,
                            body: pendingCount > 0
                                ? "No classes today. You have \(pendingCount) pending task\(pendingCount == 1 ? "" : "s")."
                                : "No scheduled classes today. Enjoy your holiday!",
                            fireDate: fireDate,
                            deepLinkURL: "classflow://tab/0",
                            categoryIdentifier: "DAILY_DIGEST"
                        )
                    )
                } else {
                    let activeSessions = dayEntry.sessions.filter { session in
                        let rec = attendanceByKey["\(session.id)|\(dateStr)"]
                        return rec?.status != .cancelled &&
                            rec?.status != .holiday &&
                            !(rec?.status == .shifted && rec?.shiftedToDate != dateStr)
                    }.sorted { $0.startMinutes < $1.startMinutes }

                    let count = activeSessions.count
                    let summaryBody: String
                    if let first = activeSessions.first {
                        let firstCode = courseById[first.courseId]?.shortName ?? "Class"
                        let taskSuffix = pendingCount > 0
                            ? " • \(pendingCount) pending task\(pendingCount == 1 ? "" : "s")"
                            : ""
                        summaryBody = "\(count) class\(count == 1 ? "" : "es") today starting at \(first.startTime) (\(firstCode))\(taskSuffix)."
                    } else {
                        summaryBody = pendingCount > 0
                            ? "No classes scheduled today • \(pendingCount) pending task\(pendingCount == 1 ? "" : "s")."
                            : "Clear schedule today! Great time to review upcoming material."
                    }

                    items.append(
                        ScheduledNotificationItem(
                            identifier: "cf_digest_\(dateStr)",
                            title: "ClassFlow Morning Digest",
                            subtitle: count > 0 ? "\(count) Scheduled" : "Free Day",
                            body: summaryBody,
                            fireDate: fireDate,
                            deepLinkURL: "classflow://tab/0",
                            categoryIdentifier: "DAILY_DIGEST"
                        )
                    )
                }
            }
        }

        // Deduplicate by identifier (e.g. (session.id, dateStr) for classes) before capping at 60.
        var seenIdentifiers = Set<String>()
        return items
            .sorted { $0.fireDate < $1.fireDate }
            .filter { seenIdentifiers.insert($0.identifier).inserted }
            .prefix(60)
            .map { $0 }
    }

    // MARK: - Scheduling into UNUserNotificationCenter

    public func syncFromStore(_ store: TimetableStore) async {
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let daysWithSessions: [(date: Date, sessions: [ClassSession])] = (0..<7).compactMap { offset in
            guard let day = cal.date(byAdding: .day, value: offset, to: today) else { return nil }
            return (day, store.sessions(forDate: day))
        }

        let config = NotificationScheduleConfig(
            notificationsEnabled: store.notificationsEnabled,
            classReminderBuffer: store.classReminderBuffer,
            taskReminderEnabled: store.taskReminderEnabled,
            taskReminderBuffer: store.taskReminderBuffer,
            examReminderEnabled: store.examReminderEnabled,
            dailyDigestEnabled: store.dailyDigestEnabled,
            dailyDigestHour: store.dailyDigestHour,
            dailyDigestMinute: store.dailyDigestMinute
        )

        let planned = Self.planNotifications(
            daysWithSessions: daysWithSessions,
            courses: store.courses,
            tasks: store.tasks,
            exams: store.exams,
            holidays: store.holidays,
            attendances: store.attendances,
            config: config,
            activeSemester: store.activeSemester(),
            now: Date(),
            calendar: cal
        )

        #if canImport(UserNotifications) && !os(macOS)
        syncGeneration &+= 1
        let activeGen = syncGeneration
        let center = UNUserNotificationCenter.current()
        let settings = await center.notificationSettings()
        guard syncGeneration == activeGen else { return }
        self.authorizationStatus = settings.authorizationStatus

        let existing = await center.pendingNotificationRequests()
        guard syncGeneration == activeGen else { return }
        let oldIds = existing.map(\.identifier).filter { id in
            Self.managedPrefixes.contains(where: { id.hasPrefix($0) })
        }
        if !oldIds.isEmpty {
            center.removePendingNotificationRequests(withIdentifiers: oldIds)
        }

        guard settings.authorizationStatus == .authorized || settings.authorizationStatus == .provisional else {
            self.scheduledCount = 0
            self.lastSyncDate = Date()
            return
        }

        for item in planned {
            guard syncGeneration == activeGen else { return }
            let content = UNMutableNotificationContent()
            content.title = item.title
            if let subtitle = item.subtitle {
                content.subtitle = subtitle
            }
            content.body = item.body
            content.sound = .default
            content.categoryIdentifier = item.categoryIdentifier
            var info: [String: Any] = ["url": item.deepLinkURL]
            for (k, v) in item.userInfo {
                info[k] = v
            }
            content.userInfo = info

            let comps = cal.dateComponents([.year, .month, .day, .hour, .minute], from: item.fireDate)
            let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)
            let request = UNNotificationRequest(identifier: item.identifier, content: content, trigger: trigger)
            do {
                try await center.add(request)
            } catch {
                print("[NotificationManager] Failed scheduling \(item.identifier): \(error.localizedDescription)")
                self.lastTestResultMessage = "Some reminders could not be scheduled: \(error.localizedDescription)"
            }
        }

        let updatedPending = await center.pendingNotificationRequests()
        guard syncGeneration == activeGen else { return }
        self.scheduledCount = updatedPending.filter { req in
            Self.managedPrefixes.contains(where: { req.identifier.hasPrefix($0) })
        }.count
        self.lastSyncDate = Date()
        #else
        self.scheduledCount = planned.count
        self.lastSyncDate = Date()
        #endif
    }

    @discardableResult
    public func sendTestNotification(bufferMinutes: Int) async -> Bool {
        #if canImport(UserNotifications) && !os(macOS)
        let center = UNUserNotificationCenter.current()
        var settings = await center.notificationSettings()
        if settings.authorizationStatus == .notDetermined {
            _ = await requestAuthorization()
            settings = await center.notificationSettings()
        }

        self.authorizationStatus = settings.authorizationStatus
        guard settings.authorizationStatus == .authorized || settings.authorizationStatus == .provisional else {
            lastTestResultMessage = "Permission denied. Enable notifications in iOS Settings."
            return false
        }

        let content = UNMutableNotificationContent()
        content.title = "ClassFlow Alerts Working"
        content.subtitle = "Test Notification"
        content.body = "Class reminders set to \(bufferMinutes)m before start. Tap to jump to Today."
        content.sound = .default
        content.userInfo = ["url": "classflow://tab/0"]

        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: 1.5, repeats: false)
        let request = UNNotificationRequest(identifier: "cf_test_preview", content: content, trigger: trigger)
        do {
            center.removePendingNotificationRequests(withIdentifiers: ["cf_test_preview"])
            try await center.add(request)
            lastTestResultMessage = "Test alert scheduled — arriving in ~2 seconds."
            return true
        } catch {
            lastTestResultMessage = "Failed to schedule test alert: \(error.localizedDescription)"
            return false
        }
        #else
        lastTestResultMessage = "Preview mode: Test notification queued."
        return true
        #endif
    }

    // MARK: - Helpers

    private static func dateFromDayStart(_ dayStart: Date, minutes: Int, calendar: Calendar) -> Date? {
        calendar.date(byAdding: .minute, value: minutes, to: dayStart)
    }

    public static func parseTimeMinutes(_ raw: String?) -> Int? {
        ClassSession.parseTimeMinutes(raw)
    }

    private static func formatBuffer(_ minutes: Int) -> String {
        if minutes >= 60 && minutes % 60 == 0 {
            let h = minutes / 60
            return "\(h)h"
        }
        return "\(minutes)m"
    }
}

#if canImport(UserNotifications) && !os(macOS)
extension NotificationManager: UNUserNotificationCenterDelegate {
    nonisolated public func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .sound, .list, .badge]
    }

    nonisolated public func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse
    ) async {
        let userInfo = response.notification.request.content.userInfo
        let actionStatus: AttendanceStatus? = switch response.actionIdentifier {
        case Self.markPresentActionId: .present
        case Self.markAbsentActionId: .absent
        case Self.markCancelledActionId: .cancelled
        default: nil
        }

        if let actionStatus,
           let classId = userInfo["classId"] as? String,
           let courseId = userInfo["courseId"] as? String {
            let dateStr = userInfo["date"] as? String
            await MainActor.run {
                TimetableStore.shared.markAttendance(
                    classId: classId,
                    courseId: courseId,
                    date: dateStr,
                    status: actionStatus
                )
            }
            center.removeDeliveredNotifications(withIdentifiers: [response.notification.request.identifier])
            return
        }

        let rawUrl = userInfo["url"] as? String
        if let rawUrl, let url = URL(string: rawUrl) {
            await MainActor.run {
                handleIncomingURL(url)
            }
        }
    }
}
#endif

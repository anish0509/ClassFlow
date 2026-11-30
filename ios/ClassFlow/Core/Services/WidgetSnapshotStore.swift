import Foundation
#if canImport(WidgetKit)
import WidgetKit
#endif

public struct WidgetClassEntry: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let courseId: String
    public let courseName: String
    public let shortName: String
    public let professor: String
    public let startTime: String
    public let endTime: String
    public let room: String
    public let colorHex: String
    public let attendanceStatus: String?
    public let isShifted: Bool

    public init(
        id: String,
        courseId: String,
        courseName: String,
        shortName: String,
        professor: String,
        startTime: String,
        endTime: String,
        room: String,
        colorHex: String,
        attendanceStatus: String? = nil,
        isShifted: Bool = false
    ) {
        self.id = id
        self.courseId = courseId
        self.courseName = courseName
        self.shortName = shortName
        self.professor = professor
        self.startTime = startTime
        self.endTime = endTime
        self.room = room
        self.colorHex = colorHex
        self.attendanceStatus = attendanceStatus
        self.isShifted = isShifted
    }

    public var startMinutes: Int {
        Self.parseMinutes(startTime)
    }

    public var endMinutes: Int {
        Self.parseMinutes(endTime)
    }

    private static func parseMinutes(_ raw: String) -> Int {
        let parts = raw.split(separator: ":").compactMap { Int($0) }
        guard parts.count == 2 else { return 0 }
        return parts[0] * 60 + parts[1]
    }
}

public struct WidgetTaskEntry: Codable, Equatable, Identifiable, Sendable {
    public let id: String
    public let title: String
    public let courseShortName: String?
    public let courseColorHex: String?
    public let dueDate: String?
    public let dueTime: String?
    public let priority: String
    public let isOverdue: Bool

    public init(
        id: String,
        title: String,
        courseShortName: String? = nil,
        courseColorHex: String? = nil,
        dueDate: String? = nil,
        dueTime: String? = nil,
        priority: String = "medium",
        isOverdue: Bool = false
    ) {
        self.id = id
        self.title = title
        self.courseShortName = courseShortName
        self.courseColorHex = courseColorHex
        self.dueDate = dueDate
        self.dueTime = dueTime
        self.priority = priority
        self.isOverdue = isOverdue
    }
}

public struct WidgetDaySchedule: Codable, Equatable, Sendable {
    public let dateString: String
    public let isHoliday: Bool
    public let holidayReason: String?
    public let classes: [WidgetClassEntry]

    public init(
        dateString: String,
        isHoliday: Bool = false,
        holidayReason: String? = nil,
        classes: [WidgetClassEntry] = []
    ) {
        self.dateString = dateString
        self.isHoliday = isHoliday
        self.holidayReason = holidayReason
        self.classes = classes
    }
}

public struct WidgetSnapshot: Codable, Equatable, Sendable {
    public let updatedAt: Date
    public let dateString: String
    public let semesterName: String
    public let isHolidayToday: Bool
    public let holidayReason: String?
    public let todayClasses: [WidgetClassEntry]
    public let pendingTasks: [WidgetTaskEntry]
    public let rollingDays: [WidgetDaySchedule]?

    public init(
        updatedAt: Date = Date(),
        dateString: String,
        semesterName: String,
        isHolidayToday: Bool = false,
        holidayReason: String? = nil,
        todayClasses: [WidgetClassEntry] = [],
        pendingTasks: [WidgetTaskEntry] = [],
        rollingDays: [WidgetDaySchedule]? = nil
    ) {
        self.updatedAt = updatedAt
        self.dateString = dateString
        self.semesterName = semesterName
        self.isHolidayToday = isHolidayToday
        self.holidayReason = holidayReason
        self.todayClasses = todayClasses
        self.pendingTasks = pendingTasks
        self.rollingDays = rollingDays
    }

    /// Resolves schedule for a concrete calendar date using rolling multi-day data when present,
    /// avoiding stale yesterday data after midnight rollover before the main app launches.
    public func schedule(for date: Date) -> (isHoliday: Bool, holidayReason: String?, classes: [WidgetClassEntry]) {
        let targetDateStr = Self.dateString(for: date)
        if targetDateStr == dateString {
            return (isHolidayToday, holidayReason, todayClasses)
        }
        if let match = rollingDays?.first(where: { $0.dateString == targetDateStr }) {
            return (match.isHoliday, match.holidayReason, match.classes)
        }
        return (isHolidayToday, holidayReason, todayClasses)
    }

    private static let snapshotDateLock = NSLock()
    private static let snapshotDateFormatter: DateFormatter = {
        let fmt = DateFormatter()
        fmt.calendar = Calendar(identifier: .gregorian)
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "yyyy-MM-dd"
        return fmt
    }()

    public static func dateString(for date: Date) -> String {
        snapshotDateLock.lock()
        defer { snapshotDateLock.unlock() }
        return snapshotDateFormatter.string(from: date)
    }

    public static func samplePreview() -> WidgetSnapshot {
        WidgetSnapshot(
            updatedAt: Date(),
            dateString: "2026-12-02",
            semesterName: "Sem 5 (Fall)",
            isHolidayToday: false,
            holidayReason: nil,
            todayClasses: [
                WidgetClassEntry(
                    id: "sample-1",
                    courseId: "cs-212",
                    courseName: "Design of Algorithms",
                    shortName: "CS-212",
                    professor: "Gaurav Sood",
                    startTime: "08:00",
                    endTime: "08:50",
                    room: "A13-1A",
                    colorHex: "#38BDF8",
                    attendanceStatus: "present"
                ),
                WidgetClassEntry(
                    id: "sample-2",
                    courseId: "cs-305",
                    courseName: "Artificial Intelligence",
                    shortName: "CS-305",
                    professor: "Varun Dutt",
                    startTime: "12:00",
                    endTime: "12:50",
                    room: "A13-1A",
                    colorHex: "#BF5AF2",
                    attendanceStatus: nil
                ),
                WidgetClassEntry(
                    id: "sample-3",
                    courseId: "ee-311",
                    courseName: "Embedded Systems",
                    shortName: "EE-311",
                    professor: "R. Sharma",
                    startTime: "15:00",
                    endTime: "15:50",
                    room: "A11-2B",
                    colorHex: "#34D399",
                    attendanceStatus: nil
                )
            ],
            pendingTasks: [
                WidgetTaskEntry(
                    id: "task-1",
                    title: "Submit DP Problem Set #4",
                    courseShortName: "CS-212",
                    courseColorHex: "#38BDF8",
                    dueDate: "2026-12-03",
                    dueTime: "23:59",
                    priority: "high",
                    isOverdue: false
                ),
                WidgetTaskEntry(
                    id: "task-2",
                    title: "Finish A* Search Lab",
                    courseShortName: "CS-305",
                    courseColorHex: "#BF5AF2",
                    dueDate: "2026-12-05",
                    dueTime: "17:00",
                    priority: "medium",
                    isOverdue: false
                )
            ]
        )
    }
}

public enum WidgetSnapshotStore {
    public static let appGroupID = "group.com.anish18.classflow.ios"
    private static let defaultsKey = "classflow_widget_snapshot_v1"
    private static let fileName = "widget_snapshot.json"

    private static var encoder: JSONEncoder {
        let enc = JSONEncoder()
        enc.dateEncodingStrategy = .iso8601
        return enc
    }

    private static var decoder: JSONDecoder {
        let dec = JSONDecoder()
        dec.dateDecodingStrategy = .iso8601
        return dec
    }

    private static func sharedFileURL() -> URL? {
        if let container = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: appGroupID) {
            return container.appendingPathComponent(fileName)
        }
        return nil
    }

    private static func fallbackFileURL() -> URL? {
        guard let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first else {
            return nil
        }
        let dir = base.appendingPathComponent("ClassFlow", isDirectory: true)
        if !FileManager.default.fileExists(atPath: dir.path) {
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        }
        return dir.appendingPathComponent(fileName)
    }

    public static func save(_ snapshot: WidgetSnapshot, reloadTimelines: Bool = true) {
        guard let data = try? encoder.encode(snapshot) else { return }

        if let sharedURL = sharedFileURL() {
            try? data.write(to: sharedURL, options: .atomic)
        } else if let fallbackURL = fallbackFileURL() {
            // Fallback for unit-test sandboxes lacking App Group container access.
            try? data.write(to: fallbackURL, options: .atomic)
        } else {
            UserDefaults.standard.set(data, forKey: defaultsKey)
        }

        if reloadTimelines {
            #if canImport(WidgetKit) && !os(macOS)
            WidgetCenter.shared.reloadAllTimelines()
            #endif
        }
    }

    public static func load() -> WidgetSnapshot? {
        if let sharedURL = sharedFileURL(),
           let data = try? Data(contentsOf: sharedURL),
           let decoded = try? decoder.decode(WidgetSnapshot.self, from: data) {
            return decoded
        }
        if let fallbackURL = fallbackFileURL(),
           let data = try? Data(contentsOf: fallbackURL),
           let decoded = try? decoder.decode(WidgetSnapshot.self, from: data) {
            return decoded
        }
        if let suiteDefaults = UserDefaults(suiteName: appGroupID),
           let data = suiteDefaults.data(forKey: defaultsKey),
           let decoded = try? decoder.decode(WidgetSnapshot.self, from: data) {
            return decoded
        }
        if let data = UserDefaults.standard.data(forKey: defaultsKey),
           let decoded = try? decoder.decode(WidgetSnapshot.self, from: data) {
            return decoded
        }
        return nil
    }

    public static func reloadWidgets() {
        #if canImport(WidgetKit) && !os(macOS)
        WidgetCenter.shared.reloadAllTimelines()
        #endif
    }
}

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
        Self.parseMinutes(startTime) ?? 0
    }

    public var endMinutes: Int {
        let end = Self.parseMinutes(endTime) ?? 0
        if let start = Self.parseMinutes(startTime), end <= start {
            return end + 24 * 60
        }
        return end
    }

    fileprivate static func parseMinutes(_ raw: String) -> Int? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        guard !trimmed.isEmpty else { return nil }
        let isPM = trimmed.hasSuffix("PM")
        let isAM = trimmed.hasSuffix("AM")
        let core = trimmed
            .replacingOccurrences(of: "AM", with: "")
            .replacingOccurrences(of: "PM", with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        let parts = core.split(separator: ":").compactMap { Int($0) }
        guard parts.count == 2 else { return nil }
        var hour = parts[0]
        let minute = parts[1]
        guard (0...59).contains(minute) else { return nil }
        if isAM || isPM {
            guard (1...12).contains(hour) else { return nil }
            if isPM && hour < 12 { hour += 12 }
            if isAM && hour == 12 { hour = 0 }
        } else {
            guard (0...23).contains(hour) else { return nil }
        }
        return hour * 60 + minute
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

    public func computedIsOverdue(at referenceDate: Date = Date(), calendar: Calendar = .current) -> Bool {
        guard let dueDate = dueDate else { return false }
        guard let dueDayDate = WidgetSnapshot.parseDate(dueDate) else { return isOverdue }
        let today = calendar.startOfDay(for: referenceDate)
        let dueDay = calendar.startOfDay(for: dueDayDate)
        if dueDay < today { return true }
        if dueDay == today, let mins = WidgetClassEntry.parseMinutes(dueTime ?? "") {
            let comps = calendar.dateComponents([.hour, .minute], from: referenceDate)
            let nowMins = (comps.hour ?? 0) * 60 + (comps.minute ?? 0)
            return nowMins > mins
        }
        return false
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
        return (false, nil, [])
    }

    private final class SnapshotDateFormatterBox: @unchecked Sendable {
        let lock = NSLock()
        private var observer: NSObjectProtocol?
        let formatter: DateFormatter

        init() {
            let fmt = DateFormatter()
            fmt.calendar = Calendar(identifier: .gregorian)
            fmt.locale = Locale(identifier: "en_US_POSIX")
            fmt.timeZone = TimeZone.current
            fmt.dateFormat = "yyyy-MM-dd"
            formatter = fmt

            observer = NotificationCenter.default.addObserver(
                forName: .NSSystemTimeZoneDidChange,
                object: nil,
                queue: nil
            ) { [weak self] _ in
                self?.resetTimeZone()
            }
        }

        deinit {
            if let observer {
                NotificationCenter.default.removeObserver(observer)
            }
        }

        func resetTimeZone() {
            lock.lock()
            defer { lock.unlock() }
            formatter.timeZone = TimeZone.current
        }
    }

    private static let snapshotDateBox = SnapshotDateFormatterBox()

    public static func dateString(for date: Date) -> String {
        snapshotDateBox.lock.lock()
        defer { snapshotDateBox.lock.unlock() }
        return snapshotDateBox.formatter.string(from: date)
    }

    public static func parseDate(_ string: String) -> Date? {
        snapshotDateBox.lock.lock()
        defer { snapshotDateBox.lock.unlock() }
        return snapshotDateBox.formatter.date(from: string)
    }

    /// Returns whether `date` lies inside the snapshot's concrete rolling horizon (or matches `dateString`).
    public func covers(date: Date) -> Bool {
        let targetDateStr = Self.dateString(for: date)
        if targetDateStr == dateString { return true }
        return rollingDays?.contains(where: { $0.dateString == targetDateStr }) == true
    }

    /// Returns a copy with task `isOverdue` flags recomputed dynamically against `referenceDate`.
    public func refreshedForDate(_ referenceDate: Date = Date(), calendar: Calendar = .current) -> WidgetSnapshot {
        let refreshedTasks = pendingTasks.map { task in
            WidgetTaskEntry(
                id: task.id,
                title: task.title,
                courseShortName: task.courseShortName,
                courseColorHex: task.courseColorHex,
                dueDate: task.dueDate,
                dueTime: task.dueTime,
                priority: task.priority,
                isOverdue: task.computedIsOverdue(at: referenceDate, calendar: calendar)
            )
        }
        return WidgetSnapshot(
            updatedAt: updatedAt,
            dateString: dateString,
            semesterName: semesterName,
            isHolidayToday: isHolidayToday,
            holidayReason: holidayReason,
            todayClasses: todayClasses,
            pendingTasks: refreshedTasks,
            rollingDays: rollingDays
        )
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
    private static let lock = NSLock()
    nonisolated(unsafe) static var fileURLOverrideForTesting: URL? = nil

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
        lock.lock()
        let overrideURL = fileURLOverrideForTesting
        lock.unlock()
        if let overrideURL { return overrideURL }
        if let container = FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: appGroupID) {
            return container.appendingPathComponent(fileName)
        }
        return nil
    }

    private static func fallbackFileURL(createDirectory: Bool) -> URL? {
        guard let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first else {
            return nil
        }
        let dir = base.appendingPathComponent("ClassFlow", isDirectory: true)
        if createDirectory && !FileManager.default.fileExists(atPath: dir.path) {
            do {
                try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            } catch {
                print("[WidgetSnapshotStore] Failed creating fallback directory: \(error.localizedDescription)")
                return nil
            }
        }
        return dir.appendingPathComponent(fileName)
    }

    public static func save(_ snapshot: WidgetSnapshot, reloadTimelines: Bool = true) {
        let data: Data
        do {
            data = try encoder.encode(snapshot)
        } catch {
            print("[WidgetSnapshotStore] Failed encoding snapshot: \(error.localizedDescription)")
            return
        }

        if let sharedURL = sharedFileURL() {
            let parent = sharedURL.deletingLastPathComponent()
            if !FileManager.default.fileExists(atPath: parent.path) {
                try? FileManager.default.createDirectory(at: parent, withIntermediateDirectories: true)
            }
            let coordinator = NSFileCoordinator(filePresenter: nil)
            var coordError: NSError?
            var writeError: Error?
            coordinator.coordinate(writingItemAt: sharedURL, options: .forReplacing, error: &coordError) { url in
                do {
                    try data.write(to: url, options: .atomic)
                } catch {
                    writeError = error
                }
            }
            if let coordError {
                print("[WidgetSnapshotStore] Coordinator write failed: \(coordError.localizedDescription)")
                do {
                    try data.write(to: sharedURL, options: .atomic)
                } catch {
                    print("[WidgetSnapshotStore] Direct fallback write failed: \(error.localizedDescription)")
                }
            } else if let writeError {
                print("[WidgetSnapshotStore] Snapshot write failed: \(writeError.localizedDescription)")
            }
        } else if let fallbackURL = fallbackFileURL(createDirectory: true) {
            // Fallback for unit-test sandboxes lacking App Group container access.
            do {
                try data.write(to: fallbackURL, options: .atomic)
            } catch {
                print("[WidgetSnapshotStore] Fallback write failed: \(error.localizedDescription)")
            }
        } else {
            UserDefaults.standard.set(data, forKey: defaultsKey)
        }

        if reloadTimelines {
            #if canImport(WidgetKit) && !os(macOS)
            WidgetCenter.shared.reloadAllTimelines()
            #endif
        }
    }

    public static func load(referenceDate: Date = Date()) -> WidgetSnapshot? {
        if let sharedURL = sharedFileURL() {
            var loaded: WidgetSnapshot?
            let coordinator = NSFileCoordinator(filePresenter: nil)
            var coordError: NSError?
            coordinator.coordinate(readingItemAt: sharedURL, options: .withoutChanges, error: &coordError) { url in
                guard FileManager.default.fileExists(atPath: url.path) else { return }
                do {
                    let data = try Data(contentsOf: url)
                    loaded = try decoder.decode(WidgetSnapshot.self, from: data)
                } catch {
                    print("[WidgetSnapshotStore] Failed reading/decoding shared snapshot: \(error.localizedDescription)")
                }
            }
            if let loaded {
                return loaded.refreshedForDate(referenceDate)
            }
            if let coordError {
                print("[WidgetSnapshotStore] Coordinator read failed: \(coordError.localizedDescription)")
            }
            if FileManager.default.fileExists(atPath: sharedURL.path) {
                do {
                    let data = try Data(contentsOf: sharedURL)
                    return try decoder.decode(WidgetSnapshot.self, from: data).refreshedForDate(referenceDate)
                } catch {
                    print("[WidgetSnapshotStore] Direct shared read failed: \(error.localizedDescription)")
                }
            }
        }
        // Never create Application Support/ClassFlow inside the widget extension when reading.
        if let fallbackURL = fallbackFileURL(createDirectory: false),
           FileManager.default.fileExists(atPath: fallbackURL.path) {
            do {
                let data = try Data(contentsOf: fallbackURL)
                return try decoder.decode(WidgetSnapshot.self, from: data).refreshedForDate(referenceDate)
            } catch {
                print("[WidgetSnapshotStore] Fallback read/decode failed: \(error.localizedDescription)")
            }
        }
        if let suiteDefaults = UserDefaults(suiteName: appGroupID),
           let data = suiteDefaults.data(forKey: defaultsKey) {
            do {
                return try decoder.decode(WidgetSnapshot.self, from: data).refreshedForDate(referenceDate)
            } catch {
                print("[WidgetSnapshotStore] AppGroup defaults decode failed: \(error.localizedDescription)")
            }
        }
        if let data = UserDefaults.standard.data(forKey: defaultsKey) {
            do {
                return try decoder.decode(WidgetSnapshot.self, from: data).refreshedForDate(referenceDate)
            } catch {
                print("[WidgetSnapshotStore] Standard defaults decode failed: \(error.localizedDescription)")
            }
        }
        return nil
    }

    public static func reloadWidgets() {
        #if canImport(WidgetKit) && !os(macOS)
        WidgetCenter.shared.reloadAllTimelines()
        #endif
    }
}

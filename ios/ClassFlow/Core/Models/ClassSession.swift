import Foundation

public struct ClassSession: Identifiable, Codable, Equatable, Hashable, Sendable {
    public var id: String
    public var courseId: String
    public var dayOfWeek: String // "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"
    public var startTime: String // "HH:mm" (24h)
    public var endTime: String   // "HH:mm" (24h)
    public var room: String?
    public var semesterId: String?
    public var buildingBlock: String?
    public var floor: String?
    public var isExtra: Boolean?
    public var extraDate: String?
    public var repeatMode: String
    
    public init(
        id: String = UUID().uuidString,
        courseId: String,
        dayOfWeek: String,
        startTime: String,
        endTime: String,
        room: String? = nil,
        semesterId: String? = nil,
        buildingBlock: String? = nil,
        floor: String? = nil,
        isExtra: Boolean? = false,
        extraDate: String? = nil,
        repeatMode: String = "weekly"
    ) {
        self.id = id
        self.courseId = courseId
        self.dayOfWeek = Self.normalizeDay(dayOfWeek)
        self.startTime = startTime
        self.endTime = endTime
        self.room = room
        self.semesterId = semesterId
        self.buildingBlock = buildingBlock
        self.floor = floor
        self.isExtra = isExtra
        self.extraDate = extraDate
        self.repeatMode = repeatMode.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
    }
    
    public static func normalizeDay(_ raw: String) -> String {
        let lower = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if lower.hasPrefix("mon") { return "monday" }
        if lower.hasPrefix("tue") { return "tuesday" }
        if lower.hasPrefix("wed") { return "wednesday" }
        if lower.hasPrefix("thu") { return "thursday" }
        if lower.hasPrefix("fri") { return "friday" }
        if lower.hasPrefix("sat") { return "saturday" }
        if lower.hasPrefix("sun") { return "sunday" }
        return lower
    }
    
    public static func dayName(for date: Date) -> String {
        let weekday = Calendar.current.component(.weekday, from: date)
        switch weekday {
        case 1: return "sunday"
        case 2: return "monday"
        case 3: return "tuesday"
        case 4: return "wednesday"
        case 5: return "thursday"
        case 6: return "friday"
        case 7: return "saturday"
        default: return "monday"
        }
    }

    private static let formatterLock = NSLock()

    private static let yyyyMMddFormatter: DateFormatter = {
        let fmt = DateFormatter()
        fmt.calendar = Calendar(identifier: .gregorian)
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "yyyy-MM-dd"
        return fmt
    }()

    private static let shortMonthDayFormatter: DateFormatter = {
        let fmt = DateFormatter()
        fmt.calendar = Calendar(identifier: .gregorian)
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "MMM d"
        return fmt
    }()

    private static let headerDayFormatter: DateFormatter = {
        let fmt = DateFormatter()
        fmt.calendar = Calendar(identifier: .gregorian)
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "EEEE, d MMM"
        return fmt
    }()

    private static let monthYearFormatter: DateFormatter = {
        let fmt = DateFormatter()
        fmt.calendar = Calendar(identifier: .gregorian)
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "MMMM yyyy"
        return fmt
    }()

    private static let icsUtcFormatter: DateFormatter = {
        let fmt = DateFormatter()
        fmt.calendar = Calendar(identifier: .gregorian)
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.timeZone = TimeZone(secondsFromGMT: 0)
        fmt.dateFormat = "yyyyMMdd'T'HHmmss'Z'"
        return fmt
    }()

    private static let sharedISOFormatter: ISO8601DateFormatter = {
        ISO8601DateFormatter()
    }()

    public static func dateString(for date: Date) -> String {
        formatterLock.lock()
        defer { formatterLock.unlock() }
        return yyyyMMddFormatter.string(from: date)
    }

    public static func parseDate(_ string: String) -> Date? {
        formatterLock.lock()
        defer { formatterLock.unlock() }
        return yyyyMMddFormatter.date(from: string)
    }

    public static func shortDateLabel(from string: String) -> String? {
        guard let date = parseDate(string) else { return nil }
        formatterLock.lock()
        defer { formatterLock.unlock() }
        return shortMonthDayFormatter.string(from: date)
    }

    public static func headerDateLabel(for date: Date) -> String {
        formatterLock.lock()
        defer { formatterLock.unlock() }
        return headerDayFormatter.string(from: date)
    }

    public static func monthYearLabel(for date: Date) -> String {
        formatterLock.lock()
        defer { formatterLock.unlock() }
        return monthYearFormatter.string(from: date)
    }

    public static func icsUTCTimestamp(for date: Date = Date()) -> String {
        formatterLock.lock()
        defer { formatterLock.unlock() }
        return icsUtcFormatter.string(from: date)
    }

    public static func isoTimestamp(for date: Date = Date()) -> String {
        formatterLock.lock()
        defer { formatterLock.unlock() }
        return sharedISOFormatter.string(from: date)
    }

    /// Parses either 24h ("HH:mm") or 12h ("hh:mm AM/PM") into minutes since midnight.
    public static func parseTimeMinutes(_ raw: String?) -> Int? {
        guard let raw = raw?.trimmingCharacters(in: .whitespacesAndNewlines), !raw.isEmpty else {
            return nil
        }
        let upper = raw.uppercased()
        let isPM = upper.contains("PM")
        let isAM = upper.contains("AM")
        let cleaned = upper
            .replacingOccurrences(of: "AM", with: "")
            .replacingOccurrences(of: "PM", with: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)

        let parts = cleaned.split(separator: ":").compactMap { Int($0) }
        guard parts.count >= 2 else { return nil }
        var hour = parts[0]
        let minute = parts[1]
        guard minute >= 0, minute < 60 else { return nil }
        if isPM && hour < 12 { hour += 12 }
        if isAM && hour == 12 { hour = 0 }
        guard hour >= 0, hour < 24 else { return nil }
        return hour * 60 + minute
    }

    public static func format24Hour(_ minutes: Int) -> String {
        let clamped = max(0, min(23 * 60 + 59, minutes))
        return String(format: "%02d:%02d", clamped / 60, clamped % 60)
    }

    public static func dateFromTimeString(_ raw: String?, fallbackHour: Int = 9, fallbackMinute: Int = 0, on baseDate: Date = Date()) -> Date {
        let mins = parseTimeMinutes(raw) ?? (fallbackHour * 60 + fallbackMinute)
        var comps = Calendar.current.dateComponents([.year, .month, .day], from: baseDate)
        comps.hour = mins / 60
        comps.minute = mins % 60
        return Calendar.current.date(from: comps) ?? baseDate
    }
    
    public func isActive(on date: Date) -> Bool {
        let dateStr = Self.dateString(for: date)
        let mode = repeatMode.lowercased()
        switch mode {
        case "once":
            return extraDate == dateStr
        case "monthly":
            guard let extraDate, let anchor = Self.parseDate(extraDate) else { return false }
            let cal = Calendar.current
            return cal.startOfDay(for: date) >= cal.startOfDay(for: anchor)
                && cal.component(.day, from: date) == cal.component(.day, from: anchor)
        case "yearly":
            guard let extraDate, let anchor = Self.parseDate(extraDate) else { return false }
            let cal = Calendar.current
            return cal.startOfDay(for: date) >= cal.startOfDay(for: anchor)
                && cal.component(.month, from: date) == cal.component(.month, from: anchor)
                && cal.component(.day, from: date) == cal.component(.day, from: anchor)
        case "bi-weekly":
            let targetDay = Self.dayName(for: date)
            guard Self.normalizeDay(dayOfWeek) == targetDay else { return false }
            guard let extraDate, let anchor = Self.parseDate(extraDate) else { return true }
            let cal = Calendar.current
            let days = cal.dateComponents([.day], from: cal.startOfDay(for: anchor), to: cal.startOfDay(for: date)).day ?? 0
            return days >= 0 && (days / 7) % 2 == 0
        default:
            if isExtra == true, let extraDate, !extraDate.isEmpty {
                return extraDate == dateStr
            }
            return Self.normalizeDay(dayOfWeek) == Self.dayName(for: date)
        }
    }
    
    public var startMinutes: Int {
        let parts = startTime.split(separator: ":").compactMap { Int($0) }
        guard parts.count == 2 else { return 0 }
        return parts[0] * 60 + parts[1]
    }
    
    public var endMinutes: Int {
        let parts = endTime.split(separator: ":").compactMap { Int($0) }
        guard parts.count == 2 else { return 0 }
        return parts[0] * 60 + parts[1]
    }
    
    public var durationMinutes: Int {
        max(1, endMinutes - startMinutes)
    }
}
public typealias Boolean = Bool

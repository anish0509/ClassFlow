import Foundation

public enum AttendanceStatus: String, Codable, CaseIterable, Sendable {
    case present = "present"
    case absent = "absent"
    case cancelled = "cancelled"
    case shifted = "shifted"
    case holiday = "holiday"
    
    public var title: String {
        switch self {
        case .present: return "Present"
        case .absent: return "Absent"
        case .cancelled: return "Cancelled"
        case .shifted: return "Shifted"
        case .holiday: return "Holiday"
        }
    }
    
    public static func fromStrict(_ raw: String) -> AttendanceStatus? {
        switch raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() {
        case "present", "attended": return .present
        case "absent": return .absent
        case "cancelled", "canceled": return .cancelled
        case "shifted": return .shifted
        case "holiday": return .holiday
        default: return nil
        }
    }

    @available(*, deprecated, renamed: "fromStrict(_:)")
    public static func from(_ raw: String) -> AttendanceStatus {
        fromStrict(raw) ?? .present
    }
    
    public init(from decoder: Decoder) throws {
        let container = try decoder.singleValueContainer()
        let raw = try container.decode(String.self)
        guard let parsed = Self.fromStrict(raw) else {
            throw DecodingError.dataCorruptedError(
                in: container,
                debugDescription: "Unknown AttendanceStatus: '\(raw)'"
            )
        }
        self = parsed
    }
}

public struct Attendance: Identifiable, Codable, Equatable, Hashable, Sendable {
    public var id: String
    public var classId: String
    public var courseId: String
    public var date: String // "yyyy-MM-dd"
    public var status: AttendanceStatus
    public var markedAt: String // ISO string
    public var notes: String?
    public var shiftedToDate: String?
    public var shiftedStartTime: String?
    public var shiftedEndTime: String?
    public var shiftedRoom: String?
    
    public init(
        id: String = UUID().uuidString,
        classId: String,
        courseId: String,
        date: String,
        status: AttendanceStatus,
        markedAt: String = ClassSession.isoTimestamp(),
        notes: String? = nil,
        shiftedToDate: String? = nil,
        shiftedStartTime: String? = nil,
        shiftedEndTime: String? = nil,
        shiftedRoom: String? = nil
    ) {
        self.id = id
        self.classId = classId
        self.courseId = courseId
        self.date = date
        self.status = status
        self.markedAt = markedAt
        self.notes = notes
        self.shiftedToDate = shiftedToDate
        self.shiftedStartTime = shiftedStartTime
        self.shiftedEndTime = shiftedEndTime
        self.shiftedRoom = shiftedRoom
    }
}

import Foundation

public enum TaskPriority: String, Codable, CaseIterable, Sendable {
    case low = "low"
    case medium = "medium"
    case high = "high"
    
    public var title: String {
        switch self {
        case .low: return "Low"
        case .medium: return "Medium"
        case .high: return "High"
        }
    }
    
    public init(from decoder: Decoder) throws {
        let container = try decoder.singleValueContainer()
        let raw = try container.decode(String.self).trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard let parsed = TaskPriority(rawValue: raw) else {
            throw DecodingError.dataCorruptedError(
                in: container,
                debugDescription: "Unknown TaskPriority: '\(raw)'"
            )
        }
        self = parsed
    }
}

public enum TaskStatus: String, Codable, CaseIterable, Sendable {
    case pending = "pending"
    case completed = "completed"
    
    public init(from decoder: Decoder) throws {
        let container = try decoder.singleValueContainer()
        let raw = try container.decode(String.self).trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard let parsed = TaskStatus(rawValue: raw) else {
            throw DecodingError.dataCorruptedError(
                in: container,
                debugDescription: "Unknown TaskStatus: '\(raw)'"
            )
        }
        self = parsed
    }
}

public struct TaskItem: Identifiable, Codable, Equatable, Hashable, Sendable {
    public var id: String
    public var courseId: String?
    public var semesterId: String?
    public var title: String
    public var description: String?
    public var dueDate: String? // "yyyy-MM-dd"
    public var dueTime: String? // "HH:mm"
    public var priority: TaskPriority
    public var status: TaskStatus
    public var createdAt: String
    public var completedAt: String?
    
    enum CodingKeys: String, CodingKey {
        case id, courseId, semesterId, title, description, dueDate, dueTime, priority, status, createdAt, completedAt
    }
    
    public init(
        id: String = UUID().uuidString,
        courseId: String? = nil,
        semesterId: String? = nil,
        title: String,
        description: String? = nil,
        dueDate: String? = nil,
        dueTime: String? = nil,
        priority: TaskPriority = .medium,
        status: TaskStatus = .pending,
        createdAt: String = ClassSession.isoTimestamp(),
        completedAt: String? = nil
    ) {
        self.id = id
        self.courseId = courseId
        self.semesterId = semesterId
        self.title = title
        self.description = description
        self.dueDate = dueDate
        self.dueTime = dueTime
        self.priority = priority
        self.status = status
        self.createdAt = createdAt
        self.completedAt = completedAt
    }
    
    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decodeIfPresent(String.self, forKey: .id) ?? UUID().uuidString
        courseId = try container.decodeIfPresent(String.self, forKey: .courseId)
        semesterId = try container.decodeIfPresent(String.self, forKey: .semesterId)
        title = try container.decode(String.self, forKey: .title)
        description = try container.decodeIfPresent(String.self, forKey: .description)
        dueDate = try container.decodeIfPresent(String.self, forKey: .dueDate)
        dueTime = try container.decodeIfPresent(String.self, forKey: .dueTime)
        priority = try container.decodeIfPresent(TaskPriority.self, forKey: .priority) ?? .medium
        status = try container.decodeIfPresent(TaskStatus.self, forKey: .status) ?? .pending
        createdAt = try container.decodeIfPresent(String.self, forKey: .createdAt) ?? ClassSession.isoTimestamp()
        completedAt = try container.decodeIfPresent(String.self, forKey: .completedAt)
    }

    public var dueMinutes: Int? {
        ClassSession.parseTimeMinutes(dueTime)
    }
    
    public var isOverdue: Bool {
        guard status == .pending, let dueDate = dueDate else { return false }
        guard let due = ClassSession.parseDate(dueDate) else { return false }
        let cal = Calendar.current
        let today = cal.startOfDay(for: Date())
        let dueDay = cal.startOfDay(for: due)
        if dueDay < today { return true }
        if dueDay == today, let mins = dueMinutes {
            let comps = cal.dateComponents([.hour, .minute], from: Date())
            let nowMins = (comps.hour ?? 0) * 60 + (comps.minute ?? 0)
            return nowMins > mins
        }
        return false
    }
}

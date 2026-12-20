import Foundation

public struct SyllabusTopic: Identifiable, Codable, Equatable, Hashable, Sendable {
    public var id: String
    public var courseId: String
    public var unitTitle: String
    public var topicTitle: String
    public var isCompleted: Bool
    public var linkedExamId: String?
    public var estimatedMinutes: Int
    public var sortOrder: Int

    enum CodingKeys: String, CodingKey {
        case id, courseId, unitTitle, topicTitle, isCompleted, linkedExamId, estimatedMinutes, sortOrder
    }

    public init(
        id: String = UUID().uuidString,
        courseId: String,
        unitTitle: String = "Unit 1",
        topicTitle: String,
        isCompleted: Bool = false,
        linkedExamId: String? = nil,
        estimatedMinutes: Int = 45,
        sortOrder: Int = 0
    ) {
        self.id = id
        self.courseId = courseId
        self.unitTitle = unitTitle
        self.topicTitle = topicTitle
        self.isCompleted = isCompleted
        self.linkedExamId = linkedExamId
        self.estimatedMinutes = estimatedMinutes
        self.sortOrder = sortOrder
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(String.self, forKey: .id) ?? UUID().uuidString
        self.courseId = try container.decode(String.self, forKey: .courseId)
        self.unitTitle = try container.decodeIfPresent(String.self, forKey: .unitTitle) ?? "Unit 1"
        self.topicTitle = try container.decode(String.self, forKey: .topicTitle)
        if !container.contains(.isCompleted) {
            self.isCompleted = false
        } else if try container.decodeNil(forKey: .isCompleted) {
            self.isCompleted = false
        } else if let boolVal = try? container.decode(Bool.self, forKey: .isCompleted) {
            self.isCompleted = boolVal
        } else {
            let intVal = try container.decode(Int.self, forKey: .isCompleted)
            self.isCompleted = intVal != 0
        }
        self.linkedExamId = try container.decodeIfPresent(String.self, forKey: .linkedExamId)
        self.estimatedMinutes = try container.decodeIfPresent(Int.self, forKey: .estimatedMinutes) ?? 45
        self.sortOrder = try container.decodeIfPresent(Int.self, forKey: .sortOrder) ?? 0
    }
}

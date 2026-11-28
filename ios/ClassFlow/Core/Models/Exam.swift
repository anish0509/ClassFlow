import Foundation

public struct ExamItem: Identifiable, Codable, Equatable, Hashable, Sendable {
    public var id: String
    public var title: String
    public var examType: String // "Midterm", "Quiz", "Final", "Assignment Exam", "Lab Exam"
    public var courseId: String?
    public var examDate: String // "yyyy-MM-dd"
    public var examTime: String // "09:00 AM"
    public var location: String?
    public var notes: String?
    public var semesterId: String?
    public var reminderMinutesBefore: Int
    public var isCompleted: Bool
    
    enum CodingKeys: String, CodingKey {
        case id, title, examType, courseId, examDate, examTime, location, notes
        case semesterId, reminderMinutesBefore, isCompleted
    }
    
    public init(
        id: String = UUID().uuidString,
        title: String,
        examType: String = "Final",
        courseId: String? = nil,
        examDate: String,
        examTime: String = "09:00 AM",
        location: String? = nil,
        notes: String? = nil,
        semesterId: String? = nil,
        reminderMinutesBefore: Int = 60,
        isCompleted: Bool = false
    ) {
        self.id = id
        self.title = title
        self.examType = examType
        self.courseId = courseId
        self.examDate = examDate
        self.examTime = examTime
        self.location = location
        self.notes = notes
        self.semesterId = semesterId
        self.reminderMinutesBefore = reminderMinutesBefore
        self.isCompleted = isCompleted
    }
    
    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        if let strId = try? container.decode(String.self, forKey: .id) {
            self.id = strId
        } else if let intId = try? container.decode(Int64.self, forKey: .id) {
            self.id = String(intId)
        } else {
            self.id = UUID().uuidString
        }
        self.title = try container.decode(String.self, forKey: .title)
        self.examType = try container.decodeIfPresent(String.self, forKey: .examType) ?? "Final"
        self.courseId = try container.decodeIfPresent(String.self, forKey: .courseId)
        self.examDate = try container.decode(String.self, forKey: .examDate)
        self.examTime = try container.decodeIfPresent(String.self, forKey: .examTime) ?? "09:00 AM"
        self.location = try container.decodeIfPresent(String.self, forKey: .location)
        self.notes = try container.decodeIfPresent(String.self, forKey: .notes)
        self.semesterId = try container.decodeIfPresent(String.self, forKey: .semesterId)
        self.reminderMinutesBefore = try container.decodeIfPresent(Int.self, forKey: .reminderMinutesBefore) ?? 60
        self.isCompleted = try container.decodeIfPresent(Bool.self, forKey: .isCompleted) ?? false
    }

    public var startMinutes: Int {
        ClassSession.parseTimeMinutes(examTime) ?? (9 * 60)
    }

    public var endMinutes: Int {
        min(24 * 60, startMinutes + 90)
    }
}

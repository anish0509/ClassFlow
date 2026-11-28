import Foundation

public struct HolidayItem: Identifiable, Codable, Equatable, Hashable, Sendable {
    public var id: String
    public var date: String // "yyyy-MM-dd"
    public var reason: String
    public var isAcademic: Bool
    
    enum CodingKeys: String, CodingKey {
        case id, date, reason, isAcademic
    }
    
    public init(
        id: String = UUID().uuidString,
        date: String,
        reason: String,
        isAcademic: Bool = true
    ) {
        self.id = id
        self.date = date
        self.reason = reason
        self.isAcademic = isAcademic
    }
    
    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decodeIfPresent(String.self, forKey: .id) ?? UUID().uuidString
        date = try container.decode(String.self, forKey: .date)
        reason = try container.decode(String.self, forKey: .reason)
        isAcademic = try container.decodeIfPresent(Bool.self, forKey: .isAcademic) ?? true
    }
}

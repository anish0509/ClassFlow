import Foundation

public struct SemesterItem: Identifiable, Codable, Equatable, Hashable, Sendable {
    public var id: String
    public var name: String
    public var startDate: String // "yyyy-MM-dd"
    public var endDate: String   // "yyyy-MM-dd"
    public var isActive: Bool
    
    enum CodingKeys: String, CodingKey {
        case id, name, startDate, endDate, isActive
    }
    
    public init(
        id: String = UUID().uuidString,
        name: String,
        startDate: String,
        endDate: String,
        isActive: Bool = true
    ) {
        self.id = id
        self.name = name
        self.startDate = startDate
        self.endDate = endDate
        self.isActive = isActive
    }
    
    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decodeIfPresent(String.self, forKey: .id) ?? UUID().uuidString
        name = try container.decode(String.self, forKey: .name)
        startDate = try container.decode(String.self, forKey: .startDate)
        endDate = try container.decode(String.self, forKey: .endDate)
        isActive = try container.decodeIfPresent(Bool.self, forKey: .isActive) ?? false
    }
}

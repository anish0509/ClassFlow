import Foundation
import SwiftUI

public struct Course: Identifiable, Codable, Equatable, Hashable, Sendable {
    public var id: String
    public var name: String
    public var shortName: String
    public var professor: String
    public var credits: Int
    public var room: String
    public var colorHex: String
    public var semesterId: String?
    public var minAttendanceRequirement: Int?
    public var professorEmail: String?
    public var professorPhone: String?
    public var syllabusUrl: String?
    public var notes: String?
    public var attachmentUris: String?
    
    enum CodingKeys: String, CodingKey {
        case id, name, shortName, professor, credits, room, colorHex, color
        case semesterId, minAttendanceRequirement, professorEmail, professorPhone
        case syllabusUrl, notes, attachmentUris
    }
    
    public init(
        id: String = UUID().uuidString,
        name: String,
        shortName: String,
        professor: String,
        credits: Int = 3,
        room: String,
        colorHex: String,
        semesterId: String? = nil,
        minAttendanceRequirement: Int? = 75,
        professorEmail: String? = nil,
        professorPhone: String? = nil,
        syllabusUrl: String? = nil,
        notes: String? = nil,
        attachmentUris: String? = nil
    ) {
        self.id = id
        self.name = name
        self.shortName = shortName
        self.professor = professor
        self.credits = credits
        self.room = room
        self.colorHex = colorHex
        self.semesterId = semesterId
        self.minAttendanceRequirement = minAttendanceRequirement
        self.professorEmail = professorEmail
        self.professorPhone = professorPhone
        self.syllabusUrl = syllabusUrl
        self.notes = notes
        self.attachmentUris = attachmentUris
    }
    
    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        id = try container.decodeIfPresent(String.self, forKey: .id) ?? UUID().uuidString
        name = try container.decode(String.self, forKey: .name)
        shortName = try container.decodeIfPresent(String.self, forKey: .shortName) ?? ""
        professor = try container.decodeIfPresent(String.self, forKey: .professor) ?? ""
        credits = try container.decodeIfPresent(Int.self, forKey: .credits) ?? 3
        room = try container.decodeIfPresent(String.self, forKey: .room) ?? ""
        colorHex = try container.decodeIfPresent(String.self, forKey: .colorHex)
            ?? (try container.decodeIfPresent(String.self, forKey: .color))
            ?? "#0088FF"
        semesterId = try container.decodeIfPresent(String.self, forKey: .semesterId)
        minAttendanceRequirement = try container.decodeIfPresent(Int.self, forKey: .minAttendanceRequirement)
        professorEmail = try container.decodeIfPresent(String.self, forKey: .professorEmail)
        professorPhone = try container.decodeIfPresent(String.self, forKey: .professorPhone)
        syllabusUrl = try container.decodeIfPresent(String.self, forKey: .syllabusUrl)
        notes = try container.decodeIfPresent(String.self, forKey: .notes)
        attachmentUris = try container.decodeIfPresent(String.self, forKey: .attachmentUris)
    }
    
    public func encode(to encoder: Encoder) throws {
        var container = encoder.container(keyedBy: CodingKeys.self)
        try container.encode(id, forKey: .id)
        try container.encode(name, forKey: .name)
        try container.encode(shortName, forKey: .shortName)
        try container.encode(professor, forKey: .professor)
        try container.encode(credits, forKey: .credits)
        try container.encode(room, forKey: .room)
        try container.encode(colorHex, forKey: .colorHex)
        try container.encodeIfPresent(semesterId, forKey: .semesterId)
        try container.encodeIfPresent(minAttendanceRequirement, forKey: .minAttendanceRequirement)
        try container.encodeIfPresent(professorEmail, forKey: .professorEmail)
        try container.encodeIfPresent(professorPhone, forKey: .professorPhone)
        try container.encodeIfPresent(syllabusUrl, forKey: .syllabusUrl)
        try container.encodeIfPresent(notes, forKey: .notes)
        try container.encodeIfPresent(attachmentUris, forKey: .attachmentUris)
    }
    
    public var color: Color {
        Color(hex: colorHex)
    }
}

public extension Color {
    init(hex: String) {
        let trimmed = hex.trimmingCharacters(in: .whitespacesAndNewlines)
        let cleanHex = trimmed.hasPrefix("#") ? String(trimmed.dropFirst()) : trimmed
        let isValidHexDigits = !cleanHex.isEmpty && cleanHex.utf8.allSatisfy { byte in
            (byte >= 48 && byte <= 57) || // 0-9
            (byte >= 65 && byte <= 70) || // A-F
            (byte >= 97 && byte <= 102)   // a-f
        }
        var int: UInt64 = 0
        let scanner = Scanner(string: cleanHex)
        let scanned = isValidHexDigits && scanner.scanHexInt64(&int) && scanner.isAtEnd
        let a, r, g, b: UInt64
        switch scanned ? cleanHex.count : 0 {
        case 3: // RGB (12-bit)
            (a, r, g, b) = (255, (int >> 8) * 17, (int >> 4 & 0xF) * 17, (int & 0xF) * 17)
        case 6: // RGB (24-bit)
            (a, r, g, b) = (255, int >> 16, int >> 8 & 0xFF, int & 0xFF)
        case 8: // ARGB (32-bit)
            (a, r, g, b) = (int >> 24, int >> 16 & 0xFF, int >> 8 & 0xFF, int & 0xFF)
        default:
            (a, r, g, b) = (255, 0, 122, 255)
        }
        self.init(
            .sRGB,
            red: Double(r) / 255,
            green: Double(g) / 255,
            blue: Double(b) / 255,
            opacity: Double(a) / 255
        )
    }
}

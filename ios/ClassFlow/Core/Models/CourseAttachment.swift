import Foundation

public struct CourseAttachment: Identifiable, Codable, Equatable, Hashable, Sendable {
    public var id: String
    public var courseId: String
    public var fileName: String
    public var localPath: String
    public var fileType: String // "pdf", "image", or "other"
    public var attachedDate: String?
    public var attachedTime: String?
    
    public init(
        id: String = UUID().uuidString,
        courseId: String,
        fileName: String,
        localPath: String,
        fileType: String,
        attachedDate: String? = nil,
        attachedTime: String? = nil
    ) {
        self.id = id
        self.courseId = courseId
        self.fileName = fileName
        self.localPath = localPath
        self.fileType = fileType
        self.attachedDate = attachedDate
        self.attachedTime = attachedTime
    }
}

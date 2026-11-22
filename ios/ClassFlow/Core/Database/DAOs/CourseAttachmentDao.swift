import Foundation

public struct CourseAttachmentDao: Sendable {
    private let engine: SQLiteEngine
    
    public init(engine: SQLiteEngine) {
        self.engine = engine
    }
    
    public func getAll() throws -> [CourseAttachment] {
        try engine.query("SELECT * FROM course_attachments ORDER BY attachedDate DESC, attachedTime DESC;") { row in
            Self.map(row)
        }
    }
    
    public func getForCourse(_ courseId: String) throws -> [CourseAttachment] {
        try engine.query(
            "SELECT * FROM course_attachments WHERE courseId = ? ORDER BY attachedDate DESC, attachedTime DESC;",
            bindings: [.text(courseId)]
        ) { row in
            Self.map(row)
        }
    }
    
    public func getById(_ id: String) throws -> CourseAttachment? {
        try engine.queryOne(
            "SELECT * FROM course_attachments WHERE id = ? LIMIT 1;",
            bindings: [.text(id)]
        ) { row in
            Self.map(row)
        }
    }
    
    public func upsert(_ attachment: CourseAttachment) throws {
        try engine.execute(
            """
            INSERT INTO course_attachments (
                id, courseId, fileName, localPath, fileType, attachedDate, attachedTime
            )
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                courseId = excluded.courseId,
                fileName = excluded.fileName,
                localPath = excluded.localPath,
                fileType = excluded.fileType,
                attachedDate = excluded.attachedDate,
                attachedTime = excluded.attachedTime;
            """,
            bindings: [
                .text(attachment.id),
                .text(attachment.courseId),
                .text(attachment.fileName),
                .text(attachment.localPath),
                .text(attachment.fileType),
                .from(attachment.attachedDate),
                .from(attachment.attachedTime)
            ]
        )
    }
    
    public func delete(id: String) throws {
        try engine.execute("DELETE FROM course_attachments WHERE id = ?;", bindings: [.text(id)])
    }
    
    static func map(_ row: SQLiteRow) -> CourseAttachment {
        CourseAttachment(
            id: row.string("id"),
            courseId: row.string("courseId"),
            fileName: row.string("fileName"),
            localPath: row.string("localPath"),
            fileType: row.string("fileType"),
            attachedDate: row.optionalString("attachedDate"),
            attachedTime: row.optionalString("attachedTime")
        )
    }
}

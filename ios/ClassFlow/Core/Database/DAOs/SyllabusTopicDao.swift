import Foundation

public struct SyllabusTopicDao: Sendable {
    private let engine: SQLiteEngine

    public init(engine: SQLiteEngine) {
        self.engine = engine
    }

    public func getAll() throws -> [SyllabusTopic] {
        try engine.query(
            "SELECT * FROM syllabus_topics ORDER BY courseId ASC, sortOrder ASC, unitTitle ASC, topicTitle ASC;"
        ) { row in
            Self.map(row)
        }
    }

    public func getForCourse(_ courseId: String) throws -> [SyllabusTopic] {
        try engine.query(
            "SELECT * FROM syllabus_topics WHERE courseId = ? ORDER BY sortOrder ASC, unitTitle ASC, topicTitle ASC;",
            bindings: [.text(courseId)]
        ) { row in
            Self.map(row)
        }
    }

    public func upsert(_ topic: SyllabusTopic) throws {
        try engine.execute(
            """
            INSERT INTO syllabus_topics (
                id, courseId, unitTitle, topicTitle, isCompleted, linkedExamId, estimatedMinutes, sortOrder
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                courseId = excluded.courseId,
                unitTitle = excluded.unitTitle,
                topicTitle = excluded.topicTitle,
                isCompleted = excluded.isCompleted,
                linkedExamId = excluded.linkedExamId,
                estimatedMinutes = excluded.estimatedMinutes,
                sortOrder = excluded.sortOrder;
            """,
            bindings: [
                .text(topic.id),
                .text(topic.courseId),
                .text(topic.unitTitle),
                .text(topic.topicTitle),
                .bool(topic.isCompleted),
                .from(topic.linkedExamId),
                .integer(Int64(topic.estimatedMinutes)),
                .integer(Int64(topic.sortOrder))
            ]
        )
    }

    public func upsertBatch(_ topics: [SyllabusTopic]) throws {
        try engine.transaction {
            for topic in topics {
                try upsert(topic)
            }
        }
    }

    public func delete(id: String) throws {
        try engine.execute("DELETE FROM syllabus_topics WHERE id = ?;", bindings: [.text(id)])
    }

    public func deleteForCourse(_ courseId: String) throws {
        try engine.execute("DELETE FROM syllabus_topics WHERE courseId = ?;", bindings: [.text(courseId)])
    }

    public func clearLinkedExamId(_ examId: String) throws {
        try engine.execute(
            "UPDATE syllabus_topics SET linkedExamId = NULL WHERE linkedExamId = ?;",
            bindings: [.text(examId)]
        )
    }

    private static func map(_ row: SQLiteRow) -> SyllabusTopic {
        SyllabusTopic(
            id: row.string("id"),
            courseId: row.string("courseId"),
            unitTitle: row.string("unitTitle", default: "Unit 1"),
            topicTitle: row.string("topicTitle"),
            isCompleted: row.bool("isCompleted"),
            linkedExamId: row.optionalString("linkedExamId"),
            estimatedMinutes: max(15, row.int("estimatedMinutes", default: 45)),
            sortOrder: row.int("sortOrder", default: 0)
        )
    }
}

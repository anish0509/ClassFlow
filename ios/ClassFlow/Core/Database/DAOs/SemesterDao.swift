import Foundation

public struct SemesterDao: Sendable {
    private let engine: SQLiteEngine
    
    public init(engine: SQLiteEngine) {
        self.engine = engine
    }
    
    public func getAll() throws -> [SemesterItem] {
        try engine.query("SELECT * FROM semesters ORDER BY startDate ASC, name ASC;") { row in
            Self.map(row)
        }
    }
    
    public func getActive() throws -> SemesterItem? {
        try engine.queryOne("SELECT * FROM semesters WHERE isActive = 1 LIMIT 1;") { row in
            Self.map(row)
        }
    }
    
    public func getById(_ id: String) throws -> SemesterItem? {
        try engine.queryOne("SELECT * FROM semesters WHERE id = ? LIMIT 1;", bindings: [.text(id)]) { row in
            Self.map(row)
        }
    }
    
    public func upsert(_ semester: SemesterItem) throws {
        try engine.execute(
            """
            INSERT INTO semesters (id, name, startDate, endDate, isActive)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                name = excluded.name,
                startDate = excluded.startDate,
                endDate = excluded.endDate,
                isActive = excluded.isActive;
            """,
            bindings: [
                .text(semester.id),
                .text(semester.name),
                .text(semester.startDate),
                .text(semester.endDate),
                .bool(semester.isActive)
            ]
        )
    }
    
    public func update(_ semester: SemesterItem) throws {
        try upsert(semester)
    }
    
    public func deactivateAll() throws {
        try engine.execute("UPDATE semesters SET isActive = 0;")
    }
    
    public func setActive(id: String) throws {
        try engine.transaction {
            try deactivateAll()
            try engine.execute("UPDATE semesters SET isActive = 1 WHERE id = ?;", bindings: [.text(id)])
        }
    }
    
    public func delete(id: String) throws {
        try engine.execute("DELETE FROM semesters WHERE id = ?;", bindings: [.text(id)])
    }
    
    private static func map(_ row: SQLiteRow) -> SemesterItem {
        SemesterItem(
            id: row.string("id"),
            name: row.string("name"),
            startDate: row.string("startDate"),
            endDate: row.string("endDate"),
            isActive: row.bool("isActive")
        )
    }
}

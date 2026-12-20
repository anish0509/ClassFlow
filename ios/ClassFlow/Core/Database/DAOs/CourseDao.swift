import Foundation

public struct CourseDao: Sendable {
    private let engine: SQLiteEngine
    
    public init(engine: SQLiteEngine) {
        self.engine = engine
    }
    
    public func getAll() throws -> [Course] {
        try engine.query("SELECT * FROM courses ORDER BY name ASC;") { row in
            Self.map(row)
        }
    }
    
    public func getBySemester(_ semesterId: String) throws -> [Course] {
        try engine.query(
            "SELECT * FROM courses WHERE semesterId = ? ORDER BY name ASC;",
            bindings: [.text(semesterId)]
        ) { row in
            Self.map(row)
        }
    }
    
    public func getForActiveSemester(_ semesterId: String?) throws -> [Course] {
        guard let semesterId else {
            return try getAll()
        }
        return try engine.query(
            "SELECT * FROM courses WHERE semesterId = ? ORDER BY name ASC;",
            bindings: [.text(semesterId)]
        ) { row in
            Self.map(row)
        }
    }
    
    public func getById(_ id: String) throws -> Course? {
        try engine.queryOne("SELECT * FROM courses WHERE id = ? LIMIT 1;", bindings: [.text(id)]) { row in
            Self.map(row)
        }
    }
    
    public func upsert(_ course: Course) throws {
        try engine.execute(
            """
            INSERT INTO courses (
                id, name, shortName, professor, credits, room, colorHex,
                semesterId, minAttendanceRequirement, professorEmail, professorPhone,
                syllabusUrl, notes, attachmentUris
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                name = excluded.name,
                shortName = excluded.shortName,
                professor = excluded.professor,
                credits = excluded.credits,
                room = excluded.room,
                colorHex = excluded.colorHex,
                semesterId = excluded.semesterId,
                minAttendanceRequirement = excluded.minAttendanceRequirement,
                professorEmail = excluded.professorEmail,
                professorPhone = excluded.professorPhone,
                syllabusUrl = excluded.syllabusUrl,
                notes = excluded.notes,
                attachmentUris = excluded.attachmentUris;
            """,
            bindings: [
                .text(course.id),
                .text(course.name),
                .text(course.shortName),
                .text(course.professor),
                .integer(Int64(course.credits)),
                .text(course.room),
                .text(course.colorHex),
                .from(course.semesterId),
                .from(course.minAttendanceRequirement),
                .from(course.professorEmail),
                .from(course.professorPhone),
                .from(course.syllabusUrl),
                .from(course.notes),
                .from(course.attachmentUris)
            ]
        )
    }
    
    public func update(_ course: Course) throws {
        try upsert(course)
    }
    
    public func delete(id: String) throws {
        try engine.execute("DELETE FROM courses WHERE id = ?;", bindings: [.text(id)])
    }
    
    public func search(query: String, semesterId: String? = nil) throws -> [Course] {
        let pattern = SQLiteEngine.escapedLikePattern(query)
        if let semesterId {
            return try engine.query(
                """
                SELECT * FROM courses
                WHERE semesterId = ?
                  AND (name LIKE ? COLLATE NOCASE ESCAPE '\\'
                       OR shortName LIKE ? COLLATE NOCASE ESCAPE '\\'
                       OR professor LIKE ? COLLATE NOCASE ESCAPE '\\'
                       OR room LIKE ? COLLATE NOCASE ESCAPE '\\')
                ORDER BY name ASC;
                """,
                bindings: [.text(semesterId), .text(pattern), .text(pattern), .text(pattern), .text(pattern)]
            ) { row in Self.map(row) }
        }
        return try engine.query(
            """
            SELECT * FROM courses
            WHERE name LIKE ? COLLATE NOCASE ESCAPE '\\'
               OR shortName LIKE ? COLLATE NOCASE ESCAPE '\\'
               OR professor LIKE ? COLLATE NOCASE ESCAPE '\\'
               OR room LIKE ? COLLATE NOCASE ESCAPE '\\'
            ORDER BY name ASC;
            """,
            bindings: [.text(pattern), .text(pattern), .text(pattern), .text(pattern)]
        ) { row in Self.map(row) }
    }
    
    static func map(_ row: SQLiteRow) -> Course {
        Course(
            id: row.string("id"),
            name: row.string("name"),
            shortName: row.string("shortName"),
            professor: row.string("professor"),
            credits: row.int("credits", default: 3),
            room: row.string("room"),
            colorHex: row.string("colorHex", default: "#0088FF"),
            semesterId: row.optionalString("semesterId"),
            minAttendanceRequirement: row.optionalInt("minAttendanceRequirement"),
            professorEmail: row.optionalString("professorEmail"),
            professorPhone: row.optionalString("professorPhone"),
            syllabusUrl: row.optionalString("syllabusUrl"),
            notes: row.optionalString("notes"),
            attachmentUris: row.optionalString("attachmentUris")
        )
    }
}

import Foundation

public struct ClassSessionDao: Sendable {
    private let engine: SQLiteEngine
    
    public init(engine: SQLiteEngine) {
        self.engine = engine
    }
    
    public func getAll() throws -> [ClassSession] {
        try engine.query("SELECT * FROM classes ORDER BY startTime ASC;") { row in
            Self.map(row)
        }
    }
    
    public func getBySemester(_ semesterId: String) throws -> [ClassSession] {
        try engine.query(
            """
            SELECT cl.* FROM classes cl
            LEFT JOIN courses c ON cl.courseId = c.id
            WHERE cl.semesterId = ?
               OR (cl.semesterId IS NULL AND c.semesterId = ?)
            ORDER BY cl.startTime ASC;
            """,
            bindings: [.text(semesterId), .text(semesterId)]
        ) { row in
            Self.map(row)
        }
    }
    
    public func getForActiveSemester(_ semesterId: String?) throws -> [ClassSession] {
        guard let semesterId else {
            return try getAll()
        }
        return try engine.query(
            """
            SELECT cl.* FROM classes cl
            LEFT JOIN courses c ON cl.courseId = c.id
            WHERE cl.semesterId = ?
               OR (cl.semesterId IS NULL AND c.semesterId = ?)
            ORDER BY cl.startTime ASC;
            """,
            bindings: [.text(semesterId), .text(semesterId)]
        ) { row in
            Self.map(row)
        }
    }
    
    public func getByCourse(_ courseId: String) throws -> [ClassSession] {
        try engine.query(
            "SELECT * FROM classes WHERE courseId = ? ORDER BY startTime ASC;",
            bindings: [.text(courseId)]
        ) { row in
            Self.map(row)
        }
    }
    
    public func getForDay(_ dayOfWeek: String, semesterId: String? = nil) throws -> [ClassSession] {
        let normalized = ClassSession.normalizeDay(dayOfWeek)
        if let semesterId {
            return try engine.query(
                """
                SELECT cl.* FROM classes cl
                LEFT JOIN courses c ON cl.courseId = c.id
                WHERE LOWER(cl.dayOfWeek) = ?
                  AND (cl.semesterId = ? OR (cl.semesterId IS NULL AND c.semesterId = ?))
                ORDER BY cl.startTime ASC;
                """,
                bindings: [.text(normalized), .text(semesterId), .text(semesterId)]
            ) { row in
                Self.map(row)
            }
        }
        return try engine.query(
            "SELECT * FROM classes WHERE LOWER(dayOfWeek) = ? ORDER BY startTime ASC;",
            bindings: [.text(normalized)]
        ) { row in
            Self.map(row)
        }
    }
    
    public func getById(_ id: String) throws -> ClassSession? {
        try engine.queryOne("SELECT * FROM classes WHERE id = ? LIMIT 1;", bindings: [.text(id)]) { row in
            Self.map(row)
        }
    }
    
    public func upsert(_ session: ClassSession) throws {
        let normalizedDay = ClassSession.normalizeDay(session.dayOfWeek)
        let normalizedRepeat = session.repeatMode.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        try engine.execute(
            """
            INSERT INTO classes (
                id, courseId, dayOfWeek, startTime, endTime, room,
                semesterId, buildingBlock, floor, isExtra, extraDate, repeatMode
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                courseId = excluded.courseId,
                dayOfWeek = excluded.dayOfWeek,
                startTime = excluded.startTime,
                endTime = excluded.endTime,
                room = excluded.room,
                semesterId = excluded.semesterId,
                buildingBlock = excluded.buildingBlock,
                floor = excluded.floor,
                isExtra = excluded.isExtra,
                extraDate = excluded.extraDate,
                repeatMode = excluded.repeatMode;
            """,
            bindings: [
                .text(session.id),
                .text(session.courseId),
                .text(normalizedDay),
                .text(session.startTime),
                .text(session.endTime),
                .from(session.room),
                .from(session.semesterId),
                .from(session.buildingBlock),
                .from(session.floor),
                .bool(session.isExtra ?? false),
                .from(session.extraDate),
                .text(normalizedRepeat.isEmpty ? "weekly" : normalizedRepeat)
            ]
        )
    }
    
    public func update(_ session: ClassSession) throws {
        try upsert(session)
    }
    
    public func delete(id: String) throws {
        try engine.execute("DELETE FROM classes WHERE id = ?;", bindings: [.text(id)])
    }
    
    public func search(query: String, semesterId: String? = nil) throws -> [ClassSession] {
        let pattern = SQLiteEngine.escapedLikePattern(query)
        if let semesterId {
            return try engine.query(
                """
                SELECT cl.* FROM classes cl
                INNER JOIN courses c ON cl.courseId = c.id
                WHERE (cl.semesterId = ? OR (cl.semesterId IS NULL AND c.semesterId = ?))
                  AND (c.name LIKE ? COLLATE NOCASE ESCAPE '\\'
                       OR c.shortName LIKE ? COLLATE NOCASE ESCAPE '\\'
                       OR cl.room LIKE ? COLLATE NOCASE ESCAPE '\\'
                       OR cl.dayOfWeek LIKE ? COLLATE NOCASE ESCAPE '\\')
                ORDER BY cl.startTime ASC;
                """,
                bindings: [.text(semesterId), .text(semesterId), .text(pattern), .text(pattern), .text(pattern), .text(pattern)]
            ) { row in
                Self.map(row)
            }
        }
        return try engine.query(
            """
            SELECT cl.* FROM classes cl
            INNER JOIN courses c ON cl.courseId = c.id
            WHERE c.name LIKE ? COLLATE NOCASE ESCAPE '\\'
               OR c.shortName LIKE ? COLLATE NOCASE ESCAPE '\\'
               OR cl.room LIKE ? COLLATE NOCASE ESCAPE '\\'
               OR cl.dayOfWeek LIKE ? COLLATE NOCASE ESCAPE '\\'
            ORDER BY cl.startTime ASC;
            """,
            bindings: [.text(pattern), .text(pattern), .text(pattern), .text(pattern)]
        ) { row in
            Self.map(row)
        }
    }
    
    static func map(_ row: SQLiteRow) -> ClassSession {
        ClassSession(
            id: row.string("id"),
            courseId: row.string("courseId"),
            dayOfWeek: row.string("dayOfWeek"),
            startTime: row.string("startTime"),
            endTime: row.string("endTime"),
            room: row.optionalString("room"),
            semesterId: row.optionalString("semesterId"),
            buildingBlock: row.optionalString("buildingBlock"),
            floor: row.optionalString("floor"),
            isExtra: row.bool("isExtra"),
            extraDate: row.optionalString("extraDate"),
            repeatMode: row.string("repeatMode", default: "weekly")
        )
    }
}

import Foundation

public struct TaskDao: Sendable {
    private let engine: SQLiteEngine
    
    public init(engine: SQLiteEngine) {
        self.engine = engine
    }
    
    public func getAll() throws -> [TaskItem] {
        try engine.query(
            """
            SELECT * FROM tasks
            ORDER BY
                CASE WHEN status = 'pending' THEN 0 ELSE 1 END ASC,
                CASE WHEN dueDate IS NULL THEN 1 ELSE 0 END ASC,
                dueDate ASC,
                createdAt DESC;
            """
        ) { row in
            Self.map(row)
        }
    }
    
    public func getForActiveSemester(_ semesterId: String?) throws -> [TaskItem] {
        guard let semesterId else {
            return try getAll()
        }
        return try engine.query(
            """
            SELECT t.* FROM tasks t
            LEFT JOIN courses c ON t.courseId = c.id
            WHERE (t.semesterId = ?)
               OR (t.semesterId IS NULL AND (t.courseId IS NULL OR c.semesterId = ?))
            ORDER BY
                CASE WHEN t.status = 'pending' THEN 0 ELSE 1 END ASC,
                CASE WHEN t.dueDate IS NULL THEN 1 ELSE 0 END ASC,
                t.dueDate ASC,
                t.createdAt DESC;
            """,
            bindings: [.text(semesterId), .text(semesterId)]
        ) { row in
            Self.map(row)
        }
    }

    public func getForCourse(_ courseId: String) throws -> [TaskItem] {
        try engine.query(
            """
            SELECT * FROM tasks
            WHERE courseId = ?
            ORDER BY
                CASE WHEN dueDate IS NULL THEN 1 ELSE 0 END ASC,
                dueDate ASC,
                createdAt DESC;
            """,
            bindings: [.text(courseId)]
        ) { row in
            Self.map(row)
        }
    }
    
    public func getPending() throws -> [TaskItem] {
        try engine.query(
            "SELECT * FROM tasks WHERE status = 'pending' ORDER BY CASE WHEN dueDate IS NULL THEN 1 ELSE 0 END ASC, dueDate ASC, createdAt DESC;"
        ) { row in
            Self.map(row)
        }
    }
    
    public func getById(_ id: String) throws -> TaskItem? {
        try engine.queryOne("SELECT * FROM tasks WHERE id = ? LIMIT 1;", bindings: [.text(id)]) { row in
            Self.map(row)
        }
    }
    
    public func upsert(_ task: TaskItem) throws {
        try engine.execute(
            """
            INSERT INTO tasks (
                id, courseId, semesterId, title, description, dueDate, dueTime,
                priority, status, createdAt, completedAt
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                courseId = excluded.courseId,
                semesterId = excluded.semesterId,
                title = excluded.title,
                description = excluded.description,
                dueDate = excluded.dueDate,
                dueTime = excluded.dueTime,
                priority = excluded.priority,
                status = excluded.status,
                createdAt = excluded.createdAt,
                completedAt = excluded.completedAt;
            """,
            bindings: [
                .text(task.id),
                .from(task.courseId),
                .from(task.semesterId),
                .text(task.title),
                .from(task.description),
                .from(task.dueDate),
                .from(task.dueTime),
                .text(task.priority.rawValue),
                .text(task.status.rawValue),
                .text(task.createdAt),
                .from(task.completedAt)
            ]
        )
    }
    
    public func update(_ task: TaskItem) throws {
        try upsert(task)
    }
    
    public func toggleStatus(id: String, nowISO: String = ClassSession.isoTimestamp()) throws {
        try engine.transaction {
            guard var task = try getById(id) else { return }
            if task.status == .completed {
                task.status = .pending
                task.completedAt = nil
            } else {
                task.status = .completed
                task.completedAt = nowISO
            }
            try upsert(task)
        }
    }
    
    public func delete(id: String) throws {
        try engine.execute("DELETE FROM tasks WHERE id = ?;", bindings: [.text(id)])
    }
    
    public func search(query: String, semesterId: String? = nil) throws -> [TaskItem] {
        let pattern = SQLiteEngine.escapedLikePattern(query)
        if let semesterId {
            return try engine.query(
                """
                SELECT t.* FROM tasks t
                LEFT JOIN courses c ON t.courseId = c.id
                WHERE ((t.semesterId = ?) OR (t.semesterId IS NULL AND (t.courseId IS NULL OR c.semesterId = ?)))
                  AND (t.title LIKE ? COLLATE NOCASE ESCAPE '\\' OR t.description LIKE ? COLLATE NOCASE ESCAPE '\\')
                ORDER BY CASE WHEN t.dueDate IS NULL THEN 1 ELSE 0 END ASC, t.dueDate ASC, t.createdAt DESC;
                """,
                bindings: [.text(semesterId), .text(semesterId), .text(pattern), .text(pattern)]
            ) { row in
                Self.map(row)
            }
        }
        return try engine.query(
            """
            SELECT * FROM tasks
            WHERE title LIKE ? COLLATE NOCASE ESCAPE '\\'
               OR description LIKE ? COLLATE NOCASE ESCAPE '\\'
            ORDER BY CASE WHEN dueDate IS NULL THEN 1 ELSE 0 END ASC, dueDate ASC, createdAt DESC;
            """,
            bindings: [.text(pattern), .text(pattern)]
        ) { row in
            Self.map(row)
        }
    }
    
    static func map(_ row: SQLiteRow) -> TaskItem {
        TaskItem(
            id: row.string("id"),
            courseId: row.optionalString("courseId"),
            semesterId: row.optionalString("semesterId"),
            title: row.string("title"),
            description: row.optionalString("description"),
            dueDate: row.optionalString("dueDate"),
            dueTime: row.optionalString("dueTime"),
            priority: TaskPriority(rawValue: row.string("priority").lowercased()) ?? .medium,
            status: TaskStatus(rawValue: row.string("status").lowercased()) ?? .pending,
            createdAt: row.string("createdAt"),
            completedAt: row.optionalString("completedAt")
        )
    }
}

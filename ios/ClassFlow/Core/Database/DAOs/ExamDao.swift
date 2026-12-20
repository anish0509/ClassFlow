import Foundation

public struct ExamDao: Sendable {
    private let engine: SQLiteEngine
    
    public init(engine: SQLiteEngine) {
        self.engine = engine
    }
    
    public func getAll() throws -> [ExamItem] {
        let rows = try engine.query("SELECT * FROM exams ORDER BY examDate ASC;") { row in
            Self.map(row)
        }
        return Self.sortedByDateAndTime(rows)
    }
    
    public func getForSemester(_ semesterId: String) throws -> [ExamItem] {
        let rows = try engine.query(
            """
            SELECT e.* FROM exams e
            LEFT JOIN courses c ON e.courseId = c.id
            WHERE e.semesterId = ?
               OR (e.semesterId IS NULL AND (e.courseId IS NULL OR c.semesterId = ?))
            ORDER BY e.examDate ASC;
            """,
            bindings: [.text(semesterId), .text(semesterId)]
        ) { row in
            Self.map(row)
        }
        return Self.sortedByDateAndTime(rows)
    }
    
    public func getPendingForSemester(_ semesterId: String) throws -> [ExamItem] {
        let rows = try engine.query(
            """
            SELECT e.* FROM exams e
            LEFT JOIN courses c ON e.courseId = c.id
            WHERE (e.semesterId = ?
               OR (e.semesterId IS NULL AND (e.courseId IS NULL OR c.semesterId = ?)))
              AND e.isCompleted = 0
            ORDER BY e.examDate ASC;
            """,
            bindings: [.text(semesterId), .text(semesterId)]
        ) { row in
            Self.map(row)
        }
        return Self.sortedByDateAndTime(rows)
    }
    
    public func getUpcoming(fromDate: String) throws -> [ExamItem] {
        let rows = try engine.query(
            "SELECT * FROM exams WHERE examDate >= ? ORDER BY examDate ASC;",
            bindings: [.text(fromDate)]
        ) { row in
            Self.map(row)
        }
        return Self.sortedByDateAndTime(rows)
    }
    
    public func getForCourse(_ courseId: String) throws -> [ExamItem] {
        let rows = try engine.query(
            "SELECT * FROM exams WHERE courseId = ? ORDER BY examDate ASC;",
            bindings: [.text(courseId)]
        ) { row in
            Self.map(row)
        }
        return Self.sortedByDateAndTime(rows)
    }
    
    public func getById(_ id: String) throws -> ExamItem? {
        try engine.queryOne("SELECT * FROM exams WHERE id = ? LIMIT 1;", bindings: [.text(id)]) { row in
            Self.map(row)
        }
    }
    
    public func upsert(_ exam: ExamItem) throws {
        try engine.execute(
            """
            INSERT INTO exams (
                id, title, examType, courseId, examDate, examTime,
                location, notes, semesterId, reminderMinutesBefore, isCompleted
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                title = excluded.title,
                examType = excluded.examType,
                courseId = excluded.courseId,
                examDate = excluded.examDate,
                examTime = excluded.examTime,
                location = excluded.location,
                notes = excluded.notes,
                semesterId = excluded.semesterId,
                reminderMinutesBefore = excluded.reminderMinutesBefore,
                isCompleted = excluded.isCompleted;
            """,
            bindings: [
                .text(exam.id),
                .text(exam.title),
                .text(exam.examType),
                .from(exam.courseId),
                .text(exam.examDate),
                .text(exam.examTime),
                .from(exam.location),
                .from(exam.notes),
                .from(exam.semesterId),
                .integer(Int64(exam.reminderMinutesBefore)),
                .bool(exam.isCompleted)
            ]
        )
    }
    
    public func update(_ exam: ExamItem) throws {
        try upsert(exam)
    }
    
    public func toggleCompleted(id: String) throws {
        try engine.transaction {
            guard var exam = try getById(id) else { return }
            exam.isCompleted.toggle()
            try upsert(exam)
        }
    }
    
    public func delete(id: String) throws {
        try engine.execute("DELETE FROM exams WHERE id = ?;", bindings: [.text(id)])
    }
    
    public func deleteByCourse(_ courseId: String) throws {
        try engine.execute("DELETE FROM exams WHERE courseId = ?;", bindings: [.text(courseId)])
    }
    
    public func search(query: String) throws -> [ExamItem] {
        let pattern = SQLiteEngine.escapedLikePattern(query)
        let rows = try engine.query(
            """
            SELECT * FROM exams
            WHERE title LIKE ? COLLATE NOCASE ESCAPE '\\'
               OR examType LIKE ? COLLATE NOCASE ESCAPE '\\'
               OR location LIKE ? COLLATE NOCASE ESCAPE '\\'
               OR notes LIKE ? COLLATE NOCASE ESCAPE '\\'
            ORDER BY examDate ASC;
            """,
            bindings: [.text(pattern), .text(pattern), .text(pattern), .text(pattern)]
        ) { row in
            Self.map(row)
        }
        return Self.sortedByDateAndTime(rows)
    }

    private static func sortedByDateAndTime(_ items: [ExamItem]) -> [ExamItem] {
        items.sorted { lhs, rhs in
            if lhs.examDate != rhs.examDate { return lhs.examDate < rhs.examDate }
            if lhs.startMinutes != rhs.startMinutes { return lhs.startMinutes < rhs.startMinutes }
            return lhs.title.localizedCaseInsensitiveCompare(rhs.title) == .orderedAscending
        }
    }
    
    static func map(_ row: SQLiteRow) -> ExamItem {
        ExamItem(
            id: row.string("id"),
            title: row.string("title"),
            examType: row.string("examType", default: "Final"),
            courseId: row.optionalString("courseId"),
            examDate: row.string("examDate"),
            examTime: row.string("examTime", default: "09:00 AM"),
            location: row.optionalString("location"),
            notes: row.optionalString("notes"),
            semesterId: row.optionalString("semesterId"),
            reminderMinutesBefore: row.int("reminderMinutesBefore", default: 60),
            isCompleted: row.bool("isCompleted")
        )
    }
}

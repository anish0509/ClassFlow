import Foundation

public struct AttendanceDao: Sendable {
    private let engine: SQLiteEngine
    
    public init(engine: SQLiteEngine) {
        self.engine = engine
    }
    
    public func getAll() throws -> [Attendance] {
        try engine.query("SELECT * FROM attendance ORDER BY date DESC, markedAt DESC;") { row in
            Self.map(row)
        }.compactMap { $0 }
    }
    
    public func getForCourse(_ courseId: String) throws -> [Attendance] {
        try engine.query(
            "SELECT * FROM attendance WHERE courseId = ? ORDER BY date DESC, markedAt DESC;",
            bindings: [.text(courseId)]
        ) { row in
            Self.map(row)
        }.compactMap { $0 }
    }
    
    public func getForClassAndDate(classId: String, courseId: String? = nil, date: String) throws -> Attendance? {
        if Self.isManualClassId(classId) {
            if let courseId {
                return try engine.queryOne(
                    "SELECT * FROM attendance WHERE classId IS NULL AND courseId = ? AND date = ? ORDER BY markedAt DESC, rowid DESC LIMIT 1;",
                    bindings: [.text(courseId), .text(date)]
                ) { row in Self.map(row) } ?? nil
            }
            return try engine.queryOne(
                "SELECT * FROM attendance WHERE classId IS NULL AND date = ? ORDER BY markedAt DESC, rowid DESC LIMIT 1;",
                bindings: [.text(date)]
            ) { row in Self.map(row) } ?? nil
        }
        return try engine.queryOne(
            "SELECT * FROM attendance WHERE classId = ? AND date = ? ORDER BY markedAt DESC, rowid DESC LIMIT 1;",
            bindings: [.text(classId), .text(date)]
        ) { row in
            Self.map(row)
        } ?? nil
    }
    
    public func getById(_ id: String) throws -> Attendance? {
        try engine.queryOne("SELECT * FROM attendance WHERE id = ? LIMIT 1;", bindings: [.text(id)]) { row in
            Self.map(row)
        } ?? nil
    }
    
    /// Inserts a new attendance record directly (preserving manual records as distinct rows when called with unique id).
    public func insert(_ attendance: Attendance) throws {
        let resolvedClassId = try resolveSessionForeignKey(classId: attendance.classId)
        if resolvedClassId != nil {
            try upsert(attendance)
        } else {
            try executeUpsert(attendance, resolvedClassId: nil)
        }
    }
    
    /// Semantic update-or-insert matching either (classId, date) for scheduled sessions or (courseId, date) for manual logs.
    public func upsert(_ attendance: Attendance) throws {
        try engine.transaction {
            let resolvedClassId = try resolveSessionForeignKey(classId: attendance.classId)
            
            let existing: Attendance?
            if let fkClassId = resolvedClassId {
                existing = try engine.queryOne(
                    "SELECT * FROM attendance WHERE classId = ? AND date = ? ORDER BY markedAt DESC, rowid DESC LIMIT 1;",
                    bindings: [.text(fkClassId), .text(attendance.date)]
                ) { row in Self.map(row) } ?? nil
            } else {
                existing = try engine.queryOne(
                    "SELECT * FROM attendance WHERE classId IS NULL AND courseId = ? AND date = ? ORDER BY markedAt DESC, rowid DESC LIMIT 1;",
                    bindings: [.text(attendance.courseId), .text(attendance.date)]
                ) { row in Self.map(row) } ?? nil
            }
            
            var target = attendance
            if let existing {
                target.id = existing.id
            }
            try executeUpsert(target, resolvedClassId: resolvedClassId)
        }
    }
    
    public func update(_ attendance: Attendance) throws {
        let resolvedClassId = try resolveSessionForeignKey(classId: attendance.classId)
        try executeUpsert(attendance, resolvedClassId: resolvedClassId)
    }
    
    public func delete(id: String) throws {
        try engine.execute("DELETE FROM attendance WHERE id = ?;", bindings: [.text(id)])
    }
    
    public func deleteForDate(_ date: String) throws {
        try engine.execute("DELETE FROM attendance WHERE date = ?;", bindings: [.text(date)])
    }
    
    private func resolveSessionForeignKey(classId: String) throws -> String? {
        guard !Self.isManualClassId(classId) else { return nil }
        let exists = try engine.queryOne(
            "SELECT 1 AS found FROM classes WHERE id = ? LIMIT 1;",
            bindings: [.text(classId)]
        ) { row in
            row.int("found")
        }
        return exists == 1 ? classId : nil
    }
    
    private func executeUpsert(_ attendance: Attendance, resolvedClassId: String?) throws {
        try engine.execute(
            """
            INSERT INTO attendance (
                id, classId, courseId, date, status, markedAt, notes,
                shiftedToDate, shiftedStartTime, shiftedEndTime, shiftedRoom
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                classId = excluded.classId,
                courseId = excluded.courseId,
                date = excluded.date,
                status = excluded.status,
                markedAt = excluded.markedAt,
                notes = excluded.notes,
                shiftedToDate = excluded.shiftedToDate,
                shiftedStartTime = excluded.shiftedStartTime,
                shiftedEndTime = excluded.shiftedEndTime,
                shiftedRoom = excluded.shiftedRoom;
            """,
            bindings: [
                .text(attendance.id),
                .from(resolvedClassId),
                .text(attendance.courseId),
                .text(attendance.date),
                .text(attendance.status.rawValue),
                .text(attendance.markedAt),
                .from(attendance.notes),
                .from(attendance.shiftedToDate),
                .from(attendance.shiftedStartTime),
                .from(attendance.shiftedEndTime),
                .from(attendance.shiftedRoom)
            ]
        )
    }
    
    private static func isManualClassId(_ classId: String) -> Bool {
        let normalized = classId.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return normalized.isEmpty || normalized == "manual" || normalized == "unknown"
    }
    
    static func map(_ row: SQLiteRow) -> Attendance? {
        let rawStatus = row.string("status")
        guard let status = AttendanceStatus.fromStrict(rawStatus) else {
            print("[AttendanceDao] Skipping row \(row.string("id")) with unknown status '\(rawStatus)'")
            return nil
        }
        return Attendance(
            id: row.string("id"),
            classId: row.optionalString("classId") ?? "manual",
            courseId: row.string("courseId"),
            date: row.string("date"),
            status: status,
            markedAt: row.string("markedAt"),
            notes: row.optionalString("notes"),
            shiftedToDate: row.optionalString("shiftedToDate"),
            shiftedStartTime: row.optionalString("shiftedStartTime"),
            shiftedEndTime: row.optionalString("shiftedEndTime"),
            shiftedRoom: row.optionalString("shiftedRoom")
        )
    }
}

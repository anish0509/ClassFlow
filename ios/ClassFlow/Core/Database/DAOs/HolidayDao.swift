import Foundation

public struct HolidayDao: Sendable {
    private let engine: SQLiteEngine
    
    public init(engine: SQLiteEngine) {
        self.engine = engine
    }
    
    public func getAll() throws -> [HolidayItem] {
        try engine.query("SELECT * FROM holidays ORDER BY date ASC;") { row in
            Self.map(row)
        }
    }
    
    public func getByDate(_ date: String) throws -> [HolidayItem] {
        try engine.query("SELECT * FROM holidays WHERE date = ?;", bindings: [.text(date)]) { row in
            Self.map(row)
        }
    }
    
    public func upsert(_ holiday: HolidayItem) throws {
        try engine.transaction {
            // Ensure at most one holiday row exists per (date, reason) (matches UNIQUE index idx_holidays_unique_date_reason).
            try engine.execute(
                "DELETE FROM holidays WHERE date = ? AND reason = ? AND id != ?;",
                bindings: [.text(holiday.date), .text(holiday.reason), .text(holiday.id)]
            )
            try engine.execute(
                """
                INSERT INTO holidays (id, date, reason, isAcademic)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    date = excluded.date,
                    reason = excluded.reason,
                    isAcademic = excluded.isAcademic;
                """,
                bindings: [
                    .text(holiday.id),
                    .text(holiday.date),
                    .text(holiday.reason),
                    .bool(holiday.isAcademic)
                ]
            )
        }
    }
    
    public func insertAll(_ holidays: [HolidayItem]) throws {
        try engine.transaction {
            for holiday in holidays {
                try upsert(holiday)
            }
        }
    }
    
    public func delete(id: String) throws {
        try engine.execute("DELETE FROM holidays WHERE id = ?;", bindings: [.text(id)])
    }
    
    public func deleteByDate(_ date: String) throws {
        try engine.execute("DELETE FROM holidays WHERE date = ?;", bindings: [.text(date)])
    }
    
    static func map(_ row: SQLiteRow) -> HolidayItem {
        HolidayItem(
            id: row.string("id"),
            date: row.string("date"),
            reason: row.string("reason"),
            isAcademic: row.bool("isAcademic", default: true)
        )
    }
}

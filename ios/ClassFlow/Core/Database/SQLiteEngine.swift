import Foundation
import SQLite3

public enum SQLiteError: Error, LocalizedError, Equatable {
    case openFailed(message: String, code: Int32? = nil)
    case prepareFailed(sql: String, message: String, code: Int32? = nil)
    case stepFailed(sql: String, message: String, code: Int32? = nil)
    case executionFailed(sql: String, message: String, code: Int32? = nil)
    
    public var sqliteCode: Int32? {
        switch self {
        case .openFailed(_, let code),
             .prepareFailed(_, _, let code),
             .stepFailed(_, _, let code),
             .executionFailed(_, _, let code):
            return code
        }
    }

    public var isCorruption: Bool {
        guard let code = sqliteCode else { return false }
        let primary = code & 0xFF
        return primary == SQLITE_CORRUPT || primary == SQLITE_NOTADB
    }

    public var errorDescription: String? {
        switch self {
        case .openFailed(let message, _):
            return "SQLite open failed: \(message)"
        case .prepareFailed(let sql, let message, _):
            return "SQLite prepare failed [\(message)] for SQL: \(sql)"
        case .stepFailed(let sql, let message, _):
            return "SQLite step failed [\(message)] for SQL: \(sql)"
        case .executionFailed(let sql, let message, _):
            return "SQLite execution failed [\(message)] for SQL: \(sql)"
        }
    }
}

extension SQLiteEngine {
    static func escapedLikePattern(_ query: String) -> String {
        let escaped = query
            .replacingOccurrences(of: "\\", with: "\\\\")
            .replacingOccurrences(of: "%", with: "\\%")
            .replacingOccurrences(of: "_", with: "\\_")
        return "%\(escaped)%"
    }
}

public enum SQLiteValue: Sendable, Equatable {
    case text(String)
    case integer(Int64)
    case double(Double)
    case bool(Bool)
    case null
    
    public static func from(_ value: String?) -> SQLiteValue {
        value.map { .text($0) } ?? .null
    }
    
    public static func from(_ value: Int?) -> SQLiteValue {
        value.map { .integer(Int64($0)) } ?? .null
    }
    
    public static func from(_ value: Bool?) -> SQLiteValue {
        value.map { .bool($0) } ?? .null
    }
}

public struct SQLiteRow: Sendable {
    private let storage: [String: SQLiteValue]
    
    public init(storage: [String: SQLiteValue]) {
        self.storage = storage
    }
    
    public func string(_ column: String, default fallback: String = "") -> String {
        switch storage[column] {
        case .text(let value): return value
        case .integer(let value): return String(value)
        case .double(let value): return String(value)
        default: return fallback
        }
    }
    
    public func optionalString(_ column: String) -> String? {
        switch storage[column] {
        case .text(let value): return value
        case .integer(let value): return String(value)
        case .double(let value): return String(value)
        case .null, .none: return nil
        case .bool(let value): return value ? "1" : "0"
        }
    }
    
    public func int(_ column: String, default fallback: Int = 0) -> Int {
        switch storage[column] {
        case .integer(let value): return Int(value)
        case .double(let value): return Int(value)
        case .text(let value): return Int(value) ?? fallback
        case .bool(let value): return value ? 1 : 0
        default: return fallback
        }
    }
    
    public func optionalInt(_ column: String) -> Int? {
        switch storage[column] {
        case .integer(let value): return Int(value)
        case .double(let value): return Int(value)
        case .text(let value): return Int(value)
        case .bool(let value): return value ? 1 : 0
        case .null, .none: return nil
        }
    }
    
    public func bool(_ column: String, default fallback: Bool = false) -> Bool {
        switch storage[column] {
        case .integer(let value): return value != 0
        case .bool(let value): return value
        case .text(let value): return value == "1" || value.lowercased() == "true"
        default: return fallback
        }
    }
    
    public func double(_ column: String, default fallback: Double = 0.0) -> Double {
        switch storage[column] {
        case .double(let value): return value
        case .integer(let value): return Double(value)
        case .text(let value): return Double(value) ?? fallback
        default: return fallback
        }
    }
}

private let sqliteTransient = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

public final class SQLiteEngine: @unchecked Sendable {
    public let path: String
    private var db: OpaquePointer?
    private let queue: DispatchQueue
    private let queueKey = DispatchSpecificKey<UInt8>()
    private let queueContextValue: UInt8 = 1
    private var transactionDepth: Int = 0
    
    public init(path: String) throws {
        self.path = path
        self.queue = DispatchQueue(label: "com.anish18.classflow.sqlite.\(UUID().uuidString)")
        self.queue.setSpecific(key: queueKey, value: queueContextValue)
        
        if path != ":memory:" {
            let parentURL = URL(fileURLWithPath: path).deletingLastPathComponent()
            if !FileManager.default.fileExists(atPath: parentURL.path) {
                try FileManager.default.createDirectory(at: parentURL, withIntermediateDirectories: true)
            }
        }
        
        var handle: OpaquePointer?
        let flags = SQLITE_OPEN_READWRITE | SQLITE_OPEN_CREATE | SQLITE_OPEN_FULLMUTEX
        let rc = sqlite3_open_v2(path, &handle, flags, nil)
        guard rc == SQLITE_OK, let openedDb = handle else {
            let errCode = handle.map { sqlite3_extended_errcode($0) } ?? rc
            let errMsg = handle.flatMap { String(cString: sqlite3_errmsg($0)) } ?? "Unknown error (\(rc))"
            if let handle { sqlite3_close(handle) }
            throw SQLiteError.openFailed(message: errMsg, code: errCode)
        }
        self.db = openedDb
        
        try execute("PRAGMA foreign_keys = ON;")
        try execute("PRAGMA busy_timeout = 5000;")
        if path != ":memory:" {
            // Best-effort WAL mode for concurrency & durability; log failures rather than ignoring silently.
            do {
                try execute("PRAGMA journal_mode = WAL;")
            } catch {
                print("[SQLiteEngine] WAL mode setup failed: \(error.localizedDescription)")
            }
            do {
                try execute("PRAGMA synchronous = NORMAL;")
            } catch {
                print("[SQLiteEngine] PRAGMA synchronous = NORMAL failed: \(error.localizedDescription)")
            }
        }
    }
    
    deinit {
        if let db {
            sqlite3_close_v2(db)
        }
    }
    
    public func close() {
        syncOnQueue {
            if let db {
                sqlite3_close_v2(db)
                self.db = nil
            }
        }
    }
    
    public var schemaVersion: Int {
        get throws {
            try query("PRAGMA user_version;") { row in
                row.int("user_version")
            }.first ?? 0
        }
    }
    
    public func setSchemaVersion(_ version: Int) throws {
        try execute("PRAGMA user_version = \(version);")
    }
    
    public func foreignKeysEnabled() throws -> Bool {
        let value = try query("PRAGMA foreign_keys;") { row in
            row.int("foreign_keys")
        }.first ?? 0
        return value == 1
    }
    
    public func execute(_ sql: String, bindings: [SQLiteValue] = []) throws {
        try syncOnQueue {
            try executeLocked(sql, bindings: bindings)
        }
    }
    
    public func query<T>(_ sql: String, bindings: [SQLiteValue] = [], mapper: (SQLiteRow) throws -> T) throws -> [T] {
        try syncOnQueue {
            try queryLocked(sql, bindings: bindings, mapper: mapper)
        }
    }
    
    public func queryOne<T>(_ sql: String, bindings: [SQLiteValue] = [], mapper: (SQLiteRow) throws -> T) throws -> T? {
        try query(sql, bindings: bindings, mapper: mapper).first
    }
    
    @discardableResult
    public func transaction<T>(_ block: () throws -> T) throws -> T {
        try syncOnQueue {
            let depth = transactionDepth
            transactionDepth += 1
            defer { transactionDepth = depth }
            
            let savepointName = "cf_sp_\(depth)"
            if depth == 0 {
                try executeLocked("BEGIN IMMEDIATE;")
            } else {
                try executeLocked("SAVEPOINT \(savepointName);")
            }
            
            do {
                let result = try block()
                if depth == 0 {
                    try executeLocked("COMMIT;")
                } else {
                    try executeLocked("RELEASE SAVEPOINT \(savepointName);")
                }
                return result
            } catch {
                if depth == 0 {
                    _ = try? executeLocked("ROLLBACK;")
                } else {
                    _ = try? executeLocked("ROLLBACK TO SAVEPOINT \(savepointName);")
                    _ = try? executeLocked("RELEASE SAVEPOINT \(savepointName);")
                }
                throw error
            }
        }
    }
    
    // MARK: - Private Locked Helpers
    
    private func syncOnQueue<T>(_ work: () throws -> T) rethrows -> T {
        if DispatchQueue.getSpecific(key: queueKey) == queueContextValue {
            return try work()
        }
        return try queue.sync(execute: work)
    }
    
    private func executeLocked(_ sql: String, bindings: [SQLiteValue] = []) throws {
        guard let db else {
            throw SQLiteError.openFailed(message: "Database connection is closed")
        }
        
        if bindings.isEmpty {
            var errPtr: UnsafeMutablePointer<CChar>?
            let rc = sqlite3_exec(db, sql, nil, nil, &errPtr)
            if rc != SQLITE_OK {
                let errCode = sqlite3_extended_errcode(db)
                let msg = errPtr.map { String(cString: $0) } ?? String(cString: sqlite3_errmsg(db))
                sqlite3_free(errPtr)
                throw SQLiteError.executionFailed(sql: sql, message: msg, code: errCode == SQLITE_OK ? rc : errCode)
            }
            return
        }
        
        var stmt: OpaquePointer?
        let prepRc = sqlite3_prepare_v2(db, sql, -1, &stmt, nil)
        guard prepRc == SQLITE_OK, let statement = stmt else {
            let errCode = sqlite3_extended_errcode(db)
            throw SQLiteError.prepareFailed(sql: sql, message: String(cString: sqlite3_errmsg(db)), code: errCode == SQLITE_OK ? prepRc : errCode)
        }
        defer { sqlite3_finalize(statement) }
        
        try bind(bindings, to: statement, sql: sql)
        
        let stepResult = sqlite3_step(statement)
        guard stepResult == SQLITE_DONE || stepResult == SQLITE_ROW else {
            let errCode = sqlite3_extended_errcode(db)
            throw SQLiteError.stepFailed(sql: sql, message: String(cString: sqlite3_errmsg(db)), code: errCode == SQLITE_OK ? stepResult : errCode)
        }
    }
    
    private func queryLocked<T>(_ sql: String, bindings: [SQLiteValue] = [], mapper: (SQLiteRow) throws -> T) throws -> [T] {
        guard let db else {
            throw SQLiteError.openFailed(message: "Database connection is closed")
        }
        
        var stmt: OpaquePointer?
        let prepRc = sqlite3_prepare_v2(db, sql, -1, &stmt, nil)
        guard prepRc == SQLITE_OK, let statement = stmt else {
            let errCode = sqlite3_extended_errcode(db)
            throw SQLiteError.prepareFailed(sql: sql, message: String(cString: sqlite3_errmsg(db)), code: errCode == SQLITE_OK ? prepRc : errCode)
        }
        defer { sqlite3_finalize(statement) }
        
        try bind(bindings, to: statement, sql: sql)
        
        let columnCount = Int(sqlite3_column_count(statement))
        let columnNames: [String] = (0..<columnCount).map { idx in
            guard let cName = sqlite3_column_name(statement, Int32(idx)) else {
                return "col_\(idx)"
            }
            return String(cString: cName)
        }
        
        var results: [T] = []
        while true {
            let rc = sqlite3_step(statement)
            if rc == SQLITE_ROW {
                var rowDict: [String: SQLiteValue] = Dictionary(minimumCapacity: columnCount)
                for idx in 0..<columnCount {
                    let colIdx = Int32(idx)
                    let name = columnNames[idx]
                    switch sqlite3_column_type(statement, colIdx) {
                    case SQLITE_INTEGER:
                        rowDict[name] = .integer(sqlite3_column_int64(statement, colIdx))
                    case SQLITE_FLOAT:
                        rowDict[name] = .double(sqlite3_column_double(statement, colIdx))
                    case SQLITE_TEXT:
                        if let ptr = sqlite3_column_text(statement, colIdx) {
                            let byteCount = Int(sqlite3_column_bytes(statement, colIdx))
                            if byteCount > 0 {
                                let data = Data(bytes: ptr, count: byteCount)
                                rowDict[name] = .text(String(decoding: data, as: UTF8.self))
                            } else {
                                rowDict[name] = .text("")
                            }
                        } else {
                            rowDict[name] = .text("")
                        }
                    case SQLITE_NULL:
                        rowDict[name] = .null
                    default:
                        if let ptr = sqlite3_column_text(statement, colIdx) {
                            let byteCount = Int(sqlite3_column_bytes(statement, colIdx))
                            if byteCount > 0 {
                                let data = Data(bytes: ptr, count: byteCount)
                                rowDict[name] = .text(String(decoding: data, as: UTF8.self))
                            } else {
                                rowDict[name] = .text("")
                            }
                        } else {
                            rowDict[name] = .null
                        }
                    }
                }
                results.append(try mapper(SQLiteRow(storage: rowDict)))
            } else if rc == SQLITE_DONE {
                break
            } else {
                let errCode = sqlite3_extended_errcode(db)
                throw SQLiteError.stepFailed(sql: sql, message: String(cString: sqlite3_errmsg(db)), code: errCode == SQLITE_OK ? rc : errCode)
            }
        }
        return results
    }
    
    private func bind(_ values: [SQLiteValue], to statement: OpaquePointer, sql: String) throws {
        guard let db else { return }
        for (idx, value) in values.enumerated() {
            let paramIndex = Int32(idx + 1)
            let rc: Int32
            switch value {
            case .text(let str):
                let utf8 = Array(str.utf8)
                rc = utf8.withUnsafeBufferPointer { buf in
                    if let base = buf.baseAddress {
                        return sqlite3_bind_text(
                            statement,
                            paramIndex,
                            UnsafeRawPointer(base).assumingMemoryBound(to: CChar.self),
                            Int32(buf.count),
                            sqliteTransient
                        )
                    } else {
                        return sqlite3_bind_text(statement, paramIndex, "", 0, sqliteTransient)
                    }
                }
            case .integer(let num):
                rc = sqlite3_bind_int64(statement, paramIndex, num)
            case .double(let num):
                rc = sqlite3_bind_double(statement, paramIndex, num)
            case .bool(let flag):
                rc = sqlite3_bind_int64(statement, paramIndex, flag ? 1 : 0)
            case .null:
                rc = sqlite3_bind_null(statement, paramIndex)
            }
            if rc != SQLITE_OK {
                let errCode = sqlite3_extended_errcode(db)
                throw SQLiteError.prepareFailed(sql: sql, message: "Bind failed at index \(paramIndex): \(String(cString: sqlite3_errmsg(db)))", code: errCode == SQLITE_OK ? rc : errCode)
            }
        }
    }
}

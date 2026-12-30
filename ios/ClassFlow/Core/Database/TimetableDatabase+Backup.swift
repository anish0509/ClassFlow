import CryptoKit
import Foundation
import zlib

extension TimetableDatabase {
    // MARK: - Unified Backup & Export (iOS + Android Interoperable)
    
    public func exportSnapshot() throws -> DatabaseSnapshot {
        DatabaseSnapshot(
            semesters: try semesterDao.getAll(),
            courses: try courseDao.getAll(),
            classes: try classSessionDao.getAll(),
            attendances: try attendanceDao.getAll(),
            tasks: try taskDao.getAll(),
            exams: try examDao.getAll(),
            holidays: try holidayDao.getAll(),
            attachments: try attachmentDao.getAll(),
            syllabusTopics: try syllabusTopicDao.getAll(),
            minAttendanceGoal: try settingsDao.getInt(SettingsDao.Keys.minAttendanceGoal, default: 75)
        )
    }
    
    public func exportJSON() throws -> String {
        let snapshot = try exportSnapshot()
        let payload = AndroidMinifiedBackupData(
            sem: snapshot.semesters,
            crs: snapshot.courses,
            cls: snapshot.classes,
            att: snapshot.attendances,
            tsk: snapshot.tasks,
            hol: snapshot.holidays,
            exm: snapshot.exams,
            syl: snapshot.syllabusTopics ?? [],
            attachments: snapshot.attachments ?? [],
            minAttendanceGoal: snapshot.minAttendanceGoal
        )
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys]
        let payloadData = try encoder.encode(payload)
        guard let dataObj = try JSONSerialization.jsonObject(with: payloadData) as? [String: Any] else {
            throw BackupImportError.invalidEncoding
        }
        let normalized = Self.canonicalJSONString(dataObj)
        let checksum = Self.sha256Hex(normalized)
        let wrapper: [String: Any] = [
            "metadata": [
                "schemaVersion": "1.0",
                "appVersion": "1.0.0",
                "exportedAt": Int64(Date().timeIntervalSince1970 * 1000)
            ],
            "checksum": checksum,
            "data": dataObj
        ]
        let data = try JSONSerialization.data(withJSONObject: wrapper, options: [.prettyPrinted, .sortedKeys])
        guard let text = String(data: data, encoding: .utf8) else {
            throw BackupImportError.invalidEncoding
        }
        return text
    }
    
    public func importJSON(_ input: String, sharedSemesterOnly: Bool = false) throws {
        let rawText = try decompressQRPayloadIfNeeded(input)
        guard let data = rawText.data(using: .utf8) else {
            throw BackupImportError.invalidEncoding
        }
        
        guard let root = try JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            throw BackupImportError.unrecognizedFormat
        }
        
        let decoder = JSONDecoder()
        
        // 1. Android Unified Backup format: { metadata, checksum, data: { sem, crs, cls, att, tsk, hol, exm, syl, ... } }
        if root["metadata"] != nil, let checksum = root["checksum"] as? String, let dataObj = root["data"] {
            guard !sharedSemesterOnly else { throw BackupImportError.unrecognizedFormat }
            let normalized = Self.canonicalJSONString(dataObj)
            let calculated = Self.sha256Hex(normalized)
            guard checksum.lowercased() == calculated.lowercased() else {
                throw BackupImportError.checksumMismatch
            }
            let payloadData = try JSONSerialization.data(withJSONObject: dataObj)
            let payload = try decoder.decode(AndroidMinifiedBackupData.self, from: payloadData)
            try restoreBackup(
                semesters: payload.sem,
                courses: payload.crs,
                classes: payload.cls,
                attendances: payload.att,
                tasks: payload.tsk,
                holidays: payload.hol ?? [],
                exams: payload.exm ?? [],
                attachments: payload.attachments ?? [],
                syllabusTopics: payload.syl ?? [],
                minAttendanceGoal: payload.minAttendanceGoal
            )
            return
        }
        
        // 2. Android V2 Compact QR Array Format: { v: 2, s: [...], c: [...], cl: [...] }
        if let version = root["v"] as? Int, version == 2,
           let sArr = root["s"] as? [Any],
           let cArr = root["c"] as? [[Any]],
           let clArr = root["cl"] as? [[Any]] {
            let semId = UUID().uuidString
            let semName = (sArr.count > 0 ? sArr[0] as? String : nil) ?? "Imported Semester"
            let semStart = (sArr.count > 1 ? sArr[1] as? String : nil) ?? ClassSession.dateString(for: Date())
            let semEnd = (sArr.count > 2 ? sArr[2] as? String : nil)
                ?? ClassSession.dateString(for: Calendar.current.date(byAdding: .month, value: 4, to: Date()) ?? Date())
            let semester = SemesterItem(id: semId, name: semName, startDate: semStart, endDate: semEnd, isActive: true)
            
            var courses: [Course] = []
            for (idx, item) in cArr.enumerated() {
                let cId = UUID().uuidString
                let name = (item.count > 0 ? item[0] as? String : nil) ?? "Course \(idx + 1)"
                let short = (item.count > 1 ? item[1] as? String : nil) ?? ""
                let prof = (item.count > 2 ? item[2] as? String : nil) ?? ""
                let credits = (item.count > 3 ? (item[3] as? NSNumber)?.intValue : nil) ?? 3
                let room = (item.count > 4 ? item[4] as? String : nil) ?? ""
                let color = (item.count > 5 ? item[5] as? String : nil) ?? "#0088FF"
                courses.append(Course(id: cId, name: name, shortName: short, professor: prof, credits: credits, room: room, colorHex: color, semesterId: semId))
            }
            
            var sessions: [ClassSession] = []
            for item in clArr {
                let cIdx = (item.count > 0 ? (item[0] as? NSNumber)?.intValue : nil) ?? 0
                guard courses.indices.contains(cIdx) else { continue }
                let targetCourseId = courses[cIdx].id
                let day = (item.count > 1 ? item[1] as? String : nil) ?? "monday"
                let start = (item.count > 2 ? item[2] as? String : nil) ?? "09:00"
                let end = (item.count > 3 ? item[3] as? String : nil) ?? "10:00"
                let rawRoom = item.count > 4 ? (item[4] as? String) : nil
                let room = (rawRoom?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty == false) ? rawRoom : nil
                sessions.append(ClassSession(id: UUID().uuidString, courseId: targetCourseId, dayOfWeek: day, startTime: start, endTime: end, room: room, semesterId: semId))
            }
            
            _ = try importSharedSemester(semester: semester, courses: courses, classes: sessions)
            return
        }
        
        // 3. Android V1 Compact Object QR Format: { s: {...}, c: [...], cl: [...] }
        if let sObj = root["s"] as? [String: Any],
           let cArr = root["c"] as? [[String: Any]],
           let clArr = root["cl"] as? [[String: Any]] {
            let semId = UUID().uuidString
            let semName = (sObj["n"] as? String) ?? "Imported Semester"
            let semStart = (sObj["sd"] as? String) ?? ClassSession.dateString(for: Date())
            let semEnd = (sObj["ed"] as? String) ?? ClassSession.dateString(for: Calendar.current.date(byAdding: .month, value: 4, to: Date()) ?? Date())
            let semester = SemesterItem(id: semId, name: semName, startDate: semStart, endDate: semEnd, isActive: true)
            
            var idMap: [String: String] = [:]
            var courses: [Course] = []
            for item in cArr {
                let oldId = (item["id"] as? String) ?? UUID().uuidString
                let newId = UUID().uuidString
                idMap[oldId] = newId
                courses.append(Course(
                    id: newId,
                    name: (item["n"] as? String) ?? "Course",
                    shortName: (item["sn"] as? String) ?? "",
                    professor: (item["p"] as? String) ?? "",
                    credits: (item["cr"] as? NSNumber)?.intValue ?? 3,
                    room: (item["r"] as? String) ?? "",
                    colorHex: (item["co"] as? String) ?? "#0088FF",
                    semesterId: semId
                ))
            }
            
            var sessions: [ClassSession] = []
            for item in clArr {
                let oldCourseId = (item["ci"] as? String) ?? ""
                guard let mappedId = idMap[oldCourseId], !mappedId.isEmpty else { continue }
                let rawRoom = item["r"] as? String
                let room = (rawRoom?.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty == false) ? rawRoom : nil
                sessions.append(ClassSession(
                    id: UUID().uuidString,
                    courseId: mappedId,
                    dayOfWeek: (item["d"] as? String) ?? "monday",
                    startTime: (item["st"] as? String) ?? "09:00",
                    endTime: (item["et"] as? String) ?? "10:00",
                    room: room,
                    semesterId: semId
                ))
            }
            
            _ = try importSharedSemester(semester: semester, courses: courses, classes: sessions)
            return
        }
        
        // 4. Native iOS DatabaseSnapshot JSON
        if root["courses"] != nil || root["semesters"] != nil || root["classes"] != nil || root["tasks"] != nil || root["exams"] != nil {
            guard !sharedSemesterOnly else { throw BackupImportError.unrecognizedFormat }
            let snapshot = try decoder.decode(DatabaseSnapshot.self, from: data)
            try restoreBackup(
                semesters: snapshot.semesters,
                courses: snapshot.courses,
                classes: snapshot.classes,
                attendances: snapshot.attendances,
                tasks: snapshot.tasks,
                holidays: snapshot.holidays,
                exams: snapshot.exams,
                attachments: snapshot.attachments ?? [],
                syllabusTopics: snapshot.syllabusTopics ?? [],
                minAttendanceGoal: snapshot.minAttendanceGoal
            )
            return
        }
        
        throw BackupImportError.unrecognizedFormat
    }
    
    // MARK: - Canonical JSON & Checksum / QR Decompression
    
    public static func sha256Hex(_ string: String) -> String {
        let digest = SHA256.hash(data: Data(string.utf8))
        return digest.map { String(format: "%02x", $0) }.joined()
    }
    
    static func canonicalJSONString(_ value: Any) -> String {
        if let dict = value as? [String: Any] {
            let keys = dict.keys.sorted()
            let pairs = keys.map { key -> String in
                let escapedKey = escapeJSONString(key)
                return "\"\(escapedKey)\":\(canonicalJSONString(dict[key] ?? NSNull()))"
            }
            return "{\(pairs.joined(separator: ","))}"
        } else if let arr = value as? [Any] {
            return "[\(arr.map { canonicalJSONString($0) }.joined(separator: ","))]"
        } else if let str = value as? String {
            return "\"\(escapeJSONString(str))\""
        } else if let num = value as? NSNumber {
            if CFGetTypeID(num) == CFBooleanGetTypeID() {
                return num.boolValue ? "true" : "false"
            }
            return canonicalizeNumber(num)
        } else {
            return "null"
        }
    }

    /// Formats numbers matching Android BigDecimal.stripTrailingZeros() semantics without Double truncation for >2^53 ints.
    private static func canonicalizeNumber(_ num: NSNumber) -> String {
        if !CFNumberIsFloatType(num) {
            let objCType = UInt8(bitPattern: num.objCType.pointee)
            if objCType == UInt8(ascii: "Q") || objCType == UInt8(ascii: "I") || objCType == UInt8(ascii: "S") || objCType == UInt8(ascii: "C") || objCType == UInt8(ascii: "L") {
                if num.uint64Value > UInt64(Int64.max) {
                    return String(num.uint64Value)
                }
            }
            return String(num.int64Value)
        }
        let dec = num.decimalValue
        if dec.isNaN { return "null" }
        var rounded = Decimal()
        var copy = dec
        NSDecimalRound(&rounded, &copy, 0, .plain)
        if rounded == dec {
            return NSDecimalNumber(decimal: rounded).stringValue
        }
        return num.stringValue
    }
    
    private static func escapeJSONString(_ s: String) -> String {
        var result = ""
        result.reserveCapacity(s.count)
        for scalar in s.unicodeScalars {
            switch scalar.value {
            case 0x5C: result += "\\\\"
            case 0x22: result += "\\\""
            case 0x08: result += "\\b"
            case 0x0C: result += "\\f"
            case 0x0A: result += "\\n"
            case 0x0D: result += "\\r"
            case 0x09: result += "\\t"
            case 0x00...0x1F:
                result += String(format: "\\u%04x", scalar.value)
            default:
                result.unicodeScalars.append(scalar)
            }
        }
        return result
    }
    
    private func decompressQRPayloadIfNeeded(_ payload: String) throws -> String {
        let trimmed = payload.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.hasPrefix("CF1:") else {
            return trimmed
        }
        let encoded = String(trimmed.dropFirst(4))
            .replacingOccurrences(of: "-", with: "+")
            .replacingOccurrences(of: "_", with: "/")
        let remainder = encoded.count % 4
        let padded = remainder == 0 ? encoded : encoded + String(repeating: "=", count: 4 - remainder)
        guard let compressed = Data(base64Encoded: padded) else {
            throw BackupImportError.invalidBase64
        }
        let decompressed = try Self.gunzip(compressed)
        guard let text = String(data: decompressed, encoding: .utf8) else {
            throw BackupImportError.invalidEncoding
        }
        return text
    }
    
    /// RFC 1952 GZIP decompression via zlib (`windowBits = 31`), verifying CRC32 & ISIZE trailers with a 16 MB cap.
    private static func gunzip(_ data: Data) throws -> Data {
        guard data.count >= 18,
              data[data.startIndex] == 0x1f,
              data[data.index(after: data.startIndex)] == 0x8b else {
            throw BackupImportError.corruptedCompressedPayload
        }

        var stream = z_stream()
        let initRc = inflateInit2_(&stream, 31, ZLIB_VERSION, Int32(MemoryLayout<z_stream>.size))
        guard initRc == Z_OK else {
            throw BackupImportError.corruptedCompressedPayload
        }
        defer { inflateEnd(&stream) }

        let chunkSize = 65_536
        let maxOutputBytes = 16 * 1024 * 1024
        var chunk = [UInt8](repeating: 0, count: chunkSize)
        var output = Data()

        try data.withUnsafeBytes { rawBuffer in
            guard let baseAddress = rawBuffer.bindMemory(to: UInt8.self).baseAddress else {
                throw BackupImportError.corruptedCompressedPayload
            }
            guard data.count <= Int(UInt32.max) else {
                throw BackupImportError.payloadTooLarge
            }
            stream.next_in = UnsafeMutablePointer(mutating: baseAddress)
            stream.avail_in = uInt(data.count)

            while true {
                var produced = 0
                let status: Int32 = chunk.withUnsafeMutableBufferPointer { dst in
                    stream.next_out = dst.baseAddress
                    stream.avail_out = uInt(chunkSize)
                    let rc = inflate(&stream, Z_NO_FLUSH)
                    produced = chunkSize - Int(stream.avail_out)
                    return rc
                }

                if produced > 0 {
                    if output.count + produced > maxOutputBytes {
                        throw BackupImportError.payloadTooLarge
                    }
                    output.append(contentsOf: chunk[0..<produced])
                }

                if status == Z_STREAM_END {
                    return
                }
                if status != Z_OK {
                    throw BackupImportError.corruptedCompressedPayload
                }
                if produced == 0 && stream.avail_in == 0 {
                    throw BackupImportError.corruptedCompressedPayload
                }
            }
        }

        guard !output.isEmpty else {
            throw BackupImportError.corruptedCompressedPayload
        }
        return output
    }
}

private struct AndroidMinifiedBackupData: Codable {
    let sem: [SemesterItem]
    let crs: [Course]
    let cls: [ClassSession]
    let att: [Attendance]
    let tsk: [TaskItem]
    let hol: [HolidayItem]?
    let exm: [ExamItem]?
    let syl: [SyllabusTopic]?
    let attachments: [CourseAttachment]?
    let minAttendanceGoal: Int?
}

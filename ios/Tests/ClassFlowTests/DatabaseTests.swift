import XCTest
import Compression
@testable import ClassFlow

@MainActor
final class DatabaseTests: XCTestCase {
    func testSharedTimetableQRImageRoundTrip() throws {
        let db = try TimetableDatabase(inMemory: true)
        let fixture = ##"{"v":2,"s":["Autumn","2026-08-01","2026-12-12"],"c":[["Café Studies","CS","Lee",3,"A2","#224488"]],"cl":[[0,"monday","09:00","10:00","A2"]]}"##
        try db.importJSON(fixture)
        let store = TimetableStore(database: db)
        let originalID = try XCTUnwrap(store.activeSemester()?.id)
        let image = try TimetableQR.image(for: store)
        let payload = try TimetableQR.readImage(XCTUnwrap(image.pngData()))
        XCTAssertTrue(payload.hasPrefix("CF1:"))
        XCTAssertTrue(store.importJSON(payload, sharedSemesterOnly: true))
        XCTAssertEqual(store.semesters.count, 2)
        XCTAssertTrue(store.semesters.contains { $0.id == originalID })
        XCTAssertEqual(store.allCourses.map(\.name), ["Café Studies", "Café Studies"])
        XCTAssertEqual(store.allClasses.map(\.startTime), ["09:00", "09:00"])
        XCTAssertThrowsError(try db.importJSON(db.exportJSON(), sharedSemesterOnly: true))
        XCTAssertEqual(try db.semesterDao.getAll().count, 2)
    }

    private func makeTempDBURL(name: String = UUID().uuidString) -> URL {
        FileManager.default.temporaryDirectory
            .appendingPathComponent("classflow_tests_\(name)")
            .appendingPathComponent("test.sqlite")
    }
    
    func testSchemaCreationEnablesForeignKeysAndVersion() throws {
        let db = try TimetableDatabase(inMemory: true)
        XCTAssertTrue(try db.engine.foreignKeysEnabled())
        XCTAssertEqual(try db.engine.schemaVersion, TimetableSchema.currentVersion)
    }
    
    func testDirectForeignKeyViolationIsRejectedBySQLite() throws {
        let db = try TimetableDatabase(inMemory: true)
        let orphanSession = ClassSession(
            id: "orphan-1",
            courseId: "nonexistent-course",
            dayOfWeek: "monday",
            startTime: "09:00",
            endTime: "10:00"
        )
        XCTAssertThrowsError(try db.classSessionDao.upsert(orphanSession))
    }
    
    func testTransactionRollbackRestoresPriorStateOnError() throws {
        let db = try TimetableDatabase(inMemory: true)
        let sem = SemesterItem(id: "sem-ok", name: "Existing Sem", startDate: "2026-08-01", endDate: "2026-12-15", isActive: true)
        try db.semesterDao.upsert(sem)
        
        enum SampleErr: Error { case forcedFailure }
        XCTAssertThrowsError(try db.engine.transaction {
            let newSem = SemesterItem(id: "sem-rolled-back", name: "Should Rollback", startDate: "2027-01-01", endDate: "2027-05-01", isActive: false)
            try db.semesterDao.upsert(newSem)
            throw SampleErr.forcedFailure
        })
        
        let all = try db.semesterDao.getAll()
        XCTAssertEqual(all.map(\.id), ["sem-ok"])
    }
    
    func testPersistenceAcrossDatabaseReopen() throws {
        let url = makeTempDBURL()
        defer { try? FileManager.default.removeItem(at: url.deletingLastPathComponent()) }
        
        do {
            let db = try TimetableDatabase(url: url, migrateLegacyJSONIfNeeded: false)
            let store = TimetableStore(database: db)
            let theme = ThemeManager(database: db)
            
            let sem = SemesterItem(id: "sem-1", name: "Fall 2026", startDate: "2026-08-01", endDate: "2026-12-15", isActive: true)
            store.addSemester(sem)
            
            let course = Course(
                id: "c-1",
                name: "Operating Systems",
                shortName: "CS-301",
                professor: "Prof. Hopper",
                credits: 4,
                room: "LH-202",
                colorHex: "#00BCD4",
                semesterId: sem.id,
                minAttendanceRequirement: 80
            )
            store.addCourse(course)
            
            let session = ClassSession(
                id: "s-1",
                courseId: course.id,
                dayOfWeek: "MON",
                startTime: "10:00",
                endTime: "11:00",
                room: "LH-202",
                semesterId: sem.id
            )
            store.addClassSession(session)
            store.markAttendance(classId: session.id, courseId: course.id, date: "2026-12-02", status: .present)
            store.addTask(TaskItem(id: "t-1", courseId: course.id, title: "Lab 1", dueDate: "2026-12-10", priority: .high))
            store.addExam(ExamItem(id: "e-1", title: "Midterm", examType: "Midterm", courseId: course.id, examDate: "2026-12-12"))
            store.addHoliday(HolidayItem(id: "h-1", date: "2026-12-25", reason: "Winter Break", isAcademic: true))
            store.setMinAttendanceGoal(85)
            store.setNotificationsEnabled(false)
            theme.setDarkMode(false)
            db.engine.close()
        }
        
        let reopenedDB = try TimetableDatabase(url: url, migrateLegacyJSONIfNeeded: false)
        let reopenedStore = TimetableStore(database: reopenedDB)
        let reopenedTheme = ThemeManager(database: reopenedDB)
        
        XCTAssertEqual(reopenedStore.semesters.count, 1)
        XCTAssertEqual(reopenedStore.semesters.first?.name, "Fall 2026")
        XCTAssertEqual(reopenedStore.courses.count, 1)
        XCTAssertEqual(reopenedStore.courses.first?.minAttendanceRequirement, 80)
        XCTAssertEqual(reopenedStore.classes.count, 1)
        XCTAssertEqual(reopenedStore.classes.first?.dayOfWeek, "monday")
        XCTAssertEqual(reopenedStore.attendances.count, 1)
        XCTAssertEqual(reopenedStore.attendances.first?.status, .present)
        XCTAssertEqual(reopenedStore.tasks.count, 1)
        XCTAssertEqual(reopenedStore.exams.count, 1)
        XCTAssertEqual(reopenedStore.holidays.count, 1)
        XCTAssertEqual(reopenedStore.minAttendanceGoal, 85)
        XCTAssertFalse(reopenedStore.notificationsEnabled)
        XCTAssertFalse(reopenedTheme.isDarkMode)
        XCTAssertTrue(reopenedStore.recentRooms.contains("LH-202"))
    }
    
    func testForeignKeyCascadesAndSetNullBehavior() throws {
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)
        
        let sem = SemesterItem(id: "sem-1", name: "Sem 1", startDate: "2026-08-01", endDate: "2026-12-15", isActive: true)
        store.addSemester(sem)
        
        let course = Course(id: "c-1", name: "Databases", shortName: "CS-340", professor: "Codd", room: "R1", colorHex: "#FF0000", semesterId: sem.id)
        store.addCourse(course)
        
        let session1 = ClassSession(id: "s-1", courseId: course.id, dayOfWeek: "monday", startTime: "09:00", endTime: "10:00", semesterId: sem.id)
        let session2 = ClassSession(id: "s-2", courseId: course.id, dayOfWeek: "wednesday", startTime: "09:00", endTime: "10:00", semesterId: sem.id)
        store.addClassSession(session1)
        store.addClassSession(session2)
        
        store.markAttendance(classId: session1.id, courseId: course.id, date: "2026-12-01", status: .present)
        store.markAttendance(classId: session2.id, courseId: course.id, date: "2026-12-02", status: .absent)
        store.logManualAttendance(courseId: course.id, date: "2026-12-02", status: .present)
        
        store.addAttachment(CourseAttachment(id: "att-file-1", courseId: course.id, fileName: "syllabus.pdf", localPath: "/tmp/nonexistent.pdf", fileType: "pdf"))
        store.addTask(TaskItem(id: "t-1", courseId: course.id, title: "Normalization Homework"))
        store.addExam(ExamItem(id: "e-1", title: "Final Exam", courseId: course.id, examDate: "2026-12-15", semesterId: sem.id))
        
        store.deleteClassSession(id: session1.id)
        XCTAssertEqual(store.attendances.count, 2)
        XCTAssertFalse(store.attendances.contains(where: { $0.classId == session1.id }))
        
        store.deleteCourse(id: course.id)
        XCTAssertTrue(store.courses.isEmpty)
        XCTAssertTrue(store.classes.isEmpty)
        XCTAssertTrue(store.attendances.isEmpty)
        XCTAssertTrue(store.attachments.isEmpty)
        XCTAssertEqual(store.tasks.count, 1)
        XCTAssertNil(store.tasks.first?.courseId)
        XCTAssertEqual(store.exams.count, 1)
        XCTAssertNil(store.exams.first?.courseId)
    }
    
    func testAttendanceUpsertManualIsolationAndBunkMath() throws {
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)
        
        let sem = SemesterItem(id: "sem-1", name: "Sem 1", startDate: "2026-08-01", endDate: "2026-12-15", isActive: true)
        store.addSemester(sem)
        
        let c1 = Course(id: "c-1", name: "AI", shortName: "CS-305", professor: "Varun", room: "A1", colorHex: "#00BFA5", semesterId: sem.id)
        let c2 = Course(id: "c-2", name: "Algorithms", shortName: "CS-212", professor: "Gaurav", room: "A2", colorHex: "#00BCD4", semesterId: sem.id)
        store.addCourse(c1)
        store.addCourse(c2)
        
        XCTAssertEqual(store.attendancePercentage(for: c1.id), 100.0)
        
        store.markAttendance(classId: "manual", courseId: c1.id, date: "2026-12-02", status: .present)
        store.markAttendance(classId: "manual", courseId: c2.id, date: "2026-12-02", status: .absent)
        
        XCTAssertEqual(store.attendanceRecords(for: c1.id).count, 1)
        XCTAssertEqual(store.attendanceRecords(for: c1.id).first?.status, .present)
        XCTAssertEqual(store.attendanceRecords(for: c2.id).count, 1)
        XCTAssertEqual(store.attendanceRecords(for: c2.id).first?.status, .absent)
        
        store.logManualAttendance(courseId: c1.id, date: "2026-12-03", status: .present)
        store.logManualAttendance(courseId: c1.id, date: "2026-12-04", status: .present)
        store.logManualAttendance(courseId: c1.id, date: "2026-12-05", status: .present)
        
        let breakdown = store.attendanceBreakdown(for: c1.id)
        XCTAssertEqual(breakdown.attended, 4)
        XCTAssertEqual(breakdown.missed, 0)
        XCTAssertEqual(breakdown.totalHeld, 4)
        
        let forecast = store.bunkForecast(for: c1.id)
        XCTAssertTrue(forecast.canBunk)
        XCTAssertEqual(forecast.count, 1)
        
        // Adding an academic holiday clears attendance on that date
        store.addHoliday(HolidayItem(id: "hol-dec2", date: "2026-12-02", reason: "Founders Day", isAcademic: true))
        XCTAssertTrue(store.isAcademicHoliday(date: "2026-12-02"))
        XCTAssertNil(store.attendanceRecord(for: "manual", courseId: c2.id, date: "2026-12-02"))
    }
    
    func testActiveSemesterScopingAndClashDetection() throws {
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)
        
        let sem1 = SemesterItem(id: "sem-1", name: "Sem 1", startDate: "2026-01-01", endDate: "2026-05-01", isActive: true)
        let sem2 = SemesterItem(id: "sem-2", name: "Sem 2", startDate: "2026-08-01", endDate: "2026-12-15", isActive: false)
        store.addSemester(sem1)
        store.addSemester(sem2)
        
        let c1 = Course(id: "c-1", name: "Sem 1 Course", shortName: "S1", professor: "P1", room: "R1", colorHex: "#FF0000", semesterId: sem1.id)
        let c2 = Course(id: "c-2", name: "Sem 2 Course", shortName: "S2", professor: "P2", room: "R2", colorHex: "#00FF00", semesterId: sem2.id)
        store.addCourse(c1)
        store.addCourse(c2)
        
        let s1 = ClassSession(id: "s-1", courseId: c1.id, dayOfWeek: "monday", startTime: "09:00", endTime: "10:00", semesterId: sem1.id)
        let s2 = ClassSession(id: "s-2", courseId: c2.id, dayOfWeek: "monday", startTime: "09:30", endTime: "10:30", semesterId: sem2.id)
        store.addClassSession(s1)
        store.addClassSession(s2)
        
        XCTAssertEqual(store.courses.map(\.id), ["c-1"])
        XCTAssertEqual(store.classes.map(\.id), ["s-1"])
        
        XCTAssertEqual(store.checkClash(dayOfWeek: "MON", startTime: "09:30", endTime: "10:30", semesterId: sem1.id)?.id, s1.id)
        XCTAssertNil(store.checkClash(dayOfWeek: "MON", startTime: "10:00", endTime: "11:00", semesterId: sem1.id))
        
        store.setActiveSemester(id: sem2.id)
        XCTAssertEqual(store.activeSemester()?.id, sem2.id)
        XCTAssertEqual(store.courses.map(\.id), ["c-2"])
        XCTAssertEqual(store.classes.map(\.id), ["s-2"])
    }
    
    func testClearAllDataDoesNotReseedOnRelaunch() throws {
        let url = makeTempDBURL()
        defer { try? FileManager.default.removeItem(at: url.deletingLastPathComponent()) }
        
        do {
            let db = try TimetableDatabase(url: url, migrateLegacyJSONIfNeeded: true)
            try db.seedDemoData()
            let store = TimetableStore(database: db)
            XCTAssertFalse(store.courses.isEmpty)
            
            store.clearAllData()
            XCTAssertTrue(store.courses.isEmpty)
            XCTAssertTrue(store.semesters.isEmpty)
            db.engine.close()
        }
        
        let reopened = try TimetableDatabase(url: url, migrateLegacyJSONIfNeeded: true)
        let store2 = TimetableStore(database: reopened)
        XCTAssertTrue(store2.courses.isEmpty)
        XCTAssertTrue(store2.semesters.isEmpty)
    }
    
    func testLegacyJSONMigrationAndUnifiedBackupFormats() throws {
        let db = try TimetableDatabase(inMemory: true)
        
        let snapshot = DatabaseSnapshot(
            semesters: [SemesterItem(id: "legacy-sem", name: "Legacy Sem", startDate: "2026-08-01", endDate: "2026-12-15", isActive: true)],
            courses: [Course(id: "legacy-c", name: "Compiler Design", shortName: "CS-310", professor: "Aho", room: "C1", colorHex: "#ABCDEF", semesterId: "legacy-sem")],
            classes: [ClassSession(id: "legacy-s", courseId: "legacy-c", dayOfWeek: "tuesday", startTime: "11:00", endTime: "12:00", semesterId: "legacy-sem")],
            attendances: [],
            tasks: [],
            exams: [],
            holidays: [],
            minAttendanceGoal: 80
        )
        let legacyData = try JSONEncoder().encode(snapshot)
        let migrated = try db.migrateLegacyJSONSnapshot(fromLegacyData: legacyData)
        XCTAssertTrue(migrated)
        XCTAssertEqual(try db.courseDao.getAll().first?.name, "Compiler Design")
        XCTAssertEqual(try db.settingsDao.getInt(SettingsDao.Keys.minAttendanceGoal, default: 75), 80)
        
        let store = TimetableStore(database: db)
        let exported = store.exportJSON()
        store.clearAllData()
        XCTAssertTrue(store.courses.isEmpty)
        
        XCTAssertTrue(store.importJSON(exported))
        XCTAssertEqual(store.courses.first?.name, "Compiler Design")
        XCTAssertEqual(store.classes.count, 1)
        
        // Android UnifiedBackupPayload with SHA-256 verification
        let androidDataObject: [String: Any] = [
            "sem": [["id": "a-sem", "name": "Android Sem", "startDate": "2026-08-01", "endDate": "2026-12-15", "isActive": true]],
            "crs": [["id": "a-crs", "name": "Distributed Systems", "shortName": "CS-401", "professor": "Tanenbaum", "credits": 4, "room": "D1", "color": "#112233", "semesterId": "a-sem"]],
            "cls": [],
            "att": [],
            "tsk": []
        ]
        let canonical = TimetableDatabase.canonicalJSONString(androidDataObject)
        let checksum = TimetableDatabase.sha256Hex(canonical)
        let validPayload: [String: Any] = [
            "metadata": ["schemaVersion": "1.0", "appVersion": "1.0.0", "exportedAt": 1700000000],
            "checksum": checksum,
            "data": androidDataObject
        ]
        let validJson = String(data: try JSONSerialization.data(withJSONObject: validPayload), encoding: .utf8)!
        XCTAssertTrue(store.importJSON(validJson))
        XCTAssertEqual(store.courses.first?.name, "Distributed Systems")
        XCTAssertEqual(store.courses.first?.colorHex, "#112233")
        
        let tamperedPayload: [String: Any] = [
            "metadata": ["schemaVersion": "1.0", "appVersion": "1.0.0", "exportedAt": 1700000000],
            "checksum": "0000deadbeef",
            "data": androidDataObject
        ]
        let tamperedJson = String(data: try JSONSerialization.data(withJSONObject: tamperedPayload), encoding: .utf8)!
        XCTAssertFalse(store.importJSON(tamperedJson))
        
        // Android V2 QR array format
        let v2Payload = ##"{"v":2,"s":["Shared Sem","2026-08-01","2026-12-15"],"c":[["Quantum Computing","QC-101","Feynman",3,"Q1","#9933FF"]],"cl":[[0,"friday","15:00","16:00","Q1"]]}"##
        XCTAssertTrue(store.importJSON(v2Payload))
        XCTAssertEqual(store.activeSemester()?.name, "Shared Sem")
        XCTAssertEqual(store.courses.first?.shortName, "QC-101")
    }
    
    func testSQLiteSearchTaskToggleAndICSExport() throws {
        let db = try TimetableDatabase(inMemory: true)
        try db.seedDemoData()
        let store = TimetableStore(database: db)
        
        let aiResults = store.search(query: "Artificial")
        XCTAssertEqual(aiResults.courses.count, 1)
        XCTAssertFalse(aiResults.classes.isEmpty)
        
        guard let firstTask = store.tasks.first else {
            return XCTFail("Expected seeded tasks")
        }
        let originalStatus = firstTask.status
        store.toggleTask(id: firstTask.id)
        let updated = try db.taskDao.getById(firstTask.id)
        XCTAssertNotEqual(updated?.status, originalStatus)
        
        let ics = store.exportICS()
        XCTAssertTrue(ics.contains("BEGIN:VCALENDAR"))
        XCTAssertTrue(ics.contains("CS-305: Artificial Intelligence"))
        XCTAssertTrue(ics.contains("Holiday: Christmas Holiday"))
    }
    
    func testShiftClassSessionRestoreAndSameDayAttendancePreservation() throws {
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)
        
        let sem = SemesterItem(id: "sem-1", name: "Fall", startDate: "2026-08-01", endDate: "2026-12-30", isActive: true)
        store.addSemester(sem)
        
        let course = Course(id: "c-shift", name: "Compilers", shortName: "CS-320", professor: "Aho", room: "A10", colorHex: "#8B5CF6", semesterId: sem.id)
        let otherCourse = Course(id: "c-other", name: "Networks", shortName: "CS-330", professor: "Kurose", room: "B10", colorHex: "#06B6D4", semesterId: sem.id)
        store.addCourse(course)
        store.addCourse(otherCourse)
        
        let mondaySession = ClassSession(id: "s-mon", courseId: course.id, dayOfWeek: "monday", startTime: "09:00", endTime: "09:50", room: "A10", semesterId: sem.id)
        let wednesdaySession = ClassSession(id: "s-wed", courseId: otherCourse.id, dayOfWeek: "wednesday", startTime: "14:00", endTime: "15:00", room: "B10", semesterId: sem.id)
        store.addClassSession(mondaySession)
        store.addClassSession(wednesdaySession)
        
        let monDate = ClassSession.parseDate("2026-11-30")!
        let wedDate = ClassSession.parseDate("2026-12-02")!
        let friDate = ClassSession.parseDate("2026-12-04")!
        
        // Cross-day shift Monday -> Wednesday
        store.shiftClassSession(
            session: mondaySession,
            originalDate: monDate,
            newDate: wedDate,
            startTime: "14:30",
            endTime: "15:30",
            room: "B22"
        )
        
        XCTAssertTrue(store.sessions(forDate: monDate).isEmpty)
        XCTAssertEqual(store.shiftedAwayRecords(forDate: monDate).count, 1)
        XCTAssertEqual(store.sessions(forDate: wedDate).map(\.id).sorted(), ["s-mon", "s-wed"])
        XCTAssertEqual(store.checkDateClash(date: wedDate, startTime: "14:00", endTime: "15:00", excludeClassId: "s-mon")?.id, "s-wed")
        XCTAssertTrue(store.recentRooms.contains("B22"))
        
        // Re-shift Wednesday shifted-in session -> Friday
        store.shiftClassSession(
            session: mondaySession,
            originalDate: wedDate,
            newDate: friDate,
            startTime: "11:00",
            endTime: "12:00",
            room: "C05"
        )
        XCTAssertEqual(store.sessions(forDate: wedDate).map(\.id), ["s-wed"])
        XCTAssertEqual(store.sessions(forDate: friDate).first?.room, "C05")
        XCTAssertEqual(store.shiftInRecord(for: mondaySession.id, onDate: "2026-12-04")?.date, "2026-11-30")
        
        // Marking cancelled/present on Friday shifted-in slot works independently
        store.markAttendance(classId: mondaySession.id, courseId: course.id, date: "2026-12-04", status: .cancelled)
        XCTAssertEqual(store.attendanceRecord(for: mondaySession.id, courseId: course.id, date: "2026-12-04")?.status, .cancelled)
        
        // Restore original slot removes shift record
        store.restoreShift(classId: mondaySession.id, courseId: course.id, onDate: friDate)
        XCTAssertTrue(store.sessions(forDate: friDate).isEmpty)
        XCTAssertEqual(store.sessions(forDate: monDate).map(\.id), ["s-mon"])
        
        // Same-day shift preserves shifted time even after marking present
        store.shiftClassSession(
            session: mondaySession,
            originalDate: monDate,
            newDate: monDate,
            startTime: "16:00",
            endTime: "16:50",
            room: "A19"
        )
        store.markAttendance(classId: mondaySession.id, courseId: course.id, date: "2026-11-30", status: .present)
        let sameDaySessions = store.sessions(forDate: monDate)
        XCTAssertEqual(sameDaySessions.count, 1)
        XCTAssertEqual(sameDaySessions.first?.startTime, "16:00")
        XCTAssertEqual(sameDaySessions.first?.room, "A19")
        XCTAssertEqual(store.attendanceRecord(for: mondaySession.id, courseId: course.id, date: "2026-11-30")?.status, .present)
    }
    
    func testNotificationPlannerRespectsBuffersHolidaysCancelledAndDigest() throws {
        let cal = Calendar(identifier: .gregorian)
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)
        
        let sem = SemesterItem(id: "sem-notif", name: "Fall 2026", startDate: "2026-08-01", endDate: "2026-12-31", isActive: true)
        store.addSemester(sem)
        
        let course = Course(id: "c-algo", name: "Design of Algorithms", shortName: "CS-212", professor: "Gaurav Sood", room: "A13-1A", colorHex: "#38BDF8", semesterId: sem.id)
        store.addCourse(course)
        
        // 2026-12-07 is Monday, 2026-12-08 is Tuesday, 2026-12-09 is Wednesday
        let monSession = ClassSession(id: "s-mon-algo", courseId: course.id, dayOfWeek: "monday", startTime: "08:00", endTime: "08:50", room: "A13-1A", semesterId: sem.id)
        let tueSession = ClassSession(id: "s-tue-algo", courseId: course.id, dayOfWeek: "tuesday", startTime: "10:00", endTime: "10:50", room: "A13-1A", semesterId: sem.id)
        let wedSession = ClassSession(id: "s-wed-algo", courseId: course.id, dayOfWeek: "wednesday", startTime: "14:00", endTime: "14:50", room: "A13-1A", semesterId: sem.id)
        store.addClassSession(monSession)
        store.addClassSession(tueSession)
        store.addClassSession(wedSession)
        
        // Tuesday is an academic holiday; Wednesday session is cancelled
        store.addHoliday(HolidayItem(id: "hol-tue", date: "2026-12-08", reason: "Founder's Day", isAcademic: true))
        store.markAttendance(classId: wedSession.id, courseId: course.id, date: "2026-12-09", status: .cancelled)
        
        // Task due on Monday 18:00 + Exam on Thursday 10:00 AM
        store.addTask(TaskItem(id: "t-dp", courseId: course.id, title: "DP Assignment", dueDate: "2026-12-07", dueTime: "18:00", priority: .high))
        store.addExam(ExamItem(id: "ex-mid", title: "Midterm", examType: "Midterm", courseId: course.id, examDate: "2026-12-10", examTime: "10:00 AM", location: "Hall 1", semesterId: sem.id, reminderMinutesBefore: 60))
        
        var anchorComps = DateComponents(year: 2026, month: 12, day: 7, hour: 6, minute: 0)
        let now = cal.date(from: anchorComps)!
        let todayStart = cal.startOfDay(for: now)
        let days = (0..<7).compactMap { offset -> (date: Date, sessions: [ClassSession])? in
            guard let d = cal.date(byAdding: .day, value: offset, to: todayStart) else { return nil }
            return (d, store.sessions(forDate: d))
        }
        
        let config = NotificationScheduleConfig(
            notificationsEnabled: true,
            classReminderBuffer: 15,
            taskReminderEnabled: true,
            taskReminderBuffer: 30,
            examReminderEnabled: true,
            dailyDigestEnabled: true,
            dailyDigestHour: 7,
            dailyDigestMinute: 30
        )
        
        let items = NotificationManager.planNotifications(
            daysWithSessions: days,
            courses: store.courses,
            tasks: store.tasks,
            exams: store.exams,
            holidays: store.holidays,
            attendances: store.attendances,
            config: config,
            now: now,
            calendar: cal
        )
        
        let monReminder = items.first(where: { $0.identifier == "cf_class_s-mon-algo_2026-12-07" })
        XCTAssertNotNil(monReminder)
        XCTAssertEqual(monReminder?.title, "CS-212 starts in 15m")
        XCTAssertEqual(cal.component(.hour, from: monReminder!.fireDate), 7)
        XCTAssertEqual(cal.component(.minute, from: monReminder!.fireDate), 45)
        
        // Holiday Tuesday and Cancelled Wednesday must be skipped for class alerts
        XCTAssertNil(items.first(where: { $0.identifier == "cf_class_s-tue-algo_2026-12-08" }))
        XCTAssertNil(items.first(where: { $0.identifier == "cf_class_s-wed-algo_2026-12-09" }))
        
        // Tuesday digest reflects Founder's Day holiday
        let tueDigest = items.first(where: { $0.identifier == "cf_digest_2026-12-08" })
        XCTAssertEqual(tueDigest?.subtitle, "Founder's Day")
        
        // Task & Exam alerts present with exact buffers
        let taskReminder = items.first(where: { $0.identifier == "cf_task_t-dp" })
        XCTAssertEqual(cal.component(.hour, from: taskReminder!.fireDate), 17)
        XCTAssertEqual(cal.component(.minute, from: taskReminder!.fireDate), 30)
        
        let examReminder = items.first(where: { $0.identifier == "cf_exam_ex-mid" })
        XCTAssertEqual(cal.component(.hour, from: examReminder!.fireDate), 9)
        XCTAssertEqual(cal.component(.minute, from: examReminder!.fireDate), 0)
        
        // Disabling class notifications removes class items while keeping task/digest items
        var disabledClasses = config
        disabledClasses.notificationsEnabled = false
        let withoutClasses = NotificationManager.planNotifications(
            daysWithSessions: days,
            courses: store.courses,
            tasks: store.tasks,
            exams: store.exams,
            holidays: store.holidays,
            attendances: store.attendances,
            config: disabledClasses,
            now: now,
            calendar: cal
        )
        XCTAssertFalse(withoutClasses.contains(where: { $0.identifier.hasPrefix("cf_class_") }))
        XCTAssertTrue(withoutClasses.contains(where: { $0.identifier == "cf_task_t-dp" }))
    }
    
    func testNotificationPreferencesPersistenceAndWidgetSnapshot() throws {
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)
        
        store.setNotificationsEnabled(false)
        store.setClassReminderBuffer(30)
        store.setTaskReminderEnabled(false)
        store.setTaskReminderBuffer(120)
        store.setExamReminderEnabled(false)
        store.setDailyDigestEnabled(false)
        store.setDailyDigestTime(hour: 8, minute: 15)
        
        let reloaded = TimetableStore(database: db)
        XCTAssertFalse(reloaded.notificationsEnabled)
        XCTAssertEqual(reloaded.classReminderBuffer, 30)
        XCTAssertFalse(reloaded.taskReminderEnabled)
        XCTAssertEqual(reloaded.taskReminderBuffer, 120)
        XCTAssertFalse(reloaded.examReminderEnabled)
        XCTAssertFalse(reloaded.dailyDigestEnabled)
        XCTAssertEqual(reloaded.dailyDigestHour, 8)
        XCTAssertEqual(reloaded.dailyDigestMinute, 15)
        
        try db.seedDemoData()
        reloaded.reloadFromDatabase()
        let monday = ClassSession.parseDate("2026-11-30")!
        let snapshot = reloaded.buildWidgetSnapshot(for: monday)
        XCTAssertFalse(snapshot.todayClasses.isEmpty)
        XCTAssertFalse(snapshot.pendingTasks.isEmpty)
        
        WidgetSnapshotStore.save(snapshot, reloadTimelines: false)
        let loaded = WidgetSnapshotStore.load()
        XCTAssertEqual(loaded?.semesterName, snapshot.semesterName)
        XCTAssertEqual(loaded?.todayClasses.count, snapshot.todayClasses.count)
        let tuesday = ClassSession.parseDate("2026-12-01")!
        XCTAssertFalse(snapshot.schedule(for: tuesday).classes.isEmpty)
    }

    func testDuplicateHolidaySafetyAndUniqueDateEnforcement() throws {
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)

        store.addHoliday(HolidayItem(id: "hol-a", date: "2026-12-18", reason: "Old Holiday", isAcademic: false))
        store.addHoliday(HolidayItem(id: "hol-b", date: "2026-12-18", reason: "Convocation Break", isAcademic: true))

        let persisted = try db.holidayDao.getByDate("2026-12-18")
        XCTAssertEqual(persisted.count, 1)
        XCTAssertEqual(persisted.first?.reason, "Convocation Break")
        XCTAssertEqual(persisted.first?.isAcademic, true)

        // Direct planner call with duplicate dates must never crash and prefers academic holiday
        let cal = Calendar(identifier: .gregorian)
        let dec18 = ClassSession.parseDate("2026-12-18")!
        let sem = SemesterItem(id: "s-hol", name: "Fall", startDate: "2026-08-01", endDate: "2026-12-31", isActive: true)
        let course = Course(id: "c-hol", name: "Math", shortName: "MA-101", professor: "Euler", room: "L1", colorHex: "#0088FF", semesterId: sem.id)
        let friSession = ClassSession(id: "cls-hol", courseId: course.id, dayOfWeek: "friday", startTime: "09:00", endTime: "10:00", semesterId: sem.id)
        let items = NotificationManager.planNotifications(
            daysWithSessions: [(dec18, [friSession])],
            courses: [course],
            tasks: [],
            exams: [],
            holidays: [
                HolidayItem(id: "d1", date: "2026-12-18", reason: "Event", isAcademic: false),
                HolidayItem(id: "d2", date: "2026-12-18", reason: "Campus Holiday", isAcademic: true)
            ],
            attendances: [],
            config: NotificationScheduleConfig(),
            now: cal.date(byAdding: .hour, value: 6, to: cal.startOfDay(for: dec18))!,
            calendar: cal
        )
        XCTAssertFalse(items.contains(where: { $0.identifier.hasPrefix("cf_class_") }))
    }

    func testTaskSemesterScopingAndTimelineSortingByTime() throws {
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)

        let sem1 = SemesterItem(id: "sem-1", name: "Sem 1", startDate: "2026-01-01", endDate: "2026-05-01", isActive: false)
        let sem2 = SemesterItem(id: "sem-2", name: "Sem 2", startDate: "2026-08-01", endDate: "2026-12-20", isActive: true)
        store.addSemester(sem1)
        store.addSemester(sem2)

        let c1 = Course(id: "c-1", name: "Old Course", shortName: "OC-1", professor: "A", room: "R1", colorHex: "#FF0000", semesterId: sem1.id)
        let c2 = Course(id: "c-2", name: "Active Course", shortName: "AC-2", professor: "B", room: "R2", colorHex: "#00FF00", semesterId: sem2.id)
        store.addCourse(c1)
        store.addCourse(c2)

        store.addTask(TaskItem(id: "t-old", courseId: c1.id, title: "Old Sem Task", dueDate: "2026-12-03", dueTime: "10:00"))
        store.addTask(TaskItem(id: "t-late", courseId: c2.id, title: "Late Task", dueDate: "2026-12-03", dueTime: "19:30"))
        store.addTask(TaskItem(id: "t-early", courseId: c2.id, title: "Early Task", dueDate: "2026-12-03", dueTime: "11:15"))
        store.addTask(TaskItem(id: "t-any", courseId: c2.id, title: "Untimed Task", dueDate: "2026-12-03", dueTime: nil))

        store.addExam(ExamItem(id: "ex-afternoon", title: "Lab Quiz", examType: "Quiz", courseId: c2.id, examDate: "2026-12-03", examTime: "02:30 PM", semesterId: sem2.id))
        store.addExam(ExamItem(id: "ex-morning", title: "Midterm", examType: "Midterm", courseId: c2.id, examDate: "2026-12-03", examTime: "09:30 AM", semesterId: sem2.id))

        let dec3 = ClassSession.parseDate("2026-12-03")!
        let dayTasks = store.tasks(forDate: dec3)
        XCTAssertEqual(dayTasks.map(\.id), ["t-early", "t-late", "t-any"])

        let dayExams = store.exams(forDate: dec3)
        XCTAssertEqual(dayExams.map(\.id), ["ex-morning", "ex-afternoon"])

        store.setActiveSemester(id: sem1.id)
        XCTAssertEqual(store.tasks.map(\.id), ["t-old"])
    }

    func testGeminiKeyNotStoredInSQLiteAndMigratedCleanly() throws {
        let originalKey = KeychainStore.getString(forKey: SettingsDao.Keys.geminiApiKey)
        KeychainStore.remove(forKey: SettingsDao.Keys.geminiApiKey)
        defer {
            if let originalKey, !originalKey.isEmpty {
                KeychainStore.setString(originalKey, forKey: SettingsDao.Keys.geminiApiKey)
            } else {
                KeychainStore.remove(forKey: SettingsDao.Keys.geminiApiKey)
            }
        }

        let db = try TimetableDatabase(inMemory: true)
        try db.settingsDao.setString(SettingsDao.Keys.geminiApiKey, value: "legacy-secret-123")
        let store = TimetableStore(database: db)

        XCTAssertEqual(store.geminiApiKey, "legacy-secret-123")
        XCTAssertNil(try db.settingsDao.getString(SettingsDao.Keys.geminiApiKey))

        store.setGeminiApiKey("updated-key-456")
        XCTAssertEqual(store.geminiApiKey, "updated-key-456")
        XCTAssertNil(try db.settingsDao.getString(SettingsDao.Keys.geminiApiKey))

        store.setGeminiApiKey(nil)
        XCTAssertNil(store.geminiApiKey)
    }

    func testICSExportEscapesFieldsAlignsWeekdayAndIncludesExdates() throws {
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)

        // 2026-08-01 is Saturday; Monday session must start on 2026-08-03, not 2026-08-01
        let sem = SemesterItem(id: "sem-ics", name: "Fall 2026", startDate: "2026-08-01", endDate: "2026-12-20", isActive: true)
        store.addSemester(sem)
        let course = Course(id: "c-ics", name: "Systems, C++ & OS; Lab", shortName: "CS-301", professor: "Dr. Smith, PhD", room: "Room A, 101", colorHex: "#0088FF", semesterId: sem.id)
        store.addCourse(course)
        let monBiWeekly = ClassSession(id: "s-ics", courseId: course.id, dayOfWeek: "monday", startTime: "09:00", endTime: "10:00", room: "Room A, 101", semesterId: sem.id, repeatMode: "bi-weekly")
        store.addClassSession(monBiWeekly)
        store.addHoliday(HolidayItem(id: "h-ics", date: "2026-10-05", reason: "Fall Break", isAcademic: true))

        let ics = store.exportICS()
        XCTAssertTrue(ics.contains("DTSTART;TZID="))
        XCTAssertTrue(ics.contains(":20260803T090000"))
        XCTAssertFalse(ics.contains(":20260801T090000"))
        XCTAssertTrue(ics.contains("RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO;UNTIL=20261220T235959Z"))
        XCTAssertTrue(ics.contains("EXDATE;TZID="))
        XCTAssertTrue(ics.contains(":20261005T090000"))
        XCTAssertTrue(ics.contains("Systems\\, C++ & OS\\; Lab"))
        XCTAssertTrue(ics.contains("Room A\\, 101"))
    }

    func testLargeCompressedCF1ImportUsesStreamingGunzip() throws {
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)

        // Build >80KB highly repetitive valid DatabaseSnapshot JSON (>10x compression ratio)
        let sem = SemesterItem(id: "sem-big", name: "Big Sem", startDate: "2026-08-01", endDate: "2026-12-20", isActive: true)
        let repeatedCourse = Course(
            id: "c-big",
            name: String(repeating: "Artificial Intelligence ", count: 25),
            shortName: "CS-305",
            professor: "Varun Dutt",
            room: "A13-1A",
            colorHex: "#00BFA5",
            semesterId: sem.id
        )
        let tasks = (0..<600).map { idx in
            TaskItem(id: "t-big-\(idx)", courseId: repeatedCourse.id, semesterId: sem.id, title: "Repeated Study Module Check \(idx % 3)")
        }
        let snapshot = DatabaseSnapshot(
            semesters: [sem],
            courses: [repeatedCourse],
            classes: [],
            attendances: [],
            tasks: tasks,
            exams: [],
            holidays: []
        )
        let jsonData = try JSONEncoder().encode(snapshot)
        XCTAssertGreaterThan(jsonData.count, 80_000)

        // Compress raw deflate and wrap in minimal valid RFC 1952 GZIP frame + 8-byte trailer
        let dstCapacity = jsonData.count + 512
        let dst = UnsafeMutablePointer<UInt8>.allocate(capacity: dstCapacity)
        defer { dst.deallocate() }
        let compressedCount = jsonData.withUnsafeBytes { raw -> Int in
            guard let ptr = raw.bindMemory(to: UInt8.self).baseAddress else { return 0 }
            return compression_encode_buffer(dst, dstCapacity, ptr, jsonData.count, nil, COMPRESSION_ZLIB)
        }
        XCTAssertGreaterThan(compressedCount, 0)
        XCTAssertLessThan(compressedCount * 8, jsonData.count) // Would fail fixed 8x buffer!

        var gzip = Data([0x1f, 0x8b, 0x08, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x03])
        gzip.append(dst, count: compressedCount)
        gzip.append(Data(repeating: 0, count: 8))

        let b64url = gzip.base64EncodedString()
            .replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
        let cf1Payload = "CF1:\(b64url)"

        XCTAssertTrue(store.importJSON(cf1Payload))
        XCTAssertEqual(store.tasks.count, 600)
    }

    func testNotificationActionMetadataAndLiveClassPayload() throws {
        let cal = Calendar(identifier: .gregorian)
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)

        let sem = SemesterItem(id: "sem-live", name: "Autumn", startDate: "2026-08-01", endDate: "2026-12-31", isActive: true)
        store.addSemester(sem)
        let c1 = Course(id: "c1", name: "Computational Methods", shortName: "EP-302", professor: "Roy", room: "A17-1C", colorHex: "#E91E63", semesterId: sem.id)
        let c2 = Course(id: "c2", name: "Design of Algorithms", shortName: "CS-212", professor: "Sood", room: "A13-1A", colorHex: "#00BCD4", semesterId: sem.id)
        store.addCourse(c1)
        store.addCourse(c2)

        let s1 = ClassSession(id: "s1", courseId: c1.id, dayOfWeek: "monday", startTime: "08:00", endTime: "08:50", room: "A17-1C", semesterId: sem.id)
        let s2 = ClassSession(id: "s2", courseId: c2.id, dayOfWeek: "monday", startTime: "09:00", endTime: "09:50", room: "A13-1A", semesterId: sem.id)
        store.addClassSession(s1)
        store.addClassSession(s2)

        let morning = cal.date(from: DateComponents(year: 2026, month: 12, day: 7, hour: 7, minute: 0))!
        let planned = NotificationManager.planNotifications(
            daysWithSessions: [(cal.startOfDay(for: morning), [s1, s2])],
            courses: store.courses,
            tasks: [],
            exams: [],
            holidays: [],
            attendances: [],
            config: NotificationScheduleConfig(),
            now: morning,
            calendar: cal
        )
        let firstClassAlert = try XCTUnwrap(planned.first(where: { $0.identifier == "cf_class_s1_2026-12-07" }))
        XCTAssertEqual(firstClassAlert.categoryIdentifier, NotificationManager.classReminderCategoryId)
        XCTAssertEqual(firstClassAlert.userInfo["classId"], "s1")
        XCTAssertEqual(firstClassAlert.userInfo["courseId"], "c1")
        XCTAssertEqual(firstClassAlert.userInfo["date"], "2026-12-07")

        let midLecture = cal.date(from: DateComponents(year: 2026, month: 12, day: 7, hour: 8, minute: 32))!
        let payload = LiveClassActivityManager.computeOngoingPayload(
            now: midLecture,
            semester: sem,
            daySessions: [s1, s2],
            courses: store.courses,
            attendances: [],
            holidays: [],
            calendar: cal
        )
        XCTAssertEqual(payload?.classId, "s1")
        XCTAssertEqual(payload?.courseCode, "EP-302")
        XCTAssertEqual(payload?.nextCourseCode, "CS-212")
        XCTAssertEqual(payload?.nextRoom, "A13-1A")
        XCTAssertEqual(payload?.nextStartTime, "09:00")

        // Cancelled current session hides live payload cleanly
        store.markAttendance(classId: s1.id, courseId: c1.id, date: "2026-12-07", status: .cancelled)
        let cancelledPayload = LiveClassActivityManager.computeOngoingPayload(
            now: midLecture,
            semester: sem,
            daySessions: [s1, s2],
            courses: store.courses,
            attendances: store.attendances,
            holidays: [],
            calendar: cal
        )
        XCTAssertNil(cancelledPayload)
    }

    func testSyllabusTopicsSchemaAndFreeSlotRevisionPlanner() throws {
        let cal = Calendar(identifier: .gregorian)
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)

        let sem = SemesterItem(id: "sem-syl", name: "Autumn", startDate: "2026-08-01", endDate: "2026-12-31", isActive: true)
        store.addSemester(sem)
        let course = Course(id: "c-syl", name: "Design of Algorithms", shortName: "CS-212", professor: "Sood", room: "A13", colorHex: "#00BCD4", semesterId: sem.id)
        store.addCourse(course)

        // Monday 08:00-11:00 occupied; Tuesday 2026-12-08 is an academic holiday
        store.addClassSession(ClassSession(id: "s-m", courseId: course.id, dayOfWeek: "monday", startTime: "08:00", endTime: "11:00", room: "A13", semesterId: sem.id))
        store.addHoliday(HolidayItem(id: "h-t", date: "2026-12-08", reason: "Campus Break", isAcademic: true))

        let exam = ExamItem(id: "ex-algo", title: "Midterm", examType: "Midterm", courseId: course.id, examDate: "2026-12-10", semesterId: sem.id)
        store.addExam(exam)

        store.addSyllabusTopic(SyllabusTopic(id: "top-done", courseId: course.id, unitTitle: "Unit 1", topicTitle: "Asymptotics", isCompleted: true, linkedExamId: exam.id, sortOrder: 0))
        let created = store.saveSyllabusTopics(
            courseId: course.id,
            entries: [
                ("Unit 2", "Dynamic Programming", 45),
                ("Unit 3", "Shortest Paths", 45)
            ],
            linkedExamId: exam.id
        )
        XCTAssertEqual(created.count, 2)
        XCTAssertEqual(store.syllabusCompletion(for: course.id).completed, 1)
        XCTAssertEqual(store.syllabusCompletion(for: course.id).total, 3)

        let morning = cal.date(from: DateComponents(year: 2026, month: 12, day: 7, hour: 7, minute: 0))!
        let planned = store.generateRevisionPlan(forCourseId: course.id, targetExamId: exam.id, now: morning)
        XCTAssertEqual(planned.count, 2)
        XCTAssertFalse(planned.contains(where: { $0.dueDate == "2026-12-08" }))
        if let monTask = planned.first(where: { $0.dueDate == "2026-12-07" }) {
            XCTAssertEqual(monTask.dueTime, "11:00")
        }
    }

    func testLanSyncCryptoRoundTripPairingUriAndAutoBackup() throws {
        let env = LanSyncEnvelope(
            senderDevice: "Pixel 9",
            semestersCount: 1,
            coursesCount: 4,
            classesCount: 10,
            tasksCount: 3,
            examsCount: 2,
            topicsCount: 8,
            backupPayload: "CF1:sample"
        )
        let encoded = try JSONEncoder().encode(env)
        let packet = try LanSyncCrypto.encryptPacket(encoded, syncCode: "482915")
        XCTAssertEqual(String(data: packet.prefix(4), encoding: .utf8), "CFS1")

        let decrypted = try LanSyncCrypto.decryptPacket(packet, syncCode: "482915")
        let decoded = try JSONDecoder().decode(LanSyncEnvelope.self, from: decrypted)
        XCTAssertEqual(decoded, env)

        XCTAssertThrowsError(try LanSyncCrypto.decryptPacket(packet, syncCode: "999999"))

        let uri = LanSyncCrypto.buildPairingURI(host: "192.168.1.42", port: 51423, syncCode: "482915")
        let parsed = LanSyncCrypto.parsePairingURI(uri)
        XCTAssertEqual(parsed?.host, "192.168.1.42")
        XCTAssertEqual(parsed?.port, 51423)
        XCTAssertEqual(parsed?.code, "482915")

        // Verify DatabaseSnapshot syllabusTopics round-trip cleanly
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)
        let sem = SemesterItem(id: "s-bak", name: "Fall", startDate: "2026-08-01", endDate: "2026-12-20", isActive: true)
        let course = Course(id: "c-bak", name: "OS", shortName: "CS-301", professor: "Hopper", room: "L1", colorHex: "#00BCD4", semesterId: sem.id)
        store.addSemester(sem)
        store.addCourse(course)
        _ = store.saveSyllabusTopics(courseId: course.id, entries: [("Unit 1", "Virtual Memory", 45)])

        let json = store.exportJSON()
        XCTAssertTrue(json.contains("Virtual Memory"))
        let cf1 = TimetableQR.compressCF1(json)
        let restoreDB = try TimetableDatabase(inMemory: true)
        try restoreDB.importJSON(cf1)
        let restoredTopics = try restoreDB.syllabusTopicDao.getForCourse(course.id)
        XCTAssertEqual(restoredTopics.map(\.topicTitle), ["Virtual Memory"])
    }
}

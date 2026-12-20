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
        
        // Non-destructive policy: academic holidays preserve existing attendance rows
        // while flagging the date as an academic holiday for display & reminder suppression.
        store.addHoliday(HolidayItem(id: "hol-dec2", date: "2026-12-02", reason: "Founders Day", isAcademic: true))
        XCTAssertTrue(store.isAcademicHoliday(date: "2026-12-02"))
        XCTAssertNotNil(store.attendanceRecord(for: "manual", courseId: c2.id, date: "2026-12-02"))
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
        
        let tmpWidgetDir = FileManager.default.temporaryDirectory.appendingPathComponent("cf_widget_test_\(UUID().uuidString)", isDirectory: true)
        try FileManager.default.createDirectory(at: tmpWidgetDir, withIntermediateDirectories: true)
        let prevOverride = WidgetSnapshotStore.fileURLOverrideForTesting
        WidgetSnapshotStore.fileURLOverrideForTesting = tmpWidgetDir.appendingPathComponent("widget_snapshot.json")
        defer {
            WidgetSnapshotStore.fileURLOverrideForTesting = prevOverride
            try? FileManager.default.removeItem(at: tmpWidgetDir)
        }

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
        store.addHoliday(HolidayItem(id: "hol-c", date: "2026-12-18", reason: "Convocation Break", isAcademic: true))

        let persisted = try db.holidayDao.getByDate("2026-12-18")
        // Schema v5 aligns with Android Room: UNIQUE(date, reason) deduplicates exact duplicates
        // while allowing distinct holiday reasons on the same date.
        XCTAssertEqual(persisted.count, 2)
        XCTAssertTrue(persisted.contains(where: { $0.reason == "Convocation Break" && $0.isAcademic }))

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
        // 2026-08-03 is Monday (week 0); bi-weekly Monday occurs on 2026-10-12 (week 10), not 2026-10-05 (week 9).
        store.addHoliday(HolidayItem(id: "h-ics-even", date: "2026-10-12", reason: "Fall Break", isAcademic: true))
        store.addHoliday(HolidayItem(id: "h-ics-odd", date: "2026-10-05", reason: "Off-Cycle Holiday", isAcademic: true))

        let ics = store.exportICS()
        XCTAssertTrue(ics.contains("DTSTART;TZID="))
        XCTAssertTrue(ics.contains(":20260803T090000"))
        XCTAssertFalse(ics.contains(":20260801T090000"))
        XCTAssertTrue(ics.contains("RRULE:FREQ=WEEKLY;INTERVAL=2;BYDAY=MO;UNTIL=20261220T235959Z"))
        XCTAssertTrue(ics.contains("EXDATE;TZID="))
        XCTAssertTrue(ics.contains(":20261012T090000"))
        XCTAssertFalse(ics.contains("EXDATE;TZID=\(TimeZone.current.identifier):20261005T090000"))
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

        // Produce a valid RFC 1952 GZIP stream (including CRC32 + ISIZE trailer) with >8x compression.
        let gzip = try AutoBackupManager.gzip(jsonData)
        XCTAssertGreaterThan(gzip.count, 18)
        XCTAssertLessThan(gzip.count * 8, jsonData.count) // Would fail fixed 8x buffer!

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

    func testAutoBackupAndUnifiedSnapshotRoundTrip() throws {
        // Verify Unified Backup JSON + CF1 round-trip cleanly (including syllabus topics & control chars)
        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)
        let sem = SemesterItem(id: "s-bak", name: "Fall", startDate: "2026-08-01", endDate: "2026-12-20", isActive: true)
        let course = Course(id: "c-bak", name: "OS\tCore", shortName: "CS-301", professor: "Hopper", room: "L1", colorHex: "#00BCD4", semesterId: sem.id)
        store.addSemester(sem)
        store.addCourse(course)
        _ = store.saveSyllabusTopics(courseId: course.id, entries: [("Unit 1", "Virtual Memory", 45)])

        let json = store.exportJSON()
        XCTAssertTrue(json.contains("Virtual Memory"))
        XCTAssertTrue(json.contains("\"checksum\""))
        let cf1 = try AutoBackupManager.compressCF1(json)
        XCTAssertTrue(cf1.hasPrefix("CF1:"))

        let tmpDir = FileManager.default.temporaryDirectory.appendingPathComponent("cf_autobak_\(UUID().uuidString)", isDirectory: true)
        defer { try? FileManager.default.removeItem(at: tmpDir) }
        let written = try AutoBackupManager.writeSnapshotDetailed(cf1Payload: cf1, customFolderBookmarkBase64: nil, storageDirectory: tmpDir)
        XCTAssertTrue(FileManager.default.fileExists(atPath: written.localURL.path))
        XCTAssertNil(written.mirrorError)

        let restoreDB = try TimetableDatabase(inMemory: true)
        try restoreDB.importJSON(cf1)
        let restoredTopics = try restoreDB.syllabusTopicDao.getForCourse(course.id)
        XCTAssertEqual(restoredTopics.map(\.topicTitle), ["Virtual Memory"])

        // Corrupted CF1 payload must fail explicitly rather than silently falling back
        XCTAssertThrowsError(try restoreDB.importJSON("CF1:not_valid_gzip!!!"))

        // Unknown attendance statuses must return nil from strict parser instead of inflating .present
        XCTAssertNil(AttendanceStatus.fromStrict("unknown_future_status"))
        XCTAssertEqual(AttendanceStatus.fromStrict("present"), .present)

        // Academic holidays must NOT wipe existing attendance records
        let session = ClassSession(id: "cls-hol", courseId: course.id, dayOfWeek: "monday", startTime: "09:00", endTime: "10:00", room: "L1", semesterId: sem.id)
        store.addClassSession(session)
        store.markAttendance(classId: session.id, courseId: course.id, date: "2026-12-07", status: .present)
        store.addHoliday(HolidayItem(id: "hol-1", date: "2026-12-07", reason: "Break", isAcademic: true))
        XCTAssertEqual(store.attendances.count, 1)
    }

    func testNotificationPlannerStopsAfterSemesterEndDate() throws {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(secondsFromGMT: 0)!

        let sem = SemesterItem(id: "sem-end", name: "Fall", startDate: "2026-08-01", endDate: "2026-12-15", isActive: true)
        let course = Course(id: "c1", name: "AI", shortName: "CS-305", professor: "Dutt", room: "A1", colorHex: "#0A84FF", semesterId: sem.id)
        let session = ClassSession(id: "s1", courseId: course.id, dayOfWeek: "monday", startTime: "09:00", endTime: "10:00", room: "A1", semesterId: sem.id)
        let courseTask = TaskItem(id: "t-crs", courseId: course.id, title: "Ended Sem Task", dueDate: "2026-12-19", dueTime: "15:00", priority: .high)
        let standaloneTask = TaskItem(id: "t-free", courseId: nil, title: "Personal Task", dueDate: "2026-12-19", dueTime: "12:00", priority: .medium)
        let endedSemExam = ExamItem(id: "e-end", title: "Makeup Quiz", examType: "Quiz", courseId: course.id, examDate: "2026-12-20", examTime: "10:00", semesterId: sem.id)

        // Dec 17 is AFTER sem.endDate (Dec 15)
        let afterEnd = cal.date(from: DateComponents(year: 2026, month: 12, day: 17, hour: 6, minute: 0))!
        let days = (0..<7).compactMap { offset -> (date: Date, sessions: [ClassSession])? in
            guard let d = cal.date(byAdding: .day, value: offset, to: afterEnd) else { return nil }
            return (d, [session])
        }

        let config = NotificationScheduleConfig(
            notificationsEnabled: true,
            classReminderBuffer: 10,
            taskReminderEnabled: true,
            taskReminderBuffer: 30,
            examReminderEnabled: true,
            dailyDigestEnabled: true,
            dailyDigestHour: 7,
            dailyDigestMinute: 30
        )

        let planned = NotificationManager.planNotifications(
            daysWithSessions: days,
            courses: [course],
            tasks: [courseTask, standaloneTask],
            exams: [endedSemExam],
            holidays: [],
            attendances: [],
            config: config,
            activeSemester: sem,
            now: afterEnd,
            calendar: cal
        )

        XCTAssertFalse(planned.contains { $0.identifier.hasPrefix("cf_class_") })
        XCTAssertFalse(planned.contains { $0.identifier.hasPrefix("cf_digest_") })
        XCTAssertFalse(planned.contains { $0.identifier.hasPrefix("cf_exam_") })
        XCTAssertFalse(planned.contains { $0.identifier == "cf_task_t-crs" })
        XCTAssertEqual(planned.map(\.identifier), ["cf_task_t-free"])
    }

    func testSchemaV4MigrationAndDeletedSemesterIsolation() throws {
        let url = makeTempDBURL(name: "v4_migration_\(UUID().uuidString)")
        defer { try? FileManager.default.removeItem(at: url.deletingLastPathComponent()) }

        // Seed a legacy schema v3 database with duplicate attendance and numeric epoch timestamps
        do {
            let engine = try SQLiteEngine(path: url.path)
            // Migrate step-by-step up to v3 then simulate pre-v4 dirty state
            try TimetableSchema.migrate(engine: engine)
            try engine.execute("DROP INDEX IF EXISTS idx_attendance_class_date;")
            try engine.setSchemaVersion(3)

            try engine.execute("INSERT INTO semesters (id, name, startDate, endDate, isActive) VALUES ('sem-a', 'Fall', '2026-08-01', '2026-12-20', 1);")
            try engine.execute("INSERT INTO courses (id, name, shortName, semesterId) VALUES ('c-a', 'Physics', 'PH-101', 'sem-a');")
            try engine.execute("INSERT INTO classes (id, courseId, dayOfWeek, startTime, endTime, semesterId) VALUES ('s-a', 'c-a', 'monday', '09:00', '10:00', 'sem-a');")
            try engine.execute("INSERT INTO attendance (id, classId, courseId, date, status, markedAt) VALUES ('att-old', 's-a', 'c-a', '2026-12-07', 'absent', '1733560000000');")
            try engine.execute("INSERT INTO attendance (id, classId, courseId, date, status, markedAt) VALUES ('att-new', 's-a', 'c-a', '2026-12-07', 'present', '1733570000000');")
            engine.close()
        }

        let db = try TimetableDatabase(url: url, migrateLegacyJSONIfNeeded: false)
        XCTAssertEqual(try db.engine.schemaVersion, TimetableSchema.currentVersion)

        let records = try db.attendanceDao.getAll()
        XCTAssertEqual(records.count, 1)
        XCTAssertEqual(records.first?.status, .present)
        XCTAssertTrue(records.first?.markedAt.contains("T") == true)

        // Verify Semester deletion cascades courses/classes/tasks cleanly and does not leak into remaining semesters
        let semB = SemesterItem(id: "sem-b", name: "Spring", startDate: "2027-01-05", endDate: "2027-05-15", isActive: true)
        try db.semesterDao.upsert(semB)
        try db.semesterDao.setActive(id: "sem-b")
        try db.semesterDao.delete(id: "sem-a")

        XCTAssertTrue(try db.courseDao.getForActiveSemester("sem-b").isEmpty)
        XCTAssertTrue(try db.classSessionDao.getForActiveSemester("sem-b").isEmpty)
    }

    func testBiweeklyAliasSameDayShiftCustomTimeAndWidgetHorizon() throws {
        let anchor = ClassSession.parseDate("2026-12-07")!
        let twoWeeksLater = ClassSession.parseDate("2026-12-21")!
        let oneWeekLater = ClassSession.parseDate("2026-12-14")!
        let biweekly = ClassSession(
            id: "bw-1",
            courseId: "c1",
            dayOfWeek: "monday",
            startTime: "02:00 PM",
            endTime: "03:00 PM",
            extraDate: "2026-12-07",
            repeatMode: "biweekly"
        )
        XCTAssertEqual(biweekly.startMinutes, 14 * 60)
        XCTAssertEqual(biweekly.durationMinutes, 60)
        XCTAssertTrue(biweekly.isActive(on: anchor))
        XCTAssertFalse(biweekly.isActive(on: oneWeekLater))
        XCTAssertTrue(biweekly.isActive(on: twoWeeksLater))

        let db = try TimetableDatabase(inMemory: true)
        let store = TimetableStore(database: db)
        let sem = SemesterItem(id: "s1", name: "Fall", startDate: "2026-08-01", endDate: "2026-12-31", isActive: true)
        let crs = Course(id: "c1", name: "Algo", shortName: "CS-212", professor: "P", room: "R1", colorHex: "#0A84FF", semesterId: "s1")
        let slot = ClassSession(id: "cls1", courseId: "c1", dayOfWeek: "monday", startTime: "09:00", endTime: "10:00", room: "R1", semesterId: "s1")
        store.addSemester(sem)
        store.addCourse(crs)
        store.addClassSession(slot)

        let mon = ClassSession.parseDate("2026-12-07")!
        let wed = ClassSession.parseDate("2026-12-09")!
        store.shiftClassSession(session: slot, originalDate: mon, newDate: wed, startTime: "14:00", endTime: "15:00", room: "R2")
        // Shifting back from Wed to Mon with CUSTOM time 16:00 must keep custom override rather than deleting shift record
        store.shiftClassSession(session: slot, originalDate: wed, newDate: mon, startTime: "16:00", endTime: "17:00", room: "R9")
        let monClasses = store.sessions(forDate: mon)
        XCTAssertEqual(monClasses.first?.startTime, "16:00")
        XCTAssertEqual(monClasses.first?.room, "R9")

        // Stale snapshot horizon (> 7 days ahead) returns empty instead of yesterday's classes
        let snap = store.buildWidgetSnapshot(for: mon)
        let farFuture = ClassSession.parseDate("2026-12-30")!
        XCTAssertTrue(snap.schedule(for: farFuture).classes.isEmpty)
    }
}

import Foundation

public enum TimetableSchema {
    public static let currentVersion: Int = 5
    
    public static func migrate(engine: SQLiteEngine) throws {
        let version = try engine.schemaVersion
        if version < 1 {
            try engine.transaction {
                try applyV1(engine: engine)
                try engine.setSchemaVersion(1)
            }
        }
        if version < 2 {
            try engine.transaction {
                try applyV2(engine: engine)
                try engine.setSchemaVersion(2)
            }
        }
        if version < 3 {
            try engine.transaction {
                try applyV3(engine: engine)
                try engine.setSchemaVersion(3)
            }
        }
        if version < 4 {
            try engine.transaction {
                try applyV4(engine: engine)
                try engine.setSchemaVersion(4)
            }
        }
        if version < 5 {
            try engine.transaction {
                try applyV5(engine: engine)
                try engine.setSchemaVersion(5)
            }
        }
    }

    private static func applyV5(engine: SQLiteEngine) throws {
        // Align holidays uniqueness with Android Room schema: UNIQUE(date, reason).
        // Deduplicate any exact (date, reason) collisions first (preferring isAcademic = 1).
        try engine.execute("""
        DELETE FROM holidays
        WHERE id NOT IN (
            SELECT h2.id FROM holidays h2
            WHERE h2.date = holidays.date AND h2.reason = holidays.reason
            ORDER BY h2.isAcademic DESC, h2.id ASC
            LIMIT 1
        );
        """)
        try engine.execute("DROP INDEX IF EXISTS idx_holidays_unique_date;")
        try engine.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_holidays_unique_date_reason ON holidays(date, reason);")
        // Note: syllabus_topics.linkedExamId intentionally omits an FK rebuild here to avoid
        // risky SQLite table recreation on existing devices; TimetableStore.deleteExam(id:)
        // clears linkedExamId atomically inside the same transaction as exam deletion.
    }

    private static func applyV4(engine: SQLiteEngine) throws {
        // Normalize legacy numeric epoch timestamps (millis or seconds) to canonical ISO-8601 UTC.
        try engine.execute("""
        UPDATE attendance
        SET markedAt = CASE
            WHEN LENGTH(markedAt) >= 12 THEN strftime('%Y-%m-%dT%H:%M:%SZ', CAST(markedAt AS REAL) / 1000.0, 'unixepoch')
            ELSE strftime('%Y-%m-%dT%H:%M:%SZ', CAST(markedAt AS REAL), 'unixepoch')
        END
        WHERE markedAt GLOB '[0-9]*' AND LENGTH(markedAt) > 0;
        """)

        // Deduplicate scheduled attendance rows sharing (classId, date), keeping the most recent markedAt.
        try engine.execute("""
        DELETE FROM attendance
        WHERE classId IS NOT NULL
          AND rowid NOT IN (
              SELECT a1.rowid FROM attendance a1
              WHERE a1.classId = attendance.classId
                AND a1.date = attendance.date
              ORDER BY a1.markedAt DESC, a1.rowid DESC
              LIMIT 1
          );
        """)

        try engine.execute("DROP INDEX IF EXISTS idx_attendance_class_date;")
        try engine.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_attendance_class_date ON attendance(classId, date) WHERE classId IS NOT NULL;")

        // Backfill missing semesterId on tasks, exams, and classes from their linked courses.
        try engine.execute("""
        UPDATE classes
        SET semesterId = (SELECT c.semesterId FROM courses c WHERE c.id = classes.courseId)
        WHERE semesterId IS NULL AND courseId IS NOT NULL;
        """)
        try engine.execute("""
        UPDATE tasks
        SET semesterId = (SELECT c.semesterId FROM courses c WHERE c.id = tasks.courseId)
        WHERE semesterId IS NULL AND courseId IS NOT NULL;
        """)
        try engine.execute("""
        UPDATE exams
        SET semesterId = (SELECT c.semesterId FROM courses c WHERE c.id = exams.courseId)
        WHERE semesterId IS NULL AND courseId IS NOT NULL;
        """)
        try engine.execute("DELETE FROM courses WHERE semesterId IS NOT NULL AND semesterId NOT IN (SELECT id FROM semesters);")
    }

    private static func applyV3(engine: SQLiteEngine) throws {
        try engine.execute("""
        CREATE TABLE IF NOT EXISTS syllabus_topics (
            id TEXT PRIMARY KEY NOT NULL,
            courseId TEXT NOT NULL,
            unitTitle TEXT NOT NULL DEFAULT 'Unit 1',
            topicTitle TEXT NOT NULL,
            isCompleted INTEGER NOT NULL DEFAULT 0,
            linkedExamId TEXT,
            estimatedMinutes INTEGER NOT NULL DEFAULT 45,
            sortOrder INTEGER NOT NULL DEFAULT 0,
            FOREIGN KEY(courseId) REFERENCES courses(id) ON UPDATE NO ACTION ON DELETE CASCADE
        );
        """)
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_syllabus_courseId ON syllabus_topics(courseId);")
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_syllabus_examId ON syllabus_topics(linkedExamId);")
    }

    private static func applyV2(engine: SQLiteEngine) throws {
        // Deduplicate any duplicate holidays on the same date before enforcing uniqueness (preferring isAcademic = 1).
        try engine.execute("""
        DELETE FROM holidays
        WHERE id NOT IN (
            SELECT id FROM holidays h2
            WHERE h2.date = holidays.date
            ORDER BY h2.isAcademic DESC, h2.id ASC
            LIMIT 1
        );
        """)
        try engine.execute("DROP INDEX IF EXISTS idx_holidays_date;")
        try engine.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_holidays_unique_date ON holidays(date);")

        // Add semesterId to tasks when upgrading an existing v1 database.
        let existingTaskCols = try engine.query("PRAGMA table_info(tasks);") { row in
            row.string("name")
        }
        if !existingTaskCols.contains("semesterId") {
            try engine.execute("ALTER TABLE tasks ADD COLUMN semesterId TEXT;")
        }
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_tasks_semesterId ON tasks(semesterId);")
        try engine.execute("""
        UPDATE tasks
        SET semesterId = (
            SELECT c.semesterId FROM courses c WHERE c.id = tasks.courseId
        )
        WHERE semesterId IS NULL AND courseId IS NOT NULL;
        """)
    }
    
    private static func applyV1(engine: SQLiteEngine) throws {
        try engine.execute("""
        CREATE TABLE IF NOT EXISTS semesters (
            id TEXT PRIMARY KEY NOT NULL,
            name TEXT NOT NULL,
            startDate TEXT NOT NULL,
            endDate TEXT NOT NULL,
            isActive INTEGER NOT NULL DEFAULT 0
        );
        """)
        
        try engine.execute("""
        CREATE TABLE IF NOT EXISTS courses (
            id TEXT PRIMARY KEY NOT NULL,
            name TEXT NOT NULL,
            shortName TEXT NOT NULL,
            professor TEXT NOT NULL DEFAULT '',
            credits INTEGER NOT NULL DEFAULT 3,
            room TEXT NOT NULL DEFAULT '',
            colorHex TEXT NOT NULL DEFAULT '#0088FF',
            semesterId TEXT,
            minAttendanceRequirement INTEGER,
            professorEmail TEXT,
            professorPhone TEXT,
            syllabusUrl TEXT,
            notes TEXT,
            attachmentUris TEXT,
            FOREIGN KEY(semesterId) REFERENCES semesters(id) ON UPDATE NO ACTION ON DELETE SET NULL
        );
        """)
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_courses_semesterId ON courses(semesterId);")
        
        try engine.execute("""
        CREATE TABLE IF NOT EXISTS classes (
            id TEXT PRIMARY KEY NOT NULL,
            courseId TEXT NOT NULL,
            dayOfWeek TEXT NOT NULL,
            startTime TEXT NOT NULL,
            endTime TEXT NOT NULL,
            room TEXT,
            semesterId TEXT,
            buildingBlock TEXT,
            floor TEXT,
            isExtra INTEGER NOT NULL DEFAULT 0,
            extraDate TEXT,
            repeatMode TEXT NOT NULL DEFAULT 'weekly',
            FOREIGN KEY(courseId) REFERENCES courses(id) ON UPDATE NO ACTION ON DELETE CASCADE,
            FOREIGN KEY(semesterId) REFERENCES semesters(id) ON UPDATE NO ACTION ON DELETE CASCADE
        );
        """)
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_classes_courseId ON classes(courseId);")
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_classes_semesterId ON classes(semesterId);")
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_classes_dayOfWeek ON classes(dayOfWeek);")
        
        try engine.execute("""
        CREATE TABLE IF NOT EXISTS attendance (
            id TEXT PRIMARY KEY NOT NULL,
            classId TEXT,
            courseId TEXT NOT NULL,
            date TEXT NOT NULL,
            status TEXT NOT NULL,
            markedAt TEXT NOT NULL,
            notes TEXT,
            shiftedToDate TEXT,
            shiftedStartTime TEXT,
            shiftedEndTime TEXT,
            shiftedRoom TEXT,
            FOREIGN KEY(classId) REFERENCES classes(id) ON UPDATE NO ACTION ON DELETE CASCADE,
            FOREIGN KEY(courseId) REFERENCES courses(id) ON UPDATE NO ACTION ON DELETE CASCADE
        );
        """)
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_attendance_classId ON attendance(classId);")
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_attendance_courseId ON attendance(courseId);")
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_attendance_date ON attendance(date);")
        
        try engine.execute("""
        CREATE TABLE IF NOT EXISTS tasks (
            id TEXT PRIMARY KEY NOT NULL,
            courseId TEXT,
            title TEXT NOT NULL,
            description TEXT,
            dueDate TEXT,
            dueTime TEXT,
            priority TEXT NOT NULL DEFAULT 'medium',
            status TEXT NOT NULL DEFAULT 'pending',
            createdAt TEXT NOT NULL,
            completedAt TEXT,
            FOREIGN KEY(courseId) REFERENCES courses(id) ON UPDATE NO ACTION ON DELETE SET NULL
        );
        """)
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_tasks_courseId ON tasks(courseId);")
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_tasks_status_dueDate ON tasks(status, dueDate);")
        
        try engine.execute("""
        CREATE TABLE IF NOT EXISTS course_attachments (
            id TEXT PRIMARY KEY NOT NULL,
            courseId TEXT NOT NULL,
            fileName TEXT NOT NULL,
            localPath TEXT NOT NULL,
            fileType TEXT NOT NULL,
            attachedDate TEXT,
            attachedTime TEXT,
            FOREIGN KEY(courseId) REFERENCES courses(id) ON UPDATE NO ACTION ON DELETE CASCADE
        );
        """)
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_attachments_courseId ON course_attachments(courseId);")
        
        try engine.execute("""
        CREATE TABLE IF NOT EXISTS holidays (
            id TEXT PRIMARY KEY NOT NULL,
            date TEXT NOT NULL,
            reason TEXT NOT NULL,
            isAcademic INTEGER NOT NULL DEFAULT 1
        );
        """)
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_holidays_date ON holidays(date);")
        
        try engine.execute("""
        CREATE TABLE IF NOT EXISTS exams (
            id TEXT PRIMARY KEY NOT NULL,
            title TEXT NOT NULL,
            examType TEXT NOT NULL DEFAULT 'Final',
            courseId TEXT,
            examDate TEXT NOT NULL,
            examTime TEXT NOT NULL DEFAULT '09:00 AM',
            location TEXT,
            notes TEXT,
            semesterId TEXT,
            reminderMinutesBefore INTEGER NOT NULL DEFAULT 60,
            isCompleted INTEGER NOT NULL DEFAULT 0,
            FOREIGN KEY(semesterId) REFERENCES semesters(id) ON UPDATE NO ACTION ON DELETE CASCADE,
            FOREIGN KEY(courseId) REFERENCES courses(id) ON UPDATE NO ACTION ON DELETE SET NULL
        );
        """)
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_exams_semesterId ON exams(semesterId);")
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_exams_courseId ON exams(courseId);")
        try engine.execute("CREATE INDEX IF NOT EXISTS idx_exams_examDate ON exams(examDate);")
        
        try engine.execute("""
        CREATE TABLE IF NOT EXISTS app_settings (
            key TEXT PRIMARY KEY NOT NULL,
            value TEXT NOT NULL
        );
        """)
    }
}

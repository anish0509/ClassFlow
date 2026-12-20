package com.anish18.classflow.core.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.anish18.classflow.core.data.database.dao.*
import com.anish18.classflow.core.data.model.*

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        Semester::class,
        Course::class,
        ClassSession::class,
        Attendance::class,
        Task::class,
        CourseAttachment::class,
        Holiday::class,
        Exam::class,
        SyllabusTopic::class
    ],
    version = 15,
    exportSchema = true
)
abstract class TimetableDatabase : RoomDatabase() {
    abstract fun semesterDao(): SemesterDao
    abstract fun courseDao(): CourseDao
    abstract fun classSessionDao(): ClassSessionDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun taskDao(): TaskDao
    abstract fun holidayDao(): HolidayDao
    abstract fun examDao(): ExamDao
    abstract fun syllabusTopicDao(): SyllabusTopicDao

    companion object {
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exams` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `examType` TEXT NOT NULL,
                        `courseId` TEXT,
                        `examDate` TEXT NOT NULL,
                        `examTime` TEXT NOT NULL,
                        `location` TEXT,
                        `notes` TEXT,
                        `semesterId` TEXT NOT NULL,
                        `reminderMinutesBefore` INTEGER NOT NULL DEFAULT 60,
                        `isCompleted` INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY(`semesterId`) REFERENCES `semesters`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`courseId`) REFERENCES `courses`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exams_semesterId` ON `exams` (`semesterId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_exams_courseId` ON `exams` (`courseId`)")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `holidays` ADD COLUMN `isAcademic` INTEGER NOT NULL DEFAULT 1")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `classes` ADD COLUMN `isExtra` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `classes` ADD COLUMN `extraDate` TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `classes` ADD COLUMN `repeatMode` TEXT NOT NULL DEFAULT 'weekly'")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `syllabus_topics` (
                        `id` TEXT NOT NULL,
                        `courseId` TEXT NOT NULL,
                        `unitTitle` TEXT NOT NULL DEFAULT 'Unit 1',
                        `topicTitle` TEXT NOT NULL,
                        `isCompleted` INTEGER NOT NULL DEFAULT 0,
                        `linkedExamId` TEXT DEFAULT NULL,
                        `estimatedMinutes` INTEGER NOT NULL DEFAULT 45,
                        `sortOrder` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`courseId`) REFERENCES `courses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_syllabus_topics_courseId` ON `syllabus_topics` (`courseId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_syllabus_topics_linkedExamId` ON `syllabus_topics` (`linkedExamId`)")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Note: Room executes Migration.migrate() inside an active SQLite transaction,
                // where SQLite ignores `PRAGMA foreign_keys = OFF`. Rebuild tables safely by
                // cleaning orphaned child references first (and preserving nullable semesterId IS NULL rows).
                db.execSQL("PRAGMA foreign_keys = OFF")
                // 1. Clean orphaned courses (preserving nullable semesterId IS NULL) and rebuild with ON DELETE CASCADE
                db.execSQL("DELETE FROM `courses` WHERE `semesterId` IS NOT NULL AND `semesterId` NOT IN (SELECT `id` FROM `semesters`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `courses_new` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `shortName` TEXT NOT NULL,
                        `professor` TEXT NOT NULL,
                        `credits` INTEGER NOT NULL,
                        `room` TEXT NOT NULL,
                        `color` TEXT NOT NULL,
                        `semesterId` TEXT,
                        `minAttendanceRequirement` INTEGER,
                        `professorEmail` TEXT,
                        `professorPhone` TEXT,
                        `syllabusUrl` TEXT,
                        `notes` TEXT,
                        `attachmentUris` TEXT,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`semesterId`) REFERENCES `semesters`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `courses_new` (
                        `id`, `name`, `shortName`, `professor`, `credits`, `room`, `color`,
                        `semesterId`, `minAttendanceRequirement`, `professorEmail`, `professorPhone`,
                        `syllabusUrl`, `notes`, `attachmentUris`
                    )
                    SELECT `id`, `name`, `shortName`, `professor`, `credits`, `room`, `color`,
                        `semesterId`, `minAttendanceRequirement`, `professorEmail`, `professorPhone`,
                        `syllabusUrl`, `notes`, `attachmentUris`
                    FROM `courses`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `courses`")
                db.execSQL("ALTER TABLE `courses_new` RENAME TO `courses`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_courses_semesterId` ON `courses` (`semesterId`)")

                // 2. Clean orphaned course attachments & syllabus topics & classes referencing deleted courses
                db.execSQL("DELETE FROM `course_attachments` WHERE `courseId` NOT IN (SELECT `id` FROM `courses`)")
                db.execSQL("DELETE FROM `syllabus_topics` WHERE `courseId` NOT IN (SELECT `id` FROM `courses`)")
                db.execSQL("DELETE FROM `classes` WHERE `courseId` NOT IN (SELECT `id` FROM `courses`)")
                db.execSQL("UPDATE `exams` SET `courseId` = NULL WHERE `courseId` IS NOT NULL AND `courseId` NOT IN (SELECT `id` FROM `courses`)")

                // 3. Rebuild tasks table with ON DELETE CASCADE on courseId
                db.execSQL("DELETE FROM `tasks` WHERE `courseId` IS NOT NULL AND `courseId` NOT IN (SELECT `id` FROM `courses`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tasks_new` (
                        `id` TEXT NOT NULL,
                        `courseId` TEXT,
                        `title` TEXT NOT NULL,
                        `description` TEXT,
                        `dueDate` TEXT,
                        `dueTime` TEXT,
                        `priority` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `completedAt` TEXT,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`courseId`) REFERENCES `courses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `tasks_new` (
                        `id`, `courseId`, `title`, `description`, `dueDate`, `dueTime`,
                        `priority`, `status`, `createdAt`, `completedAt`
                    )
                    SELECT `id`, `courseId`, `title`, `description`, `dueDate`, `dueTime`,
                        `priority`, `status`, `createdAt`, `completedAt`
                    FROM `tasks`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `tasks`")
                db.execSQL("ALTER TABLE `tasks_new` RENAME TO `tasks`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tasks_courseId` ON `tasks` (`courseId`)")

                // 4. Deduplicate holidays on (date, reason) and create unique index
                db.execSQL(
                    """
                    DELETE FROM `holidays`
                    WHERE `rowid` NOT IN (
                        SELECT `h1`.`rowid`
                        FROM `holidays` `h1`
                        WHERE `h1`.`rowid` = (
                            SELECT `h2`.`rowid`
                            FROM `holidays` `h2`
                            WHERE `h2`.`date` = `h1`.`date` AND `h2`.`reason` = `h1`.`reason`
                            ORDER BY `h2`.`isAcademic` DESC, `h2`.`rowid` ASC
                            LIMIT 1
                        )
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_holidays_date_reason` ON `holidays` (`date`, `reason`)")

                // 5. Normalize attendance classId (allow NULL for manual marks), normalize numeric markedAt to ISO-8601,
                //    deduplicate (classId, date) comparing parsed timestamps, and add unique index.
                db.execSQL("DELETE FROM `attendance` WHERE `courseId` NOT IN (SELECT `id` FROM `courses`)")
                db.execSQL(
                    """
                    UPDATE `attendance`
                    SET `markedAt` = strftime('%Y-%m-%dT%H:%M:%fZ', CAST(`markedAt` AS REAL) / 1000.0, 'unixepoch')
                    WHERE `markedAt` GLOB '[0-9]*' AND LENGTH(`markedAt`) >= 12
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE `attendance`
                    SET `markedAt` = strftime('%Y-%m-%dT%H:%M:%fZ', CAST(`markedAt` AS REAL), 'unixepoch')
                    WHERE `markedAt` GLOB '[0-9]*' AND LENGTH(`markedAt`) BETWEEN 9 AND 11
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `attendance_new` (
                        `id` TEXT NOT NULL,
                        `classId` TEXT,
                        `courseId` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `markedAt` TEXT NOT NULL,
                        `notes` TEXT,
                        `shiftedToDate` TEXT,
                        `shiftedStartTime` TEXT,
                        `shiftedEndTime` TEXT,
                        `shiftedRoom` TEXT,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`classId`) REFERENCES `classes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`courseId`) REFERENCES `courses`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `attendance_new` (
                        `id`, `classId`, `courseId`, `date`, `status`, `markedAt`,
                        `notes`, `shiftedToDate`, `shiftedStartTime`, `shiftedEndTime`, `shiftedRoom`
                    )
                    SELECT `a`.`id`,
                        CASE WHEN `a`.`classId` IN (SELECT `id` FROM `classes`) THEN `a`.`classId` ELSE NULL END,
                        `a`.`courseId`,
                        `a`.`date`,
                        `a`.`status`,
                        `a`.`markedAt`,
                        `a`.`notes`,
                        `a`.`shiftedToDate`,
                        `a`.`shiftedStartTime`,
                        `a`.`shiftedEndTime`,
                        `a`.`shiftedRoom`
                    FROM `attendance` `a`
                    WHERE `a`.`rowid` = (
                        SELECT `a2`.`rowid`
                        FROM `attendance` `a2`
                        WHERE (
                            (`a2`.`classId` IN (SELECT `id` FROM `classes`) AND `a2`.`classId` = `a`.`classId` AND `a2`.`date` = `a`.`date`)
                            OR
                            ((`a2`.`classId` IS NULL OR `a2`.`classId` NOT IN (SELECT `id` FROM `classes`)) AND `a2`.`id` = `a`.`id`)
                        )
                        ORDER BY COALESCE(julianday(`a2`.`markedAt`), 0) DESC, `a2`.`markedAt` DESC, `a2`.`rowid` DESC
                        LIMIT 1
                    )
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `attendance`")
                db.execSQL("ALTER TABLE `attendance_new` RENAME TO `attendance`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_classId` ON `attendance` (`classId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_attendance_courseId` ON `attendance` (`courseId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_attendance_classId_date` ON `attendance` (`classId`, `date`)")
                db.execSQL("PRAGMA foreign_keys = ON")
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15
        )

        @Volatile
        private var INSTANCE: TimetableDatabase? = null

        fun getInstance(context: Context): TimetableDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TimetableDatabase::class.java,
                    "timetable.db"
                )
                .addMigrations(*ALL_MIGRATIONS)
                // Narrowed strictly to legacy pre-v9 schemas; v9+ upgrades use explicit migrations.
                // Removed fallbackToDestructiveMigrationOnDowngrade() to prevent silent data loss on downgrade.
                .fallbackToDestructiveMigrationFrom(1, 2, 3, 4, 5, 6, 7, 8)
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

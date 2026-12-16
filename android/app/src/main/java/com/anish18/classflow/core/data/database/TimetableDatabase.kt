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
    version = 14,
    exportSchema = false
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

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14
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
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

package com.anish18.classflow.core.data.database.dao

import androidx.room.*
import com.anish18.classflow.core.data.model.Attendance
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance ORDER BY date DESC, markedAt DESC")
    fun getAllAttendanceFlow(): Flow<List<Attendance>>

    @Query("SELECT * FROM attendance ORDER BY date DESC, markedAt DESC")
    suspend fun getAllAttendance(): List<Attendance>

    @Query("SELECT * FROM attendance WHERE courseId = :courseId ORDER BY date DESC")
    fun getAttendanceForCourseFlow(courseId: String): Flow<List<Attendance>>

    @Query("SELECT * FROM attendance WHERE courseId = :courseId ORDER BY date DESC")
    suspend fun getAttendanceForCourse(courseId: String): List<Attendance>

    @Query("SELECT * FROM attendance WHERE classId = :classId AND date = :date ORDER BY markedAt DESC LIMIT 1")
    suspend fun getAttendanceForClassAndDate(classId: String, date: String): Attendance?

    @Query("SELECT * FROM attendance WHERE courseId = :courseId AND date = :date AND classId IS NULL ORDER BY markedAt DESC LIMIT 1")
    suspend fun getManualAttendanceForCourseAndDate(courseId: String, date: String): Attendance?

    @Query("SELECT * FROM attendance WHERE date = :date OR shiftedToDate = :date")
    suspend fun getAttendanceForDateOrShiftedTo(date: String): List<Attendance>

    @Query("SELECT * FROM attendance WHERE id = :id")
    suspend fun getAttendanceById(id: String): Attendance?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: Attendance)

    // Preferred for mark-attendance flows: semantically correct update-or-insert.
    @androidx.room.Upsert
    suspend fun upsertAttendance(attendance: Attendance)

    @Update
    suspend fun updateAttendance(attendance: Attendance)

    @Delete
    suspend fun deleteAttendance(attendance: Attendance)

    @Query("DELETE FROM attendance WHERE date = :date")
    suspend fun deleteAttendanceForDate(date: String)
}

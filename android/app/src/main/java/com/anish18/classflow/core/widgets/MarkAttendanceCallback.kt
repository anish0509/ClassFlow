package com.anish18.classflow.core.widgets

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.anish18.classflow.core.data.database.TimetableDatabase
import com.anish18.classflow.core.data.model.Attendance
import java.time.LocalDate
import java.util.UUID

val ClassIdParamKey = ActionParameters.Key<String>("class_id")
val CourseIdParamKey = ActionParameters.Key<String>("course_id")
val StatusParamKey = ActionParameters.Key<String>("status")

class MarkAttendanceCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val classId = parameters[ClassIdParamKey] ?: return
        val courseId = parameters[CourseIdParamKey] ?: return
        val targetStatus = parameters[StatusParamKey] ?: "present"
        val todayStr = LocalDate.now().toString()

        try {
            val db = TimetableDatabase.getInstance(context)
            val existing = db.attendanceDao().getAttendanceForClassAndDate(classId, todayStr)

            if (existing != null) {
                if (existing.status == targetStatus) {
                    // Tapping the same marked status toggles/clears it
                    db.attendanceDao().deleteAttendance(existing)
                } else {
                    // Update to new status and clear stale shift metadata unless same-day shift
                    val preserveSameDayShift = targetStatus != "shifted" &&
                        existing.date == todayStr &&
                        existing.shiftedToDate == todayStr
                    val updated = existing.copy(
                        status = targetStatus,
                        markedAt = java.time.Instant.now().toString(),
                        shiftedToDate = if (preserveSameDayShift) existing.shiftedToDate else null,
                        shiftedStartTime = if (preserveSameDayShift) existing.shiftedStartTime else null,
                        shiftedEndTime = if (preserveSameDayShift) existing.shiftedEndTime else null,
                        shiftedRoom = if (preserveSameDayShift) existing.shiftedRoom else null
                    )
                    db.attendanceDao().updateAttendance(updated)
                }
            } else {
                // Insert new record
                val newRecord = Attendance(
                    id = UUID.randomUUID().toString(),
                    classId = classId,
                    courseId = courseId,
                    date = todayStr,
                    status = targetStatus,
                    markedAt = java.time.Instant.now().toString()
                )
                db.attendanceDao().insertAttendance(newRecord)
            }

            // Refresh live notification, active Glance widget, and study mode ringer state
            com.anish18.classflow.core.alarm.LiveClassNotificationUpdater.update(context)
            val appSettings = com.anish18.classflow.core.data.repository.AppSettings(context)
            val activeSemester = db.semesterDao().getActiveSemester()
            val classes = if (activeSemester != null) {
                db.classSessionDao().getClassesBySemester(activeSemester.id)
            } else {
                emptyList()
            }
            val holidays = db.holidayDao().getAllHolidays()
            val attendances = db.attendanceDao().getAllAttendance()
            com.anish18.classflow.core.alarm.AlarmScheduler.scheduleStudyModeAlarms(
                context,
                classes,
                appSettings.studyModeEnabled.value,
                activeSemester,
                holidays,
                attendances
            )
            ClassesWidget().update(context, glanceId)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

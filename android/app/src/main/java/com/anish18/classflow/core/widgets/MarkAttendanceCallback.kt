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
                    // Update to new status
                    val updated = existing.copy(
                        status = targetStatus,
                        markedAt = System.currentTimeMillis().toString()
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
                    markedAt = System.currentTimeMillis().toString()
                )
                db.attendanceDao().insertAttendance(newRecord)
            }

            // Update active glance widget
            ClassesWidget().update(context, glanceId)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

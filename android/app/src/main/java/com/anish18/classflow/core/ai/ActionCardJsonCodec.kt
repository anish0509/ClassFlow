package com.anish18.classflow.core.ai

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Serializes and deserializes Flow AI [ActionCard] instances for durable chat persistence.
 * Pure JVM-safe (no direct android.util.Log calls); optional [onDecodeError] callback reports failures safely.
 */
object ActionCardJsonCodec {

    const val SCHEMA_VERSION = 1

    fun encode(card: ActionCard): JSONObject = when (card) {
        is ActionCard.TodayScheduleCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "TodayScheduleCard")
            put("dateLabel", card.dateLabel)
            card.holidayReason?.let { put("holidayReason", it) }
            put("entries", JSONArray().apply {
                card.entries.forEach { e ->
                    put(JSONObject().apply {
                        put("courseName", e.courseName)
                        put("courseColor", e.courseColor)
                        put("startTime", e.startTime)
                        put("endTime", e.endTime)
                        e.room?.let { put("room", it) }
                        put("isOngoing", e.isOngoing)
                        put("isPast", e.isPast)
                        put("isCancelled", e.isCancelled)
                        e.classId?.let { put("classId", it) }
                        e.courseId?.let { put("courseId", it) }
                        e.dateStr?.let { put("dateStr", it) }
                        e.attendanceStatus?.let { put("attendanceStatus", it) }
                    })
                }
            })
        }

        is ActionCard.AttendanceCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "AttendanceCard")
            put("rows", JSONArray().apply {
                card.rows.forEach { r ->
                    put(JSONObject().apply {
                        put("courseName", r.courseName)
                        put("courseColor", r.courseColor)
                        put("attended", r.attended)
                        put("total", r.total)
                        put("percentage", r.percentage.toFiniteDouble(100.0))
                        r.minRequired?.let { put("minRequired", it) }
                        put("presents", r.presents)
                        put("absents", r.absents)
                        put("unmarked", r.unmarked)
                        put("skipCount", r.skipCount)
                        put("attendNeeded", r.attendNeeded)
                        r.courseId?.let { put("courseId", it) }
                    })
                }
            })
        }

        is ActionCard.TasksCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "TasksCard")
            put("tasks", JSONArray().apply {
                card.tasks.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        t.dueDate?.let { put("dueDate", it) }
                        put("priority", t.priority)
                        t.courseName?.let { put("courseName", it) }
                        put("isOverdue", t.isOverdue)
                    })
                }
            })
        }

        is ActionCard.ExamsCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "ExamsCard")
            put("exams", JSONArray().apply {
                card.exams.forEach { ex ->
                    put(JSONObject().apply {
                        put("id", ex.id)
                        put("title", ex.title)
                        put("examType", ex.examType)
                        put("examDate", ex.examDate)
                        ex.examTime?.let { put("examTime", it) }
                        ex.courseName?.let { put("courseName", it) }
                        ex.location?.let { put("location", it) }
                        put("daysUntil", ex.daysUntil)
                    })
                }
            })
        }

        is ActionCard.FreeTimeCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "FreeTimeCard")
            put("totalFreeMinutes", card.totalFreeMinutes)
            put("windows", JSONArray().apply {
                card.windows.forEach { w ->
                    put(JSONObject().apply {
                        put("startTime", w.startTime)
                        put("endTime", w.endTime)
                        put("durationMinutes", w.durationMinutes)
                    })
                }
            })
        }

        is ActionCard.StatsCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "StatsCard")
            put("totalCourses", card.totalCourses)
            put("overallAttendance", card.overallAttendance.toFiniteDouble(100.0))
            put("pendingTasks", card.pendingTasks)
            put("upcomingExams", card.upcomingExams)
            put("classesToday", card.classesToday)
            card.nextClass?.let { put("nextClass", it) }
        }

        is ActionCard.ConfirmationCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "ConfirmationCard")
            put("action", card.action)
            put("detail", card.detail)
            put("icon", card.icon)
            put("canUndo", card.canUndo)
            put("status", card.status.name)
            card.undoToken?.let { put("undoToken", it) }
        }

        is ActionCard.PendingConfirmationCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "PendingConfirmationCard")
            put("confirmationId", card.confirmationId)
            put("kind", card.kind.name)
            put("title", card.title)
            put("detail", card.detail)
            card.warning?.let { put("warning", it) }
            put("confirmLabel", card.confirmLabel)
            put("cancelLabel", card.cancelLabel)
            put("isDestructive", card.isDestructive)
            put("resolved", card.resolved)
            card.resolution?.let { put("resolution", it) }
        }

        is ActionCard.ErrorCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "ErrorCard")
            put("reason", card.reason)
            put("canRetry", card.canRetry)
        }

        is ActionCard.WhatIfCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "WhatIfCard")
            put("scenario", card.scenario)
            put("recommendation", card.recommendation)
            put("isSafeOverall", card.isSafeOverall)
            put("rows", JSONArray().apply {
                card.rows.forEach { r ->
                    put(JSONObject().apply {
                        put("courseName", r.courseName)
                        put("courseColor", r.courseColor)
                        put("currentPct", r.currentPct.toFiniteDouble(100.0))
                        put("projectedPct", r.projectedPct.toFiniteDouble(100.0))
                        put("deltaPct", r.deltaPct.toFiniteDouble(0.0))
                        put("targetPct", r.targetPct)
                        put("isAtRisk", r.isAtRisk)
                    })
                }
            })
        }

        is ActionCard.CancelledGapCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "CancelledGapCard")
            put("courseName", card.courseName)
            put("openedSlot", card.openedSlot)
            put("durationMinutes", card.durationMinutes)
            card.suggestedTaskTitle?.let { put("suggestedTaskTitle", it) }
            card.suggestedTaskId?.let { put("suggestedTaskId", it) }
        }

        is ActionCard.SwapClassesCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "SwapClassesCard")
            put("course1", card.course1)
            put("slot1", card.slot1)
            put("course2", card.course2)
            put("slot2", card.slot2)
            put("canUndo", card.canUndo)
            card.undoToken?.let { put("undoToken", it) }
        }

        is ActionCard.HolidayRangeCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "HolidayRangeCard")
            put("reason", card.reason)
            put("dateRange", card.dateRange)
            put("daysCount", card.daysCount)
            put("mutedClassesCount", card.mutedClassesCount)
            put("canUndo", card.canUndo)
            card.undoToken?.let { put("undoToken", it) }
        }

        is ActionCard.HolidaysCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "HolidaysCard")
            put("holidays", JSONArray().apply {
                card.holidays.forEach { h ->
                    put(JSONObject().apply {
                        put("id", h.id)
                        put("date", h.date)
                        put("reason", h.reason)
                        put("isAcademic", h.isAcademic)
                    })
                }
            })
        }

        is ActionCard.AppScopeCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "AppScopeCard")
            put("allowedCategories", JSONArray(card.allowedCategories))
            put("suggestedPrompts", JSONArray(card.suggestedPrompts))
        }

        is ActionCard.AppGuidanceCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "AppGuidanceCard")
            put("feature", card.feature)
            put("description", card.description)
            put("steps", JSONArray(card.steps))
            card.targetTab?.let { put("targetTab", it) }
        }

        is ActionCard.ExamReadinessCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "ExamReadinessCard")
            put("summary", card.summary)
            put("items", JSONArray().apply {
                card.items.forEach { item ->
                    put(JSONObject().apply {
                        put("courseName", item.courseName)
                        put("courseColor", item.courseColor)
                        item.examTitle?.let { put("examTitle", it) }
                        item.examDate?.let { put("examDate", it) }
                        item.daysUntil?.let { put("daysUntil", it) }
                        put("totalTopics", item.totalTopics)
                        put("completedTopics", item.completedTopics)
                        put("remainingMinutes", item.remainingMinutes)
                        put("scheduledRevisionCount", item.scheduledRevisionCount)
                        put("attendancePct", item.attendancePct.toFiniteDouble(100.0))
                        put("readinessScore", item.readinessScore)
                        put("statusLabel", item.statusLabel)
                    })
                }
            })
        }

        is ActionCard.WeeklyAuditCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "WeeklyAuditCard")
            put("totalHours", card.totalHours.toFiniteDouble(0.0))
            card.peakDay?.let { put("peakDay", it) }
            card.lightestDay?.let { put("lightestDay", it) }
            card.bestStudyWindow?.let { put("bestStudyWindow", it) }
            put("clashes", JSONArray(card.clashes))
            put("days", JSONArray().apply {
                card.days.forEach { d ->
                    put(JSONObject().apply {
                        put("dayName", d.dayName)
                        put("classCount", d.classCount)
                        put("totalMinutes", d.totalMinutes)
                    })
                }
            })
        }

        is ActionCard.SyllabusStatusCard -> JSONObject().apply {
            put("schemaVersion", SCHEMA_VERSION)
            put("type", "SyllabusStatusCard")
            put("courseName", card.courseName)
            put("courseColor", card.courseColor)
            put("completedCount", card.completedCount)
            put("totalCount", card.totalCount)
            put("topics", JSONArray().apply {
                card.topics.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("unitTitle", t.unitTitle)
                        put("topicTitle", t.topicTitle)
                        put("isCompleted", t.isCompleted)
                        put("estimatedMinutes", t.estimatedMinutes)
                    })
                }
            })
        }
    }

    fun decode(
        obj: JSONObject?,
        undoAvailable: Boolean,
        topUndoToken: String? = null,
        onDecodeError: ((String) -> Unit)? = null
    ): ActionCard? {
        if (obj == null) return null
        val typeName = obj.optString("type").ifBlank { "unknown" }
        return runCatching {
            when (typeName) {
                "TodayScheduleCard" -> ActionCard.TodayScheduleCard(
                    entries = obj.optJSONArray("entries").mapObjects { e ->
                        ActionCard.ScheduleEntry(
                            courseName = e.optString("courseName"),
                            courseColor = e.optString("courseColor", "#0A84FF"),
                            startTime = e.optString("startTime"),
                            endTime = e.optString("endTime"),
                            room = e.optNullableString("room"),
                            isOngoing = e.optBoolean("isOngoing", false),
                            isPast = e.optBoolean("isPast", false),
                            isCancelled = e.optBoolean("isCancelled", false),
                            classId = e.optNullableString("classId"),
                            courseId = e.optNullableString("courseId"),
                            dateStr = e.optNullableString("dateStr"),
                            attendanceStatus = e.optNullableString("attendanceStatus")
                        )
                    },
                    dateLabel = obj.optString("dateLabel", "Today"),
                    holidayReason = obj.optNullableString("holidayReason")
                )

                "AttendanceCard" -> ActionCard.AttendanceCard(
                    rows = obj.optJSONArray("rows").mapObjects { r ->
                        ActionCard.AttendanceRow(
                            courseName = r.optString("courseName"),
                            courseColor = r.optString("courseColor", "#0A84FF"),
                            attended = r.optInt("attended", 0),
                            total = r.optInt("total", 0),
                            percentage = r.optFiniteFloat("percentage", 100f),
                            minRequired = if (r.has("minRequired") && !r.isNull("minRequired")) r.optInt("minRequired") else 75,
                            presents = r.optInt("presents", 0),
                            absents = r.optInt("absents", 0),
                            unmarked = r.optInt("unmarked", 0),
                            skipCount = r.optInt("skipCount", 0),
                            attendNeeded = r.optInt("attendNeeded", 0),
                            courseId = r.optNullableString("courseId")
                        )
                    }
                )

                "TasksCard" -> ActionCard.TasksCard(
                    tasks = obj.optJSONArray("tasks").mapObjects { t ->
                        ActionCard.TaskEntry(
                            id = t.optNullableString("id") ?: UUID.randomUUID().toString(),
                            title = t.optString("title"),
                            dueDate = t.optNullableString("dueDate"),
                            priority = t.optString("priority", "medium"),
                            courseName = t.optNullableString("courseName"),
                            isOverdue = t.optBoolean("isOverdue", false)
                        )
                    }
                )

                "ExamsCard" -> ActionCard.ExamsCard(
                    exams = obj.optJSONArray("exams").mapObjects { ex ->
                        ActionCard.ExamEntry(
                            id = ex.optLong("id", 0L),
                            title = ex.optString("title"),
                            examType = ex.optString("examType", "Exam"),
                            examDate = ex.optString("examDate"),
                            examTime = ex.optNullableString("examTime"),
                            courseName = ex.optNullableString("courseName"),
                            location = ex.optNullableString("location"),
                            daysUntil = ex.optInt("daysUntil", 0)
                        )
                    }
                )

                "FreeTimeCard" -> ActionCard.FreeTimeCard(
                    windows = obj.optJSONArray("windows").mapObjects { w ->
                        ActionCard.FreeWindow(
                            startTime = w.optString("startTime"),
                            endTime = w.optString("endTime"),
                            durationMinutes = w.optInt("durationMinutes", 0)
                        )
                    },
                    totalFreeMinutes = obj.optInt("totalFreeMinutes", 0)
                )

                "StatsCard" -> ActionCard.StatsCard(
                    totalCourses = obj.optInt("totalCourses", 0),
                    overallAttendance = obj.optFiniteFloat("overallAttendance", 100f),
                    pendingTasks = obj.optInt("pendingTasks", 0),
                    upcomingExams = obj.optInt("upcomingExams", 0),
                    classesToday = obj.optInt("classesToday", 0),
                    nextClass = obj.optNullableString("nextClass")
                )

                "ConfirmationCard" -> {
                    val token = obj.optNullableString("undoToken")
                    val canUndo = undoAvailable && obj.optBoolean("canUndo", false) &&
                        (topUndoToken == null || token == null || token == topUndoToken)
                    val statusRaw = obj.optNullableString("status")
                    val status = statusRaw?.let { raw ->
                        runCatching { ConfirmationStatus.valueOf(raw) }.getOrNull()
                    } ?: ConfirmationStatus.SUCCESS
                    ActionCard.ConfirmationCard(
                        action = obj.optString("action"),
                        detail = obj.optString("detail"),
                        icon = obj.optString("icon", "✅"),
                        canUndo = canUndo,
                        status = status,
                        undoToken = if (canUndo) token else null
                    )
                }

                "PendingConfirmationCard" -> {
                    val kindRaw = obj.optNullableString("kind")
                    val kind = kindRaw?.let { raw ->
                        runCatching { PendingActionKind.valueOf(raw) }.getOrNull()
                    } ?: return null
                    val wasResolved = obj.optBoolean("resolved", false)
                    val storedResolution = obj.optNullableString("resolution")
                    // In-memory pending mutation payloads do not survive process restarts.
                    ActionCard.PendingConfirmationCard(
                        confirmationId = obj.optNullableString("confirmationId") ?: UUID.randomUUID().toString(),
                        kind = kind,
                        title = obj.optString("title"),
                        detail = obj.optString("detail"),
                        warning = obj.optNullableString("warning"),
                        confirmLabel = obj.optString("confirmLabel", "Confirm"),
                        cancelLabel = obj.optString("cancelLabel", "Cancel"),
                        isDestructive = obj.optBoolean("isDestructive", true),
                        resolved = true,
                        resolution = if (wasResolved) (storedResolution ?: "Resolved") else "Expired"
                    )
                }

                "ErrorCard" -> ActionCard.ErrorCard(
                    reason = obj.optString("reason"),
                    canRetry = obj.optBoolean("canRetry", false)
                )

                "WhatIfCard" -> ActionCard.WhatIfCard(
                    scenario = obj.optString("scenario"),
                    rows = obj.optJSONArray("rows").mapObjects { r ->
                        ActionCard.WhatIfRow(
                            courseName = r.optString("courseName"),
                            courseColor = r.optString("courseColor", "#0A84FF"),
                            currentPct = r.optFiniteFloat("currentPct", 100f),
                            projectedPct = r.optFiniteFloat("projectedPct", 100f),
                            deltaPct = r.optFiniteFloat("deltaPct", 0f),
                            targetPct = r.optInt("targetPct", 75),
                            isAtRisk = r.optBoolean("isAtRisk", false)
                        )
                    },
                    recommendation = obj.optString("recommendation"),
                    isSafeOverall = obj.optBoolean("isSafeOverall", true)
                )

                "CancelledGapCard" -> ActionCard.CancelledGapCard(
                    courseName = obj.optString("courseName"),
                    openedSlot = obj.optString("openedSlot"),
                    durationMinutes = obj.optInt("durationMinutes", 60),
                    suggestedTaskTitle = obj.optNullableString("suggestedTaskTitle"),
                    suggestedTaskId = obj.optNullableString("suggestedTaskId")
                )

                "SwapClassesCard" -> {
                    val token = obj.optNullableString("undoToken")
                    val canUndo = undoAvailable && obj.optBoolean("canUndo", false) &&
                        (topUndoToken == null || token == null || token == topUndoToken)
                    ActionCard.SwapClassesCard(
                        course1 = obj.optString("course1"),
                        slot1 = obj.optString("slot1"),
                        course2 = obj.optString("course2"),
                        slot2 = obj.optString("slot2"),
                        canUndo = canUndo,
                        undoToken = if (canUndo) token else null
                    )
                }

                "HolidayRangeCard" -> {
                    val token = obj.optNullableString("undoToken")
                    val canUndo = undoAvailable && obj.optBoolean("canUndo", false) &&
                        (topUndoToken == null || token == null || token == topUndoToken)
                    ActionCard.HolidayRangeCard(
                        reason = obj.optString("reason"),
                        dateRange = obj.optString("dateRange"),
                        daysCount = obj.optInt("daysCount", 0),
                        mutedClassesCount = obj.optInt("mutedClassesCount", 0),
                        canUndo = canUndo,
                        undoToken = if (canUndo) token else null
                    )
                }

                "HolidaysCard" -> ActionCard.HolidaysCard(
                    holidays = obj.optJSONArray("holidays").mapObjects { h ->
                        ActionCard.HolidayEntry(
                            id = h.optNullableString("id") ?: UUID.randomUUID().toString(),
                            date = h.optString("date"),
                            reason = h.optString("reason"),
                            isAcademic = h.optBoolean("isAcademic", true)
                        )
                    }
                )

                "AppScopeCard" -> ActionCard.AppScopeCard(
                    allowedCategories = obj.optJSONArray("allowedCategories").toStringList(),
                    suggestedPrompts = obj.optJSONArray("suggestedPrompts").toStringList()
                )

                "AppGuidanceCard" -> ActionCard.AppGuidanceCard(
                    feature = obj.optString("feature"),
                    description = obj.optString("description"),
                    steps = obj.optJSONArray("steps").toStringList(),
                    targetTab = obj.optNullableString("targetTab")
                )

                "ExamReadinessCard" -> ActionCard.ExamReadinessCard(
                    items = obj.optJSONArray("items").mapObjects { item ->
                        ActionCard.ExamReadinessItem(
                            courseName = item.optString("courseName"),
                            courseColor = item.optString("courseColor", "#0A84FF"),
                            examTitle = item.optNullableString("examTitle"),
                            examDate = item.optNullableString("examDate"),
                            daysUntil = if (item.has("daysUntil") && !item.isNull("daysUntil")) item.optInt("daysUntil") else null,
                            totalTopics = item.optInt("totalTopics", 0),
                            completedTopics = item.optInt("completedTopics", 0),
                            remainingMinutes = item.optInt("remainingMinutes", 0),
                            scheduledRevisionCount = item.optInt("scheduledRevisionCount", 0),
                            attendancePct = item.optFiniteFloat("attendancePct", 100f),
                            readinessScore = item.optInt("readinessScore", 0),
                            statusLabel = item.optString("statusLabel")
                        )
                    },
                    summary = obj.optString("summary")
                )

                "WeeklyAuditCard" -> ActionCard.WeeklyAuditCard(
                    days = obj.optJSONArray("days").mapObjects { d ->
                        ActionCard.WeeklyDayLoad(
                            dayName = d.optString("dayName"),
                            classCount = d.optInt("classCount", 0),
                            totalMinutes = d.optInt("totalMinutes", 0)
                        )
                    },
                    totalHours = obj.optFiniteFloat("totalHours", 0f),
                    peakDay = obj.optNullableString("peakDay"),
                    lightestDay = obj.optNullableString("lightestDay"),
                    clashes = obj.optJSONArray("clashes").toStringList(),
                    bestStudyWindow = obj.optNullableString("bestStudyWindow")
                )

                "SyllabusStatusCard" -> ActionCard.SyllabusStatusCard(
                    courseName = obj.optString("courseName"),
                    courseColor = obj.optString("courseColor", "#0A84FF"),
                    completedCount = obj.optInt("completedCount", 0),
                    totalCount = obj.optInt("totalCount", 0),
                    topics = obj.optJSONArray("topics").mapObjects { t ->
                        ActionCard.SyllabusTopicEntry(
                            id = t.optNullableString("id") ?: UUID.randomUUID().toString(),
                            unitTitle = t.optString("unitTitle"),
                            topicTitle = t.optString("topicTitle"),
                            isCompleted = t.optBoolean("isCompleted", false),
                            estimatedMinutes = t.optInt("estimatedMinutes", 45)
                        )
                    }
                )

                else -> {
                    onDecodeError?.invoke("Unknown ActionCard type: $typeName")
                    null
                }
            }
        }.onFailure { err ->
            onDecodeError?.invoke("Failed to decode $typeName: ${err::class.simpleName}")
        }.getOrNull()
    }

    private fun Float.toFiniteDouble(fallback: Double): Double =
        if (this.isFinite()) this.toDouble() else fallback

    private fun JSONObject.optFiniteFloat(key: String, fallback: Float): Float {
        if (!has(key) || isNull(key)) return fallback
        val v = optDouble(key, fallback.toDouble())
        return if (v.isFinite()) v.toFloat() else fallback
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null

    private inline fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                optJSONObject(i)?.let { add(transform(it)) }
            }
        }
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList(length()) {
            for (i in 0 until length()) {
                if (!isNull(i)) {
                    val s = optString(i)
                    if (s.isNotBlank()) add(s)
                }
            }
        }
    }
}

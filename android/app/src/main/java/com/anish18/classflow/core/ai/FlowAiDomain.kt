package com.anish18.classflow.core.ai

// ── Message ───────────────────────────────────────────────────────────────────

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val role: Role,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val actionCard: ActionCard? = null,
    val suggestions: List<String> = emptyList()  // quick-reply chips
) {
    enum class Role { USER, ASSISTANT }
}

// ── Intent ────────────────────────────────────────────────────────────────────

sealed class UserIntent {

    // Queries
    object QueryTodaySchedule : UserIntent()
    data class QueryScheduleForDate(val dateStr: String) : UserIntent()
    data class QueryAttendance(val courseFilter: String?) : UserIntent()
    data class QueryUpcomingTasks(val limit: Int = 10) : UserIntent()
    data class QueryUpcomingExams(val limit: Int = 5) : UserIntent()
    object QueryFreeTime : UserIntent()
    object QueryNextClass : UserIntent()
    object QueryCourseSummary : UserIntent()
    object QueryLowAttendance : UserIntent()
    object QueryStats : UserIntent()
    data class StudyPlan(val subject: String? = null) : UserIntent()

    // Mutations
    data class AddTask(
        val title: String,
        val courseHint: String? = null,
        val dueDateHint: String? = null,
        val priority: String? = "medium"
    ) : UserIntent()

    data class MarkTaskDone(val titleHint: String) : UserIntent()

    data class AddClass(
        val courseHint: String?,
        val dayHint: String?,
        val startTime: String?,
        val endTime: String?,
        val roomHint: String?,
        val repeatMode: String? = null
    ) : UserIntent()

    data class AddExam(
        val titleHint: String,
        val courseHint: String? = null,
        val dateHint: String? = null,
        val timeHint: String? = null,
        val examType: String = "Midterm",
        val location: String? = null
    ) : UserIntent()

    data class AddCourse(
        val nameHint: String?,
        val shortNameHint: String? = null,
        val professorHint: String? = null,
        val roomHint: String? = null,
        val credits: Int = 3
    ) : UserIntent()

    data class MarkAttendance(
        val courseHint: String?,
        val statusHint: String?,
        val dateHint: String?
    ) : UserIntent()

    data class AddHoliday(val dateHint: String?, val reason: String?) : UserIntent()

    data class DeleteClass(
        val courseHint: String?,
        val scope: String = "today", // "today", "date", "after_today", "all"
        val dateHint: String? = null
    ) : UserIntent()

    object RevertAction : UserIntent()

    data class RescheduleClass(
        val courseHint: String?,
        val targetDateHint: String?,
        val newStartTime: String?,
        val newEndTime: String?,
        val newRoom: String?,
        val scope: String = "only_today"
    ) : UserIntent()

    // Advanced Academic Intents
    data class SimulateAttendance(
        val courseHint: String? = null,
        val scenarioHint: String? = null
    ) : UserIntent()

    data class ReportClassCancelled(
        val courseHint: String?,
        val reason: String? = null
    ) : UserIntent()

    data class SwapClasses(
        val course1Hint: String?,
        val course2Hint: String?,
        val day1Hint: String? = null,
        val day2Hint: String? = null
    ) : UserIntent()

    data class DeclareHolidayRange(
        val startDateHint: String,
        val endDateHint: String,
        val reason: String? = null
    ) : UserIntent()

    // Meta & App Scope
    data class OffTopic(val rawText: String, val category: String? = null) : UserIntent()
    data class AppGuidance(val topic: String) : UserIntent()
    object Greeting : UserIntent()
    object Help : UserIntent()
    data class Unknown(val rawText: String) : UserIntent()
}

// ── Action Cards ──────────────────────────────────────────────────────────────

sealed class ActionCard {

    data class TodayScheduleCard(
        val entries: List<ScheduleEntry>,
        val dateLabel: String = "Today"
    ) : ActionCard()

    data class ScheduleEntry(
        val courseName: String,
        val courseColor: String,
        val startTime: String,
        val endTime: String,
        val room: String?,
        val isOngoing: Boolean = false,
        val isPast: Boolean = false,
        val isCancelled: Boolean = false
    )

    data class AttendanceCard(val rows: List<AttendanceRow>) : ActionCard()
    data class AttendanceRow(
        val courseName: String,
        val courseColor: String,
        val attended: Int,
        val total: Int,
        val percentage: Float,
        val minRequired: Int? = 75,
        val presents: Int = attended,
        val absents: Int = 0,
        val unmarked: Int = 0,
        val skipCount: Int = 0,
        val attendNeeded: Int = 0
    )

    data class TasksCard(val tasks: List<TaskEntry>) : ActionCard()
    data class TaskEntry(
        val id: String = java.util.UUID.randomUUID().toString(),
        val title: String,
        val dueDate: String?,
        val priority: String,
        val courseName: String?,
        val isOverdue: Boolean = false
    )

    data class ExamsCard(val exams: List<ExamEntry>) : ActionCard()
    data class ExamEntry(
        val id: Long = 0,
        val title: String,
        val examType: String,
        val examDate: String,
        val examTime: String? = null,
        val courseName: String? = null,
        val location: String? = null,
        val daysUntil: Int = 0
    )

    data class FreeTimeCard(val windows: List<FreeWindow>, val totalFreeMinutes: Int = 0) : ActionCard()
    data class FreeWindow(val startTime: String, val endTime: String, val durationMinutes: Int)

    data class StatsCard(
        val totalCourses: Int,
        val overallAttendance: Float,
        val pendingTasks: Int,
        val upcomingExams: Int,
        val classesToday: Int,
        val nextClass: String?
    ) : ActionCard()

    data class ConfirmationCard(val action: String, val detail: String, val icon: String = "✅") : ActionCard()
    data class ErrorCard(val reason: String) : ActionCard()

    // Advanced Cards
    data class WhatIfCard(
        val scenario: String,
        val rows: List<WhatIfRow>,
        val recommendation: String,
        val isSafeOverall: Boolean
    ) : ActionCard()

    data class WhatIfRow(
        val courseName: String,
        val courseColor: String,
        val currentPct: Float,
        val projectedPct: Float,
        val deltaPct: Float,
        val targetPct: Int = 75,
        val isAtRisk: Boolean
    )

    data class CancelledGapCard(
        val courseName: String,
        val openedSlot: String,
        val durationMinutes: Int,
        val suggestedTaskTitle: String? = null,
        val suggestedTaskId: String? = null
    ) : ActionCard()

    data class SwapClassesCard(
        val course1: String,
        val slot1: String,
        val course2: String,
        val slot2: String
    ) : ActionCard()

    data class HolidayRangeCard(
        val reason: String,
        val dateRange: String,
        val daysCount: Int,
        val mutedClassesCount: Int
    ) : ActionCard()

    data class AppScopeCard(
        val allowedCategories: List<String>,
        val suggestedPrompts: List<String>
    ) : ActionCard()

    data class AppGuidanceCard(
        val feature: String,
        val description: String,
        val steps: List<String>,
        val targetTab: String? = null
    ) : ActionCard()
}

// ── Response ──────────────────────────────────────────────────────────────────

data class AssistantResponse(
    val text: String,
    val card: ActionCard? = null,
    val suggestions: List<String> = emptyList()
)

// ── Multi-turn Conversational Pending Actions ────────────────────────────────

sealed class PendingAction {
    data class AddClassPending(
        val courseId: String,
        val courseName: String,
        val courseCode: String,
        val dayOfWeek: String,
        val startTime: String,
        val endTime: String,
        val defaultRoom: String?,
        val repeatMode: String? = null,
        val roomHint: String? = null,
        val step: PendingStep = PendingStep.ASK_REPEAT_MODE
    ) : PendingAction()

    enum class PendingStep {
        ASK_REPEAT_MODE,
        ASK_ROOM
    }
}

// ── Orchestrator ──────────────────────────────────────────────────────────────

interface AssistantOrchestrator {
    suspend fun process(
        userText: String,
        history: List<ChatMessage>,
        imageBitmap: android.graphics.Bitmap? = null,
        extraImages: List<android.graphics.Bitmap> = emptyList(),
        documentName: String? = null
    ): AssistantResponse
}


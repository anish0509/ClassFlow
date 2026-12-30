package com.anish18.classflow.core.ai

import java.util.UUID

// ── Shared Gemini Model Allowlist ─────────────────────────────────────────────

object GeminiModels {
    const val DEFAULT_MODEL = "gemini-2.5-flash"

    val ALLOWED_MODELS: Set<String> = setOf(
        "gemini-2.5-flash",
        "gemini-2.5-pro",
        "gemini-2.5-flash-lite"
    )

    fun normalize(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        return if (trimmed in ALLOWED_MODELS) trimmed else DEFAULT_MODEL
    }
}

// ── Structured Tool Status & Outcome ──────────────────────────────────────────

enum class ConfirmationStatus {
    SUCCESS,
    INFO,
    WARNING,
    ERROR,
    DELETED,
    REVERTED,
    PENDING_CONFIRMATION
}

enum class ToolStatus {
    SUCCESS,
    NOOP,
    INFO,
    WARNING,
    ERROR,
    AMBIGUOUS,
    PENDING_CONFIRMATION
}

data class ToolOutcome(
    val status: ToolStatus,
    val card: ActionCard,
    val message: String,
    val confirmationId: String? = null
)

enum class PendingActionKind {
    DELETE_CLASSES,
    DELETE_TASK,
    DELETE_EXAM,
    REMOVE_HOLIDAY,
    REMOVE_HOLIDAY_BY_ID,
    DECLARE_HOLIDAY_RANGE,
    BATCH_IMPORT_TIMETABLE,
    SAVE_SYLLABUS_TOPICS,
    UPDATE_COURSE_SETTINGS,
    CREATE_SEMESTER,
    DELETE_SEMESTER
}

// ── Message ───────────────────────────────────────────────────────────────────

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: Role,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val actionCard: ActionCard? = null,
    val suggestions: List<String> = emptyList(),  // quick-reply chips
    val retryQuery: String? = null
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
    data class QueryExamReadiness(val courseHint: String? = null) : UserIntent()
    object QueryWeeklyWorkload : UserIntent()
    object QueryDailyBriefing : UserIntent()
    data class QuerySyllabusStatus(val courseHint: String? = null) : UserIntent()
    object QueryHolidays : UserIntent()
    object QuerySemesters : UserIntent()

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
        val repeatMode: String? = null,
        val dateHint: String? = null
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

    data class ToggleSyllabusTopic(
        val topicHint: String,
        val courseHint: String? = null,
        val completed: Boolean = true
    ) : UserIntent()

    data class UpdateCourseSettings(
        val courseHint: String?,
        val minAttendanceGoal: Int? = null,
        val roomHint: String? = null
    ) : UserIntent()

    data class RemoveHoliday(val dateHint: String?, val reasonHint: String? = null) : UserIntent()
    data class DeleteTask(val titleHint: String) : UserIntent()
    data class CompleteExam(val titleHint: String) : UserIntent()
    data class DeleteExam(val titleHint: String) : UserIntent()
    data class SaveSyllabusText(val courseHint: String?, val rawTopicsText: String) : UserIntent()
    data class CreateSemester(
        val name: String,
        val startDateHint: String? = null,
        val endDateHint: String? = null,
        val makeActive: Boolean = true
    ) : UserIntent()
    data class SwitchSemester(val nameHint: String) : UserIntent()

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
        val dateLabel: String = "Today",
        val holidayReason: String? = null
    ) : ActionCard()

    data class ScheduleEntry(
        val courseName: String,
        val courseColor: String,
        val startTime: String,
        val endTime: String,
        val room: String?,
        val isOngoing: Boolean = false,
        val isPast: Boolean = false,
        val isCancelled: Boolean = false,
        val classId: String? = null,
        val courseId: String? = null,
        val dateStr: String? = null,
        val attendanceStatus: String? = null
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
        val attendNeeded: Int = 0,
        val courseId: String? = null
    )

    data class TasksCard(val tasks: List<TaskEntry>) : ActionCard()
    data class TaskEntry(
        val id: String = UUID.randomUUID().toString(),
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

    data class ConfirmationCard(
        val action: String,
        val detail: String,
        val icon: String = "✅",
        val canUndo: Boolean = false,
        val status: ConfirmationStatus = ConfirmationStatus.SUCCESS,
        val undoToken: String? = null
    ) : ActionCard()

    data class PendingConfirmationCard(
        val confirmationId: String = UUID.randomUUID().toString(),
        val kind: PendingActionKind,
        val title: String,
        val detail: String,
        val warning: String? = null,
        val confirmLabel: String = "Confirm",
        val cancelLabel: String = "Cancel",
        val isDestructive: Boolean = true,
        val resolved: Boolean = false,
        val resolution: String? = null // "Confirmed", "Cancelled", "Expired"
    ) : ActionCard()

    data class ErrorCard(val reason: String, val canRetry: Boolean = false) : ActionCard()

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
        val slot2: String,
        val canUndo: Boolean = true,
        val undoToken: String? = null
    ) : ActionCard()

    data class HolidayRangeCard(
        val reason: String,
        val dateRange: String,
        val daysCount: Int,
        val mutedClassesCount: Int,
        val canUndo: Boolean = true,
        val undoToken: String? = null
    ) : ActionCard()

    data class HolidaysCard(val holidays: List<HolidayEntry>) : ActionCard()
    data class HolidayEntry(
        val id: String,
        val date: String,
        val reason: String,
        val isAcademic: Boolean = true
    )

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

    data class ExamReadinessCard(
        val items: List<ExamReadinessItem>,
        val summary: String
    ) : ActionCard()

    data class ExamReadinessItem(
        val courseName: String,
        val courseColor: String,
        val examTitle: String?,
        val examDate: String?,
        val daysUntil: Int?,
        val totalTopics: Int,
        val completedTopics: Int,
        val remainingMinutes: Int,
        val scheduledRevisionCount: Int,
        val attendancePct: Float,
        val readinessScore: Int,
        val statusLabel: String
    )

    data class WeeklyAuditCard(
        val days: List<WeeklyDayLoad>,
        val totalHours: Float,
        val peakDay: String?,
        val lightestDay: String?,
        val clashes: List<String>,
        val bestStudyWindow: String?
    ) : ActionCard()

    data class WeeklyDayLoad(
        val dayName: String,
        val classCount: Int,
        val totalMinutes: Int
    )

    data class SyllabusStatusCard(
        val courseName: String,
        val courseColor: String,
        val completedCount: Int,
        val totalCount: Int,
        val topics: List<SyllabusTopicEntry>
    ) : ActionCard()

    data class SyllabusTopicEntry(
        val id: String,
        val unitTitle: String,
        val topicTitle: String,
        val isCompleted: Boolean,
        val estimatedMinutes: Int
    )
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
        val courseId: String?,
        val courseName: String,
        val courseCode: String,
        val dayOfWeek: String,
        val startTime: String,
        val endTime: String,
        val defaultRoom: String?,
        val repeatMode: String? = null,
        val roomHint: String? = null,
        val dateHint: String? = null,
        val isNewCourse: Boolean = false,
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

    fun clearPendingState() {}
}

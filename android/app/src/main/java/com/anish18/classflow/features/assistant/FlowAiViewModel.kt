package com.anish18.classflow.features.assistant

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anish18.classflow.core.ai.ActionCard
import com.anish18.classflow.core.ai.ActionCardJsonCodec
import com.anish18.classflow.core.ai.ActionExecutor
import com.anish18.classflow.core.ai.AssistantOrchestrator
import com.anish18.classflow.core.ai.ChatMessage
import com.anish18.classflow.core.ai.ConfirmationStatus
import com.anish18.classflow.core.ai.GeminiAssistantClient
import com.anish18.classflow.core.ai.PendingActionKind
import com.anish18.classflow.core.ai.generateRevisionPlan
import com.anish18.classflow.core.ai.getProactiveSuggestions
import com.anish18.classflow.core.ai.markExamDoneById
import com.anish18.classflow.core.ai.markSessionAttendance
import com.anish18.classflow.core.ai.markTaskDoneById
import com.anish18.classflow.core.ai.removeHolidayById
import com.anish18.classflow.core.ai.toggleSyllabusTopicById
import com.anish18.classflow.core.data.model.AttendanceStatus
import com.anish18.classflow.core.data.repository.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

data class FlowAiUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val inputText: String = "",
    val isGeminiActive: Boolean = false,
    val geminiModel: String = "gemini-2.5-flash",
    val showGeminiDialog: Boolean = false,
    val selectedImage: Bitmap? = null,
    val selectedExtraImages: List<Bitmap> = emptyList(),
    val attachedDocumentName: String? = null,
    val isListeningVoice: Boolean = false,
    val proactiveChips: List<String> = emptyList()
)

@HiltViewModel
class FlowAiViewModel @Inject constructor(
    private val orchestrator: AssistantOrchestrator,
    private val geminiClient: GeminiAssistantClient,
    private val executor: ActionExecutor,
    private val appSettings: AppSettings
) : ViewModel() {

    val geminiApiKey: StateFlow<String?> = appSettings.geminiApiKey
    val geminiModel: StateFlow<String> = appSettings.geminiModel

    private val _uiState = MutableStateFlow(FlowAiUiState())
    val uiState: StateFlow<FlowAiUiState> = _uiState.asStateFlow()

    private var activeRequestJob: Job? = null

    init {
        // Collect Gemini API key reactively
        viewModelScope.launch {
            appSettings.geminiApiKey.collect { key ->
                val hasGemini = !key.isNullOrBlank()
                _uiState.update { it.copy(isGeminiActive = hasGemini) }
                refreshProactiveChips(hasGemini)
            }
        }

        // Collect Gemini model reactively
        viewModelScope.launch {
            appSettings.geminiModel.collect { model ->
                _uiState.update { it.copy(geminiModel = model) }
            }
        }

        val hasGemini = !appSettings.geminiApiKey.value.isNullOrBlank()
        val initialModel = normalizeModel(appSettings.geminiModel.value)
        val restored = loadPersistedMessages().ifEmpty {
            listOf(buildWelcomeMessage(hasGemini, initialModel))
        }
        _uiState.update {
            it.copy(
                messages = restored,
                isGeminiActive = hasGemini,
                geminiModel = initialModel
            )
        }
        refreshProactiveChips(hasGemini)
    }

    private fun refreshProactiveChips(hasGemini: Boolean) {
        viewModelScope.launch {
            val chips = runCatching { executor.getProactiveSuggestions(hasGemini) }.getOrDefault(emptyList())
            if (chips.isNotEmpty()) {
                _uiState.update { state ->
                    val updatedMsgs = if (state.messages.size == 1 && state.messages.first().role == ChatMessage.Role.ASSISTANT && state.messages.first().actionCard == null) {
                        listOf(state.messages.first().copy(suggestions = chips))
                    } else state.messages
                    state.copy(proactiveChips = chips, messages = updatedMsgs)
                }
            }
        }
    }

    private fun normalizeModel(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.isEmpty() || trimmed.contains("1.5") || trimmed.contains("2.0")) {
            "gemini-2.5-flash"
        } else {
            trimmed
        }
    }

    private fun buildWelcomeMessage(hasGemini: Boolean, model: String): ChatMessage {
        val introText = if (hasGemini) {
            "Hi! I'm **Flow AI** powered by Google Gemini (`$model`). Ask me about your schedule, safe bunks, free study gaps, or tell me to add a class, task, exam, or mark attendance!"
        } else {
            "Hi! I'm **Flow AI** — your ClassFlow schedule assistant. Ask me about today's classes, free slots, bunk safety, exams, deadlines, or add a Gemini key for full AI planning."
        }
        val chips = if (hasGemini) {
            listOf("Today's schedule", "When am I free?", "Attendance status")
        } else {
            listOf("Setup Gemini", "Today's schedule", "Attendance status")
        }
        return ChatMessage(
            role = ChatMessage.Role.ASSISTANT,
            text = introText,
            actionCard = null,
            suggestions = chips
        )
    }

    fun openGeminiDialog() {
        _uiState.update { it.copy(showGeminiDialog = true) }
    }

    fun dismissGeminiDialog() {
        _uiState.update { it.copy(showGeminiDialog = false) }
    }

    fun setGeminiApiKey(key: String?) {
        appSettings.setGeminiApiKey(key)
    }

    fun setGeminiModel(model: String) {
        appSettings.setGeminiModel(model)
    }

    suspend fun testGeminiConnection(key: String, model: String): Result<String> =
        geminiClient.testConnection(key, model)

    fun onImageSelected(bitmap: Bitmap?) {
        _uiState.update {
            it.copy(
                selectedImage = bitmap,
                selectedExtraImages = emptyList(),
                attachedDocumentName = null
            )
        }
    }

    fun onDocumentAttached(fileName: String, pageBitmaps: List<Bitmap>) {
        if (pageBitmaps.isEmpty()) return
        _uiState.update {
            it.copy(
                selectedImage = pageBitmaps.first(),
                selectedExtraImages = pageBitmaps.drop(1),
                attachedDocumentName = fileName
            )
        }
    }

    fun onClearImage() {
        _uiState.update {
            it.copy(
                selectedImage = null,
                selectedExtraImages = emptyList(),
                attachedDocumentName = null
            )
        }
    }

    fun onVoiceInput(transcription: String) {
        val trimmed = transcription.trim()
        if (trimmed.isNotBlank()) {
            executeMessage(trimmed)
        }
    }

    fun setListeningVoice(listening: Boolean) {
        _uiState.update { it.copy(isListeningVoice = listening) }
    }

    fun onInputChange(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun onSuggestionClick(chip: String) {
        if (chip.equals("Connect Gemini", ignoreCase = true) || chip.equals("Setup Gemini", ignoreCase = true)) {
            openGeminiDialog()
            return
        }
        executeMessage(chip)
    }

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        val img = _uiState.value.selectedImage
        val docName = _uiState.value.attachedDocumentName
        if (text.isBlank() && img == null) return
        val effectiveText = when {
            text.isNotBlank() -> text
            !docName.isNullOrBlank() -> "Extract syllabus units and topics from $docName and save them to the matching course"
            else -> "Extract and schedule classes or syllabus items from this image"
        }
        executeMessage(effectiveText)
    }

    fun stopGeneration() {
        activeRequestJob?.cancel()
        activeRequestJob = null
        if (_uiState.value.isLoading) {
            val stoppedMsg = ChatMessage(
                role = ChatMessage.Role.ASSISTANT,
                text = "Generation stopped.",
                suggestions = _uiState.value.proactiveChips.ifEmpty { listOf("Daily briefing", "Today's schedule") }
            )
            appendAssistantMessage(stoppedMsg)
        }
    }

    fun retryQuery(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty() && !_uiState.value.isLoading) {
            executeMessage(clean)
        }
    }

    fun markSessionAttendanceFromCard(
        classId: String,
        courseId: String,
        dateStr: String,
        status: String
    ) {
        viewModelScope.launch {
            val canonical = AttendanceStatus.fromValue(status)?.value ?: AttendanceStatus.PRESENT.value
            val card = executor.markSessionAttendance(classId, courseId, dateStr, canonical)
            _uiState.update { state ->
                val refreshed = state.messages.map { msg ->
                    val existingCard = msg.actionCard
                    if (existingCard is ActionCard.TodayScheduleCard) {
                        msg.copy(
                            actionCard = existingCard.copy(
                                entries = existingCard.entries.map { entry ->
                                    if (entry.classId == classId && entry.dateStr == dateStr) {
                                        entry.copy(
                                            attendanceStatus = canonical,
                                            isCancelled = AttendanceStatus.isCancelled(canonical)
                                        )
                                    } else entry
                                }
                            )
                        )
                    } else msg
                }
                state.copy(messages = refreshed)
            }
            appendAssistantMessage(
                ChatMessage(
                    role = ChatMessage.Role.ASSISTANT,
                    text = card.detail,
                    actionCard = card,
                    suggestions = listOf("Show attendance", "Low attendance", "Today's schedule")
                )
            )
        }
    }

    fun completeTaskFromCard(taskId: String) {
        viewModelScope.launch {
            val card = executor.markTaskDoneById(taskId)
            _uiState.update { state ->
                val refreshed = state.messages.map { msg ->
                    when (val existingCard = msg.actionCard) {
                        is ActionCard.TasksCard -> msg.copy(
                            actionCard = existingCard.copy(
                                tasks = existingCard.tasks.filterNot { it.id == taskId }
                            )
                        )
                        is ActionCard.CancelledGapCard -> if (existingCard.suggestedTaskId == taskId) {
                            msg.copy(actionCard = existingCard.copy(suggestedTaskTitle = null, suggestedTaskId = null))
                        } else msg
                        else -> msg
                    }
                }
                state.copy(messages = refreshed)
            }
            appendAssistantMessage(
                ChatMessage(
                    role = ChatMessage.Role.ASSISTANT,
                    text = card.detail,
                    actionCard = card,
                    suggestions = listOf("Pending tasks", "Daily briefing")
                )
            )
        }
    }

    fun undoLastActionFromCard() {
        viewModelScope.launch {
            val card = executor.revertLastAction()
            val canStillUndo = executor.canUndo()
            _uiState.update { state ->
                val cleared = state.messages.map { msg ->
                    when (val c = msg.actionCard) {
                        is ActionCard.ConfirmationCard -> if (c.canUndo) msg.copy(actionCard = c.copy(canUndo = canStillUndo)) else msg
                        is ActionCard.SwapClassesCard -> if (c.canUndo) msg.copy(actionCard = c.copy(canUndo = canStillUndo)) else msg
                        is ActionCard.HolidayRangeCard -> if (c.canUndo) msg.copy(actionCard = c.copy(canUndo = canStillUndo)) else msg
                        else -> msg
                    }
                }
                state.copy(messages = cleared)
            }
            appendAssistantMessage(
                ChatMessage(
                    role = ChatMessage.Role.ASSISTANT,
                    text = card.detail,
                    actionCard = card,
                    suggestions = listOf("Today's schedule", "Show attendance", "Analyze my week")
                )
            )
        }
    }

    fun completeExamFromCard(examId: Long) {
        viewModelScope.launch {
            val card = executor.markExamDoneById(examId)
            _uiState.update { state ->
                val refreshed = state.messages.map { msg ->
                    val existing = msg.actionCard
                    if (existing is ActionCard.ExamsCard) {
                        msg.copy(actionCard = existing.copy(exams = existing.exams.filterNot { it.id == examId }))
                    } else msg
                }
                state.copy(messages = refreshed)
            }
            appendAssistantMessage(
                ChatMessage(
                    role = ChatMessage.Role.ASSISTANT,
                    text = card.detail,
                    actionCard = card,
                    suggestions = listOf("Upcoming exams", "Exam readiness", "Today's schedule")
                )
            )
        }
    }

    fun removeHolidayFromCard(holidayId: String) {
        viewModelScope.launch {
            val confirmation = executor.stageConfirmation(
                kind = PendingActionKind.REMOVE_HOLIDAY_BY_ID,
                title = "Remove Holiday?",
                detail = "Remove this holiday entry from your calendar?",
                confirmLabel = "Remove",
                isDestructive = true
            ) {
                val card = executor.removeHolidayById(holidayId)
                _uiState.update { state ->
                    val refreshed = state.messages.map { msg ->
                        val existing = msg.actionCard
                        if (existing is ActionCard.HolidaysCard) {
                            msg.copy(actionCard = existing.copy(holidays = existing.holidays.filterNot { it.id == holidayId }))
                        } else msg
                    }
                    state.copy(messages = refreshed)
                }
                card
            }
            appendAssistantMessage(
                ChatMessage(
                    role = ChatMessage.Role.ASSISTANT,
                    text = "Please confirm removing this holiday.",
                    actionCard = confirmation
                )
            )
        }
    }

    fun confirmPendingActionFromCard(confirmationId: String) {
        viewModelScope.launch {
            val resultCard = executor.confirmPendingAction(confirmationId)
            _uiState.update { state ->
                val updated = state.messages.map { msg ->
                    val c = msg.actionCard
                    if (c is ActionCard.PendingConfirmationCard && c.confirmationId == confirmationId) {
                        msg.copy(
                            actionCard = c.copy(
                                resolved = true,
                                resolution = if (resultCard != null) "Confirmed" else "Expired"
                            )
                        )
                    } else msg
                }
                state.copy(messages = updated)
            }
            if (resultCard == null) {
                appendAssistantMessage(
                    ChatMessage(
                        role = ChatMessage.Role.ASSISTANT,
                        text = "This confirmation request expired (for example after restarting the app). Please repeat the request if needed.",
                        actionCard = ActionCard.ConfirmationCard("Request Expired", "Please ask again to perform this action.", "ℹ️", status = ConfirmationStatus.INFO)
                    )
                )
            } else {
                val summary = when (resultCard) {
                    is ActionCard.ConfirmationCard -> resultCard.detail
                    is ActionCard.HolidayRangeCard -> "Declared ${resultCard.reason} for ${resultCard.dateRange}."
                    else -> "Confirmed and completed."
                }
                appendAssistantMessage(
                    ChatMessage(
                        role = ChatMessage.Role.ASSISTANT,
                        text = summary,
                        actionCard = resultCard,
                        suggestions = listOf("Today's schedule", "Show attendance", "Revert back")
                    )
                )
            }
        }
    }

    fun cancelPendingActionFromCard(confirmationId: String) {
        viewModelScope.launch {
            executor.cancelPendingAction(confirmationId)
            _uiState.update { state ->
                val updated = state.messages.map { msg ->
                    val c = msg.actionCard
                    if (c is ActionCard.PendingConfirmationCard && c.confirmationId == confirmationId) {
                        msg.copy(actionCard = c.copy(resolved = true, resolution = "Cancelled"))
                    } else msg
                }
                persistMessages(updated)
                state.copy(messages = updated)
            }
        }
    }

    fun generateRevisionPlanFromCard(courseName: String, examTitle: String?) {
        viewModelScope.launch {
            val card = executor.generateRevisionPlan(courseName, examTitle)
            appendAssistantMessage(
                ChatMessage(
                    role = ChatMessage.Role.ASSISTANT,
                    text = "${card.action}: ${card.detail}",
                    actionCard = card,
                    suggestions = listOf("Pending tasks", "Exam readiness", "Today's schedule")
                )
            )
        }
    }

    fun toggleSyllabusTopicFromCard(topicId: String) {
        viewModelScope.launch {
            val card = executor.toggleSyllabusTopicById(topicId)
            _uiState.update { state ->
                val refreshed = state.messages.map { msg ->
                    val existing = msg.actionCard
                    if (existing is ActionCard.SyllabusStatusCard) {
                        val updatedTopics = existing.topics.map { topic ->
                            if (topic.id == topicId) topic.copy(isCompleted = !topic.isCompleted) else topic
                        }
                        msg.copy(
                            actionCard = existing.copy(
                                completedCount = updatedTopics.count { it.isCompleted },
                                topics = updatedTopics
                            )
                        )
                    } else msg
                }
                state.copy(messages = refreshed)
            }
            refreshProactiveChips(_uiState.value.isGeminiActive)
            // Keep brief confirmation Toast-style in chat only if not viewing card? No, ticking inline already gives instant visual feedback.
            if (card.icon == "ℹ️") {
                appendAssistantMessage(ChatMessage(role = ChatMessage.Role.ASSISTANT, text = card.detail, actionCard = card))
            }
        }
    }

    private fun executeMessage(text: String) {
        val historySnapshot = _uiState.value.messages
        val attachedImage = _uiState.value.selectedImage
        val extraImages = _uiState.value.selectedExtraImages
        val docName = _uiState.value.attachedDocumentName
        val displayUserText = if (!docName.isNullOrBlank()) "$text\n📎 $docName" else if (attachedImage != null) "$text\n🖼️ Attached photo" else text
        val userMsg = ChatMessage(role = ChatMessage.Role.USER, text = displayUserText)

        _uiState.update {
            val nextMessages = it.messages + userMsg
            persistMessages(nextMessages)
            it.copy(
                messages = nextMessages,
                inputText = "",
                selectedImage = null,
                selectedExtraImages = emptyList(),
                attachedDocumentName = null,
                isLoading = true
            )
        }

        activeRequestJob?.cancel()
        activeRequestJob = viewModelScope.launch {
            try {
                val response = orchestrator.process(
                    userText = text,
                    history = historySnapshot,
                    imageBitmap = attachedImage,
                    extraImages = extraImages,
                    documentName = docName
                )
                val isRetryableError = (response.card as? ActionCard.ErrorCard)?.canRetry == true
                val assistantMsg = ChatMessage(
                    role = ChatMessage.Role.ASSISTANT,
                    text = response.text,
                    actionCard = response.card,
                    suggestions = response.suggestions,
                    retryQuery = if (isRetryableError) text else null
                )
                appendAssistantMessage(assistantMsg)
                refreshProactiveChips(_uiState.value.isGeminiActive)
            } catch (_: CancellationException) {
                // Handled gracefully by stopGeneration()
            } catch (e: Exception) {
                val errorMsg = ChatMessage(
                    role = ChatMessage.Role.ASSISTANT,
                    text = "Sorry, something went wrong (${e.localizedMessage ?: "unexpected error"}).",
                    actionCard = ActionCard.ErrorCard("Request failed. Tap Retry to try again.", canRetry = true),
                    retryQuery = text
                )
                appendAssistantMessage(errorMsg)
            }
        }
    }

    private fun appendAssistantMessage(assistantMsg: ChatMessage) {
        _uiState.update { state ->
            val nextMessages = state.messages + assistantMsg
            persistMessages(nextMessages)
            state.copy(
                messages = nextMessages,
                isLoading = false
            )
        }
    }

    private fun persistMessages(messages: List<ChatMessage>) {
        val tail = messages.takeLast(40)
        val arr = JSONArray()
        tail.forEach { msg ->
            if (msg.text.isBlank() && msg.actionCard == null) return@forEach
            val obj = JSONObject().apply {
                put("id", msg.id)
                put("role", msg.role.name)
                put("text", msg.text)
                put("ts", msg.timestampMs)
                msg.retryQuery?.let { put("retryQuery", it) }
                msg.actionCard?.let { put("actionCard", ActionCardJsonCodec.encode(it)) }
                if (msg.suggestions.isNotEmpty()) {
                    put("suggestions", JSONArray(msg.suggestions))
                }
            }
            arr.put(obj)
        }
        appSettings.setFlowAiChatHistoryJson(arr.toString())
    }

    private fun loadPersistedMessages(): List<ChatMessage> {
        val raw = appSettings.getFlowAiChatHistoryJson() ?: return emptyList()
        val canUndoNow = executor.canUndo()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val roleName = obj.optString("role")
                    val role = runCatching { ChatMessage.Role.valueOf(roleName) }.getOrNull() ?: continue
                    val text = obj.optString("text")
                    val restoredCard = ActionCardJsonCodec.decode(obj.optJSONObject("actionCard"), canUndoNow)
                    if (text.isBlank() && restoredCard == null) continue
                    val sugArr = obj.optJSONArray("suggestions")
                    val suggestions = buildList {
                        if (sugArr != null) {
                            for (j in 0 until sugArr.length()) {
                                val s = sugArr.optString(j)
                                if (s.isNotBlank()) add(s)
                            }
                        }
                    }
                    add(
                        ChatMessage(
                            id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                            role = role,
                            text = text,
                            timestampMs = obj.optLong("ts", System.currentTimeMillis()),
                            actionCard = restoredCard,
                            suggestions = suggestions,
                            retryQuery = if (obj.has("retryQuery") && !obj.isNull("retryQuery")) {
                                obj.optString("retryQuery").takeIf { it.isNotBlank() }
                            } else null
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun clearHistory() {
        activeRequestJob?.cancel()
        activeRequestJob = null
        viewModelScope.launch { executor.clearPendingConfirmations() }
        appSettings.setFlowAiChatHistoryJson(null)
        _uiState.update { state ->
            val welcome = buildWelcomeMessage(state.isGeminiActive, normalizeModel(state.geminiModel))
                .copy(suggestions = state.proactiveChips.ifEmpty { buildWelcomeMessage(state.isGeminiActive, normalizeModel(state.geminiModel)).suggestions })
            state.copy(
                messages = listOf(welcome),
                inputText = "",
                isLoading = false,
                selectedImage = null,
                selectedExtraImages = emptyList(),
                attachedDocumentName = null
            )
        }
        refreshProactiveChips(_uiState.value.isGeminiActive)
    }
}

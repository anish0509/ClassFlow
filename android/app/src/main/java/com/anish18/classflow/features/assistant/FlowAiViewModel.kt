package com.anish18.classflow.features.assistant

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anish18.classflow.core.ai.AssistantOrchestrator
import com.anish18.classflow.core.ai.ChatMessage
import com.anish18.classflow.core.ai.GeminiAssistantClient
import com.anish18.classflow.core.data.repository.AppSettings
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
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
    val isListeningVoice: Boolean = false
)

@HiltViewModel
class FlowAiViewModel @Inject constructor(
    private val orchestrator: AssistantOrchestrator,
    private val geminiClient: GeminiAssistantClient,
    private val appSettings: AppSettings
) : ViewModel() {

    val geminiApiKey: StateFlow<String?> = appSettings.geminiApiKey
    val geminiModel: StateFlow<String> = appSettings.geminiModel

    private val _uiState = MutableStateFlow(FlowAiUiState())
    val uiState: StateFlow<FlowAiUiState> = _uiState.asStateFlow()

    init {
        // Collect Gemini API key reactively
        viewModelScope.launch {
            appSettings.geminiApiKey.collect { key ->
                val hasGemini = !key.isNullOrBlank()
                _uiState.update { it.copy(isGeminiActive = hasGemini) }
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
        _uiState.update {
            it.copy(
                messages = listOf(buildWelcomeMessage(hasGemini, initialModel)),
                isGeminiActive = hasGemini,
                geminiModel = initialModel
            )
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

    private fun executeMessage(text: String) {
        val attachedImage = _uiState.value.selectedImage
        val extraImages = _uiState.value.selectedExtraImages
        val docName = _uiState.value.attachedDocumentName
        val userMsg = ChatMessage(role = ChatMessage.Role.USER, text = text)

        _uiState.update {
            it.copy(
                messages = it.messages + userMsg,
                inputText = "",
                selectedImage = null,
                selectedExtraImages = emptyList(),
                attachedDocumentName = null,
                isLoading = true
            )
        }

        viewModelScope.launch {
            try {
                val response = orchestrator.process(
                    userText = text,
                    history = _uiState.value.messages,
                    imageBitmap = attachedImage,
                    extraImages = extraImages,
                    documentName = docName
                )
                val assistantMsg = ChatMessage(
                    role = ChatMessage.Role.ASSISTANT,
                    text = response.text,
                    actionCard = response.card,
                    suggestions = response.suggestions
                )
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages + assistantMsg,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                val errorMsg = ChatMessage(
                    role = ChatMessage.Role.ASSISTANT,
                    text = "Sorry, something went wrong. Please try again."
                )
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages + errorMsg,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun clearHistory() {
        _uiState.update { state ->
            state.copy(
                messages = listOf(buildWelcomeMessage(state.isGeminiActive, normalizeModel(state.geminiModel))),
                inputText = "",
                selectedImage = null,
                selectedExtraImages = emptyList(),
                attachedDocumentName = null
            )
        }
    }
}

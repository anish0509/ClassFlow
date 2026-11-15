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
        val introText = if (hasGemini) {
            "Hi! I'm **Flow AI** ✨ powered by **Google Gemini** with native timetable tools.\n\nAsk me anything about your schedule, bunk calculations, exams, assignments, or ask for academic advice!"
        } else {
            "Hi! I'm **Flow AI** 👋 — your academic assistant with offline semantic intelligence.\n\nAsk me about your schedule, attendance, tasks, exams, or tap **Connect Gemini** in the header to unlock deep reasoning & AI study plans."
        }

        val welcome = ChatMessage(
            role = ChatMessage.Role.ASSISTANT,
            text = introText,
            actionCard = null,
            suggestions = if (hasGemini) listOf("What's today?", "My attendance", "Upcoming tasks", "Stats overview")
                else listOf("Connect Gemini", "What's today?", "My attendance", "Upcoming tasks")
        )
        _uiState.update {
            it.copy(
                messages = listOf(welcome),
                isGeminiActive = hasGemini,
                geminiModel = appSettings.geminiModel.value
            )
        }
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
        _uiState.update { it.copy(selectedImage = bitmap) }
    }

    fun onClearImage() {
        _uiState.update { it.copy(selectedImage = null) }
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
        if (chip.equals("Connect Gemini", ignoreCase = true)) {
            openGeminiDialog()
            return
        }
        executeMessage(chip)
    }

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        val img = _uiState.value.selectedImage
        if (text.isBlank() && img == null) return
        val effectiveText = if (text.isBlank() && img != null) "Extract and schedule classes from this timetable image" else text
        executeMessage(effectiveText)
    }

    private fun executeMessage(text: String) {
        val attachedImage = _uiState.value.selectedImage
        val userMsg = ChatMessage(role = ChatMessage.Role.USER, text = text)

        _uiState.update {
            it.copy(
                messages = it.messages + userMsg,
                inputText = "",
                selectedImage = null,
                isLoading = true
            )
        }

        viewModelScope.launch {
            try {
                val response = orchestrator.process(
                    userText = text,
                    history = _uiState.value.messages,
                    imageBitmap = attachedImage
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
        _uiState.update {
            it.copy(
                messages = it.messages.take(1), // keep the welcome message
                inputText = ""
            )
        }
    }
}

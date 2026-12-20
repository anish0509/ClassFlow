package com.anish18.classflow.core.ai

import android.content.Context
import android.content.pm.ApplicationInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.anish18.classflow.core.data.repository.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Intelligent Hybrid Orchestrator for ClassFlow.
 *
 * Execution flow:
 *   1. If Gemini API key is configured AND validated internet is connected:
 *      Routes to Google Gemini 2.5 (via [GeminiModels]) with Native Tool / Function Calling.
 *   2. If Gemini encounters a non-cancellation issue (quota, network, timeout) OR when offline:
 *      Falls back to [DeterministicOrchestrator] (100% offline).
 *      Always rethrows [CancellationException] so cancelled requests never trigger fallback mutations.
 */
@Singleton
class HybridOrchestrator @Inject constructor(
    private val deterministicOrchestrator: DeterministicOrchestrator,
    private val geminiClient: GeminiAssistantClient,
    private val appSettings: AppSettings,
    @ApplicationContext private val context: Context
) : AssistantOrchestrator {

    override fun clearPendingState() {
        deterministicOrchestrator.clearPendingAction()
    }

    override suspend fun process(
        userText: String,
        history: List<ChatMessage>,
        imageBitmap: android.graphics.Bitmap?,
        extraImages: List<android.graphics.Bitmap>,
        documentName: String?
    ): AssistantResponse {
        val hasAttachment = imageBitmap != null || extraImages.isNotEmpty()
        val intent = IntentParser.parse(userText)

        // 1. Zero-Quota Deterministic Pre-filter:
        // Intercept Off-Topic prompts and App Guidance questions immediately ONLY when no attachment is present.
        if (!hasAttachment && (intent is UserIntent.OffTopic || intent is UserIntent.AppGuidance)) {
            deterministicOrchestrator.clearPendingAction()
            return deterministicOrchestrator.executeIntent(intent)
        }

        // Read API key ONCE to prevent TOCTOU races between check and Gemini call.
        val apiKey = appSettings.geminiApiKey.value?.trim()

        if (!apiKey.isNullOrBlank() && isNetworkAvailable()) {
            deterministicOrchestrator.clearPendingAction()
            try {
                return geminiClient.process(
                    userText = userText,
                    history = history,
                    imageBitmap = imageBitmap,
                    extraImages = extraImages,
                    documentName = documentName,
                    apiKeyOverride = apiKey
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (isDebugBuild()) {
                    android.util.Log.e("HybridOrchestrator", "Gemini online call failed (${e::class.simpleName})")
                }
                val friendlyReason = classifyGeminiError(e)

                // Multimodal attachments and open-ended prompts cannot be handled by offline regex NLU.
                if (hasAttachment || intent is UserIntent.Unknown) {
                    return AssistantResponse(
                        text = friendlyReason,
                        card = ActionCard.ErrorCard(reason = friendlyReason, canRetry = true),
                        suggestions = listOf("Daily briefing", "Today's schedule", "Setup Gemini")
                    )
                }

                val fallback = deterministicOrchestrator.process(userText, history, null, emptyList(), null)
                return fallback.copy(
                    text = "${fallback.text}\n\n_Offline fallback used — ${friendlyReason}_"
                )
            }
        }

        return deterministicOrchestrator.process(userText, history, imageBitmap, extraImages, documentName)
    }

    private fun isDebugBuild(): Boolean = runCatching {
        (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
    }.getOrDefault(false)

    private fun classifyGeminiError(e: Exception): String {
        val raw = e.message.orEmpty()
        return when {
            raw.contains("429") || raw.contains("RESOURCE_EXHAUSTED") || raw.contains("quota", ignoreCase = true) ->
                "Gemini rate limit or quota reached. Try again shortly or switch to 2.5 Flash-Lite in Setup."
            raw.contains("401") || raw.contains("403") || raw.contains("API_KEY_INVALID", ignoreCase = true) || raw.contains("API key", ignoreCase = true) ->
                "Gemini API key was rejected. Tap Setup to verify your API key."
            raw.contains("timeout", ignoreCase = true) || raw.contains("ConnectException", ignoreCase = true) || raw.contains("UnknownHost", ignoreCase = true) ->
                "Could not reach Gemini servers (connection timeout)."
            raw.contains("blocked", ignoreCase = true) || raw.contains("SAFETY", ignoreCase = true) ->
                "Gemini blocked this request due to content safety filters."
            else -> "Gemini is temporarily unavailable. Please try again."
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}

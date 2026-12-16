package com.anish18.classflow.core.ai

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.anish18.classflow.core.data.repository.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Intelligent Hybrid Orchestrator for ClassFlow.
 *
 * Execution flow:
 *   1. If Gemini API key is configured AND internet is connected:
 *      Routes to Google Gemini 1.5/2.0 with Native Tool / Function Calling.
 *   2. If Gemini encounters an issue (quota, network, timeout) OR when offline:
 *      Seamlessly and instantaneously falls back to DeterministicOrchestrator (100% offline).
 */
@Singleton
class HybridOrchestrator @Inject constructor(
    private val deterministicOrchestrator: DeterministicOrchestrator,
    private val geminiClient: GeminiAssistantClient,
    private val appSettings: AppSettings,
    @ApplicationContext private val context: Context
) : AssistantOrchestrator {

    override suspend fun process(
        userText: String,
        history: List<ChatMessage>,
        imageBitmap: android.graphics.Bitmap?,
        extraImages: List<android.graphics.Bitmap>,
        documentName: String?
    ): AssistantResponse {
        // 1. Zero-Quota Deterministic Pre-filter:
        // Intercept Off-Topic prompts and App Guidance questions immediately.
        // This preserves Gemini API quota and guarantees strict ClassFlow domain enforcement.
        val intent = IntentParser.parse(userText)
        if (intent is UserIntent.OffTopic || intent is UserIntent.AppGuidance) {
            return deterministicOrchestrator.executeIntent(intent)
        }

        val apiKey = appSettings.geminiApiKey.value?.trim()

        if (!apiKey.isNullOrBlank() && isNetworkAvailable()) {
            try {
                return geminiClient.process(userText, history, imageBitmap, extraImages, documentName)
            } catch (e: Exception) {
                android.util.Log.e("HybridOrchestrator", "Gemini online call failed", e)
                val fallback = deterministicOrchestrator.process(userText, history, imageBitmap, extraImages, documentName)
                val rawMsg = e.localizedMessage ?: e.message ?: "Unknown error"
                val isQuota = rawMsg.contains("429") || rawMsg.contains("RESOURCE_EXHAUSTED") || rawMsg.contains("quota", ignoreCase = true)
                val isTimeout = rawMsg.contains("timeout", ignoreCase = true) || rawMsg.contains("ConnectException", ignoreCase = true)
                
                return fallback
            }
        }

        return deterministicOrchestrator.process(userText, history, imageBitmap, extraImages, documentName)
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

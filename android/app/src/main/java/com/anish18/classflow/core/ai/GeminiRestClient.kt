package com.anish18.classflow.core.ai

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight, zero-dependency Gemini REST v1beta client replacing the deprecated
 * `com.google.ai.client.generativeai:generativeai:0.9.0` SDK.
 *
 * Uses the `x-goog-api-key` header (keeping keys out of URLs) and preserves raw model
 * response parts across function-calling turns (including thought signatures).
 */
internal object GeminiRestClient {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val MAX_RESPONSE_BYTES = 4 * 1024 * 1024

    data class ParsedFunctionCall(
        val name: String,
        val args: Map<String, String?>
    )

    data class GenerateResponse(
        val text: String?,
        val modelContent: JSONObject?,
        val functionCalls: List<ParsedFunctionCall>
    )

    suspend fun generateContent(
        apiKey: String,
        modelName: String,
        contents: JSONArray,
        systemInstruction: String? = null,
        functionDeclarations: JSONArray? = null,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 45_000
    ): GenerateResponse = withContext(Dispatchers.IO) {
        val encodedModel = URLEncoder.encode(modelName.trim(), "UTF-8").replace("+", "%20")
        val endpoint = "$BASE_URL/$encodedModel:generateContent"

        val body = JSONObject().apply {
            put("contents", contents)
            if (!systemInstruction.isNullOrBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemInstruction))
                    )
                )
            }
            if (functionDeclarations != null && functionDeclarations.length() > 0) {
                put(
                    "tools",
                    JSONArray().put(JSONObject().put("functionDeclarations", functionDeclarations))
                )
            }
            put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.25)
                    .put("maxOutputTokens", 4096)
            )
        }

        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey.trim())
        }

        try {
            connection.outputStream.use { out ->
                out.write(body.toString().toByteArray(StandardCharsets.UTF_8))
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val rawResponse = stream?.use { readBoundedUtf8(it) }.orEmpty()

            if (code !in 200..299) {
                val apiError = runCatching {
                    JSONObject(rawResponse).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                throw IllegalStateException(apiError ?: "Gemini API error (HTTP $code)")
            }

            parseResponse(rawResponse)
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseResponse(rawJson: String): GenerateResponse {
        val root = JSONObject(rawJson)
        val candidates = root.optJSONArray("candidates")
            ?: return GenerateResponse(null, null, emptyList())
        if (candidates.length() == 0) {
            return GenerateResponse(null, null, emptyList())
        }

        val contentObj = candidates.optJSONObject(0)?.optJSONObject("content")
            ?: return GenerateResponse(null, null, emptyList())
        val parts = contentObj.optJSONArray("parts") ?: JSONArray()

        val textBuilder = StringBuilder()
        val calls = mutableListOf<ParsedFunctionCall>()

        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val isThought = part.optBoolean("thought", false)
            if (!isThought && part.has("text") && !part.isNull("text")) {
                val segment = part.optString("text")
                if (segment.isNotEmpty()) {
                    if (textBuilder.isNotEmpty()) textBuilder.append("\n")
                    textBuilder.append(segment)
                }
            }
            val fc = part.optJSONObject("functionCall")
            if (fc != null) {
                val fnName = fc.optString("name").trim()
                if (fnName.isNotEmpty()) {
                    val argsObj = fc.optJSONObject("args")
                    val argsMap = mutableMapOf<String, String?>()
                    if (argsObj != null) {
                        val keys = argsObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            argsMap[k] = if (argsObj.isNull(k)) null else argsObj.opt(k)?.toString()
                        }
                    }
                    calls += ParsedFunctionCall(fnName, argsMap)
                }
            }
        }

        return GenerateResponse(
            text = textBuilder.toString().takeIf { it.isNotBlank() },
            modelContent = contentObj,
            functionCalls = calls
        )
    }

    private fun readBoundedUtf8(stream: InputStream): String {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > MAX_RESPONSE_BYTES) {
                throw IllegalStateException("Gemini response exceeded size limit.")
            }
            out.write(buffer, 0, read)
        }
        return String(out.toByteArray(), StandardCharsets.UTF_8)
    }
}

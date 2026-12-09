package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Optional on-phone localhost server adapter (default http://127.0.0.1:11434)
 * supporting local Termux Ollama (/api/generate) and llama.cpp (/v1/chat/completions).
 */
class LocalhostLlmClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun generate(
        baseUrl: String,
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Localhost URL is empty."))
        }

        // Attempt Ollama /api/generate first, then OpenAI-compatible llama.cpp /v1/chat/completions
        val ollamaResult = callOllamaGenerate(cleanBase, modelName, systemPrompt, userPrompt)
        if (ollamaResult.isSuccess) return@withContext ollamaResult

        callOpenAiCompatible(cleanBase, modelName, systemPrompt, userPrompt)
    }

    suspend fun pingServer(baseUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        runCatching {
            val req = Request.Builder()
                .url("$cleanBase/api/tags")
                .get()
                .build()
            val start = System.currentTimeMillis()
            client.newCall(req).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                if (resp.isSuccessful) {
                    "Connected to local server (HTTP ${resp.code}, ${elapsed}ms)"
                } else {
                    error("Local server returned HTTP ${resp.code}")
                }
            }
        }
    }

    private fun callOllamaGenerate(
        cleanBase: String,
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = runCatching {
        val payload = JSONObject().apply {
            put("model", modelName.ifBlank { "qwen2.5:1.5b" })
            put("system", systemPrompt)
            put("prompt", userPrompt)
            put("stream", false)
            put("options", JSONObject().apply {
                put("temperature", 0.2)
                put("num_predict", 256)
            })
        }
        val req = Request.Builder()
            .url("$cleanBase/api/generate")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("Ollama HTTP ${resp.code}")
            }
            val parsed = JSONObject(bodyStr)
            parsed.optString("response", "").trim()
                .ifBlank { error("Empty response from localhost Ollama.") }
        }
    }

    private fun callOpenAiCompatible(
        cleanBase: String,
        modelName: String,
        systemPrompt: String,
        userPrompt: String
    ): Result<String> = runCatching {
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }
        val payload = JSONObject().apply {
            put("model", modelName.ifBlank { "local-model" })
            put("messages", messages)
            put("temperature", 0.2)
            put("max_tokens", 256)
        }
        val req = Request.Builder()
            .url("$cleanBase/v1/chat/completions")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { resp ->
            val bodyStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("Local server HTTP ${resp.code}")
            }
            val root = JSONObject(bodyStr)
            val choices = root.optJSONArray("choices")
            val content = choices?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content", "")
                .orEmpty()
                .trim()
            content.ifBlank { error("Empty response from localhost llama.cpp server.") }
        }
    }
}

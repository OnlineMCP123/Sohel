package com.example.ai

import org.json.JSONObject

data class ExtractedToolCall(
    val connectorId: String,
    val action: String,
    val params: Map<String, String>,
    val reply: String
)

/**
 * Robust balanced-brace JSON extractor designed for compact quantized local LLMs
 * that occasionally wrap tool JSON inside markdown code blocks or conversational prose.
 */
object BalancedJsonExtractor {

    fun extractJsonBlock(rawOutput: String): String? {
        if (rawOutput.isBlank()) return null

        var startIndex = -1
        var depth = 0
        var inString = false
        var escaping = false

        for (i in rawOutput.indices) {
            val ch = rawOutput[i]
            if (inString) {
                if (escaping) {
                    escaping = false
                } else if (ch == '\\') {
                    escaping = true
                } else if (ch == '"') {
                    inString = false
                }
                continue
            }

            when (ch) {
                '"' -> inString = true
                '{' -> {
                    if (depth == 0) startIndex = i
                    depth++
                }
                '}' -> {
                    if (depth > 0) {
                        depth--
                        if (depth == 0 && startIndex >= 0) {
                            val candidate = rawOutput.substring(startIndex, i + 1)
                            if (candidate.contains(":")) {
                                return candidate
                            }
                            startIndex = -1
                        }
                    }
                }
            }
        }
        return null
    }

    fun parseToolCall(rawOutput: String): ExtractedToolCall? {
        val jsonText = extractJsonBlock(rawOutput) ?: return null
        return runCatching {
            val root = JSONObject(jsonText)
            val connector = root.optString("connector", "none").trim()
            val action = root.optString("action", "chat").trim()
            val reply = root.optString("reply", "").trim()
            val paramsObj = root.optJSONObject("params")
            val params = mutableMapOf<String, String>()
            if (paramsObj != null) {
                val keys = paramsObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = paramsObj.opt(key)
                    if (value != null && value != JSONObject.NULL) {
                        params[key] = value.toString()
                    }
                }
            }
            ExtractedToolCall(
                connectorId = connector,
                action = action,
                params = params,
                reply = reply
            )
        }.getOrNull()
    }
}

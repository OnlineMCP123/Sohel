package com.example.connectors

import android.content.Context
import com.example.data.local.CustomWebhookEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Dynamic user-created local/LAN webhook connector (PC bridges, local n8n, Home Assistant webhooks).
 */
class DynamicWebhookConnector(
    val webhook: CustomWebhookEntity
) : JarvisConnector {

    override val id: String = "webhook_${webhook.id}"
    override val name: String = webhook.name
    override val description: String = webhook.description.ifBlank {
        "${webhook.httpMethod} ${webhook.endpointUrl}"
    }
    override val category: ConnectorCategory = ConnectorCategory.CUSTOM_WEBHOOK
    override val isCustom: Boolean = true

    override val actions: List<ConnectorAction> = listOf(
        ConnectorAction(
            name = "trigger_webhook",
            description = "Execute ${webhook.httpMethod} ${webhook.endpointUrl}" +
                if (webhook.triggerKeywords.isNotBlank()) " (Triggers: ${webhook.triggerKeywords})" else "",
            params = listOf(
                ActionParam("command", "string", "Original voice or text command", required = false)
            )
        )
    )

    override suspend fun execute(
        action: String,
        params: Map<String, String>,
        context: Context
    ): ConnectorResult {
        val result = executeWebhookRequest(
            endpointUrl = webhook.endpointUrl,
            httpMethod = webhook.httpMethod,
            authHeader = webhook.authHeader,
            commandText = params["command"].orEmpty()
        )
        return result.fold(
            onSuccess = { (code, latencyMs, _) ->
                ConnectorResult(
                    success = true,
                    spokenEnglish = "Done, Sir. ${webhook.name} responded with status $code in $latencyMs milliseconds.",
                    spokenHinglish = "Bilkul Sir, ${webhook.name} execute ho gaya (HTTP $code, ${latencyMs}ms).",
                    spokenHindi = "जी सर, ${webhook.name} सफलतापूर्वक चला दिया गया (HTTP $code)।",
                    detail = "HTTP $code • ${latencyMs}ms"
                )
            },
            onFailure = { err ->
                ConnectorResult(
                    success = false,
                    spokenEnglish = "The ${webhook.name} webhook could not be reached, Sir: ${err.message ?: "connection failed"}.",
                    spokenHinglish = "Sir, ${webhook.name} webhook connect nahi ho paya.",
                    detail = err.message ?: "Connection error"
                )
            }
        )
    }

    companion object {
        private val client = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()

        private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

        suspend fun executeWebhookRequest(
            endpointUrl: String,
            httpMethod: String,
            authHeader: String,
            commandText: String
        ): Result<Triple<Int, Long, String>> = withContext(Dispatchers.IO) {
            val url = endpointUrl.trim()
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                return@withContext Result.failure(
                    IllegalArgumentException("Endpoint URL must start with http:// or https://")
                )
            }
            runCatching {
                val builder = Request.Builder().url(url)
                val trimmedAuth = authHeader.trim()
                if (trimmedAuth.isNotEmpty()) {
                    if (trimmedAuth.contains(":")) {
                        val headerName = trimmedAuth.substringBefore(":").trim()
                        val headerVal = trimmedAuth.substringAfter(":").trim()
                        builder.header(headerName, headerVal)
                    } else {
                        builder.header("Authorization", trimmedAuth)
                    }
                }

                if (httpMethod.equals("GET", ignoreCase = true)) {
                    builder.get()
                } else {
                    val payload = JSONObject().apply {
                        put("source", "jarvis_local_assistant")
                        put("command", commandText)
                        put("timestamp", System.currentTimeMillis())
                    }
                    builder.post(payload.toString().toRequestBody(jsonMediaType))
                }

                val start = System.currentTimeMillis()
                client.newCall(builder.build()).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val snippet = resp.body?.string().orEmpty().take(120)
                    if (!resp.isSuccessful) {
                        error("HTTP ${resp.code}: ${snippet.ifBlank { resp.message }}")
                    }
                    Triple(resp.code, elapsed, snippet)
                }
            }
        }
    }
}

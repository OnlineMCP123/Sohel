package com.example.connectors

import android.content.Context
import com.example.data.local.JarvisPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Local Wi-Fi Home Assistant REST API Connector for lights, switches, fans, AC, and scenes.
 * Runs strictly on the user's private local LAN without cloud relays.
 */
class SmartHomeConnector(
    private val preferences: JarvisPreferences
) : JarvisConnector {

    override val id: String = "smart_home"
    override val name: String = "Smart Home (Local HA)"
    override val description: String =
        "Control lights, switches, fans, AC, and scenes via your local Wi-Fi Home Assistant REST API."
    override val category: ConnectorCategory = ConnectorCategory.SMART_HOME

    override val actions: List<ConnectorAction> = listOf(
        ConnectorAction(
            name = "control_device",
            description = "Turn a local Home Assistant light, fan, switch, or AC on or off",
            params = listOf(
                ActionParam("domain", "string", "light, switch, fan, or climate"),
                ActionParam("entity_name", "string", "Friendly entity name or entity_id"),
                ActionParam("state", "string", "on or off")
            )
        ),
        ConnectorAction(
            name = "activate_scene",
            description = "Activate a Home Assistant scene",
            params = listOf(ActionParam("entity_name", "string", "Scene name or entity_id"))
        )
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    override suspend fun execute(
        action: String,
        params: Map<String, String>,
        context: Context
    ): ConnectorResult = withContext(Dispatchers.IO) {
        val settings = preferences.getSettingsSnapshot()
        val baseUrl = settings.homeAssistantUrl.trim().trimEnd('/')
        val token = settings.homeAssistantToken.trim()

        if (baseUrl.isEmpty() || token.isEmpty()) {
            return@withContext ConnectorResult(
                success = false,
                spokenEnglish = "Please configure your local Home Assistant URL and access token in AI & Voice settings first, Sir.",
                spokenHinglish = "Sir, pehle AI & Voice settings mein apna local Home Assistant URL aur token add kar dein.",
                spokenHindi = "सर, कृपया पहले सेटिंग्स में अपना लोकल होम असिस्टेंट यूआरएल और टोकन दर्ज करें।"
            )
        }

        val domain = params["domain"]?.lowercase(Locale.ROOT)?.ifBlank { "light" } ?: "light"
        val rawName = params["entity_name"]?.trim()?.ifBlank { "living_room" } ?: "living_room"
        val state = params["state"]?.lowercase(Locale.ROOT) ?: "on"

        val normalizedSlug = rawName
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_]+"), "_")
            .trim('_')
        val entityId = if (normalizedSlug.contains(".")) normalizedSlug else "$domain.$normalizedSlug"

        val service = when {
            action == "activate_scene" || domain == "scene" -> "turn_on"
            state == "off" -> "turn_off"
            else -> "turn_on"
        }
        val targetDomain = if (action == "activate_scene") "scene" else domain

        val url = "$baseUrl/api/services/$targetDomain/$service"
        val payload = JSONObject().put("entity_id", entityId).toString()

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Content-Type", "application/json")
            .post(payload.toRequestBody(jsonType))
            .build()

        runCatching {
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    val stateWord = if (service == "turn_off") "off" else "on"
                    ConnectorResult(
                        success = true,
                        spokenEnglish = "Local smart home command sent: $rawName switched $stateWord, Sir.",
                        spokenHinglish = "Bilkul Sir, $rawName $stateWord kar diya hai.",
                        spokenHindi = "जी सर, $rawName को $stateWord कर दिया है।",
                        detail = "HTTP ${resp.code} • $entityId"
                    )
                } else {
                    ConnectorResult(
                        success = false,
                        spokenEnglish = "Home Assistant returned status ${resp.code} for $entityId, Sir.",
                        spokenHinglish = "Sir, Home Assistant se status ${resp.code} aaya ($entityId).",
                        detail = "HTTP ${resp.code}"
                    )
                }
            }
        }.getOrElse { err ->
            ConnectorResult(
                success = false,
                spokenEnglish = "I couldn't reach your local Home Assistant server on Wi-Fi, Sir.",
                spokenHinglish = "Sir, local Wi-Fi Home Assistant server se connect nahi ho paya.",
                detail = err.message ?: "Network unreachable"
            )
        }
    }

    suspend fun testConnection(baseUrl: String, token: String): Result<String> =
        withContext(Dispatchers.IO) {
            val cleanBase = baseUrl.trim().trimEnd('/')
            if (cleanBase.isEmpty() || token.isBlank()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Enter both Home Assistant URL and Long-Lived Access Token.")
                )
            }
            runCatching {
                val start = System.currentTimeMillis()
                val req = Request.Builder()
                    .url("$cleanBase/api/")
                    .header("Authorization", "Bearer ${token.trim()}")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    if (resp.isSuccessful) {
                        "Home Assistant API Online (HTTP ${resp.code}, ${elapsed}ms)"
                    } else {
                        error("Home Assistant HTTP ${resp.code}")
                    }
                }
            }
        }
}

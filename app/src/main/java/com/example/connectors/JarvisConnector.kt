package com.example.connectors

import android.content.Context

enum class ConnectorCategory(val label: String) {
    SYSTEM("Device & System"),
    COMMUNICATION("Messaging & Calls"),
    MEDIA_WEB("Media & Navigation"),
    SMART_HOME("Local Smart Home"),
    PRODUCTIVITY("Private Notes & Calendar"),
    CUSTOM_WEBHOOK("Custom LAN Webhook")
}

data class ActionParam(
    val name: String,
    val type: String,
    val description: String,
    val required: Boolean = true
)

data class ConnectorAction(
    val name: String,
    val description: String,
    val params: List<ActionParam> = emptyList()
)

data class ConnectorResult(
    val success: Boolean,
    val spokenEnglish: String,
    val spokenHinglish: String = spokenEnglish,
    val spokenHindi: String = spokenHinglish,
    val detail: String = ""
)

/**
 * Clean pluggable contract for every built-in and custom JARVIS connector.
 */
interface JarvisConnector {
    val id: String
    val name: String
    val description: String
    val category: ConnectorCategory
    val actions: List<ConnectorAction>
    val isCustom: Boolean get() = false

    suspend fun execute(
        action: String,
        params: Map<String, String>,
        context: Context
    ): ConnectorResult
}

package com.example.connectors

import android.content.Context
import com.example.data.local.CustomWebhookEntity
import com.example.data.local.JarvisRepository

data class ConnectorUiItem(
    val id: String,
    val name: String,
    val description: String,
    val category: ConnectorCategory,
    val actions: List<ConnectorAction>,
    val enabled: Boolean,
    val isCustom: Boolean,
    val customWebhook: CustomWebhookEntity? = null
)

/**
 * Central ConnectorRegistry managing all built-in and dynamic webhook connectors,
 * generating compact LLM tool catalogs of enabled connectors, and safely dispatching actions.
 */
class ConnectorRegistry(
    private val repository: JarvisRepository
) {
    val smartHomeConnector = SmartHomeConnector(repository.preferences)

    private val builtInConnectors: List<JarvisConnector> = listOf(
        PhoneSystemConnector(),
        WhatsAppSmsConnector(),
        WebSearchMediaConnector(),
        smartHomeConnector,
        NotesReminderConnector(repository)
    )

    fun buildConnectorItems(
        toggles: Map<String, Boolean>,
        customWebhooks: List<CustomWebhookEntity>
    ): List<ConnectorUiItem> {
        val builtIns = builtInConnectors.map { connector ->
            val enabled = toggles[connector.id]
                ?: repository.preferences.isConnectorEnabled(connector.id, defaultEnabled = true)
            ConnectorUiItem(
                id = connector.id,
                name = connector.name,
                description = connector.description,
                category = connector.category,
                actions = connector.actions,
                enabled = enabled,
                isCustom = false
            )
        }

        val dynamicItems = customWebhooks.map { webhook ->
            val dynamic = DynamicWebhookConnector(webhook)
            ConnectorUiItem(
                id = dynamic.id,
                name = dynamic.name,
                description = dynamic.description,
                category = dynamic.category,
                actions = dynamic.actions,
                enabled = webhook.enabled,
                isCustom = true,
                customWebhook = webhook
            )
        }

        return builtIns + dynamicItems
    }

    fun getEnabledConnectorIds(
        toggles: Map<String, Boolean>,
        customWebhooks: List<CustomWebhookEntity>
    ): Set<String> {
        return buildConnectorItems(toggles, customWebhooks)
            .filter { it.enabled }
            .map { it.id }
            .toSet()
    }

    /**
     * Generates a compact tool catalog containing ONLY currently enabled connectors
     * so small 1B-1.5B local models stay fast and accurate within small context windows.
     */
    fun buildCompactToolCatalog(
        toggles: Map<String, Boolean>,
        customWebhooks: List<CustomWebhookEntity>
    ): String {
        val enabled = buildConnectorItems(toggles, customWebhooks).filter { it.enabled }
        if (enabled.isEmpty()) return "No connectors are currently enabled."

        return buildString {
            enabled.forEach { item ->
                append("- connector=\"${item.id}\" (${item.name}): ")
                val actionSpecs = item.actions.joinToString("; ") { act ->
                    val paramSpec = act.params.joinToString(",") { p -> p.name }
                    if (paramSpec.isEmpty()) act.name else "${act.name}($paramSpec)"
                }
                append(actionSpecs)
                if (item.customWebhook != null && item.customWebhook.triggerKeywords.isNotBlank()) {
                    append(" [triggers: ${item.customWebhook.triggerKeywords}]")
                }
                appendLine()
            }
        }.trim()
    }

    suspend fun dispatch(
        connectorId: String,
        action: String,
        params: Map<String, String>,
        customWebhooks: List<CustomWebhookEntity>,
        context: Context
    ): Pair<String, ConnectorResult> {
        val builtIn = builtInConnectors.firstOrNull { it.id == connectorId }
        if (builtIn != null) {
            val enabled = repository.preferences.isConnectorEnabled(builtIn.id, defaultEnabled = true)
            if (!enabled) {
                return builtIn.name to ConnectorResult(
                    success = false,
                    spokenEnglish = "The ${builtIn.name} connector is currently switched off in Connectors Hub, Sir.",
                    spokenHinglish = "Sir, ${builtIn.name} connector abhi disabled hai."
                )
            }
            return runCatching {
                builtIn.name to builtIn.execute(action, params, context)
            }.getOrElse { err ->
                builtIn.name to ConnectorResult(
                    success = false,
                    spokenEnglish = "I encountered an error while executing ${builtIn.name}, Sir.",
                    detail = err.message ?: "Execution error"
                )
            }
        }

        if (connectorId.startsWith("webhook_")) {
            val idNum = connectorId.removePrefix("webhook_").toLongOrNull()
            val entity = customWebhooks.firstOrNull { it.id == idNum }
            if (entity != null) {
                if (!entity.enabled) {
                    return entity.name to ConnectorResult(
                        success = false,
                        spokenEnglish = "The custom connector ${entity.name} is currently paused, Sir.",
                        spokenHinglish = "Sir, ${entity.name} custom connector abhi off hai."
                    )
                }
                val connector = DynamicWebhookConnector(entity)
                return runCatching {
                    connector.name to connector.execute(action, params, context)
                }.getOrElse { err ->
                    connector.name to ConnectorResult(
                        success = false,
                        spokenEnglish = "Custom webhook ${entity.name} failed to execute, Sir.",
                        detail = err.message ?: "Webhook error"
                    )
                }
            }
        }

        return "System" to ConnectorResult(
            success = false,
            spokenEnglish = "Connector '$connectorId' was not found, Sir.",
            spokenHinglish = "Sir, '$connectorId' connector nahi mila."
        )
    }
}

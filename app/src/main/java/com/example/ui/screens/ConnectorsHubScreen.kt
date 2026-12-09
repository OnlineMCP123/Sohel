package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Http
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.connectors.ConnectorCategory
import com.example.connectors.ConnectorUiItem
import com.example.data.local.CustomWebhookEntity
import com.example.ui.WebhookTestStatus
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SteelSecondary
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TelemetryBlue

@Composable
fun ConnectorsHubScreen(
    connectors: List<ConnectorUiItem>,
    webhookTests: Map<Long, WebhookTestStatus>,
    onToggleConnector: (ConnectorUiItem, Boolean) -> Unit,
    onAddCustomWebhook: (
        name: String,
        description: String,
        endpointUrl: String,
        httpMethod: String,
        authHeader: String,
        triggerKeywords: String
    ) -> Unit,
    onTestWebhook: (CustomWebhookEntity) -> Unit,
    onDeleteWebhook: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }

    val builtIns = remember(connectors) { connectors.filter { !it.isCustom } }
    val customItems = remember(connectors) { connectors.filter { it.isCustom } }
    val activeCount = remember(connectors) { connectors.count { it.enabled } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianDeep),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.connectors_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$activeCount of ${connectors.size} active • ${stringResource(R.string.connectors_subtitle)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = SteelSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArcCyan,
                            contentColor = ObsidianDeep
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("add_connector_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.connectors_add),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            // Built-In Connectors Section
            item {
                Text(
                    text = stringResource(R.string.connectors_builtin_section).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = ArcCyan,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            items(builtIns, key = { it.id }) { item ->
                ConnectorCard(
                    item = item,
                    testStatus = null,
                    onToggle = { onToggleConnector(item, it) },
                    onTestWebhook = null,
                    onDeleteWebhook = null
                )
            }

            // Custom Dynamic Webhooks Section
            item {
                Text(
                    text = stringResource(R.string.connectors_custom_section).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = TelemetryBlue,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            if (customItems.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurface.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, ObsidianCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = stringResource(R.string.connectors_empty_custom),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SteelSecondary
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { showAddDialog = true },
                                border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = ArcCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Local Webhook", color = ArcCyan)
                            }
                        }
                    }
                }
            } else {
                items(customItems, key = { it.id }) { item ->
                    val webhook = item.customWebhook
                    ConnectorCard(
                        item = item,
                        testStatus = webhook?.let { webhookTests[it.id] },
                        onToggle = { onToggleConnector(item, it) },
                        onTestWebhook = webhook?.let { { onTestWebhook(it) } },
                        onDeleteWebhook = webhook?.let { { onDeleteWebhook(it.id) } }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }

    if (showAddDialog) {
        AddCustomWebhookDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, desc, url, method, auth, triggers ->
                onAddCustomWebhook(name, desc, url, method, auth, triggers)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun ConnectorCard(
    item: ConnectorUiItem,
    testStatus: WebhookTestStatus?,
    onToggle: (Boolean) -> Unit,
    onTestWebhook: (() -> Unit)?,
    onDeleteWebhook: (() -> Unit)?
) {
    var expanded by rememberSaveable(item.id) { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface.copy(alpha = 0.92f),
        border = BorderStroke(
            width = 1.dp,
            color = if (item.enabled) ArcCyan.copy(alpha = 0.35f) else ObsidianCardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("connector_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (item.enabled) ArcCyanContainer else ObsidianElevated,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = iconForCategory(item.category),
                            contentDescription = null,
                            tint = if (item.enabled) ArcCyan else SteelSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (item.customWebhook != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ObsidianElevated,
                                border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.4f))
                            ) {
                                Text(
                                    text = item.customWebhook.httpMethod,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArcCyan,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.category.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = SteelSecondary
                    )
                }

                Switch(
                    checked = item.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ObsidianDeep,
                        checkedTrackColor = ArcCyan,
                        uncheckedThumbColor = SteelSecondary,
                        uncheckedTrackColor = ObsidianElevated
                    ),
                    modifier = Modifier.testTag("connector_switch_${item.id}")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = SteelSecondary
            )

            if (item.customWebhook != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.customWebhook.endpointUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = TelemetryBlue
                )
                if (item.customWebhook.triggerKeywords.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Voice Triggers: ${item.customWebhook.triggerKeywords}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (onTestWebhook != null) {
                        OutlinedButton(
                            onClick = onTestWebhook,
                            enabled = testStatus?.isTesting != true,
                            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("test_webhook_${item.id}")
                        ) {
                            if (testStatus?.isTesting == true) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = ArcCyan
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = ArcCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Test", color = ArcCyan, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    if (testStatus != null && !testStatus.isTesting && testStatus.message.isNotBlank()) {
                        Text(
                            text = testStatus.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (testStatus.success == true) TacticalGreen else TacticalCrimson,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    if (onDeleteWebhook != null) {
                        IconButton(
                            onClick = onDeleteWebhook,
                            modifier = Modifier.testTag("delete_webhook_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete custom connector",
                                tint = TacticalCrimson
                            )
                        }
                    }
                }
            }

            // Expandable Action Capabilities list
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${item.actions.size} Action${if (item.actions.size == 1) "" else "s"} Available",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcCyan
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse actions" else "Expand actions",
                    tint = SteelSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    item.actions.forEach { act ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ObsidianElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                val paramSig = act.params.joinToString(", ") { it.name }
                                Text(
                                    text = if (paramSig.isBlank()) act.name else "${act.name}($paramSig)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = TelemetryBlue
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = act.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SteelSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCustomWebhookDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        description: String,
        endpointUrl: String,
        httpMethod: String,
        authHeader: String,
        triggerKeywords: String
    ) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var endpointUrl by rememberSaveable { mutableStateOf("http://192.168.1.") }
    var httpMethod by rememberSaveable { mutableStateOf("POST") }
    var authHeader by rememberSaveable { mutableStateOf("") }
    var triggerKeywords by rememberSaveable { mutableStateOf("") }
    var errorMsg by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = {
            Text(
                text = "Add Custom LAN / Webhook",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Connector Name") },
                    placeholder = { Text("e.g. PC Sleep Bridge / Local n8n") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("webhook_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    placeholder = { Text("What this local automation triggers") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = endpointUrl,
                    onValueChange = { endpointUrl = it; errorMsg = null },
                    label = { Text("Endpoint URL") },
                    placeholder = { Text("http://192.168.1.50:5678/webhook/jarvis") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("webhook_url_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("POST", "GET").forEach { method ->
                        FilterChip(
                            selected = httpMethod == method,
                            onClick = { httpMethod = method },
                            label = { Text(method) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ArcCyanContainer,
                                selectedLabelColor = ArcCyan
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = authHeader,
                    onValueChange = { authHeader = it },
                    label = { Text("Optional Auth Header") },
                    placeholder = { Text("Bearer your_local_token") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = triggerKeywords,
                    onValueChange = { triggerKeywords = it },
                    label = { Text("Voice Triggers (EN / Hinglish / हिंदी)") },
                    placeholder = { Text("pc lock, computer band karo, कंप्यूटर लॉक") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("webhook_triggers_input")
                )

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalCrimson
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedUrl = endpointUrl.trim()
                    when {
                        name.isBlank() -> errorMsg = "Please enter a connector name."
                        !trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://") ->
                            errorMsg = "URL must start with http:// or https://"
                        else -> onConfirm(name, description, trimmedUrl, httpMethod, authHeader, triggerKeywords)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArcCyan,
                    contentColor = ObsidianDeep
                ),
                modifier = Modifier.testTag("save_webhook_button")
            ) {
                Text("Save Connector")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SteelSecondary)
            }
        }
    )
}

private fun iconForCategory(category: ConnectorCategory): ImageVector {
    return when (category) {
        ConnectorCategory.SYSTEM -> Icons.Default.Smartphone
        ConnectorCategory.COMMUNICATION -> Icons.Default.Chat
        ConnectorCategory.MEDIA_WEB -> Icons.Default.Public
        ConnectorCategory.SMART_HOME -> Icons.Default.Home
        ConnectorCategory.PRODUCTIVITY -> Icons.Default.Description
        ConnectorCategory.CUSTOM_WEBHOOK -> Icons.Default.Http
    }
}

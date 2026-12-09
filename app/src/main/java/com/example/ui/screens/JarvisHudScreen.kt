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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.HearingDisabled
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ConversationEntryEntity
import com.example.data.model.AiMode
import com.example.data.model.AssistantState
import com.example.data.model.JarvisSettings
import com.example.data.model.ModelLoadState
import com.example.ui.components.ArcReactorOrb
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PrecisionAmber
import com.example.ui.theme.SteelSecondary
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalGreen
import com.example.ui.theme.TacticalGreenContainer
import com.example.ui.theme.TelemetryBlue

private val trilingualSampleCommands = listOf(
    "Check battery status",
    "टॉर्च जला दो",
    "YouTube par Arijit Singh chalao",
    "Subah 7 baje ka alarm laga do",
    "Note: Review architecture tonight",
    "Rahul ko WhatsApp kar ki 10 min mein aata hoon"
)

@Composable
fun JarvisHudScreen(
    assistantState: AssistantState,
    audioAmplitude: Float,
    partialTranscript: String,
    isWakeServiceRunning: Boolean,
    hasMicPermission: Boolean,
    settings: JarvisSettings,
    modelLoadState: ModelLoadState,
    conversations: List<ConversationEntryEntity>,
    statusBanner: String?,
    onRequestPermissions: () -> Unit,
    onToggleWakeWord: () -> Unit,
    onTapArcReactor: () -> Unit,
    onSubmitCommand: (String) -> Unit,
    onClearHistory: () -> Unit,
    onDismissBanner: () -> Unit,
    onOpenAiSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var commandText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(conversations.size) {
        if (conversations.isNotEmpty()) {
            listState.animateScrollToItem(conversations.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianDeep,
                        Color(0xFF07111F),
                        ObsidianDeep
                    )
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // 1. Tactical Top Telemetry Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 100% On-Device Privacy Shield Badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = TacticalGreenContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, TacticalGreen.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = TacticalGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.badge_on_device),
                            style = MaterialTheme.typography.labelSmall,
                            color = TacticalGreen
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Quick Wake-Word Standby Toggle Pill
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isWakeServiceRunning) ArcCyanContainer else ObsidianSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isWakeServiceRunning) ArcCyan.copy(alpha = 0.75f) else ObsidianCardBorder
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .testTag("wake_word_hud_toggle")
                            .clickable(onClick = onToggleWakeWord)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isWakeServiceRunning) {
                                    Icons.Default.Hearing
                                } else {
                                    Icons.Default.HearingDisabled
                                },
                                contentDescription = stringResource(R.string.hud_wake_toggle_cd),
                                tint = if (isWakeServiceRunning) ArcCyan else SteelSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isWakeServiceRunning) {
                                    stringResource(R.string.badge_wake_listening)
                                } else {
                                    stringResource(R.string.badge_wake_paused)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isWakeServiceRunning) ArcCyan else SteelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (conversations.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        IconButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = stringResource(R.string.hud_clear_log_cd),
                                tint = SteelSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 2. Active Local Brain Telemetry Strip (tappable to open AI & Voice settings)
            EngineTelemetryStrip(
                settings = settings,
                modelLoadState = modelLoadState,
                onClick = onOpenAiSettings
            )

            // Optional Microphone Permission Rationale Banner
            AnimatedVisibility(visible = !hasMicPermission) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianElevated.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, PrecisionAmber.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.perm_mic_rationale),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = onRequestPermissions,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrecisionAmber,
                                contentColor = ObsidianDeep
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("grant_mic_permission_button")
                        ) {
                            Text(
                                text = stringResource(R.string.perm_grant_cta),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Optional Status / Error Banner
            AnimatedVisibility(visible = !statusBanner.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianElevated.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = statusBanner.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = TelemetryBlue,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = onDismissBanner) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss status",
                                tint = SteelSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 3. Centerpiece Arc Reactor Orb + Live Partial Transcript
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ArcReactorOrb(
                    assistantState = assistantState,
                    audioAmplitude = audioAmplitude,
                    onClick = onTapArcReactor
                )
                AnimatedVisibility(visible = partialTranscript.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ArcCyanContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text(
                            text = "\"$partialTranscript\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ArcCyan,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // 4. Interactive Trilingual Sample Chips (ready instantly on first launch)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(trilingualSampleCommands) { sample ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = ObsidianSurface.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, ObsidianCardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onSubmitCommand(sample) }
                    ) {
                        Text(
                            text = sample,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 5. Scrollable Conversation Log with Connector Attribution
            if (conversations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianSurface.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, ObsidianCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.hud_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = ArcCyan
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.hud_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SteelSecondary
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    items(conversations, key = { it.id }) { entry ->
                        ConversationTurnCard(entry = entry)
                    }
                }
            }

            // 6. Quick Text & Voice Command Input Bar
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, ObsidianCardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onTapArcReactor,
                        modifier = Modifier.testTag("hud_mic_button")
                    ) {
                        Icon(
                            imageVector = if (assistantState == AssistantState.LISTENING) {
                                Icons.Default.Stop
                            } else {
                                Icons.Default.Mic
                            },
                            contentDescription = stringResource(R.string.hud_mic_cd),
                            tint = if (assistantState == AssistantState.LISTENING) {
                                TacticalCrimson
                            } else {
                                ArcCyan
                            }
                        )
                    }

                    OutlinedTextField(
                        value = commandText,
                        onValueChange = { commandText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.hud_command_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = SteelSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            cursorColor = ArcCyan
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (commandText.isNotBlank()) {
                                    onSubmitCommand(commandText)
                                    commandText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hud_command_input")
                    )

                    IconButton(
                        onClick = {
                            if (commandText.isNotBlank()) {
                                onSubmitCommand(commandText)
                                commandText = ""
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (commandText.isNotBlank()) ArcCyan else ObsidianElevated
                            )
                            .testTag("hud_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.hud_send_cd),
                            tint = if (commandText.isNotBlank()) ObsidianDeep else SteelSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineTelemetryStrip(
    settings: JarvisSettings,
    modelLoadState: ModelLoadState,
    onClick: () -> Unit
) {
    val (label, accent) = when {
        settings.aiMode == AiMode.MEDIAPIPE_LOCAL && modelLoadState is ModelLoadState.Loaded ->
            "MEDIAPIPE • ${modelLoadState.fileName} (${modelLoadState.backend.name})" to ArcCyan
        settings.aiMode == AiMode.MEDIAPIPE_LOCAL && modelLoadState is ModelLoadState.Loading ->
            "LOADING LOCAL MODEL • ${modelLoadState.fileName}…" to PrecisionAmber
        settings.aiMode == AiMode.MEDIAPIPE_LOCAL && modelLoadState is ModelLoadState.Copying ->
            "IMPORTING MODEL • ${modelLoadState.progressPercent}%" to PrecisionAmber
        settings.aiMode == AiMode.LOCALHOST_SERVER ->
            "LOCALHOST • ${settings.localhostModelName} (${settings.localhostBaseUrl})" to TelemetryBlue
        else ->
            "QUICK RULES ACTIVE • Tap to import local .task LLM" to SteelSecondary
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurface.copy(alpha = 0.8f),
        border = BorderStroke(1.dp, ObsidianCardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (settings.aiMode == AiMode.QUICK_RULES_ONLY) {
                        Icons.Default.Bolt
                    } else {
                        Icons.Default.Memory
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = settings.replyStyle.label.substringBefore(" "),
                style = MaterialTheme.typography.labelSmall,
                color = SteelSecondary
            )
        }
    }
}

@Composable
private fun ConversationTurnCard(entry: ConversationEntryEntity) {
    val isUser = entry.role == "USER"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = if (isUser) ArcCyanContainer.copy(alpha = 0.72f) else ObsidianSurface.copy(alpha = 0.92f),
            border = BorderStroke(
                width = 1.dp,
                color = if (isUser) ArcCyan.copy(alpha = 0.45f) else ObsidianCardBorder
            ),
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isUser) "YOU" else "JARVIS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isUser) ArcCyan else TelemetryBlue
                    )
                    Text(
                        text = "• ${entry.detectedLanguage}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SteelSecondary
                    )
                    if (!isUser && !entry.engineUsed.isNullOrBlank()) {
                        Text(
                            text = "• ${entry.engineUsed}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SteelSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = entry.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Connector execution attribution pill
                if (!isUser && !entry.connectorName.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ObsidianElevated,
                        border = BorderStroke(
                            1.dp,
                            if (entry.success) TacticalGreen.copy(alpha = 0.45f)
                            else TacticalCrimson.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (entry.success) {
                                    Icons.Default.CheckCircle
                                } else {
                                    Icons.Default.ErrorOutline
                                },
                                contentDescription = null,
                                tint = if (entry.success) TacticalGreen else TacticalCrimson,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = buildString {
                                    append(entry.connectorName)
                                    if (!entry.actionName.isNullOrBlank()) {
                                        append(" • ")
                                        append(entry.actionName)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (entry.success) TacticalGreen else TacticalCrimson
                            )
                        }
                    }
                }
            }
        }
    }
}

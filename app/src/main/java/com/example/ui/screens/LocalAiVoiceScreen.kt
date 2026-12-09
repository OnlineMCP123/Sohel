package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AiMode
import com.example.data.model.HardwareBackend
import com.example.data.model.JarvisSettings
import com.example.data.model.ModelLoadState
import com.example.data.model.ReplyStyle
import com.example.data.model.VoiceEnginePreference
import com.example.data.model.VoiceInputMode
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
import com.example.ui.theme.TelemetryBlue

@Composable
fun LocalAiVoiceScreen(
    settings: JarvisSettings,
    modelLoadState: ModelLoadState,
    activeVoiceDescription: String,
    isWakeServiceRunning: Boolean,
    localhostTestMessage: String?,
    homeAssistantTestMessage: String?,
    onPickLocalModel: () -> Unit,
    onUnloadModel: () -> Unit,
    onSelectAiMode: (AiMode) -> Unit,
    onSelectBackend: (HardwareBackend) -> Unit,
    onUpdateLocalhostConfig: (url: String, model: String) -> Unit,
    onTestLocalhost: () -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onPickWakeModel: () -> Unit,
    onSelectVoiceInputMode: (VoiceInputMode) -> Unit,
    onSelectReplyStyle: (ReplyStyle) -> Unit,
    onSelectVoiceEngine: (VoiceEnginePreference) -> Unit,
    onPickVoiceModel: () -> Unit,
    onToggleSpeakAloud: (Boolean) -> Unit,
    onTestJarvisVoice: () -> Unit,
    onUpdateHomeAssistant: (url: String, token: String) -> Unit,
    onTestHomeAssistant: () -> Unit,
    modifier: Modifier = Modifier
) {
    var localhostUrlDraft by rememberSaveable(settings.localhostBaseUrl) {
        mutableStateOf(settings.localhostBaseUrl)
    }
    var localhostModelDraft by rememberSaveable(settings.localhostModelName) {
        mutableStateOf(settings.localhostModelName)
    }
    var haUrlDraft by rememberSaveable(settings.homeAssistantUrl) {
        mutableStateOf(settings.homeAssistantUrl)
    }
    var haTokenDraft by rememberSaveable(settings.homeAssistantToken) {
        mutableStateOf(settings.homeAssistantToken)
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column {
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.settings_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelSecondary
                    )
                }
            }

            // 1. On-Device MediaPipe Local LLM Picker & Backend
            item {
                TacticalSectionCard(
                    title = "On-Device Local LLM (MediaPipe GenAI)",
                    icon = Icons.Default.Memory
                ) {
                    Text(
                        text = "Recommended multilingual models: gemma3-1b-it-int4.task or Qwen2.5-1.5B-Instruct (.task / .litertlm / .bin). Files are copied privately to internal storage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    ModelStatusBanner(state = modelLoadState, savedModelName = settings.localModelName)

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPickLocalModel,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArcCyan,
                                contentColor = ObsidianDeep
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_local_model_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Pick Local Model",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (modelLoadState is ModelLoadState.Loaded) {
                            OutlinedButton(
                                onClick = onUnloadModel,
                                border = BorderStroke(1.dp, TacticalCrimson.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Unload", color = TacticalCrimson)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "HARDWARE ACCELERATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = TelemetryBlue
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HardwareBackend.entries.forEach { backend ->
                            FilterChip(
                                selected = settings.hardwareBackend == backend,
                                onClick = { onSelectBackend(backend) },
                                label = { Text(backend.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArcCyanContainer,
                                    selectedLabelColor = ArcCyan
                                ),
                                modifier = Modifier.testTag("backend_chip_${backend.name}")
                            )
                        }
                    }
                }
            }

            // 2. AI Engine Mode Selector (MediaPipe / Localhost Server / Quick Rules)
            item {
                TacticalSectionCard(
                    title = "Local AI Brain Mode",
                    icon = Icons.Default.GraphicEq
                ) {
                    AiMode.entries.forEach { mode ->
                        RadioOptionRow(
                            selected = settings.aiMode == mode,
                            title = mode.label,
                            subtitle = mode.subtitle,
                            onClick = { onSelectAiMode(mode) },
                            tag = "ai_mode_${mode.name}"
                        )
                    }

                    if (settings.aiMode == AiMode.LOCALHOST_SERVER) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = localhostUrlDraft,
                            onValueChange = {
                                localhostUrlDraft = it
                                onUpdateLocalhostConfig(it, localhostModelDraft)
                            },
                            label = { Text("Localhost Endpoint (Termux Ollama / llama.cpp)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = localhostModelDraft,
                            onValueChange = {
                                localhostModelDraft = it
                                onUpdateLocalhostConfig(localhostUrlDraft, it)
                            },
                            label = { Text("Local Model Tag") },
                            placeholder = { Text("qwen2.5:1.5b or gemma3:1b") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onTestLocalhost,
                                border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f))
                            ) {
                                Text("Test Localhost", color = ArcCyan)
                            }
                            if (!localhostTestMessage.isNullOrBlank()) {
                                Text(
                                    text = localhostTestMessage,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (localhostTestMessage.startsWith("Connected")) {
                                        TacticalGreen
                                    } else {
                                        PrecisionAmber
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Hands-Free Wake Word ("Jarvis" Only)
            item {
                TacticalSectionCard(
                    title = "Hands-Free Wake Word (\"Jarvis\")",
                    icon = Icons.Default.Hearing
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Always-On Offline Listening",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Runs persistent microphone foreground service tuned for \"Jarvis\" (English & Hindi accents).",
                                style = MaterialTheme.typography.bodySmall,
                                color = SteelSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = isWakeServiceRunning,
                            onCheckedChange = onToggleWakeWord,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianDeep,
                                checkedTrackColor = ArcCyan
                            ),
                            modifier = Modifier.testTag("settings_wake_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onPickWakeModel,
                        border = BorderStroke(1.dp, ObsidianCardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = TelemetryBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (settings.customWakeModelName.isNotBlank()) {
                                "Wake Pack: ${settings.customWakeModelName}"
                            } else {
                                "Import Optional Local Wake-Word Pack (Sherpa / Vosk)"
                            },
                            color = TelemetryBlue
                        )
                    }
                }
            }

            // 4. Trilingual Voice Input Mode
            item {
                TacticalSectionCard(
                    title = "Trilingual Voice Input Mode",
                    icon = Icons.Default.Translate
                ) {
                    VoiceInputMode.entries.forEach { mode ->
                        RadioOptionRow(
                            selected = settings.voiceInputMode == mode,
                            title = mode.label,
                            subtitle = "Offline locale: ${mode.localeTag}",
                            onClick = { onSelectVoiceInputMode(mode) },
                            tag = "voice_input_${mode.name}"
                        )
                    }
                }
            }

            // 5. Authentic Jarvis Personality & British Voice Output
            item {
                TacticalSectionCard(
                    title = "Jarvis Personality & British Voice",
                    icon = Icons.Default.RecordVoiceOver
                ) {
                    Text(
                        text = "REPLY STYLE",
                        style = MaterialTheme.typography.labelSmall,
                        color = TelemetryBlue
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    ReplyStyle.entries.forEach { style ->
                        RadioOptionRow(
                            selected = settings.replyStyle == style,
                            title = style.label,
                            subtitle = style.example,
                            onClick = { onSelectReplyStyle(style) },
                            tag = "reply_style_${style.name}"
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "OFFLINE VOICE ENGINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = TelemetryBlue
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    VoiceEnginePreference.entries.forEach { pref ->
                        RadioOptionRow(
                            selected = settings.voiceEnginePreference == pref,
                            title = pref.label,
                            subtitle = pref.subtitle,
                            onClick = { onSelectVoiceEngine(pref) },
                            tag = "voice_engine_${pref.name}"
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Active Voice: $activeVoiceDescription",
                        style = MaterialTheme.typography.labelSmall,
                        color = TacticalGreen
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Speak Replies Aloud",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = settings.speakRepliesAloud,
                            onCheckedChange = onToggleSpeakAloud,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianDeep,
                                checkedTrackColor = ArcCyan
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onTestJarvisVoice,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ArcCyan,
                                contentColor = ObsidianDeep
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_jarvis_voice_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.VolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_test_voice))
                        }
                        OutlinedButton(
                            onClick = onPickVoiceModel,
                            border = BorderStroke(1.dp, ObsidianCardBorder),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = if (settings.customVoiceModelName.isNotBlank()) "Voice Pack ✓" else "Import Piper",
                                color = TelemetryBlue
                            )
                        }
                    }
                }
            }

            // 6. Local Home Assistant Wi-Fi Configuration
            item {
                TacticalSectionCard(
                    title = "Local Smart Home (Home Assistant LAN)",
                    icon = Icons.Default.Home
                ) {
                    Text(
                        text = "Connect directly over local Wi-Fi to control lights, switches, fans, AC, and scenes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SteelSecondary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = haUrlDraft,
                        onValueChange = {
                            haUrlDraft = it
                            onUpdateHomeAssistant(it, haTokenDraft)
                        },
                        label = { Text("Home Assistant Base URL") },
                        placeholder = { Text("http://192.168.1.10:8123") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = haTokenDraft,
                        onValueChange = {
                            haTokenDraft = it
                            onUpdateHomeAssistant(haUrlDraft, it)
                        },
                        label = { Text("Long-Lived Access Token") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTestHomeAssistant,
                            border = BorderStroke(1.dp, ArcCyan.copy(alpha = 0.6f)),
                            modifier = Modifier.testTag("test_ha_button")
                        ) {
                            Text(stringResource(R.string.settings_test_ha), color = ArcCyan)
                        }
                        if (!homeAssistantTestMessage.isNullOrBlank()) {
                            Text(
                                text = homeAssistantTestMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (homeAssistantTestMessage.contains("Online")) {
                                    TacticalGreen
                                } else {
                                    PrecisionAmber
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun TacticalSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, ObsidianCardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = ArcCyan,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun ModelStatusBanner(
    state: ModelLoadState,
    savedModelName: String
) {
    val (text, color, progress) = when (state) {
        is ModelLoadState.Unloaded -> Triple(
            if (savedModelName.isNotBlank()) "Saved locally: $savedModelName (Not loaded)" else "No local .task model loaded yet — Quick Rules active",
            SteelSecondary,
            null
        )

        is ModelLoadState.Copying -> Triple(
            "Copying ${state.fileName} to private app storage (${state.progressPercent}%)…",
            PrecisionAmber,
            state.progressPercent / 100f
        )

        is ModelLoadState.Loading -> Triple(
            "Initializing ${state.fileName} on ${state.backend.name}…",
            PrecisionAmber,
            -1f
        )

        is ModelLoadState.Loaded -> Triple(
            "Loaded: ${state.fileName} (${state.sizeMb} MB • ${state.backend.name})",
            TacticalGreen,
            null
        )

        is ModelLoadState.Error -> Triple(
            "Model Error: ${state.message}",
            TacticalCrimson,
            null
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = color
            )
            if (progress != null) {
                Spacer(modifier = Modifier.height(8.dp))
                if (progress < 0f) {
                    LinearProgressIndicator(
                        color = ArcCyan,
                        trackColor = ObsidianSurface,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = ArcCyan,
                        trackColor = ObsidianSurface,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun RadioOptionRow(
    selected: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = ArcCyan,
                unselectedColor = SteelSecondary
            )
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) ArcCyan else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SteelSecondary
            )
        }
    }
}

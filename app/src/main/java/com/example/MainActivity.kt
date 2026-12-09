package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.JarvisViewModel
import com.example.ui.screens.ConnectorsHubScreen
import com.example.ui.screens.JarvisHudScreen
import com.example.ui.screens.LocalAiVoiceScreen
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanContainer
import com.example.ui.theme.JarvisLocalTheme
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SteelSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            JarvisLocalTheme {
                JarvisRootApp()
            }
        }
    }
}

private enum class JarvisTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    HUD(R.string.tab_hud, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_tab_hud"),
    CONNECTORS(R.string.tab_connectors, Icons.Filled.Extension, Icons.Outlined.Extension, "nav_tab_connectors"),
    AI_VOICE(R.string.tab_ai_voice, Icons.Filled.Tune, Icons.Outlined.Tune, "nav_tab_ai_voice")
}

@Composable
fun JarvisRootApp(
    viewModel: JarvisViewModel = viewModel()
) {
    val context = LocalContext.current
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    val assistantState by viewModel.assistantState.collectAsStateWithLifecycle()
    val audioAmplitude by viewModel.audioAmplitude.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val isWakeServiceRunning by viewModel.isWakeServiceRunning.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val modelLoadState by viewModel.modelLoadState.collectAsStateWithLifecycle()
    val activeVoiceDescription by viewModel.activeVoiceDescription.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val connectors by viewModel.connectors.collectAsStateWithLifecycle()
    val webhookTests by viewModel.webhookTests.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val localhostTestMessage by viewModel.localhostTestMessage.collectAsStateWithLifecycle()
    val homeAssistantTestMessage by viewModel.homeAssistantTestMessage.collectAsStateWithLifecycle()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var pendingActionAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val micGranted = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        hasMicPermission = micGranted
        val pending = pendingActionAfterPermission
        pendingActionAfterPermission = null
        if (micGranted) {
            pending?.invoke()
        }
    }

    fun ensureAudioPermissions(onGranted: () -> Unit) {
        val needed = buildList {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (needed.isEmpty()) {
            hasMicPermission = true
            onGranted()
        } else {
            pendingActionAfterPermission = onGranted
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    // SAF OpenDocument launchers (zero broad storage permissions required)
    val localModelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importAndLoadLocalModel(uri)
    }

    val wakeModelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importWakeModel(uri)
    }

    val voiceModelPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importVoiceModel(uri)
    }

    // Back gesture returns cleanly to HUD tab when viewing secondary tabs
    BackHandler(enabled = selectedTabIndex != 0) {
        selectedTabIndex = 0
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianDeep,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar(
                containerColor = ObsidianSurface,
                contentColor = ArcCyan,
                windowInsets = WindowInsets.navigationBars
            ) {
                JarvisTab.entries.forEachIndexed { index, tab ->
                    val selected = selectedTabIndex == index
                    NavigationBarItem(
                        selected = selected,
                        onClick = { selectedTabIndex = index },
                        icon = {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = stringResource(tab.labelRes)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(tab.labelRes),
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ArcCyan,
                            selectedTextColor = ArcCyan,
                            indicatorColor = ArcCyanContainer,
                            unselectedIconColor = SteelSecondary,
                            unselectedTextColor = SteelSecondary
                        ),
                        modifier = Modifier.testTag(tab.tag)
                    )
                }
            }
        }
    ) { innerPadding ->
        when (JarvisTab.entries[selectedTabIndex]) {
            JarvisTab.HUD -> JarvisHudScreen(
                assistantState = assistantState,
                audioAmplitude = audioAmplitude,
                partialTranscript = partialTranscript,
                isWakeServiceRunning = isWakeServiceRunning,
                hasMicPermission = hasMicPermission,
                settings = settings,
                modelLoadState = modelLoadState,
                conversations = conversations,
                statusBanner = statusBanner,
                onRequestPermissions = { ensureAudioPermissions {} },
                onToggleWakeWord = {
                    if (isWakeServiceRunning) {
                        viewModel.setWakeWordEnabled(false)
                    } else {
                        ensureAudioPermissions { viewModel.setWakeWordEnabled(true) }
                    }
                },
                onTapArcReactor = {
                    ensureAudioPermissions { viewModel.startOfflineVoiceCapture(playChime = true) }
                },
                onSubmitCommand = viewModel::submitCommand,
                onClearHistory = viewModel::clearConversations,
                onDismissBanner = viewModel::dismissBanner,
                onOpenAiSettings = { selectedTabIndex = JarvisTab.AI_VOICE.ordinal },
                modifier = Modifier.padding(innerPadding)
            )

            JarvisTab.CONNECTORS -> ConnectorsHubScreen(
                connectors = connectors,
                webhookTests = webhookTests,
                onToggleConnector = viewModel::toggleConnector,
                onAddCustomWebhook = viewModel::addCustomWebhook,
                onTestWebhook = viewModel::testCustomWebhook,
                onDeleteWebhook = viewModel::deleteCustomWebhook,
                modifier = Modifier.padding(innerPadding)
            )

            JarvisTab.AI_VOICE -> LocalAiVoiceScreen(
                settings = settings,
                modelLoadState = modelLoadState,
                activeVoiceDescription = activeVoiceDescription,
                isWakeServiceRunning = isWakeServiceRunning,
                localhostTestMessage = localhostTestMessage,
                homeAssistantTestMessage = homeAssistantTestMessage,
                onPickLocalModel = { localModelPicker.launch(arrayOf("*/*")) },
                onUnloadModel = viewModel::unloadLocalModel,
                onSelectAiMode = viewModel::setAiMode,
                onSelectBackend = viewModel::setHardwareBackend,
                onUpdateLocalhostConfig = viewModel::updateLocalhostConfig,
                onTestLocalhost = viewModel::testLocalhostServer,
                onToggleWakeWord = { enable ->
                    if (enable) {
                        ensureAudioPermissions { viewModel.setWakeWordEnabled(true) }
                    } else {
                        viewModel.setWakeWordEnabled(false)
                    }
                },
                onPickWakeModel = { wakeModelPicker.launch(arrayOf("*/*")) },
                onSelectVoiceInputMode = viewModel::setVoiceInputMode,
                onSelectReplyStyle = viewModel::setReplyStyle,
                onSelectVoiceEngine = viewModel::setVoiceEnginePreference,
                onPickVoiceModel = { voiceModelPicker.launch(arrayOf("*/*")) },
                onToggleSpeakAloud = viewModel::setSpeakRepliesAloud,
                onTestJarvisVoice = viewModel::testJarvisVoice,
                onUpdateHomeAssistant = viewModel::updateHomeAssistantConfig,
                onTestHomeAssistant = viewModel::testHomeAssistantConnection,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

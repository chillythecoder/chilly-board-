package com.chillyboard.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chillyboard.app.ChillyViewModel

@Composable
fun SettingsScreen(
    vm: ChillyViewModel,
    onBack: () -> Unit,
    onRequestMic: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val micGranted by vm.micPermission.collectAsStateWithLifecycle()
    val micRunning by vm.mic.running.collectAsStateWithLifecycle()
    val micLevel by vm.mic.level.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val version = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (e: Exception) {
            ""
        }
    }
    val micAvailable = remember { vm.mic.isAvailable() }
    var confirmClear by remember { mutableStateOf(false) }

    DisposableEffect(Unit) { onDispose { vm.mic.stop() } }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                ChillyButton("Back", onBack)
                Text("Settings", style = MaterialTheme.typography.titleLarge, color = Chilly.DeepBlue)
            }

            SettingsCard("Volume") {
                VolumeSlider("Master volume", settings.masterVolume, vm::setMasterVolume)
                VolumeSlider("Default sound volume", settings.defaultVolume, vm::setDefaultVolume)
            }

            SettingsCard("Sound pad grid size") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (n in 2..5) {
                        ChillyButton(
                            "$n columns",
                            { vm.setGridColumns(n) },
                            Modifier.weight(1f),
                            kind = if (settings.gridColumns == n) ButtonKind.Primary else ButtonKind.Soft,
                        )
                    }
                }
            }

            SettingsCard("Audio playback") {
                ToggleRow("Low latency mode", settings.lowLatency, vm::setLowLatency)
                ToggleRow("Stop sounds when the app is paused", settings.stopWhenPaused, vm::setStopWhenPaused)
            }

            SettingsCard("Microphone input test") {
                when {
                    !micAvailable -> Text(
                        "No microphone was found on this device",
                        style = MaterialTheme.typography.bodyLarge, color = Chilly.Muted,
                    )
                    !micGranted -> {
                        Text(
                            "Microphone access is turned off",
                            style = MaterialTheme.typography.bodyLarge, color = Chilly.Muted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ChillyButton("Allow Microphone", onRequestMic, kind = ButtonKind.Primary)
                            ChillyButton("App Settings", onOpenAppSettings)
                        }
                    }
                    else -> {
                        LevelBar(micLevel)
                        ChillyButton(
                            if (micRunning) "Stop Test" else "Start Test",
                            {
                                if (micRunning) vm.mic.stop()
                                else if (!vm.mic.start()) vm.postMessage("The microphone could not be opened")
                            },
                            kind = if (micRunning) ButtonKind.Soft else ButtonKind.Primary,
                        )
                    }
                }
            }

            SettingsCard("Sound library") {
                ChillyButton("Clear Sound Library", { confirmClear = true }, kind = ButtonKind.Danger)
            }

            Text(
                "Chilly Board $version",
                style = MaterialTheme.typography.bodyMedium,
                color = Chilly.Muted,
                modifier = Modifier.padding(bottom = 24.dp),
            )
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "Clear sound library",
            message = "This removes every imported sound from Chilly Board.",
            confirmText = "Clear",
            onConfirm = { vm.clearLibrary(); confirmClear = false },
            onDismiss = { confirmClear = false },
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(3.dp, shape, ambientColor = Chilly.Blue, spotColor = Chilly.Blue)
            .background(Color.White, shape)
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = Chilly.Ink)
        content()
    }
}

@Composable
private fun LevelBar(level: Float) {
    val animated by animateFloatAsState(level.coerceIn(0f, 1f), tween(80), label = "level")
    val shape = RoundedCornerShape(12.dp)
    Box(Modifier.fillMaxWidth().height(24.dp).clip(shape).background(Chilly.Frost)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(animated).clip(shape).background(Chilly.Blue))
    }
    Spacer(Modifier.height(2.dp))
}

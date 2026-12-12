package com.chillyboard.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.chillyboard.app.ChillyViewModel

private enum class Screen { Board, Settings }

@Composable
fun ChillyApp(vm: ChillyViewModel, onRequestMic: () -> Unit, onOpenAppSettings: () -> Unit) {
    var screen by remember { mutableStateOf(Screen.Board) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        vm.importUris(uris)
    }

    BackHandler(enabled = screen == Screen.Settings) { screen = Screen.Board }

    Box(Modifier.fillMaxSize().background(Chilly.Ice).safeDrawingPadding()) {
        when (screen) {
            Screen.Board -> SoundboardScreen(
                vm = vm,
                onAdd = { picker.launch(arrayOf("audio/*", "application/octet-stream")) },
                onOpenSettings = { screen = Screen.Settings },
            )
            Screen.Settings -> SettingsScreen(
                vm = vm,
                onBack = { screen = Screen.Board },
                onRequestMic = onRequestMic,
                onOpenAppSettings = onOpenAppSettings,
            )
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

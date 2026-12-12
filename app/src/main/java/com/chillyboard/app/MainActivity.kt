package com.chillyboard.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.chillyboard.app.ui.ChillyApp
import com.chillyboard.app.ui.ChillyTheme

class MainActivity : ComponentActivity() {

    private val vm: ChillyViewModel by viewModels()

    private val micPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            vm.refreshMicPermission()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!vm.micPermission.value && !vm.micPrompted) {
            vm.micPrompted = true
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        setContent {
            ChillyTheme {
                ChillyApp(
                    vm = vm,
                    onRequestMic = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    onOpenAppSettings = ::openAppSettings,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refreshMicPermission()
    }

    override fun onStop() {
        vm.onActivityStop(isChangingConfigurations)
        super.onStop()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (vm.capturingShortcutFor.value != null) {
                if (vm.captureKey(event.keyCode)) return true
            } else if (!vm.typing.value && vm.handleShortcut(event.keyCode)) {
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun openAppSettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            )
        } catch (e: Exception) {
            vm.postMessage("Open the headset Settings and choose Apps to change microphone access")
        }
    }
}

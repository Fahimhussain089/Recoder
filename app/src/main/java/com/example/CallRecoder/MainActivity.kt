package com.example.CallRecoder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.CallRecoder.data.remote.SmsWebSocketManager
import com.example.CallRecoder.data.sync.BackupSyncScheduler
import com.example.CallRecoder.ui.screens.MainScreen
import com.example.CallRecoder.ui.screens.PermissionsScreen
import com.example.CallRecoder.ui.screens.PinLockScreen
import com.example.CallRecoder.ui.theme.MyApplicationTheme
import com.example.CallRecoder.ui.viewmodel.MainViewModel
import com.example.CallRecoder.util.PermissionHelper

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private var permissionsGranted by mutableStateOf(false)
    private var pinUnlocked by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionsGranted = results.values.all { it }
        if (permissionsGranted) {
            viewModel.startService()
            viewModel.syncContacts()
            startBackupSync()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        permissionsGranted = PermissionHelper.hasAllPermissions(this)
        pinUnlocked = !viewModel.hasPin()

        if (permissionsGranted) {
            viewModel.startService()
            startBackupSync()
        }

        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    when {
                        !permissionsGranted -> PermissionsScreen(
                            missingPermissions = PermissionHelper.missingPermissions(this),
                            onRequestPermissions = { requestPermissions() }
                        )
                        !pinUnlocked -> PinLockScreen(
                            onUnlock = { pin ->
                                val ok = viewModel.verifyPin(pin)
                                if (ok) pinUnlocked = true
                                ok
                            }
                        )
                        else -> MainScreen(viewModel)
                    }
                }
            }
        }
    }

    private fun startBackupSync() {
        SmsWebSocketManager.start(this)
        BackupSyncScheduler.schedule(this)
    }

    private fun requestPermissions() {
        permissionLauncher.launch(PermissionHelper.requiredPermissions.toTypedArray())
    }
}

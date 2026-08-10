package com.example.CallRecoder

import android.Manifest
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
import com.example.CallRecoder.ui.screens.MainScreen
import com.example.CallRecoder.ui.screens.PermissionsScreen
import com.example.CallRecoder.ui.theme.MyApplicationTheme
import com.example.CallRecoder.ui.viewmodel.MainViewModel
import com.example.CallRecoder.util.PermissionHelper

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private var permissionsGranted by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionsGranted = results.values.all { it }
        if (permissionsGranted) {
            viewModel.startService()
            viewModel.syncContacts()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        permissionsGranted = PermissionHelper.hasAllPermissions(this)

        if (permissionsGranted) {
            viewModel.startService()
        }

        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (permissionsGranted) {
                        MainScreen(viewModel)
                    } else {
                        PermissionsScreen(
                            missingPermissions = PermissionHelper.missingPermissions(this),
                            onRequestPermissions = { requestPermissions() }
                        )
                    }
                }
            }
        }
    }

    private fun requestPermissions() {
        permissionLauncher.launch(PermissionHelper.requiredPermissions.toTypedArray())
    }
}

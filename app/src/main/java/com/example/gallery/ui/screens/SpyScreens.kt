package com.example.gallery.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.gallery.data.model.CallLogEntry
import com.example.gallery.data.model.ClipboardLog
import com.example.gallery.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SpyScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val serviceState by viewModel.serviceState.collectAsState()
    val clipboardLogs by viewModel.clipboardLogs.collectAsState()
    val callLogs by viewModel.callLogs.collectAsState()
    var pinInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Advanced Spy Tools", fontWeight = FontWeight.Bold)
            Text(
                "Personal monitoring — sirf legal use ke liye.",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SpySwitch(
                    title = "Shake to Record",
                    subtitle = "Phone hilao — recording start/stop",
                    checked = serviceState.shakeEnabled,
                    onChecked = { viewModel.setShakeEnabled(it) }
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SpySwitch(
                    title = "Triple Volume Up",
                    subtitle = "Home tab par bhi toggle hai — 3x volume up",
                    checked = serviceState.tripleVolUpEnabled,
                    onChecked = { viewModel.setTripleVolUp(it) }
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SpySwitch(
                    title = "Clipboard Spy",
                    subtitle = "Copy ki text DB mein save",
                    checked = serviceState.clipboardSpyEnabled,
                    onChecked = { viewModel.setClipboardSpy(it) }
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SpySwitch(
                    title = "Black Screen Recording",
                    subtitle = "Record start par black screen (tap to close)",
                    checked = serviceState.blackScreenEnabled,
                    onChecked = { viewModel.setBlackScreen(it) }
                )
            }
        }

        item {
            Button(
                onClick = { viewModel.syncCallLog() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Sync Phone Call Log")
            }
        }

        item {
            if (callLogs.isNotEmpty()) {
                Button(
                    onClick = { viewModel.clearCallLogs() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Text(" Clear call logs", modifier = Modifier.padding(start = 4.dp))
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("App PIN Lock", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 6) pinInput = it },
                        label = { Text("4-6 digit PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.setPin(pinInput) },
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text("Set PIN")
                    }
                    Button(
                        onClick = { viewModel.clearPin(); pinInput = "" },
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text("Remove PIN")
                    }
                }
            }
        }

        item {
            Text("Clipboard Logs (${clipboardLogs.size})", fontWeight = FontWeight.Bold)
        }
        if (clipboardLogs.isEmpty()) {
            item { Text("No clipboard logs yet.") }
        }
        items(clipboardLogs.take(20), key = { it.id }) { log ->
            ClipboardLogItem(log, onDelete = { viewModel.deleteClipboard(log.id) })
        }

        item {
            Text("Call History Log (${callLogs.size})", fontWeight = FontWeight.Bold)
        }
        if (callLogs.isEmpty()) {
            item { Text("Tap Sync Phone Call Log above.") }
        }
        items(callLogs.take(30), key = { "${it.id}_${it.timestamp}" }) { log ->
            CallLogItem(log, onDelete = { viewModel.deleteCallLog(log.id) })
        }
    }
}

@Composable
private fun SpySwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun ClipboardLogItem(log: ClipboardLog, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(log.content, maxLines = 3)
                Text(formatTs(log.timestamp), style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
        }
    }
}

@Composable
private fun CallLogItem(log: CallLogEntry, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(log.phoneNumber, fontWeight = FontWeight.Bold)
                Text("${log.callType} • ${log.durationSec}s")
                Text(formatTs(log.timestamp), style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
        }
    }
}

@Composable
fun PinLockScreen(
    onUnlock: (String) -> Boolean,
    modifier: Modifier = Modifier
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Enter PIN", fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = pin,
            onValueChange = { if (it.length <= 6) pin = it },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.padding(top = 16.dp)
        )
        if (error) {
            Text("Wrong PIN", color = androidx.compose.material3.MaterialTheme.colorScheme.error)
        }
        Button(
            onClick = {
                if (onUnlock(pin)) {
                    error = false
                } else {
                    error = true
                    pin = ""
                }
            },
            modifier = Modifier.padding(top = 16.dp)
        ) {
            Text("Unlock")
        }
    }
}

private fun formatTs(ts: Long): String =
    SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(ts))

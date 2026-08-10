package com.example.CallRecoder.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.CallRecoder.data.model.CallRecording
import com.example.CallRecoder.data.model.Contact
import com.example.CallRecoder.data.model.SmsLog
import com.example.CallRecoder.ui.viewmodel.MainViewModel
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Home", "Recordings", "Contacts", "SMS")

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Call Recoder") })
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("Home") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Mic, contentDescription = null) },
                    label = { Text("Recordings") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Contacts, contentDescription = null) },
                    label = { Text("Contacts") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.Message, contentDescription = null) },
                    label = { Text("SMS") }
                )
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> HomeScreen(viewModel, Modifier.padding(padding))
            1 -> RecordingsScreen(viewModel, Modifier.padding(padding))
            2 -> ContactsScreen(viewModel, Modifier.padding(padding))
            3 -> SmsScreen(viewModel, Modifier.padding(padding))
        }
    }
}

@Composable
fun HomeScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val serviceState by viewModel.serviceState.collectAsState()
    val contactCount by viewModel.contactCount.collectAsState()
    val recordingCount by viewModel.recordingCount.collectAsState()
    val smsCount by viewModel.smsCount.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatusCard(
            isRecording = serviceState.isRecording,
            trigger = serviceState.trigger.label,
            phoneNumber = serviceState.phoneNumber,
            error = serviceState.error
        )

        StatsCard(contactCount, recordingCount, smsCount)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { viewModel.startService() },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Call, contentDescription = null)
                Text("Start Monitor", modifier = Modifier.padding(start = 4.dp))
            }
            Button(
                onClick = { viewModel.syncContacts() },
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.Sync, contentDescription = null)
                Text("Sync Contacts", modifier = Modifier.padding(start = 4.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (serviceState.isRecording) {
                Button(
                    onClick = { viewModel.stopRecording() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.MicOff, contentDescription = null)
                    Text("Stop", modifier = Modifier.padding(start = 4.dp))
                }
            } else {
                Button(
                    onClick = { viewModel.startManualRecording() },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Text("Record Now", modifier = Modifier.padding(start = 4.dp))
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Flip / Rotate to Record", fontWeight = FontWeight.Bold)
                    Text(
                        "Phone ulta ya rotate karne par recording start",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Switch(
                    checked = serviceState.flipEnabled,
                    onCheckedChange = { viewModel.setFlipEnabled(it) }
                )
            }
        }

        InfoCard()
    }
}

@Composable
private fun StatusCard(
    isRecording: Boolean,
    trigger: String,
    phoneNumber: String?,
    error: String?
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isRecording) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (isRecording) "Recording Active" else "Not Recording",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (isRecording) {
                Text("Trigger: $trigger")
                phoneNumber?.let { Text("Number: $it") }
            }
            error?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun StatsCard(contacts: Int, recordings: Int, sms: Int) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatItem("Contacts", contacts)
            StatItem("Recordings", recordings)
            StatItem("SMS Logs", sms)
        }
    }
}

@Composable
private fun StatItem(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = count.toString(), style = MaterialTheme.typography.headlineSmall)
        Text(text = label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun InfoCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Important Notes", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "• Calls auto-record when answered (OFFHOOK).\n" +
                    "• App tries VOICE_CALL first for both-side audio.\n" +
                    "• Many phones block remote party recording (Android/Google policy).\n" +
                    "• Earphone calls may only record your mic side.\n" +
                    "• SMS reading needs permission and may vary by device.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun RecordingsScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val recordings by viewModel.recordings.collectAsState()
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (recordings.isEmpty()) {
            item {
                Text("No recordings yet. Start a call or tap Record Now.")
            }
        }
        items(recordings, key = { it.id }) { recording ->
            RecordingItem(
                recording = recording,
                onPlay = {
                    val file = File(recording.filePath)
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "audio/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(intent)
                },
                onDelete = { viewModel.deleteRecording(recording.id) }
            )
        }
    }
}

@Composable
private fun RecordingItem(
    recording: CallRecording,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = recording.contactName ?: recording.phoneNumber ?: "Unknown",
                fontWeight = FontWeight.Bold
            )
            Text("Trigger: ${recording.triggerType}")
            Text("Source: ${recording.audioSource}")
            Text("Duration: ${formatDuration(recording.durationMs)}")
            Text("Time: ${formatTimestamp(recording.timestamp)}")
            Row {
                Button(onClick = onPlay, modifier = Modifier.padding(top = 8.dp)) {
                    Text("Play")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = onDelete, modifier = Modifier.padding(top = 8.dp)) {
                    Text("Delete")
                }
            }
        }
    }
}

@Composable
fun ContactsScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val contacts by viewModel.contacts.collectAsState()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (contacts.isEmpty()) {
            item { Text("No contacts synced. Tap Sync Contacts on Home.") }
        }
        items(contacts, key = { "${it.id}_${it.phoneNumber}" }) { contact ->
            ContactItem(contact)
        }
    }
}

@Composable
private fun ContactItem(contact: Contact) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(contact.name, fontWeight = FontWeight.Bold)
            Text(contact.phoneNumber)
        }
    }
}

@Composable
fun SmsScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val smsLogs by viewModel.smsLogs.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshSmsLogs()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (smsLogs.isEmpty()) {
            item { Text("No SMS logs yet. Incoming messages will appear here.") }
        }
        items(smsLogs, key = { it.id }) { sms ->
            SmsItem(sms)
        }
    }
}

@Composable
private fun SmsItem(sms: SmsLog) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(sms.sender, fontWeight = FontWeight.Bold)
            Text(sms.message)
            Text(
                formatTimestamp(sms.timestamp),
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun PermissionsScreen(
    missingPermissions: List<String>,
    onRequestPermissions: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Permissions Required", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(16.dp))
        Text("This app needs the following permissions to work:")
        Spacer(modifier = Modifier.height(8.dp))
        missingPermissions.forEach { permission ->
            Text(permission, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onRequestPermissions) {
            Text("Grant Permissions")
        }
    }
}

private fun formatTimestamp(timestamp: Long): String {
    return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(timestamp))
}

private fun formatDuration(durationMs: Long): String {
    val minutes = TimeUnit.MILLISECONDS.toMinutes(durationMs)
    val seconds = TimeUnit.MILLISECONDS.toSeconds(durationMs) % 60
    return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}

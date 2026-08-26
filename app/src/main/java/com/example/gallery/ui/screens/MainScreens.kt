package com.example.gallery.ui.screens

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
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.FilterChip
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
import com.example.gallery.data.model.CallRecording
import com.example.gallery.data.model.Contact
import com.example.gallery.data.model.SmsLog
import com.example.gallery.ui.viewmodel.MainViewModel
import android.widget.Toast
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.runtime.mutableStateOf
import android.content.Intent
import androidx.compose.material.icons.filled.Security
import com.example.gallery.recording.RecordingPlayer
import com.example.gallery.util.RecordingStorage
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
                NavigationBarItem(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    icon = { Icon(Icons.Default.Security, contentDescription = null) },
                    label = { Text("Spy") }
                )
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> HomeScreen(viewModel, Modifier.padding(padding))
            1 -> RecordingsScreen(viewModel, Modifier.padding(padding))
            2 -> ContactsScreen(viewModel, Modifier.padding(padding))
            3 -> SmsScreen(viewModel, Modifier.padding(padding))
            4 -> SpyScreen(viewModel, Modifier.padding(padding))
        }
    }
}

@Composable
fun HomeScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val serviceState by viewModel.serviceState.collectAsState()
    val contactCount by viewModel.contactCount.collectAsState()
    val recordingCount by viewModel.recordingCount.collectAsState()
    val smsCount by viewModel.smsCount.collectAsState()
    val context = LocalContext.current
    var accessibilityEnabled by remember { mutableStateOf(viewModel.isVolumeAccessibilityEnabled()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = viewModel.isVolumeAccessibilityEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StatusCard(
                isRecording = serviceState.isRecording,
                trigger = serviceState.trigger.label,
                phoneNumber = serviceState.phoneNumber,
                error = serviceState.error
            )
        }

        item { StatsCard(contactCount, recordingCount, smsCount) }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { viewModel.startService() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Monitor")
                }
                Button(
                    onClick = { viewModel.syncContacts() },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Contacts")
                }
            }
        }

        item {
            if (serviceState.isRecording) {
                Button(
                    onClick = { viewModel.stopRecording() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.MicOff, contentDescription = null)
                    Text(" Stop Recording", modifier = Modifier.padding(start = 4.dp))
                }
            } else {
                Button(
                    onClick = { viewModel.startManualRecording() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null)
                    Text(" Record Now", modifier = Modifier.padding(start = 4.dp))
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SettingSwitch(
                    title = "Flip / Rotate to Record",
                    subtitle = "Phone ulta ya rotate par recording",
                    checked = serviceState.flipEnabled,
                    onCheckedChange = { viewModel.setFlipEnabled(it) }
                )
            }
        }

        item {
            AccessibilityWarningCard(
                enabled = accessibilityEnabled,
                onOpenSettings = { context.startActivity(viewModel.openAccessibilitySettings()) }
            )
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SettingSwitch(
                    title = "Triple Volume Down = Record",
                    subtitle = "3 baar volume DOWN — start/stop recording",
                    checked = serviceState.volumeKeyEnabled,
                    onCheckedChange = { viewModel.setVolumeKeyEnabled(it) }
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SettingSwitch(
                    title = "Triple Volume Up = Record",
                    subtitle = "3 baar volume UP — start/stop recording",
                    checked = serviceState.tripleVolUpEnabled,
                    onCheckedChange = { viewModel.setTripleVolUp(it) }
                )
            }
        }

        item {
            Button(
                onClick = { context.startActivity(viewModel.openAccessibilitySettings()) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Enable Volume Keys (Accessibility)")
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SettingSwitch(
                    title = "Speaker Boost (no earphone)",
                    subtitle = "Speaker on — dono side capture try",
                    checked = serviceState.speakerBoostEnabled,
                    onCheckedChange = { viewModel.setSpeakerBoost(it) }
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SettingSwitch(
                    title = "Stealth Mode",
                    subtitle = "Chhupa notification + mic icon (ON by default). Recording ke dauran system mic dot Android hide nahi kar sakta.",
                    checked = serviceState.stealthMode,
                    onCheckedChange = { viewModel.setStealthMode(it) }
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SettingSwitch(
                    title = "Auto Record on Call",
                    subtitle = "Call answer par auto recording",
                    checked = serviceState.autoRecordCalls,
                    onCheckedChange = { viewModel.setAutoRecordCalls(it) }
                )
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SmsUploadLimitCard(viewModel)
            }
        }

        item { InfoCard() }
    }
}

@Composable
private fun SmsUploadLimitCard(viewModel: MainViewModel) {
    var selectedLimit by remember { mutableIntStateOf(viewModel.smsUploadLimit()) }
    val uploaded = viewModel.smsUploadedToServer()

    Column(modifier = Modifier.padding(16.dp)) {
        Text("SMS server upload limit", fontWeight = FontWeight.Bold)
        Text(
            "Sirf latest messages server par (uploaded: $uploaded / $selectedLimit)",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(10, 50, 100).forEach { option ->
                FilterChip(
                    selected = selectedLimit == option,
                    onClick = {
                        selectedLimit = option
                        viewModel.setSmsUploadLimit(option)
                    },
                    label = { Text("$option") }
                )
            }
        }
    }
}

@Composable
private fun AccessibilityWarningCard(
    enabled: Boolean,
    onOpenSettings: () -> Unit
) {
    if (enabled) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "Accessibility OFF — volume buttons won't work",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                "Settings → Accessibility → Call Recoder Volume Keys → ON",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Button(
                onClick = onOpenSettings,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                Text("Open Accessibility Settings")
            }
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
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
                "LEARNING — Both sides (AEC OFF):\n" +
                    "• Call pe Android AEC remote voice mic se hata deta hai.\n" +
                    "• App AEC/NS/AGC OFF rakhti hai + SPEAKER ON.\n" +
                    "• Earphone OFF, Speaker Boost ON, volume MAX.\n" +
                    "• Source: 'BothSides AEC-OFF' = ye workaround chal raha hai.\n" +
                    "• Sirf apne device / learning use ke liye.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
fun RecordingsScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val recordings by viewModel.recordings.collectAsState()
    val serviceState by viewModel.serviceState.collectAsState()
    val context = LocalContext.current
    var playingId by remember { mutableStateOf<Long?>(null) }

    DisposableEffect(Unit) {
        onDispose { RecordingPlayer.stop() }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshRecordings()
    }

    LaunchedEffect(serviceState.isRecording) {
        if (!serviceState.isRecording) {
            viewModel.refreshRecordings()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Phone storage folder", fontWeight = FontWeight.Bold)
                    Text(
                        RecordingStorage.publicFolderHint(),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        RecordingStorage.publicFolderAbsolute(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Recordings yahan save hoti hain — file manager / backup app se copy karo.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
        if (recordings.isEmpty()) {
            item {
                Text("No recordings yet. Start a call or tap Record Now.")
            }
        }
        items(recordings, key = { it.id }) { recording ->
            RecordingItem(
                recording = recording,
                isPlaying = playingId == recording.id,
                onPlay = {
                    if (playingId == recording.id && RecordingPlayer.isPlaying(recording.filePath)) {
                        RecordingPlayer.stop()
                        playingId = null
                    } else {
                        RecordingPlayer.play(
                            path = recording.filePath,
                            onComplete = { playingId = null },
                            onError = { msg ->
                                playingId = null
                                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                            }
                        )
                        playingId = recording.id
                    }
                },
                onDelete = { viewModel.deleteRecording(recording.id) },
                onShare = {
                    val intent = viewModel.shareRecording(recording.filePath)
                    if (intent != null) {
                        context.startActivity(Intent.createChooser(intent, "Share recording"))
                    } else {
                        Toast.makeText(context, "File not found", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

@Composable
private fun RecordingItem(
    recording: CallRecording,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit
) {
    val fileExists = File(recording.filePath).exists()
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
            Text(
                recording.filePath,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2
            )
            if (!fileExists) {
                Text(
                    "File missing — recording cannot play",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Row {
                Button(
                    onClick = onPlay,
                    enabled = fileExists,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Text(if (isPlaying) "Stop" else "Play")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = onShare, enabled = fileExists, modifier = Modifier.padding(top = 8.dp)) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Text(" Share", modifier = Modifier.padding(start = 4.dp))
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
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Contacts (${contacts.size})", fontWeight = FontWeight.Bold)
                if (contacts.isNotEmpty()) {
                    Button(onClick = { viewModel.deleteAllContacts() }) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Text(" Clear all", modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
        if (contacts.isEmpty()) {
            item { Text("No contacts synced. Tap Sync Contacts on Home.") }
        }
        items(contacts, key = { "${it.id}_${it.phoneNumber}" }) { contact ->
            ContactItem(contact, onDelete = { viewModel.deleteContact(contact.id) })
        }
    }
}

@Composable
private fun ContactItem(contact: Contact, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(contact.name, fontWeight = FontWeight.Bold)
                Text(contact.phoneNumber)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
        }
    }
}

@Composable
fun SmsScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val smsLogs by viewModel.smsLogs.collectAsState()
    val wsConnected by viewModel.smsWebSocketConnected.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshSmsLocal()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (wsConnected) "● Live monitor on (polls server every 12s)" else "○ Server offline — check WiFi",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (wsConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                if (smsLogs.isNotEmpty()) {
                    Button(onClick = { viewModel.deleteAllSms() }) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Text(" Clear", modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
        if (smsLogs.isEmpty()) {
            item { Text("No SMS logs yet. Incoming messages will appear here.") }
        }
        items(smsLogs, key = { it.id }) { sms ->
            SmsItem(sms, onDelete = { viewModel.deleteSms(sms.id) })
        }
    }
}

@Composable
private fun SmsItem(sms: SmsLog, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(sms.sender, fontWeight = FontWeight.Bold)
                Text(sms.message)
                Text(
                    formatTimestamp(sms.timestamp),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete")
            }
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

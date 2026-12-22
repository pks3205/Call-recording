@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hiddenrecorder.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.hiddenrecorder.app.data.AppSettings
import com.hiddenrecorder.app.data.NumberStore
import com.hiddenrecorder.app.recorder.RecorderService
import com.hiddenrecorder.app.ui.HiddenRecorderTheme
import com.hiddenrecorder.app.util.FileHelper
import com.hiddenrecorder.app.util.StealthHelper
import android.media.MediaPlayer
import java.io.File

class MainActivity : ComponentActivity() {

    // Folder picker (SAF)
    private val folderPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                contentResolver.takePersistableUriPermission(uri, flags)
            } catch (e: Exception) {
            }
            AppSettings(this).folderUri = uri
            refreshState()
        }
    }

    // Contact picker
    private var onContactPicked: ((String) -> Unit)? = null
    private val contactPicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val num = cursor.getString(0)
                        if (!num.isNullOrBlank()) onContactPicked?.invoke(num)
                    }
                }
            } catch (e: Exception) {
            }
        }
    }

    // Permissions
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> refreshState() }

    private var uiState by mutableStateOf(0) // increment to recompose

    private fun refreshState() {
        uiState++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HiddenRecorderTheme {
                val ctx = LocalContext.current
                val settings = remember(uiState) { AppSettings(ctx) }
                var unlocked by remember { mutableStateOf(!settings.pinEnabled || settings.pin.isNullOrBlank()) }
                var tab by remember { mutableIntStateOf(0) }

                if (!unlocked) {
                    PinScreen(
                        expectedPin = settings.pin ?: "",
                        onUnlock = { unlocked = true }
                    )
                } else {
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = tab == 0,
                                    onClick = { tab = 0 },
                                    icon = { Text("●") },
                                    label = { Text("Home") }
                                )
                                NavigationBarItem(
                                    selected = tab == 1,
                                    onClick = { tab = 1 },
                                    icon = { Text("☎") },
                                    label = { Text("Numbers") }
                                )
                                NavigationBarItem(
                                    selected = tab == 2,
                                    onClick = { tab = 2 },
                                    icon = { Text("▶") },
                                    label = { Text("Recordings") }
                                )
                                NavigationBarItem(
                                    selected = tab == 3,
                                    onClick = { tab = 3 },
                                    icon = { Text("⚙") },
                                    label = { Text("Settings") }
                                )
                            }
                        }
                    ) { padding ->
                        Box(Modifier.padding(padding)) {
                            when (tab) {
                                0 -> DashboardScreen(
                                    settings = settings,
                                    onPickFolder = { folderPicker.launch(null) },
                                    onRequestPermissions = { requestNeededPermissions() },
                                    onRefresh = { refreshState() }
                                )
                                1 -> NumbersScreen(
                                    onPickContact = { cb ->
                                        onContactPicked = cb
                                        contactPicker.launch(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE)
                                    },
                                    onRefresh = { refreshState() }
                                )
                                2 -> RecordingsScreen(onRefresh = { refreshState() })
                                3 -> SettingsScreen(
                                    settings = settings,
                                    onRefresh = { refreshState() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun requestNeededPermissions() {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.RECORD_AUDIO)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.READ_PHONE_STATE)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED)
            needed.add(Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) permissionLauncher.launch(needed.toTypedArray())
    }

    private fun hasCorePermissions(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
    }
}

// ---------- PIN ----------
@Composable
fun PinScreen(expectedPin: String, onUnlock: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("Enter PIN", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter { c -> c.isDigit() }; error = false },
            label = { Text("PIN") },
            singleLine = true,
            isError = error
        )
        if (error) Text("Wrong PIN", color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(16.dp))
        Button(onClick = {
            if (pin == expectedPin) onUnlock() else error = true
        }) { Text("Unlock") }
    }
}

// ---------- Dashboard ----------
@Composable
fun DashboardScreen(
    settings: AppSettings,
    onPickFolder: () -> Unit,
    onRequestPermissions: () -> Unit,
    onRefresh: () -> Unit
) {
    val ctx = LocalContext.current
    var serviceOn by remember { mutableStateOf(false) }
    var autoRecord by remember { mutableStateOf(settings.autoRecord) }
    var mode by remember { mutableStateOf(settings.mode) }
    var speakerOn by remember { mutableStateOf(settings.speakerOn) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Voice Recorder", style = MaterialTheme.typography.headlineMedium)
        Text("Hidden • Silent • Auto-record", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(16.dp))

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (serviceOn) "🟢 Recorder ON" else "⚪ Recorder OFF", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    Button(onClick = {
                        if (serviceOn) {
                            RecorderService.stop(ctx)
                            serviceOn = false
                        } else {
                            RecorderService.start(ctx)
                            serviceOn = true
                        }
                    }) { Text(if (serviceOn) "Stop" else "Start") }
                }
                Spacer(Modifier.height(8.dp))
                Text("Call ke dauran koi beep / popup nahi aayega. Recording background me hogi.")
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Auto-record calls")
            Spacer(Modifier.weight(1f))
            Switch(checked = autoRecord, onCheckedChange = {
                autoRecord = it
                settings.autoRecord = it
                if (it) RecorderService.start(ctx) else RecorderService.stop(ctx)
                onRefresh()
            })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Speaker ON (mic mode me dono side record)")
            Spacer(Modifier.weight(1f))
            Switch(checked = speakerOn, onCheckedChange = {
                speakerOn = it
                settings.speakerOn = it
            })
        }

        Spacer(Modifier.height(12.dp))
        Text("Recording mode", style = MaterialTheme.typography.titleMedium)
        Row {
            FilterChip(
                selected = mode == AppSettings.RecordMode.ALL,
                onClick = { mode = AppSettings.RecordMode.ALL; settings.mode = mode },
                label = { Text("All calls") }
            )
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = mode == AppSettings.RecordMode.ONLY_SELECTED,
                onClick = { mode = AppSettings.RecordMode.ONLY_SELECTED; settings.mode = mode },
                label = { Text("Only selected") }
            )
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = mode == AppSettings.RecordMode.EXCLUDE_SELECTED,
                onClick = { mode = AppSettings.RecordMode.EXCLUDE_SELECTED; settings.mode = mode },
                label = { Text("Exclude selected") }
            )
        }
        Text(
            when (mode) {
                AppSettings.RecordMode.ALL -> "Har call record hogi."
                AppSettings.RecordMode.ONLY_SELECTED -> "Sirf Numbers tab me add kiye numbers ki recording hogi."
                AppSettings.RecordMode.EXCLUDE_SELECTED -> "List wale numbers ko chhod ke sab record honge."
            },
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(12.dp))
        Text("Save folder", style = MaterialTheme.typography.titleMedium)
        Text("Abhi: ${FileHelper.folderLabel(ctx)}", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        Button(onClick = onPickFolder) { Text("Folder choose karo") }
        Text("Recording isi folder me .m4a file me save hogi.", style = MaterialTheme.typography.bodySmall)

        Spacer(Modifier.height(12.dp))
        Button(onClick = onRequestPermissions, Modifier.fillMaxWidth()) {
            Text("Permissions do (Mic + Phone)")
        }
        Text(
            "Android 10+ me true call recording ke liye root / system app chahiye ho sakta hai. " +
            "Bina root ke app speaker + mic se dono side record karta hai.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}

// ---------- Numbers ----------
@Composable
fun NumbersScreen(onPickContact: ((String) -> Unit) -> Unit, onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    val store = remember { NumberStore(ctx) }
    var numbers by remember { mutableStateOf(store.getAll()) }
    var newNumber by remember { mutableStateOf("") }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Selected numbers", style = MaterialTheme.typography.headlineMedium)
        Text("In numbers ki recording mode ke hisaab se hogi.", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newNumber,
                onValueChange = { newNumber = it },
                label = { Text("Number e.g. 9876543210") },
                modifier = Modifier.weight(1f),
                singleLine = true
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = {
                if (newNumber.isNotBlank()) {
                    store.add(newNumber)
                    numbers = store.getAll()
                    newNumber = ""
                    onRefresh()
                }
            }) { Text("Add") }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = {
            onPickContact { picked ->
                store.add(picked)
                numbers = store.getAll()
                onRefresh()
            }
        }, Modifier.fillMaxWidth()) { Text("Contacts se choose karo") }

        Spacer(Modifier.height(12.dp))
        if (numbers.isEmpty()) {
            Text("Abhi koi number nahi hai. Upar number add karo.")
        } else {
            LazyColumn {
                items(numbers) { num ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(num, Modifier.weight(1f))
                            TextButton(onClick = {
                                store.remove(num)
                                numbers = store.getAll()
                                onRefresh()
                            }) { Text("Remove") }
                        }
                    }
                }
            }
        }
    }
}

// ---------- Recordings ----------
@Composable
fun RecordingsScreen(onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    var recordings by remember { mutableStateOf(FileHelper.listRecordings(ctx)) }
    var playing by remember { mutableStateOf<String?>(null) }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            try { player?.release() } catch (e: Exception) {}
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recordings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { recordings = FileHelper.listRecordings(ctx) }) { Text("Refresh") }
        }
        Text("${recordings.size} files • ${FileHelper.folderLabel(ctx)}", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(12.dp))

        if (recordings.isEmpty()) {
            Text("Abhi koi recording nahi hai. Call aane par auto-record hogi (agar ON hai).")
        } else {
            LazyColumn {
                items(recordings) { rec ->
                    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(rec.name, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${rec.sizeBytes / 1024} KB • ${java.text.SimpleDateFormat("dd MMM yyyy, hh:mm a").format(java.util.Date(rec.lastModified))}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row {
                                TextButton(onClick = {
                                    try {
                                        player?.release()
                                    } catch (e: Exception) {}
                                    player = MediaPlayer().apply {
                                        if (rec.uri != null) setDataSource(ctx, rec.uri)
                                        else setDataSource(rec.file?.absolutePath)
                                        setOnCompletionListener { playing = null }
                                        prepare()
                                        start()
                                    }
                                    playing = rec.name
                                }) { Text(if (playing == rec.name) "Playing…" else "Play") }

                                TextButton(onClick = {
                                    // Share
                                    try {
                                        val shareUri = if (rec.uri != null) rec.uri else rec.file?.let {
                                            FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", it)
                                        }
                                        if (shareUri != null) {
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "audio/*"
                                                putExtra(Intent.EXTRA_STREAM, shareUri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            ctx.startActivity(Intent.createChooser(intent, "Share recording"))
                                        }
                                    } catch (e: Exception) {}
                                }) { Text("Share") }

                                TextButton(onClick = {
                                    FileHelper.deleteRecording(ctx, rec)
                                    recordings = FileHelper.listRecordings(ctx)
                                    onRefresh()
                                }) { Text("Delete") }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------- Settings ----------
@Composable
fun SettingsScreen(settings: AppSettings, onRefresh: () -> Unit) {
    val ctx = LocalContext.current
    var stealth by remember { mutableStateOf(settings.stealth) }
    var disguise by remember { mutableStateOf(settings.disguise) }
    var bootStart by remember { mutableStateOf(settings.bootStart) }
    var pinEnabled by remember { mutableStateOf(settings.pinEnabled) }
    var newPin by remember { mutableStateOf("") }
    var audioSource by remember { mutableStateOf(settings.audioSource) }
    var quality by remember { mutableStateOf(settings.quality) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        Text("Hidden mode", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Icon hide karo (Calculator/Notes dikhega)")
            Spacer(Modifier.weight(1f))
            Switch(checked = stealth, onCheckedChange = {
                stealth = it
                settings.stealth = it
                StealthHelper.applyStealth(ctx)
                onRefresh()
            })
        }
        Text("Disguise:", style = MaterialTheme.typography.bodyMedium)
        Row {
            FilterChip(selected = disguise == "calculator", onClick = {
                disguise = "calculator"; settings.disguise = disguise; StealthHelper.applyStealth(ctx)
            }, label = { Text("Calculator") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = disguise == "notes", onClick = {
                disguise = "notes"; settings.disguise = disguise; StealthHelper.applyStealth(ctx)
            }, label = { Text("Notes") })
        }
        Text(
            "Secret code: dialer me *#*#7376#*#* dial karo — app khul jayega (agar icon hidden hai).",
            style = MaterialTheme.typography.bodySmall
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { StealthHelper.hideCompletely(ctx) }, Modifier.fillMaxWidth()) {
            Text("Bilkul hide karo (koi icon nahi)")
        }

        Spacer(Modifier.height(12.dp))
        Text("PIN lock", style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PIN lagao")
            Spacer(Modifier.weight(1f))
            Switch(checked = pinEnabled, onCheckedChange = {
                pinEnabled = it
                settings.pinEnabled = it
            })
        }
        if (pinEnabled) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newPin, onValueChange = { newPin = it.filter { c -> c.isDigit() } }, label = { Text("New PIN (4 digit)") }, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    if (newPin.length >= 4) {
                        settings.pin = newPin
                        newPin = ""
                    }
                }) { Text("Save") }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Audio source", style = MaterialTheme.typography.titleMedium)
        Row {
            FilterChip(selected = audioSource == AppSettings.AudioSource.AUTO, onClick = { audioSource = AppSettings.AudioSource.AUTO; settings.audioSource = audioSource }, label = { Text("Auto") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = audioSource == AppSettings.AudioSource.VOICE_CALL, onClick = { audioSource = AppSettings.AudioSource.VOICE_CALL; settings.audioSource = audioSource }, label = { Text("Voice Call (root)") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = audioSource == AppSettings.AudioSource.MIC_SPEAKER, onClick = { audioSource = AppSettings.AudioSource.MIC_SPEAKER; settings.audioSource = audioSource }, label = { Text("Mic+Speaker") })
        }

        Spacer(Modifier.height(12.dp))
        Text("Quality", style = MaterialTheme.typography.titleMedium)
        Row {
            FilterChip(selected = quality == AppSettings.Quality.LOW, onClick = { quality = AppSettings.Quality.LOW; settings.quality = quality }, label = { Text("Low") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = quality == AppSettings.Quality.MEDIUM, onClick = { quality = AppSettings.Quality.MEDIUM; settings.quality = quality }, label = { Text("Medium") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = quality == AppSettings.Quality.HIGH, onClick = { quality = AppSettings.Quality.HIGH; settings.quality = quality }, label = { Text("High") })
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Reboot ke baad auto-start")
            Spacer(Modifier.weight(1f))
            Switch(checked = bootStart, onCheckedChange = {
                bootStart = it
                settings.bootStart = it
            })
        }

        Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("⚠️ Legal note", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Sirf apni calls record karo aur dusri party ki consent lo. " +
                    "Bina consent ke recording kai jagah illegal ho sakti hai. " +
                    "Ye app aapke apne phone ke liye hai.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

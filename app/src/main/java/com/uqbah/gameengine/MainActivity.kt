package com.uqbah.gameengine

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val runtimeAudioOutput by lazy { RuntimeAudioOutput() }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        RuntimeInputRouter.offerKey(event)
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        RuntimeInputRouter.offerMotion(event)
        return super.dispatchGenericMotionEvent(event)
    }

    override fun onDestroy() {
        runtimeAudioOutput.close()
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DeviceDiagnostics.installCrashHandler(applicationContext)
        setContent { UqbaGameEngineApp() }
    }
}

private data class DetectedGame(
    val title: String,
    val executableName: String,
    val location: String,
    val documentUri: Uri
)

@Composable
private fun UqbaGameEngineApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferences = remember {
        context.getSharedPreferences("uqba_game_engine", Context.MODE_PRIVATE)
    }

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFolderName by remember { mutableStateOf("No folder selected") }
    var games by remember { mutableStateOf<List<DetectedGame>>(emptyList()) }
    var status by remember { mutableStateOf("Choose the folder containing your game files.") }
    var scanning by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showUtilities by remember { mutableStateOf(false) }
    var profileGame by remember { mutableStateOf<DetectedGame?>(null) }
    var runtimeStatus by remember { mutableStateOf("Built-in Android Wine 10.10 + Box64 0.4.4 source is included. Private rootfs installation runs on first game launch; device execution is not yet verified.") }
    var runtimeBusy by remember { mutableStateOf(false) }
    var stagingGame by remember { mutableStateOf(false) }
    var stagingStatus by remember { mutableStateOf("Game files remain in their selected storage until prepared for the runtime.") }
    val visibleGames = games.filter { game ->
        (showUtilities || !game.executableName.lowercase().let { it in setOf("7z.exe", "wget.exe", "unins000.exe", "setup.exe", "crashreport.exe", "playgtav.exe") }) &&
            (game.title.contains(searchQuery, true) || game.executableName.contains(searchQuery, true))
    }

    fun scanFolder(uri: Uri) {
        scanning = true
        status = "Scanning folders for Windows game executables…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                scanForGames(context, uri)
            }
            games = result
            scanning = false
            status = when {
                result.any { it.executableName.equals("GTA5.exe", true) } ->
                    "Grand Theft Auto V detected successfully."
                result.isNotEmpty() ->
                    "${result.size} Windows executable(s) found. GTA5.exe was not found."
                else ->
                    "No .exe files found. Select the folder that contains GTA5.exe."
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                val flags = android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: SecurityException) {
                // Read access may still be available for this session.
            }
            selectedUri = uri
            preferences.edit().putString("game_folder_uri", uri.toString()).apply()
            selectedFolderName = DocumentFile.fromTreeUri(context, uri)?.name ?: "Selected folder"
            games = emptyList()
            scanFolder(uri)
        }
    }

    val runtimePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runtimeBusy = true
            runtimeStatus = "Validating runtime package and SHA-256 checksums…"
            scope.launch {
                val result = withContext(Dispatchers.IO) { RuntimePackageManager.importBundle(context, uri) }
                runtimeStatus = result.message
                runtimeBusy = false
            }
        }
    }

    LaunchedEffect(Unit) {
        val saved = preferences.getString("game_folder_uri", null)
        if (saved != null) {
            val uri = Uri.parse(saved)
            selectedUri = uri
            selectedFolderName = DocumentFile.fromTreeUri(context, uri)?.name ?: "Saved folder"
            scanFolder(uri)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { androidx.compose.material3.Icon(Icons.Filled.SportsEsports, contentDescription = null) },
                        label = { Text("Library") }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { androidx.compose.material3.Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text("Settings") }
                    )
                }
            }
        ) { padding ->
            Surface(
                modifier = Modifier.fillMaxSize().padding(padding),
                color = MaterialTheme.colorScheme.background
            ) {
                if (selectedTab == 0) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            Spacer(Modifier.height(20.dp))
                            Text(
                                "UQBA GAME ENGINE",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Windows game launcher • Early development",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    androidx.compose.material3.Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                    Text("Game folder", style = MaterialTheme.typography.titleLarge)
                                    Text("Selected: $selectedFolderName")
                                    Button(
                                        onClick = { folderPicker.launch(null) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        androidx.compose.material3.Icon(Icons.Filled.FolderOpen, contentDescription = null)
                                        Text("  Choose game folder")
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Button(
                                            onClick = { selectedUri?.let { scanFolder(it) } },
                                            enabled = selectedUri != null && !scanning
                                        ) {
                                            androidx.compose.material3.Icon(Icons.Filled.Refresh, contentDescription = null)
                                            Text("  Rescan")
                                        }
                                        if (scanning) {
                                            Spacer(Modifier.size(12.dp))
                                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                        }
                                    }
                                    Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        item {
                            Text("Game library  •  ${visibleGames.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Search games") },
                                singleLine = true
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = showUtilities, onCheckedChange = { showUtilities = it })
                                Text("Show installers and utility executables")
                            }
                        }
                        if (games.isEmpty() && !scanning) {
                            item {
                                Card(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(18.dp)) {
                                        Text("No games detected yet")
                                        Text(
                                            "Choose the folder containing GTA5.exe. The scanner searches inside subfolders too.",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        items(visibleGames) { game ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        androidx.compose.material3.Icon(
                                            Icons.Filled.SportsEsports,
                                            contentDescription = null,
                                            modifier = Modifier.size(30.dp)
                                        )
                                        Spacer(Modifier.size(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(game.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                            Text(game.executableName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Text("Location: ${game.location}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { profileGame = game }, modifier = Modifier.fillMaxWidth()) { Text("Game profile") }
                                        Button(
                                            onClick = {
                                                val tree = selectedUri
                                                if (tree != null) scope.launch {
                                                    stagingGame = true
                                                    stagingStatus = "Preparing ${game.title} files in private storage…"
                                                    try {
                                                        val result = withContext(Dispatchers.IO) {
                                                            SafGameStager.stageExecutable(context, tree, game.documentUri)
                                                        }
                                                        stagingStatus = "Prepared ${result.executable.name} (${result.copiedBytes / (1024L * 1024L)} MiB). This is file staging, not a game launch."
                                                    } catch (error: Exception) {
                                                        stagingStatus = "Game preparation failed: " + (error.message ?: error.javaClass.simpleName)
                                                    } finally {
                                                        stagingGame = false
                                                    }
                                                }
                                            },
                                            enabled = !stagingGame && selectedUri != null,
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text(if (stagingGame) "Preparing…" else "Prepare game files") }
                                        Button(
                                            onClick = {
                                                val tree = selectedUri
                                                val activity = context as? Activity
                                                if (tree != null && activity != null) scope.launch {
                                                    stagingGame = true
                                                    stagingStatus = "Preparing ${game.title} files…"
                                                    try {
                                                        val staged = withContext(Dispatchers.IO) {
                                                            SafGameStager.stageExecutable(context, tree, game.documentUri)
                                                        }
                                                        stagingStatus = "Installing Android Wine + Box64 runtime on first launch…"
                                                        UqbaWinlatorEngine.launch(activity, staged.executable, game.title)
                                                        stagingStatus = "UQBA display opened. First Wine prefix setup may take several minutes."
                                                    } catch (error: Exception) {
                                                        stagingStatus = "Launch failed: " + (error.message ?: error.javaClass.simpleName)
                                                    } finally {
                                                        stagingGame = false
                                                    }
                                                }
                                            },
                                            enabled = !stagingGame && selectedUri != null,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            androidx.compose.material3.Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                            Text("  Launch with UQBA")
                                        }
                                    }
                                    Text(stagingStatus, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        item {
                            Text(
                                "The Android Wine/Box64 launch path is now connected. Actual game execution, graphics, audio and controls still require verification on this device.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                } else {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("UQBA Game Engine 0.15.0", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("DEVICE DIAGNOSTICS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Manufacturer: ${Build.MANUFACTURER}")
                        Text("Model: ${Build.MODEL}")
                        Text("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                        Text("Supported ABI: ${Build.SUPPORTED_ABIS.joinToString()}")
                        val diagnosticReport = remember(games.size, selectedFolderName) { DeviceDiagnostics.report(context, games.size, selectedFolderName) }
                        Text(diagnosticReport.lineSequence().filter { it.startsWith("OpenGL ES") || it.startsWith("Vulkan") || it.startsWith("  ") }.joinToString("\n"))
                        Button(onClick = { DeviceDiagnostics.share(context, diagnosticReport) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Export diagnostics and crash report")
                        }
                        Text("LIBRARY", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Detected executables: ${games.size}")
                        Text("Selected folder: $selectedFolderName")
                        Text("BUILT-IN ANDROID RUNTIME", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(runtimeStatus, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("UQBA fetches the pinned LGPL-2.1 Android engine source at build time. The first game launch extracts the Wine rootfs and Box64 0.4.4 into private storage, then opens the UQBA game display with upstream X-server, touch/gamepad and ALSA services.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("OPTIONAL RUNTIME PACKAGE IMPORT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Button(onClick = { runtimePicker.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) }, enabled = !runtimeBusy, modifier = Modifier.fillMaxWidth()) {
                            Text(if (runtimeBusy) "Validating package…" else "Import optional UQBA runtime ZIP")
                        }
                        Text("Imported custom packages are currently stored separately and do not replace the built-in engine. First-launch installation and game compatibility still require testing on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    profileGame?.let { game ->
        GameProfileDialog(gameTitle = game.title, executableName = game.executableName, preferences = preferences, onDismiss = { profileGame = null })
    }
}

private fun scanForGames(context: Context, treeUri: Uri): List<DetectedGame> {
    val root = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
    val pending = ArrayDeque<DocumentFile>()
    pending.add(root)
    val found = mutableListOf<DetectedGame>()
    var visited = 0
    val maxEntries = 15000

    while (pending.isNotEmpty() && visited < maxEntries && found.size < 40) {
        val current = pending.removeLast()
        visited++

        if (current.isDirectory) {
            val children = try {
                current.listFiles()
            } catch (_: Exception) {
                emptyArray()
            }
            for (child in children) {
                if (child.isDirectory) {
                    pending.add(child)
                } else {
                    val filename = child.name ?: continue
                    if (filename.endsWith(".exe", ignoreCase = true)) {
                        val title = when {
                            filename.equals("GTA5.exe", ignoreCase = true) -> "Grand Theft Auto V"
                            else -> filename.substringBeforeLast(".")
                        }
                        val parentName = current.name ?: "Selected folder"
                        found.add(
                            DetectedGame(
                                title = title,
                                executableName = filename,
                                location = "$parentName/$filename",
                                documentUri = child.uri
                            )
                        )
                    }
                }
            }
        }
    }
    return found.distinctBy { it.executableName.lowercase() }
}

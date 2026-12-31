package com.example.gamingassistant

import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.net.Uri
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.random.Random

private val Night = Color(0xFF080D19)
private val Panel = Color(0xFF141E32)
private val Cyan = Color(0xFF42DDF5)
private val Purple = Color(0xFF9274FF)
private val Muted = Color(0xFFAAB6CA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startService(Intent(this, LocalGameBridgeService::class.java))
        setContent { GamingAssistantApp(this) }
    }
}

@Composable
fun GamingAssistantApp(activity: ComponentActivity) {
    var gamePackage by remember { mutableStateOf("") }
    var trainingVideoUri by remember { mutableStateOf<Uri?>(null) }
    var trainingVideoName by remember { mutableStateOf("No training video selected") }
    var trainingStatus by remember { mutableStateOf("Select a gameplay recording to prepare training data.") }
    var trainingProgress by remember { mutableIntStateOf(0) }
    var trainingBusy by remember { mutableStateOf(false) }
    var trainingFrames by remember { mutableIntStateOf(0) }
    val trainingScope = rememberCoroutineScope()
    var showGamePicker by remember { mutableStateOf(false) }
    var installedGames by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    var selectedGames by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    var gameMessage by remember { mutableStateOf("Enter your own game's Android package name.") }
    var gameTelemetry by remember { mutableStateOf(LocalGameBridgeService.latestGameState) }
    var pairingKey by remember { mutableStateOf("") }
    var aiMode by remember { mutableStateOf(false) }
    var bridgeStatus by remember { mutableStateOf(LocalGameBridgeService.receiverStatus) }
    var captureActive by remember { mutableStateOf(ScreenCaptureService.isCapturing) }
    var recognizedText by remember { mutableStateOf(ScreenCaptureService.latestRecognizedText) }
    var analysisStatus by remember { mutableStateOf(ScreenCaptureService.analysisStatus) }
    var baseDelay by remember { mutableFloatStateOf(500f) }
    var randomRange by remember { mutableFloatStateOf(100f) }
    var running by remember { mutableStateOf(false) }
    var ticks by remember { mutableIntStateOf(0) }
    var lastDelay by remember { mutableIntStateOf(0) }

    LaunchedEffect(running, baseDelay, randomRange) {
        while (running) {
            val jitter = Random.nextInt(-randomRange.toInt(), randomRange.toInt() + 1)
            lastDelay = (baseDelay.toInt() + jitter).coerceAtLeast(100)
            delay(lastDelay.toLong())
            ticks++
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            captureActive = ScreenCaptureService.isCapturing
            recognizedText = ScreenCaptureService.latestRecognizedText
            analysisStatus = ScreenCaptureService.analysisStatus
            gameTelemetry = LocalGameBridgeService.latestGameState
            bridgeStatus = if (System.currentTimeMillis() - LocalGameBridgeService.lastPacketAt <= 3000L) "Authenticated game telemetry connected" else "Waiting for paired game SDK telemetry"
            delay(700)
        }
    }

    val trainingVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { activity.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            trainingVideoUri = uri
            trainingVideoName = uri.lastPathSegment?.substringAfterLast('/') ?: "Gameplay recording selected"
            trainingStatus = "Video selected. Ready to extract sample frames."
        }
    }

    val projectionManager = remember {
        activity.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }
    val captureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            val serviceIntent = Intent(activity, ScreenCaptureService::class.java).apply {
                action = ScreenCaptureService.ACTION_START
                putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data)
            }
            activity.startForegroundService(serviceIntent)
            gameMessage = "Screen capture permission granted. Starting capture…"
        } else {
            gameMessage = "Screen capture permission was not granted."
        }
    }

    if (showGamePicker) {
        AlertDialog(
            onDismissRequest = { showGamePicker = false },
            title = { Text("Installed Games", color = Color.White) },
            text = {
                if (installedGames.isEmpty()) {
                    Text("No launchable installed games were found.", color = Muted)
                } else {
                    Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                        installedGames.forEach { (pkg, label) ->
                            TextButton(
                                onClick = {
                                    gamePackage = pkg
                                    selectedGames = (selectedGames.filterNot { it.first == pkg } + (pkg to label))
                                    gameMessage = "$label selected. Use OPEN MY GAME to launch it."
                                    showGamePicker = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(label, color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Text(pkg, color = Muted, fontSize = 10.sp)
                                }
                            }
                            HorizontalDivider(color = Color(0xFF293650))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGamePicker = false }) { Text("CLOSE", color = Cyan) }
            },
            containerColor = Panel
        )
    }

    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Night, surface = Panel)) {
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Night, Color(0xFF101B33), Color(0xFF090E1B)))
        )) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("GAMING ASSISTANT 2.0", color = Cyan, fontSize = 12.sp,
                            fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
                        Text("Your game companion", color = Color.White, fontSize = 27.sp,
                            fontWeight = FontWeight.ExtraBold)
                        Text("External screen capture and test workspace", color = Muted, fontSize = 13.sp)
                    }
                    Surface(color = Color(0xFF17394A), shape = RoundedCornerShape(14.dp)) {
                        Text("BETA", color = Cyan, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("GAME CONNECTION", color = Color.White, fontWeight = FontWeight.Bold)
                        Button(onClick = {
                            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                            installedGames = activity.packageManager.queryIntentActivities(launcherIntent, 0)
                                .map { info ->
                                    val appInfo = info.activityInfo.applicationInfo
                                    appInfo.packageName to info.loadLabel(activity.packageManager).toString()
                                }
                                .filter { it.first != activity.packageName }
                                .distinctBy { it.first }
                                .sortedBy { it.second.lowercase() }
                            showGamePicker = true
                        }, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Purple)) {
                            Text("＋  ADD GAME", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        if (selectedGames.isNotEmpty()) {
                            Text("ADDED GAMES", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            selectedGames.forEach { (pkg, label) ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, color = Color.White, modifier = Modifier.weight(1f))
                                    Text("SELECTED", color = Cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(if (gamePackage.isBlank()) "No game selected" else "Selected package: $gamePackage",
                            color = Muted, fontSize = 11.sp)
                        Button(onClick = {
                            val launch = activity.packageManager.getLaunchIntentForPackage(gamePackage)
                            if (gamePackage.isBlank()) gameMessage = "Enter your game's package name first."
                            else if (launch == null) gameMessage = "Game not found. Check the package name and install status."
                            else { activity.startActivity(launch); gameMessage = "Game launch requested. Return here to start screen capture." }
                        }, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Purple)) {
                            Text("OPEN MY GAME", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Text(gameMessage, color = Muted, fontSize = 12.sp, lineHeight = 17.sp)
                        HorizontalDivider(color = Color(0xFF293650))
                        StatusLine("Screen capture", if (captureActive) "ACTIVE" else "OFF",
                            if (captureActive) Cyan else Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { captureLauncher.launch(projectionManager.createScreenCaptureIntent()) },
                                enabled = !captureActive, modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)) {
                                Text("START CAPTURE", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            OutlinedButton(onClick = {
                                activity.startService(Intent(activity, ScreenCaptureService::class.java).apply {
                                    action = ScreenCaptureService.ACTION_STOP
                                })
                                captureActive = false
                                gameMessage = "Screen capture stopped."
                            }, enabled = captureActive, modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                                Text("STOP CAPTURE", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                        Text("Android shows its own screen-sharing consent dialog. Capture stops when you stop it or Android revokes permission.",
                            color = Color(0xFFFFD58A), fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("VIDEO-BASED AI TRAINING", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Upload a screen recording of your own gameplay. The future training pipeline will extract frames and pair them with visible touch indicators/action labels.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        OutlinedButton(
                            onClick = { trainingVideoPicker.launch(arrayOf("video/*")) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Cyan)
                        ) {
                            Text("＋  SELECT GAMEPLAY VIDEO", fontWeight = FontWeight.Bold)
                        }
                        Text(trainingVideoName, color = Color.White, fontSize = 12.sp)
                        Text(trainingStatus, color = Color(0xFFFFD58A), fontSize = 11.sp, lineHeight = 16.sp)
                        LinearProgressIndicator(
                            progress = { trainingProgress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = Cyan,
                            trackColor = Color(0xFF293650)
                        )
                        Text("Dataset preparation: $trainingProgress% • Extracted frames: $trainingFrames", color = Muted, fontSize = 11.sp)
                        Text("This step extracts frames locally. It does NOT train the gameplay policy or make AI Auto Play ready. Action labels and model training/validation are still required.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                        Button(
                            onClick = {
                                val uri = trainingVideoUri
                                if (uri != null && !trainingBusy) {
                                    trainingBusy = true
                                    trainingProgress = 0
                                    trainingFrames = 0
                                    trainingStatus = "Extracting frames on this device…"
                                    trainingScope.launch {
                                        try {
                                            val result = withContext(Dispatchers.IO) {
                                                VideoTrainingProcessor.prepare(activity, uri) { progress ->
                                                    trainingProgress = progress
                                                }
                                            }
                                            trainingFrames = result.frameCount
                                            trainingProgress = 100
                                            trainingStatus = "Dataset prepared (" + result.frameCount + " frames). Model is NOT trained yet."
                                        } catch (error: Exception) {
                                            trainingStatus = "Video processing failed: " + (error.localizedMessage ?: "unknown error")
                                        } finally {
                                            trainingBusy = false
                                        }
                                    }
                                }
                            },
                            enabled = trainingVideoUri != null && !trainingBusy,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Purple)
                        ) {
                            Text(if (trainingBusy) "PROCESSING VIDEO…" else "EXTRACT TRAINING FRAMES", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("PRO HEADSHOT AI", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Planned capabilities: head/target detection, movement prediction, aim adjustment, recoil-aware control and fire timing.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        StatusLine("Head detection model", "NOT CONNECTED", Color(0xFFFFC66D))
                        StatusLine("Aim and recoil controller", "NOT CONNECTED", Muted)
                        StatusLine("Validated headshot policy", "NOT TRAINED", Muted)
                        Text("These features require a trained vision model and a tested control adapter. No automatic aiming or firing is enabled by this screen.", color = Color(0xFFFFD58A), fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("AI PLAYER CONTROL", color = Color.White, fontWeight = FontWeight.Bold)
                        StatusLine("Authenticated bridge", bridgeStatus, if (bridgeStatus.contains("Authenticated")) Cyan else Color(0xFFFFC66D))
                        OutlinedTextField(
                            value = pairingKey,
                            onValueChange = { pairingKey = it },
                            label = { Text("Pairing secret (24+ characters)") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                focusedBorderColor = Cyan, unfocusedBorderColor = Muted,
                                focusedLabelColor = Cyan, unfocusedLabelColor = Muted
                            )
                        )
                        Button(onClick = {
                            if (pairingKey.trim().length < 24) {
                                bridgeStatus = "Pairing key must be at least 24 characters"
                            } else {
                                LocalGameBridgeService.instance?.pair(pairingKey.trim())
                                bridgeStatus = LocalGameBridgeService.receiverStatus
                            }
                        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Purple)) {
                            Text("PAIR WITH MY GAME SDK", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Surface(color = Color(0xFF0B1221), shape = RoundedCornerShape(12.dp)) {
                            Text(gameTelemetry, color = Color(0xFFD8E3F4), fontSize = 12.sp, lineHeight = 18.sp, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                        Button(onClick = {
                            aiMode = false
                            LocalGameBridgeService.instance?.setAiEnabled(false)
                            gameMessage = "MANUAL mode active. AI command sending stopped."
                        }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Night)) {
                            Text("MANUAL PLAY / EMERGENCY STOP", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        Button(onClick = {
                            if (pairingKey.trim().length < 24 || LocalGameBridgeService.lastPacketAt == 0L) {
                                gameMessage = "Pair the game SDK and wait for authenticated telemetry before AI mode."
                            } else {
                                aiMode = true
                                LocalGameBridgeService.instance?.setAiEnabled(true)
                                gameMessage = "AI policy active: sending signed high-level intents. Game adapter must validate and map each intent."
                            }
                        }, modifier = Modifier.fillMaxWidth(),
                            enabled = !aiMode && pairingKey.trim().length >= 24 && System.currentTimeMillis() - LocalGameBridgeService.lastPacketAt <= 3000L,
                            colors = ButtonDefaults.buttonColors(containerColor = Purple)) {
                            Text("ENABLE AI DECISION ENGINE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                        Text("Baseline policy: low health → seek cover/heal; zone pressure → move to safe zone; visible enemy → engage; otherwise seek cover. Commands are HMAC-signed. Your Unity game adapter must implement safe, game-specific action handling; this app alone cannot move or aim in an unintegrated game.", color = Color(0xFFFFD58A), fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("AI DEVELOPMENT STATUS", color = Color.White, fontWeight = FontWeight.Bold)
                        StatusLine("Screen capture service", if (captureActive) "RUNNING" else "READY",
                            if (captureActive) Cyan else Muted)
                        StatusLine("On-device OCR vision", if (captureActive) "ACTIVE" else "READY", if (captureActive) Cyan else Muted)
                        StatusLine("Game state API", "NOT PROVIDED", Color(0xFFFFC66D))
                        StatusLine("Authorized game controls", "NOT CONFIGURED", Muted)
                        Text("Screen capture is only the input layer. An AI model and a game-specific interface are still needed to understand or control gameplay.",
                            color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("ON-DEVICE AI VISION • OCR", color = Cyan, fontWeight = FontWeight.Bold)
                        Text(analysisStatus, color = Muted, fontSize = 12.sp)
                        Text("Latest recognized screen text", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Surface(color = Color(0xFF0B1221), shape = RoundedCornerShape(12.dp)) {
                            Text(recognizedText, color = Color(0xFFD8E3F4), fontSize = 12.sp,
                                lineHeight = 18.sp, modifier = Modifier.fillMaxWidth().padding(12.dp))
                        }
                        Text("This recognizes visible text only; it does not identify enemies or make gameplay decisions.",
                            color = Color(0xFFFFD58A), fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("TIMING LAB", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text(if (running) "RUNNING" else "STOPPED", color = if (running) Cyan else Muted,
                                fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Base interval: ${baseDelay.toInt()} ms", color = Color.White, fontSize = 13.sp)
                        Slider(value = baseDelay, onValueChange = { baseDelay = it }, valueRange = 200f..2000f)
                        Text("Random variation: ±${randomRange.toInt()} ms", color = Color.White, fontSize = 13.sp)
                        Slider(value = randomRange, onValueChange = { randomRange = it }, valueRange = 0f..400f)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Demo cycles", color = Muted, fontSize = 11.sp)
                                Text(ticks.toString(), color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.weight(1f))
                            Button(onClick = { running = !running },
                                colors = ButtonDefaults.buttonColors(containerColor = if (running) Color(0xFFB54747) else Purple)) {
                                Text(if (running) "STOP" else "START", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("Last demo interval: ${if (lastDelay == 0) "—" else "$lastDelay ms"}", color = Muted, fontSize = 11.sp)
                    }
                }
                Text("GAMING ASSISTANT • ANDROID", color = Color.Gray, fontSize = 10.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

@Composable
private fun StatusLine(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

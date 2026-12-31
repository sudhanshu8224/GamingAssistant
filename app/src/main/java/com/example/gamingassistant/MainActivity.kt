package com.example.gamingassistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import kotlin.random.Random

private val Night = Color(0xFF080D19)
private val Panel = Color(0xFF141E32)
private val Cyan = Color(0xFF42DDF5)
private val Purple = Color(0xFF9274FF)
private val Muted = Color(0xFFAAB6CA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { GamingAssistantApp() }
    }
}

@Composable
fun GamingAssistantApp() {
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

    MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Night, surface = Panel)) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Night, Color(0xFF101B33), Color(0xFF090E1B)))
            )
        ) {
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
                        Text("A control and AI testing workspace", color = Muted, fontSize = 13.sp)
                    }
                    Surface(color = Color(0xFF17394A), shape = RoundedCornerShape(14.dp)) {
                        Text("BETA", color = Cyan, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("ASSISTANT STATUS", color = Color.White, fontWeight = FontWeight.Bold)
                        StatusLine("App", "READY", Cyan)
                        StatusLine("Game connection", "NOT CONNECTED", Color(0xFFFFC66D))
                        StatusLine("Screen analysis", "NOT CONFIGURED", Muted)
                        StatusLine("Touch control", "NOT ENABLED", Muted)
                        HorizontalDivider(color = Color(0xFF293650))
                        Text("Full Auto mode is selected for the project. Live game control will be added after the game-specific test connection and Android permissions are configured.",
                            color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("FULL AUTO WORKSPACE", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Development stages", color = Muted, fontSize = 12.sp)
                        StageRow("01", "Dashboard and timing lab", true)
                        StageRow("02", "Screen capture permission", false)
                        StageRow("03", "Connect your own game", false)
                        StageRow("04", "AI vision and decision engine", false)
                        StageRow("05", "Authorized test controls", false)
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("TIMING LAB", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text(if (running) "RUNNING" else "STOPPED",
                                color = if (running) Cyan else Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (running) Color(0xFFB54747) else Purple
                                )) {
                                Text(if (running) "STOP" else "START", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("Last demo interval: ${if (lastDelay == 0) "—" else "$lastDelay ms"}",
                            color = Muted, fontSize = 11.sp)
                        Text("This lab runs inside Gaming Assistant only. It does not send inputs to a game.",
                            color = Color(0xFFFFD58A), fontSize = 11.sp, lineHeight = 16.sp)
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("NEXT REQUIRED STEP", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Text("Connect your Battle Royale game", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("We need the exact game app name or its App Info screen to build the correct, authorized connection for your own game.",
                            color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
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

@Composable
private fun StageRow(number: String, title: String, complete: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(color = if (complete) Color(0xFF174657) else Color(0xFF263149),
            shape = RoundedCornerShape(8.dp)) {
            Text(number, color = if (complete) Cyan else Muted,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), fontSize = 10.sp,
                fontWeight = FontWeight.Bold)
        }
        Text(title, color = if (complete) Color.White else Muted, fontSize = 12.sp,
            modifier = Modifier.weight(1f))
        Text(if (complete) "DONE" else "NEXT", color = if (complete) Cyan else Color.Gray,
            fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

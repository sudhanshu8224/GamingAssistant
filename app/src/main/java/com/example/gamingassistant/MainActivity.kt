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

private val Night = Color(0xFF090D18)
private val Panel = Color(0xFF151D30)
private val Cyan = Color(0xFF39D7F2)
private val Purple = Color(0xFF9575FF)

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
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Night, Color(0xFF111A31))))) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("GAMING ASSISTANT", color = Cyan, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Text("Control your setup.", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
                Text("A safe timing and touch-layout companion", color = Color.LightGray, fontSize = 14.sp)

                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("TIMING LAB", color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.weight(1f))
                            Text(if (running) "RUNNING" else "STOPPED", color = if (running) Cyan else Color.Gray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Base interval: ${baseDelay.toInt()} ms", color = Color.White)
                        Slider(value = baseDelay, onValueChange = { baseDelay = it }, valueRange = 200f..2000f)
                        Text("Random variation: ±${randomRange.toInt()} ms", color = Color.White)
                        Slider(value = randomRange, onValueChange = { randomRange = it }, valueRange = 0f..400f)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Demo cycles", color = Color.LightGray, fontSize = 12.sp)
                                Text(ticks.toString(), color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.weight(1f))
                            Button(onClick = { running = !running }, colors = ButtonDefaults.buttonColors(containerColor = if (running) Color(0xFFB54747) else Purple)) {
                                Text(if (running) "STOP" else "START", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text("Last demo interval: ${if (lastDelay == 0) "—" else "$lastDelay ms"}", color = Color.Gray, fontSize = 12.sp)
                        Text("This timer demonstrates timing inside this app only; it does not send touches to other games.", color = Color(0xFFFFD58A), fontSize = 12.sp)
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("TOUCH LAYOUT PREVIEW", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Arrange a practice layout here. These are preview controls, not game inputs.", color = Color.LightGray, fontSize = 12.sp)
                        Box(Modifier.fillMaxWidth().height(210.dp).background(Color(0xFF0B1222), RoundedCornerShape(16.dp)).padding(12.dp)) {
                            Surface(Modifier.align(Alignment.BottomStart), color = Color(0xFF263B5D), shape = RoundedCornerShape(14.dp)) { Text("MOVE", Modifier.padding(horizontal = 18.dp, vertical = 12.dp), color = Color.White, fontWeight = FontWeight.Bold) }
                            Surface(Modifier.align(Alignment.CenterEnd), color = Color(0xFF4B367F), shape = RoundedCornerShape(50)) { Text("ACTION", Modifier.padding(18.dp), color = Color.White, fontWeight = FontWeight.Bold) }
                            Surface(Modifier.align(Alignment.TopEnd), color = Color(0xFF1B6676), shape = RoundedCornerShape(50)) { Text("JUMP", Modifier.padding(14.dp), color = Color.White, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
                Text("VERSION 1.0 • ANDROID", color = Color.Gray, fontSize = 11.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

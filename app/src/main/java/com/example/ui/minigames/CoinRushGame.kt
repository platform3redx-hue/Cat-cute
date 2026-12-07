package com.example.ui.minigames

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

private data class FallingCoin(
    var xNorm: Float,
    var yNorm: Float,
    val speed: Float,
    val value: Int,
)

@Composable
fun CoinRushGame(
    onFinished: (score: Int, coinsEarned: Int) -> Unit,
    onExit: () -> Unit,
) {
    BackHandler(onBack = onExit)

    var catX by remember { mutableFloatStateOf(0.5f) }
    var timeLeft by remember { mutableIntStateOf(25) }
    var coins by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    val falling = remember { mutableStateListOf<FallingCoin>() }

    LaunchedEffect(Unit) {
        while (timeLeft > 0) {
            delay(1000L)
            timeLeft--
        }
        finished = true
    }

    LaunchedEffect(finished) {
        if (finished) return@LaunchedEffect
        var tick = 0
        while (!finished) {
            delay(16L)
            tick++
            if (tick % 20 == 0) {
                val isRuby = Random.nextFloat() < 0.2f
                falling.add(
                    FallingCoin(
                        xNorm = Random.nextFloat() * 0.84f + 0.08f,
                        yNorm = -0.05f,
                        speed = 0.008f + Random.nextFloat() * 0.005f,
                        value = if (isRuby) 5 else 2,
                    ),
                )
            }
            val iter = falling.listIterator()
            while (iter.hasNext()) {
                val c = iter.next()
                c.yNorm += c.speed
                if (c.yNorm in 0.78f..0.90f && abs(c.xNorm - catX) < 0.12f) {
                    coins += c.value
                    score += c.value * 10
                    iter.remove()
                } else if (c.yNorm > 1.05f) {
                    iter.remove()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFB7E4C7), Color(0xFF74C69D))))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onExit, modifier = Modifier.testTag("coin_rush_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Time: ${timeLeft}s", style = MaterialTheme.typography.titleMedium)
            Text("Coins: +$coins", style = MaterialTheme.typography.titleMedium, color = Color(0xFF543C00))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        catX = (catX + dragAmount / size.width.toFloat()).coerceIn(0.10f, 0.90f)
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                falling.forEach { c ->
                    val cx = c.xNorm * w
                    val cy = c.yNorm * h
                    val col = if (c.value > 2) Color(0xFFE6396F) else Color(0xFFFFB703)
                    drawCircle(col, radius = if (c.value > 2) 26f else 22f, center = Offset(cx, cy))
                    drawCircle(Color.White.copy(alpha = 0.65f), radius = 8f, center = Offset(cx - 5f, cy - 5f))
                }

                // Cat collector
                val px = catX * w
                val py = h * 0.84f
                drawCircle(Color(0xFFFF7A3D), radius = 44f, center = Offset(px, py))
                drawCircle(Color(0xFFFFD8BE), radius = 24f, center = Offset(px, py + 10f))
                drawCircle(Color(0xFF231F20), radius = 6f, center = Offset(px - 14f, py - 8f))
                drawCircle(Color(0xFF231F20), radius = 6f, center = Offset(px + 14f, py - 8f))
            }

            if (finished) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Time's Up!", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("Coins Collected: +$coins", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                onFinished(score, coins)
                                onExit()
                            },
                            modifier = Modifier.testTag("coin_rush_collect_exit"),
                        ) {
                            Text("Collect & Exit")
                        }
                    }
                }
            }
        }

        Text(
            text = "Swipe to dash and grab gold (+2) & ruby (+5) coins!",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 12.dp),
        )
    }
}

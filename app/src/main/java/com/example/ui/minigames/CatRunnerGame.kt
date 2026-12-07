package com.example.ui.minigames

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

private data class RunnerObj(
    var xNorm: Float,
    val yNorm: Float,
    val isCoin: Boolean,
)

@Composable
fun CatRunnerGame(
    onFinished: (score: Int, coinsEarned: Int) -> Unit,
    onExit: () -> Unit,
) {
    BackHandler(onBack = onExit)

    var catY by remember { mutableFloatStateOf(0.75f) } // 0.75 is ground
    var velY by remember { mutableFloatStateOf(0f) }
    var jumpsLeft by remember { mutableIntStateOf(2) }
    var distanceScore by remember { mutableIntStateOf(0) }
    var coins by remember { mutableIntStateOf(0) }
    var gameOver by remember { mutableStateOf(false) }
    val objs = remember { mutableStateListOf<RunnerObj>() }

    LaunchedEffect(gameOver) {
        if (gameOver) return@LaunchedEffect
        var tick = 0
        while (!gameOver) {
            delay(16L)
            tick++
            if (tick % 6 == 0) distanceScore++

            // Gravity & jump physics
            velY += 0.00145f
            catY += velY
            if (catY >= 0.75f) {
                catY = 0.75f
                velY = 0f
                jumpsLeft = 2
            }

            if (tick % 58 == 0) {
                val spawnCoin = Random.nextFloat() < 0.55f
                objs.add(
                    RunnerObj(
                        xNorm = 1.08f,
                        yNorm = if (spawnCoin) 0.52f + Random.nextFloat() * 0.2f else 0.74f,
                        isCoin = spawnCoin,
                    ),
                )
            }

            val speed = 0.011f + (distanceScore / 800f).coerceAtMost(0.010f)
            val iter = objs.listIterator()
            while (iter.hasNext()) {
                val o = iter.next()
                o.xNorm -= speed
                if (abs(o.xNorm - 0.22f) < 0.06f && abs(o.yNorm - catY) < 0.08f) {
                    if (o.isCoin) {
                        coins += 3
                        distanceScore += 15
                        iter.remove()
                    } else {
                        gameOver = true
                    }
                } else if (o.xNorm < -0.1f) {
                    iter.remove()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF90E0EF), Color(0xFFCAF0F8))))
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
            IconButton(onClick = onExit, modifier = Modifier.testTag("runner_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Distance: $distanceScore", style = MaterialTheme.typography.titleMedium)
            Text("Coins: +$coins", style = MaterialTheme.typography.titleMedium, color = Color(0xFF0077B6))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(gameOver) {
                    detectTapGestures {
                        if (!gameOver && jumpsLeft > 0) {
                            velY = -0.028f
                            jumpsLeft--
                        }
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val groundY = h * 0.78f

                // Grass floor
                drawRect(Color(0xFF52B788), topLeft = Offset(0f, groundY), size = Size(w, h - groundY))

                // Cat character
                val cx = w * 0.22f
                val cy = catY * h
                drawCircle(Color(0xFFFF7A3D), radius = 38f, center = Offset(cx, cy))
                drawCircle(Color(0xFFFFD8BE), radius = 20f, center = Offset(cx + 10f, cy + 8f))
                drawCircle(Color(0xFF231F20), radius = 6f, center = Offset(cx + 14f, cy - 8f))

                // Obstacles & Coins
                objs.forEach { o ->
                    val ox = o.xNorm * w
                    val oy = o.yNorm * h
                    if (o.isCoin) {
                        drawCircle(Color(0xFFFFB703), radius = 24f, center = Offset(ox, oy))
                        drawCircle(Color(0xFFFFF3B0), radius = 11f, center = Offset(ox, oy))
                    } else {
                        drawRoundRect(
                            color = Color(0xFF8D5524),
                            topLeft = Offset(ox - 24f, oy - 36f),
                            size = Size(48f, 68f),
                            cornerRadius = CornerRadius(10f, 10f),
                        )
                    }
                }
            }

            if (gameOver) {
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
                        Text("Run Complete!", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("Score: $distanceScore", style = MaterialTheme.typography.titleMedium)
                        Text("Coins Earned: +$coins", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = {
                                onFinished(distanceScore, coins)
                                onExit()
                            },
                            modifier = Modifier.testTag("runner_collect_exit"),
                        ) {
                            Text("Collect & Exit")
                        }
                    }
                }
            }
        }

        Text(
            text = "Tap anywhere to Jump (Double Jump supported)!",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 12.dp),
        )
    }
}

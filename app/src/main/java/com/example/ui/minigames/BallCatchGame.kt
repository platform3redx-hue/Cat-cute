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

private enum class FallingKind { YARN, GOLDEN_FISH, BOMB }

private data class FallingBall(
    var xNorm: Float,
    var yNorm: Float,
    val speed: Float,
    val kind: FallingKind,
)

@Composable
fun BallCatchGame(
    onFinished: (score: Int, coinsEarned: Int) -> Unit,
    onExit: () -> Unit,
) {
    BackHandler(onBack = onExit)

    var basketX by remember { mutableFloatStateOf(0.5f) }
    var score by remember { mutableIntStateOf(0) }
    var coins by remember { mutableIntStateOf(0) }
    var lives by remember { mutableIntStateOf(3) }
    var gameOver by remember { mutableStateOf(false) }
    val items = remember { mutableStateListOf<FallingBall>() }

    LaunchedEffect(gameOver) {
        if (gameOver) return@LaunchedEffect
        var spawnTick = 0
        while (!gameOver) {
            delay(16L)
            spawnTick++
            if (spawnTick % 34 == 0) {
                val roll = Random.nextFloat()
                val kind = when {
                    roll < 0.18f -> FallingKind.BOMB
                    roll < 0.38f -> FallingKind.GOLDEN_FISH
                    else -> FallingKind.YARN
                }
                items.add(
                    FallingBall(
                        xNorm = Random.nextFloat() * 0.84f + 0.08f,
                        yNorm = -0.05f,
                        speed = 0.0065f + (score / 600f).coerceAtMost(0.008f),
                        kind = kind,
                    ),
                )
            }

            val iter = items.listIterator()
            while (iter.hasNext()) {
                val b = iter.next()
                b.yNorm += b.speed
                if (b.yNorm in 0.80f..0.90f && abs(b.xNorm - basketX) < 0.14f) {
                    when (b.kind) {
                        FallingKind.YARN -> {
                            score += 10
                            coins += 2
                        }
                        FallingKind.GOLDEN_FISH -> {
                            score += 25
                            coins += 5
                        }
                        FallingKind.BOMB -> {
                            lives--
                            if (lives <= 0) gameOver = true
                        }
                    }
                    iter.remove()
                } else if (b.yNorm > 1.05f) {
                    iter.remove()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFFFFF4E6), Color(0xFFFFDFC4))))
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
            IconButton(onClick = onExit, modifier = Modifier.testTag("ball_catch_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Score: $score  •  Coins: +$coins", style = MaterialTheme.typography.titleMedium)
            Text("Lives: ${"♥".repeat(lives.coerceAtLeast(0))}", style = MaterialTheme.typography.titleMedium, color = Color(0xFFE6396F))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        basketX = (basketX + dragAmount / size.width.toFloat()).coerceIn(0.10f, 0.90f)
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Draw falling balls/fish/bombs
                items.forEach { b ->
                    val cx = b.xNorm * w
                    val cy = b.yNorm * h
                    when (b.kind) {
                        FallingKind.YARN -> {
                            drawCircle(Color(0xFFFF6D2E), radius = 28f, center = Offset(cx, cy))
                            drawCircle(Color(0xFFFFC19E), radius = 14f, center = Offset(cx - 8f, cy - 8f))
                        }
                        FallingKind.GOLDEN_FISH -> {
                            drawCircle(Color(0xFFFFB703), radius = 30f, center = Offset(cx, cy))
                            drawCircle(Color.White, radius = 8f, center = Offset(cx + 10f, cy - 6f))
                        }
                        FallingKind.BOMB -> {
                            drawCircle(Color(0xFF2B2D42), radius = 26f, center = Offset(cx, cy))
                            drawCircle(Color(0xFFE63946), radius = 9f, center = Offset(cx, cy - 26f))
                        }
                    }
                }

                // Draw cat basket
                val bx = basketX * w
                val by = h * 0.85f
                drawRoundRect(
                    color = Color(0xFF00A896),
                    topLeft = Offset(bx - 110f, by - 26f),
                    size = Size(220f, 52f),
                    cornerRadius = CornerRadius(24f, 24f),
                )
                // Little cat ears on the basket
                drawCircle(Color(0xFFFF8C5A), radius = 24f, center = Offset(bx, by - 28f))
                drawCircle(Color(0xFF231F20), radius = 5f, center = Offset(bx - 8f, by - 32f))
                drawCircle(Color(0xFF231F20), radius = 5f, center = Offset(bx + 8f, by - 32f))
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
                        Text("Game Over!", style = MaterialTheme.typography.headlineMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("Final Score: $score", style = MaterialTheme.typography.titleMedium)
                        Text("Coins Earned: +$coins", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = {
                                    onFinished(score, coins)
                                    onExit()
                                },
                                modifier = Modifier.testTag("ball_catch_collect_exit"),
                            ) {
                                Text("Collect & Exit")
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "Drag left & right to catch yarn (+2) & golden fish (+5)!",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(bottom = 12.dp),
        )
    }
}

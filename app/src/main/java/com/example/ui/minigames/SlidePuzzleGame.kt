package com.example.ui.minigames

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun SlidePuzzleGame(
    onFinished: (score: Int, coinsEarned: Int) -> Unit,
    onExit: () -> Unit,
) {
    BackHandler(onBack = onExit)

    var tiles by remember { mutableStateOf(createSolvableBoard()) }
    var moves by remember { mutableIntStateOf(0) }
    val solved = tiles == listOf(1, 2, 3, 4, 5, 6, 7, 8, 0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onExit, modifier = Modifier.testTag("puzzle_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Cat Tile Puzzle", style = MaterialTheme.typography.titleLarge)
            IconButton(
                onClick = {
                    tiles = createSolvableBoard()
                    moves = 0
                },
                modifier = Modifier.testTag("puzzle_shuffle"),
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Shuffle")
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("Moves: $moves", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(20.dp))

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .aspectRatio(1f),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (r in 0..2) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        for (c in 0..2) {
                            val idx = r * 3 + c
                            val value = tiles[idx]
                            val emptyIdx = tiles.indexOf(0)
                            val canSlide = (abs(idx / 3 - emptyIdx / 3) + abs(idx % 3 - emptyIdx % 3)) == 1
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .background(
                                        color = if (value == 0) {
                                            Color.Transparent
                                        } else if (value == idx + 1) {
                                            Color(0xFF00A896)
                                        } else {
                                            Color(0xFFFF6D2E)
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                    )
                                    .clickable(enabled = !solved && canSlide) {
                                        val mutable = tiles.toMutableList()
                                        mutable[emptyIdx] = value
                                        mutable[idx] = 0
                                        tiles = mutable
                                        moves++
                                    }
                                    .testTag("puzzle_tile_$idx"),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (value != 0) {
                                    Text(
                                        text = "$value",
                                        style = MaterialTheme.typography.displayLarge,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        if (solved) {
            val score = (300 - moves * 4).coerceAtLeast(60)
            Card(shape = RoundedCornerShape(24.dp)) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Puzzle Solved!", style = MaterialTheme.typography.headlineMedium)
                    Text("Solved in $moves moves • +35 coins!", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            onFinished(score, 35)
                            onExit()
                        },
                        modifier = Modifier.testTag("puzzle_collect_exit"),
                    ) {
                        Text("Collect & Exit")
                    }
                }
            }
        } else {
            Text(
                text = "Tap tiles adjacent to the empty slot to order 1–8!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun createSolvableBoard(): List<Int> {
    val board = mutableListOf(1, 2, 3, 4, 5, 6, 7, 8, 0)
    var empty = 8
    var lastEmpty = -1
    repeat(36) {
        val r = empty / 3
        val c = empty % 3
        val neighbors = buildList {
            if (r > 0) add((r - 1) * 3 + c)
            if (r < 2) add((r + 1) * 3 + c)
            if (c > 0) add(r * 3 + c - 1)
            if (c < 2) add(r * 3 + c + 1)
        }.filter { it != lastEmpty }
        val next = neighbors.random()
        board[empty] = board[next]
        board[next] = 0
        lastEmpty = empty
        empty = next
    }
    return board
}

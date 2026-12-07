package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.MiniGameType
import com.example.model.RoomType
import com.example.ui.AppScreen
import com.example.ui.CatGameViewModel
import com.example.ui.minigames.BallCatchGame
import com.example.ui.minigames.CatRunnerGame
import com.example.ui.minigames.CoinRushGame
import com.example.ui.minigames.MiniGamesHubScreen
import com.example.ui.minigames.SlidePuzzleGame
import com.example.ui.screens.ChatLogScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StageScreen
import com.example.ui.screens.WardrobeScreen
import com.example.ui.theme.AiTalkingCatTheme

class MainActivity : ComponentActivity() {

    private val viewModel: CatGameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val stats by viewModel.stats.collectAsStateWithLifecycle()
            val nightMode = stats.isSleeping && stats.currentRoom == RoomType.BEDROOM
            AiTalkingCatTheme(darkTheme = nightMode) {
                AiTalkingCatApp(viewModel)
            }
        }
    }
}

@Composable
fun AiTalkingCatApp(viewModel: CatGameViewModel) {
    val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val unlockedIds by viewModel.unlockedIds.collectAsStateWithLifecycle()
    val scores by viewModel.miniGameScores.collectAsStateWithLifecycle()
    val messages by viewModel.chatMessages.collectAsStateWithLifecycle()

    when (val current = screen) {
        AppScreen.Stage -> StageScreen(viewModel)
        AppScreen.Wardrobe -> WardrobeScreen(
            stats = stats,
            unlockedIds = unlockedIds,
            onSelectItem = viewModel::selectOrBuyWardrobeItem,
            onBack = viewModel::navigateBack,
        )
        AppScreen.MiniGamesHub -> MiniGamesHubScreen(
            coins = stats.coins,
            scores = scores,
            onSelectGame = { game -> viewModel.navigateTo(AppScreen.ActiveMiniGame(game)) },
            onBack = viewModel::navigateBack,
        )
        is AppScreen.ActiveMiniGame -> when (current.game) {
            MiniGameType.BALL_CATCH -> BallCatchGame(
                onFinished = { score, coins -> viewModel.finishMiniGame(MiniGameType.BALL_CATCH, score, coins) },
                onExit = viewModel::navigateBack,
            )
            MiniGameType.CAT_RUNNER -> CatRunnerGame(
                onFinished = { score, coins -> viewModel.finishMiniGame(MiniGameType.CAT_RUNNER, score, coins) },
                onExit = viewModel::navigateBack,
            )
            MiniGameType.SLIDE_PUZZLE -> SlidePuzzleGame(
                onFinished = { score, coins -> viewModel.finishMiniGame(MiniGameType.SLIDE_PUZZLE, score, coins) },
                onExit = viewModel::navigateBack,
            )
            MiniGameType.COIN_RUSH -> CoinRushGame(
                onFinished = { score, coins -> viewModel.finishMiniGame(MiniGameType.COIN_RUSH, score, coins) },
                onExit = viewModel::navigateBack,
            )
        }
        AppScreen.Settings -> SettingsScreen(
            stats = stats,
            hasApiKey = viewModel.hasGeminiKeyConfigured(),
            isOnline = viewModel.isNetworkConnected(),
            onSelectQuality = viewModel::setGraphicsQuality,
            onToggleOnlineAi = viewModel::setOnlineAiEnabled,
            onBack = viewModel::navigateBack,
        )
        AppScreen.ChatLog -> ChatLogScreen(
            messages = messages,
            onBack = viewModel::navigateBack,
        )
    }
}

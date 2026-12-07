package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SentimentVerySatisfied
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Weekend
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.CatAction
import com.example.model.RoomType
import com.example.model.VoiceMode
import com.example.render3d.Cat3DViewport
import com.example.ui.AppScreen
import com.example.ui.CatGameViewModel
import com.example.ui.theme.EnergyColor
import com.example.ui.theme.HappinessColor
import com.example.ui.theme.HungerColor
import com.example.ui.theme.HygieneColor

@Composable
fun StageScreen(viewModel: CatGameViewModel) {
    val context = LocalContext.current
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val voiceMode by viewModel.voiceMode.collectAsStateWithLifecycle()
    val languageHint by viewModel.languageHint.collectAsStateWithLifecycle()
    val isListening by viewModel.voiceController.isListening.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.voiceController.isSpeaking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.voiceController.partialTranscript.collectAsStateWithLifecycle()
    val isMimicRecording by viewModel.mimicEngine.isRecording.collectAsStateWithLifecycle()
    val isMimicPlaying by viewModel.mimicEngine.isPlayingMimic.collectAsStateWithLifecycle()
    val isAiThinking by viewModel.isAiThinking.collectAsStateWithLifecycle()
    val aiNotice by viewModel.aiNoticeBanner.collectAsStateWithLifecycle()
    val toastBanner by viewModel.toastBanner.collectAsStateWithLifecycle()
    val petBubble by viewModel.activePetBubble.collectAsStateWithLifecycle()

    var typedText by remember { mutableStateOf("") }
    var dockTab by remember { mutableIntStateOf(0) } // 0 = Actions, 1 = Care
    var permissionDeniedNote by remember { mutableStateOf<String?>(null) }

    var pendingAudioAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionDeniedNote = null
            pendingAudioAction?.invoke()
        } else {
            permissionDeniedNote = "Microphone permission denied. You can still type to chat or grant mic access in Settings."
        }
        pendingAudioAction = null
    }

    fun runWithMicPermission(action: () -> Unit) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            permissionDeniedNote = null
            action()
        } else {
            pendingAudioAction = action
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed interactive 3D OpenGL ES Cat & Room stage
        Cat3DViewport(
            sceneState = viewModel.sceneState,
            onTouchZone = { zone -> viewModel.onCatTouched(zone) },
            modifier = Modifier
                .fillMaxSize()
                .testTag("cat_3d_viewport"),
        )

        // Top HUD Overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Top bar: Level + Coins + AI indicator + Chat/Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        tonalElevation = 4.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = "Level",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text("Lv.${stats.level}", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                        tonalElevation = 4.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                Icons.Default.MonetizationOn,
                                contentDescription = "Coins",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text("${stats.coins}", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    val aiChipText = when {
                        !stats.onlineAiEnabled -> "Offline Pet"
                        !viewModel.isNetworkConnected() -> "No Internet"
                        !viewModel.hasGeminiKeyConfigured() -> "Key Needed"
                        else -> "Gemini AI"
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        modifier = Modifier.clickable { viewModel.navigateTo(AppScreen.Settings) },
                    ) {
                        Text(
                            text = aiChipText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (aiChipText == "Gemini AI") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    ) {
                        IconButton(
                            onClick = { viewModel.navigateTo(AppScreen.ChatLog) },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("open_chat_log_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Conversation History")
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    ) {
                        IconButton(
                            onClick = { viewModel.navigateTo(AppScreen.Settings) },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("open_settings_button"),
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    }
                }
            }

            // 4 Pet Need Bars
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StatMeter("Food", stats.hunger, HungerColor, Icons.Default.Restaurant, Modifier.weight(1f))
                    StatMeter("Joy", stats.happiness, HappinessColor, Icons.Default.Favorite, Modifier.weight(1f))
                    StatMeter("Rest", stats.energy, EnergyColor, Icons.Default.Bedtime, Modifier.weight(1f))
                    StatMeter("Clean", stats.hygiene, HygieneColor, Icons.Default.WaterDrop, Modifier.weight(1f))
                }
            }

            // 5-Room Switcher Strip
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                items(RoomType.entries) { room ->
                    val selected = stats.currentRoom == room
                    Surface(
                        shape = CircleShape,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        },
                        modifier = Modifier
                            .clickable { viewModel.switchRoom(room) }
                            .testTag("room_chip_${room.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = roomIcon(room),
                                contentDescription = room.displayName,
                                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = room.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Honest notice or permission message if active
            val activeAlert = permissionDeniedNote ?: aiNotice ?: toastBanner
            AnimatedVisibility(visible = activeAlert != null, enter = fadeIn(), exit = fadeOut()) {
                activeAlert?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        // Cat Speech / Thought Bubble positioned over Tommy
        val bubbleMessage = when {
            isAiThinking -> "Thinking..."
            isListening && partialTranscript.isNotBlank() -> "“$partialTranscript”"
            isListening -> "Listening (${languageHint.label})..."
            isMimicRecording -> "Speak now! Tommy is listening..."
            isMimicPlaying -> "Repeating in cat voice!"
            else -> petBubble
        }
        AnimatedVisibility(
            visible = bubbleMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 220.dp, start = 28.dp, end = 28.dp),
        ) {
            bubbleMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (isAiThinking) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        }
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Bottom Controls Deck
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Voice & AI Card
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Mode Switcher + Quick Wardrobe/Games shortcuts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ModePill(
                                label = "AI Talk",
                                selected = voiceMode == VoiceMode.AI_CONVERSATION,
                                onClick = { viewModel.setVoiceMode(VoiceMode.AI_CONVERSATION) },
                                tag = "mode_ai_talk",
                            )
                            ModePill(
                                label = "Repeat After Me",
                                selected = voiceMode == VoiceMode.REPEAT_AFTER_ME,
                                onClick = { viewModel.setVoiceMode(VoiceMode.REPEAT_AFTER_ME) },
                                tag = "mode_voice_mimic",
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .clickable { viewModel.navigateTo(AppScreen.Wardrobe) }
                                    .testTag("open_wardrobe_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Default.Checkroom, contentDescription = "Wardrobe", modifier = Modifier.size(16.dp))
                                    Text("Style", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .clickable { viewModel.navigateTo(AppScreen.MiniGamesHub) }
                                    .testTag("open_minigames_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Default.SportsEsports, contentDescription = "Mini-Games", modifier = Modifier.size(16.dp))
                                    Text("Play", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    if (voiceMode == VoiceMode.AI_CONVERSATION) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .clickable { viewModel.cycleLanguageHint() }
                                    .testTag("language_hint_button"),
                            ) {
                                Text(
                                    text = languageHint.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                )
                            }

                            OutlinedTextField(
                                value = typedText,
                                onValueChange = { typedText = it },
                                placeholder = {
                                    Text(
                                        "Speak or type (English / हिन्दी / भोजपुरी)",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = {
                                    if (typedText.isNotBlank()) {
                                        viewModel.sendChatMessage(typedText)
                                        typedText = ""
                                    }
                                }),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_text_input"),
                            )

                            if (typedText.isNotBlank()) {
                                FilledIconButton(
                                    onClick = {
                                        viewModel.sendChatMessage(typedText)
                                        typedText = ""
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("send_chat_button"),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
                                }
                            } else {
                                PulsingMicButton(
                                    active = isListening,
                                    onClick = {
                                        if (isListening) {
                                            viewModel.stopAiVoiceListening()
                                        } else {
                                            runWithMicPermission { viewModel.startAiVoiceListening() }
                                        }
                                    },
                                    tag = "ai_mic_button",
                                )
                            }
                        }
                    } else {
                        // Repeat After Me / Voice Mimic Mode
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        isMimicRecording -> "Recording your voice... Tap Stop when done!"
                                        isMimicPlaying -> "Tommy is repeating in cartoon voice!"
                                        else -> "Repeat After Me Mode"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Private & offline: voice stays in memory only.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            PulsingMicButton(
                                active = isMimicRecording,
                                icon = if (isMimicRecording) Icons.Default.Stop else Icons.Default.GraphicEq,
                                onClick = {
                                    if (isMimicRecording) {
                                        viewModel.stopAndPlayMimic()
                                    } else {
                                        runWithMicPermission { viewModel.startMimicRecording() }
                                    }
                                },
                                tag = "mimic_record_button",
                            )
                        }
                    }
                }
            }

            // Bottom Action / Pet Care Dock
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        ModePill(
                            label = "Interactions",
                            selected = dockTab == 0,
                            onClick = { dockTab = 0 },
                            tag = "dock_tab_actions",
                        )
                        Spacer(Modifier.width(8.dp))
                        ModePill(
                            label = "Pet Care",
                            selected = dockTab == 1,
                            onClick = { dockTab = 1 },
                            tag = "dock_tab_care",
                        )
                    }

                    Spacer(Modifier.height(6.dp))

                    if (dockTab == 0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            DockActionButton("Laugh", Icons.Default.SentimentVerySatisfied, "action_laugh") {
                                viewModel.performFunAction(CatAction.LAUGH)
                            }
                            DockActionButton("Dance", Icons.Default.MusicNote, "action_dance") {
                                viewModel.performFunAction(CatAction.DANCE)
                            }
                            DockActionButton("Jump", Icons.Default.ArrowUpward, "action_jump") {
                                viewModel.performFunAction(CatAction.JUMP)
                            }
                            DockActionButton("Walk", Icons.AutoMirrored.Filled.DirectionsWalk, "action_walk") {
                                viewModel.performFunAction(CatAction.WALK)
                            }
                            DockActionButton(
                                label = if (stats.isSleeping) "Wake" else "Sleep",
                                icon = if (stats.isSleeping) Icons.Default.WbSunny else Icons.Default.Bedtime,
                                tag = "action_sleep",
                            ) {
                                viewModel.performFunAction(CatAction.SLEEP)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            DockActionButton("Feed", Icons.Default.Restaurant, "care_feed") {
                                viewModel.feedCat()
                            }
                            DockActionButton("Milk", Icons.Default.LocalDrink, "care_milk") {
                                viewModel.giveMilk()
                            }
                            DockActionButton("Bath", Icons.Default.Bathtub, "care_bath") {
                                viewModel.giveBath()
                            }
                            DockActionButton("Brush", Icons.Default.Brush, "care_brush") {
                                viewModel.brushCat()
                            }
                            DockActionButton("Clothes", Icons.Default.Checkroom, "care_clothes") {
                                viewModel.navigateTo(AppScreen.Wardrobe)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMeter(
    label: String,
    value: Int,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(13.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
        LinearProgressIndicator(
            progress = { (value / 100f).coerceIn(0f, 1f) },
            color = color,
            trackColor = color.copy(alpha = 0.18f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
        )
    }
}

@Composable
private fun ModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        shape = CircleShape,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(tag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun PulsingMicButton(
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
    icon: ImageVector = Icons.Default.Mic,
) {
    val scale = if (active) {
        val inf = rememberInfiniteTransition(label = "micPulse")
        val s by inf.animateFloat(
            initialValue = 1f,
            targetValue = 1.14f,
            animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse),
            label = "micScale",
        )
        s
    } else {
        1f
    }

    FilledIconButton(
        onClick = onClick,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (active) Color(0xFFE6396F) else MaterialTheme.colorScheme.primary,
            contentColor = Color.White,
        ),
        modifier = Modifier
            .size(52.dp)
            .scale(scale)
            .testTag(tag),
    ) {
        Icon(icon, contentDescription = "Microphone")
    }
}

@Composable
private fun DockActionButton(
    label: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(tag),
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

private fun roomIcon(room: RoomType): ImageVector = when (room) {
    RoomType.LIVING_ROOM -> Icons.Default.Weekend
    RoomType.BEDROOM -> Icons.Default.Bedtime
    RoomType.BATHROOM -> Icons.Default.Bathtub
    RoomType.KITCHEN -> Icons.Default.Kitchen
    RoomType.GARDEN -> Icons.Default.Park
}

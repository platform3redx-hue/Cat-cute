package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.CatAiRepository
import com.example.ai.CatAiResult
import com.example.audio.CatVoiceController
import com.example.audio.SoundEffectsEngine
import com.example.audio.SoundEffectsEngine.SfxType
import com.example.audio.VoiceMimicEngine
import com.example.data.local.AppDatabase
import com.example.data.local.MiniGameScoreEntity
import com.example.data.local.PetRepository
import com.example.model.CatAction
import com.example.model.CatExpression
import com.example.model.CatStatsUi
import com.example.model.ChatMessage
import com.example.model.GraphicsQuality
import com.example.model.MiniGameType
import com.example.model.RoomType
import com.example.model.SpeechLanguageHint
import com.example.model.VoiceMode
import com.example.model.WardrobeCatalog
import com.example.render3d.CatSceneState
import com.example.render3d.CatTouchZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface AppScreen {
    data object Stage : AppScreen
    data object Wardrobe : AppScreen
    data object MiniGamesHub : AppScreen
    data class ActiveMiniGame(val game: MiniGameType) : AppScreen
    data object Settings : AppScreen
    data object ChatLog : AppScreen
}

class CatGameViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = PetRepository(db.petDao())
    private val aiRepository = CatAiRepository(application)
    val voiceController = CatVoiceController(application, viewModelScope)
    val mimicEngine = VoiceMimicEngine(viewModelScope)
    private val sfx = SoundEffectsEngine(viewModelScope)

    val sceneState = CatSceneState()

    val stats: StateFlow<CatStatsUi> = repository.petStatsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = CatStatsUi(),
    )

    val unlockedIds: StateFlow<Set<String>> = repository.unlockedItemIdsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptySet(),
    )

    val miniGameScores: StateFlow<Map<String, MiniGameScoreEntity>> = repository.miniGameScoresFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyMap(),
    )

    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Stage)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _voiceMode = MutableStateFlow(VoiceMode.AI_CONVERSATION)
    val voiceMode: StateFlow<VoiceMode> = _voiceMode.asStateFlow()

    private val _languageHint = MutableStateFlow(SpeechLanguageHint.AUTO)
    val languageHint: StateFlow<SpeechLanguageHint> = _languageHint.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isAiThinking = MutableStateFlow(false)
    val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    private val _aiNoticeBanner = MutableStateFlow<String?>(null)
    val aiNoticeBanner: StateFlow<String?> = _aiNoticeBanner.asStateFlow()

    private val _toastBanner = MutableStateFlow<String?>(null)
    val toastBanner: StateFlow<String?> = _toastBanner.asStateFlow()

    private val _activePetBubble = MutableStateFlow<String?>(null)
    val activePetBubble: StateFlow<String?> = _activePetBubble.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }

        // Keep 3D scene state synced with Room stats + live audio mouth levels
        viewModelScope.launch {
            stats.collect { latest ->
                sceneState.stats = latest
                if (latest.isSleeping) {
                    sceneState.action = CatAction.SLEEP
                    sceneState.expression = CatExpression.SLEEPY
                }
            }
        }
        viewModelScope.launch {
            combine(
                voiceController.mouthOpenAmount,
                mimicEngine.mimicMouthOpen,
                voiceController.isSpeaking,
                mimicEngine.isPlayingMimic,
            ) { ttsMouth, mimicMouth, isTts, isMimic ->
                val combinedMouth = maxOf(ttsMouth, mimicMouth)
                Triple(combinedMouth, isTts, isMimic)
            }.collect { (mouth, isTts, isMimic) ->
                sceneState.mouthOpen = mouth
                if (isTts && sceneState.action != CatAction.TALK) {
                    sceneState.action = CatAction.TALK
                    sceneState.actionStartedMs = System.currentTimeMillis()
                } else if (isMimic && sceneState.action != CatAction.MIMIC) {
                    sceneState.action = CatAction.MIMIC
                    sceneState.actionStartedMs = System.currentTimeMillis()
                } else if (!isTts && !isMimic && (sceneState.action == CatAction.TALK || sceneState.action == CatAction.MIMIC)) {
                    sceneState.action = CatAction.IDLE
                }
            }
        }
        viewModelScope.launch {
            combine(voiceController.micLevel, mimicEngine.liveLevel) { a, b -> maxOf(a, b) }
                .collect { level -> sceneState.micLevel = level }
        }
    }

    fun hasGeminiKeyConfigured(): Boolean = aiRepository.hasValidApiKey()
    fun isNetworkConnected(): Boolean = aiRepository.isNetworkAvailable()

    fun navigateTo(screen: AppScreen) {
        _currentScreen.value = screen
    }

    fun navigateBack() {
        _currentScreen.value = when (_currentScreen.value) {
            is AppScreen.ActiveMiniGame -> AppScreen.MiniGamesHub
            else -> AppScreen.Stage
        }
    }

    fun setVoiceMode(mode: VoiceMode) {
        _voiceMode.value = mode
        voiceController.stopListening()
        mimicEngine.stopAll()
    }

    fun cycleLanguageHint() {
        val entries = SpeechLanguageHint.entries
        val next = entries[(entries.indexOf(_languageHint.value) + 1) % entries.size]
        _languageHint.value = next
        showToast("Speech hint: ${next.label}")
    }

    fun switchRoom(room: RoomType) {
        viewModelScope.launch {
            repository.switchRoom(room)
            showToast("Entered ${room.displayName}")
        }
    }

    fun onCatTouched(zone: CatTouchZone) {
        if (stats.value.isSleeping) {
            wakeUpCat()
            return
        }
        viewModelScope.launch {
            when (zone) {
                CatTouchZone.HEAD -> {
                    triggerAction(CatAction.PET_HEAD, CatExpression.LOVING)
                    sfx.play(SfxType.PURR)
                    repository.updateStats { it.copy(happiness = it.happiness + 4, xp = it.xp + 3) }
                    showPetBubble("Purrr~ That feels nice!")
                }
                CatTouchZone.BELLY -> {
                    triggerAction(CatAction.PET_BELLY, CatExpression.LAUGHING)
                    sfx.play(SfxType.GIGGLE)
                    repository.updateStats { it.copy(happiness = it.happiness + 5, xp = it.xp + 4) }
                    showPetBubble("Hehe! That tickles!")
                }
                CatTouchZone.POKE -> {
                    triggerAction(CatAction.POKE, CatExpression.SURPRISED)
                    sfx.play(SfxType.MEOW)
                    repository.updateStats { it.copy(happiness = it.happiness + 2, xp = it.xp + 2) }
                    showPetBubble("Meow! Hey, gentle poke!")
                }
            }
        }
    }

    fun performFunAction(action: CatAction) {
        viewModelScope.launch {
            if (action == CatAction.SLEEP) {
                val nextSleep = !stats.value.isSleeping
                if (nextSleep) {
                    repository.switchRoom(RoomType.BEDROOM)
                    repository.updateStats { it.copy(isSleeping = true, energy = it.energy + 18, xp = it.xp + 5) }
                    triggerAction(CatAction.SLEEP, CatExpression.SLEEPY)
                    sfx.play(SfxType.YAWN)
                    showPetBubble("Zzz... Good night!")
                } else {
                    wakeUpCat()
                }
                return@launch
            }

            if (stats.value.isSleeping) {
                repository.updateStats { it.copy(isSleeping = false) }
            }

            when (action) {
                CatAction.LAUGH -> {
                    triggerAction(CatAction.LAUGH, CatExpression.LAUGHING)
                    sfx.play(SfxType.GIGGLE)
                    repository.updateStats { it.copy(happiness = it.happiness + 7, energy = it.energy - 2, xp = it.xp + 5) }
                    showPetBubble("Hahaha! So funny!")
                }
                CatAction.DANCE -> {
                    triggerAction(CatAction.DANCE, CatExpression.HAPPY)
                    sfx.play(SfxType.COIN)
                    repository.updateStats { it.copy(happiness = it.happiness + 10, energy = it.energy - 5, xp = it.xp + 8) }
                    showPetBubble("Look at my dance moves!")
                }
                CatAction.JUMP -> {
                    triggerAction(CatAction.JUMP, CatExpression.SURPRISED)
                    sfx.play(SfxType.JUMP)
                    repository.updateStats { it.copy(happiness = it.happiness + 5, energy = it.energy - 4, xp = it.xp + 4) }
                    showPetBubble("Boing! High jump!")
                }
                CatAction.WALK -> {
                    val togglingOff = sceneState.action == CatAction.WALK
                    if (togglingOff) {
                        triggerAction(CatAction.IDLE, CatExpression.HAPPY)
                    } else {
                        triggerAction(CatAction.WALK, CatExpression.HAPPY)
                        sfx.play(SfxType.MEOW)
                        repository.updateStats { it.copy(happiness = it.happiness + 4, energy = it.energy - 3, xp = it.xp + 4) }
                        showPetBubble("Strolling around!")
                    }
                }
                else -> Unit
            }
        }
    }

    private fun wakeUpCat() {
        viewModelScope.launch {
            repository.updateStats { it.copy(isSleeping = false, energy = it.energy + 12) }
            triggerAction(CatAction.JUMP, CatExpression.HAPPY)
            sfx.play(SfxType.MEOW)
            showPetBubble("Good morning! Ready to play!")
        }
    }

    fun feedCat() {
        viewModelScope.launch {
            repository.switchRoom(RoomType.KITCHEN)
            repository.updateStats {
                it.copy(
                    isSleeping = false,
                    hunger = it.hunger + 26,
                    happiness = it.happiness + 8,
                    xp = it.xp + 8,
                )
            }
            triggerAction(CatAction.EAT, CatExpression.HAPPY)
            sfx.play(SfxType.CRUNCH)
            showPetBubble("Yum! Tasty crunchy fish!")
        }
    }

    fun giveMilk() {
        viewModelScope.launch {
            repository.switchRoom(RoomType.KITCHEN)
            repository.updateStats {
                it.copy(
                    isSleeping = false,
                    hunger = it.hunger + 16,
                    happiness = it.happiness + 10,
                    energy = it.energy + 6,
                    xp = it.xp + 6,
                )
            }
            triggerAction(CatAction.DRINK, CatExpression.LOVING)
            sfx.play(SfxType.SIP)
            showPetBubble("Slurp~ Warm creamy milk!")
        }
    }

    fun giveBath() {
        viewModelScope.launch {
            repository.switchRoom(RoomType.BATHROOM)
            repository.updateStats {
                it.copy(
                    isSleeping = false,
                    hygiene = it.hygiene + 32,
                    happiness = it.happiness + 9,
                    xp = it.xp + 8,
                )
            }
            triggerAction(CatAction.BATH, CatExpression.HAPPY)
            sfx.play(SfxType.BUBBLE)
            showPetBubble("Splash! So bubbly & clean!")
        }
    }

    fun brushCat() {
        viewModelScope.launch {
            repository.updateStats {
                it.copy(
                    isSleeping = false,
                    hygiene = it.hygiene + 16,
                    happiness = it.happiness + 12,
                    xp = it.xp + 6,
                )
            }
            triggerAction(CatAction.BRUSH, CatExpression.LOVING)
            sfx.play(SfxType.PURR)
            showPetBubble("My fur is super fluffy!")
        }
    }

    fun startAiVoiceListening() {
        if (stats.value.isSleeping) wakeUpCat()
        val preferOffline = !stats.value.onlineAiEnabled || !aiRepository.isNetworkAvailable()
        voiceController.startListening(
            hint = _languageHint.value,
            preferOffline = preferOffline,
            onResult = { spokenText ->
                sendChatMessage(spokenText)
            },
            onError = { err ->
                showToast(err)
            },
        )
    }

    fun stopAiVoiceListening() {
        voiceController.stopListening()
    }

    fun sendChatMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _isAiThinking.value) return
        if (stats.value.isSleeping) wakeUpCat()

        val detected = com.example.ai.LanguageDetector.detect(text, _languageHint.value)
        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = text,
            languageCode = detected.bcp47,
            languageLabel = detected.displayName,
        )
        _chatMessages.value = (_chatMessages.value + userMsg).takeLast(30)
        _isAiThinking.value = true

        viewModelScope.launch {
            val result = aiRepository.generateCatReply(
                userText = text,
                sessionHistory = _chatMessages.value.dropLast(1),
                stats = stats.value,
                languageHint = _languageHint.value,
            )
            _isAiThinking.value = false

            when (result) {
                is CatAiResult.OnlineSuccess -> {
                    _aiNoticeBanner.value = null
                    val catMsg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = result.reply,
                        languageCode = result.languageCode,
                        languageLabel = result.languageName,
                        isOfflineFallback = false,
                    )
                    _chatMessages.value = (_chatMessages.value + catMsg).takeLast(30)
                    showPetBubble(result.reply, durationMs = 5000L)
                    sceneState.expression = result.expression
                    result.suggestedAction?.let { act ->
                        if (act != CatAction.SLEEP) triggerAction(act, result.expression)
                    }
                    voiceController.speak(result.reply, result.ttsLanguageTag)
                    repository.updateStats { it.copy(happiness = it.happiness + 4, xp = it.xp + 5) }
                }
                is CatAiResult.OfflineFallback -> {
                    _aiNoticeBanner.value = result.reasonNotice
                    val catMsg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = result.reply,
                        languageCode = result.languageCode,
                        languageLabel = result.languageName,
                        isOfflineFallback = true,
                    )
                    _chatMessages.value = (_chatMessages.value + catMsg).takeLast(30)
                    showPetBubble(result.reply, durationMs = 5000L)
                    sceneState.expression = result.expression
                    voiceController.speak(result.reply, result.ttsLanguageTag)
                }
            }
        }
    }

    fun startMimicRecording() {
        if (stats.value.isSleeping) wakeUpCat()
        voiceController.stopSpeaking()
        showToast("Listening... Speak now!")
        mimicEngine.startRecording(
            onStatusError = { err -> showToast(err) },
            onAutoStopped = { hasAudio ->
                if (hasAudio) {
                    playMimicResult()
                }
            },
        )
    }

    fun stopAndPlayMimic() {
        if (mimicEngine.isRecording.value) {
            playMimicResult()
        }
    }

    private fun playMimicResult() {
        mimicEngine.stopRecordingAndPlayMimic(
            onEmptyRecording = {
                showToast("Didn't hear voice input — try speaking closer to the mic!")
            },
            onPlaybackComplete = {
                viewModelScope.launch {
                    repository.updateStats { it.copy(happiness = it.happiness + 3, xp = it.xp + 3) }
                }
            },
        )
    }

    fun selectOrBuyWardrobeItem(itemId: String) {
        val item = WardrobeCatalog.byId(itemId) ?: return
        viewModelScope.launch {
            val isUnlocked = unlockedIds.value.contains(itemId) || item.price == 0
            if (isUnlocked) {
                repository.unlockAndEquipItem(itemId)
                sfx.play(SfxType.PURR)
                showToast("Equipped ${item.name}!")
            } else {
                val bought = repository.purchaseAndEquipItem(itemId)
                if (bought) {
                    sfx.play(SfxType.COIN)
                    showToast("Unlocked & equipped ${item.name}!")
                } else {
                    showToast("Need ${item.price} coins — play Mini-Games to earn more!")
                }
            }
        }
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        viewModelScope.launch {
            repository.setGraphicsQuality(quality)
            showToast("Graphics quality: ${quality.label}")
        }
    }

    fun setOnlineAiEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setOnlineAiEnabled(enabled)
            _aiNoticeBanner.value = if (!enabled) {
                "Offline Pet Mode active."
            } else if (!hasGeminiKeyConfigured()) {
                "GEMINI_API_KEY not configured in AI Studio Secrets."
            } else {
                null
            }
        }
    }

    fun finishMiniGame(game: MiniGameType, score: Int, coinsEarned: Int) {
        viewModelScope.launch {
            repository.recordMiniGameResult(game.id, score, coinsEarned)
            sfx.play(SfxType.COIN)
            showToast("Great job! +$coinsEarned coins earned!")
        }
    }

    private fun triggerAction(action: CatAction, expression: CatExpression) {
        sceneState.action = action
        sceneState.expression = expression
        sceneState.actionStartedMs = System.currentTimeMillis()
    }

    private fun showToast(msg: String) {
        viewModelScope.launch {
            _toastBanner.value = msg
            delay(2800L)
            if (_toastBanner.value == msg) _toastBanner.value = null
        }
    }

    private fun showPetBubble(msg: String, durationMs: Long = 3200L) {
        viewModelScope.launch {
            _activePetBubble.value = msg
            delay(durationMs)
            if (_activePetBubble.value == msg) _activePetBubble.value = null
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceController.release()
        mimicEngine.stopAll()
    }
}

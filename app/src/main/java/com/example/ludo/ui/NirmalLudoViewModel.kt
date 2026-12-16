Kotlin

package com.example.ludo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ludo.audio.AudioSettings
import com.example.ludo.audio.LudoAudioManager
import com.example.ludo.audio.MusicTrack
import com.example.ludo.data.LeaderboardEntryEntity
import com.example.ludo.data.MatchHistoryEntity
import com.example.ludo.data.PlayerProfileEntity
import com.example.ludo.data.PlayerProgressRepository
import com.example.ludo.engine.AvatarOption
import com.example.ludo.engine.ChatBubble
import com.example.ludo.engine.DiceSkin
import com.example.ludo.engine.GameConfig
import com.example.ludo.engine.LudoEngine
import com.example.ludo.engine.LudoEvent
import com.example.ludo.engine.LudoGameState
import com.example.ludo.engine.MatchDurationPreference
import com.example.ludo.engine.PlayerControl
import com.example.ludo.engine.PlayerSetupSlot
import com.example.ludo.engine.TokenSkin
import com.example.ludo.engine.TurnPhase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class QuickPlayPhase {
    CONFIG,
    SEARCHING,
    ONLINE_UNAVAILABLE
}

data class QuickPlayUiState(
    val isVisible: Boolean = false,
    val playerCount: Int = 4,
    val duration: MatchDurationPreference = MatchDurationPreference.TEN_MIN,
    val phase: QuickPlayPhase = QuickPlayPhase.CONFIG
)

data class LobbySetupState(
    val playerCount: Int = 4,
    val duration: MatchDurationPreference = MatchDurationPreference.UNLIMITED,
    val slots: List<PlayerSetupSlot> = LudoEngine.defaultSetupSlots(
        4,
        PlayerProgressRepository.FIRST_PLAYER_NAME,
        AvatarOption.KING.id
    )
)

data class DiceAnimationState(
    val isRolling: Boolean = false,
    val rollNonce: Int = 0
)

class NirmalLudoViewModel(
    private val progressRepo: PlayerProgressRepository,
    val audioManager: LudoAudioManager
) : ViewModel() {

    val profile: StateFlow<PlayerProfileEntity> = progressRepo.profileFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            PlayerProfileEntity()
        )

    val matchHistory: StateFlow<List<MatchHistoryEntity>> =
        progressRepo.matchHistoryFlow.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            emptyList()
        )

    val leaderboard: StateFlow<List<LeaderboardEntryEntity>> =
        progressRepo.leaderboardFlow.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            emptyList()
        )

    val audioSettings: StateFlow<AudioSettings> = audioManager.settings

    private val _lobbyState = MutableStateFlow(LobbySetupState())
    val lobbyState: StateFlow<LobbySetupState> = _lobbyState.asStateFlow()

    private val _quickPlayState = MutableStateFlow(QuickPlayUiState())
    val quickPlayState: StateFlow<QuickPlayUiState> =
        _quickPlayState.asStateFlow()

    private val _gameState = MutableStateFlow<LudoGameState?>(null)
    val gameState: StateFlow<LudoGameState?> = _gameState.asStateFlow()

    private val _diceAnim = MutableStateFlow(DiceAnimationState())
    val diceAnim: StateFlow<DiceAnimationState> = _diceAnim.asStateFlow()

    private val _lastMatchCoins = MutableStateFlow(0)
    val lastMatchCoins: StateFlow<Int> = _lastMatchCoins.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _showDailyRewards = MutableStateFlow(false)
    val showDailyRewards: StateFlow<Boolean> = _showDailyRewards.asStateFlow()

    private val _showAudioSettings = MutableStateFlow(false)
    val showAudioSettings: StateFlow<Boolean> = _showAudioSettings.asStateFlow()

    private var lastConfig: GameConfig? = null
    private var aiTurnJob: Job? = null
    private var timerJob: Job? = null
    private var matchmakingJob: Job? = null

    init {
        viewModelScope.launch {
            progressRepo.ensureInitialized()
            val p = profile.value
            syncLobbyHumanIdentity(p.playerName, p.selectedAvatarId)
        }

        viewModelScope.launch {
            profile.collect { p ->
                syncLobbyHumanIdentity(p.playerName, p.selectedAvatarId)
            }
        }
    }

    private fun syncLobbyHumanIdentity(
        name: String,
        avatarId: String
    ) {
        _lobbyState.update { lobby ->
            val updated = lobby.slots.mapIndexed { index, slot ->
                if (index == 0) {
                    slot.copy(
                        name = PlayerProgressRepository.FIRST_PLAYER_NAME,
                        control = PlayerControl.HUMAN,
                        avatarId = avatarId
                    )
                } else {
                    slot
                }
            }
            lobby.copy(slots = updated)
        }
    }

    fun onUserInteraction() {
        audioManager.unlockAudioOnFirstInteraction()
    }

    fun setLobbyPlayerCount(count: Int) {
        audioManager.playButtonClick()

        val clamped = count.coerceIn(2, 6)
        val p = profile.value
        val existing = _lobbyState.value.slots

        val defaults = LudoEngine.defaultSetupSlots(
            clamped,
            PlayerProgressRepository.FIRST_PLAYER_NAME,
            p.selectedAvatarId
        )

        val merged = defaults.mapIndexed { index, defaultSlot ->
            val oldSlot = existing.getOrNull(index)

            if (index == 0) {
                defaultSlot.copy(
                    name = PlayerProgressRepository.FIRST_PLAYER_NAME,
                    control = PlayerControl.HUMAN,
                    avatarId = p.selectedAvatarId
                )
            } else {
                oldSlot?.copy(
                    seatIndex = index,
                    color = defaultSlot.color
                ) ?: defaultSlot
            }
        }

        _lobbyState.update {
            it.copy(
                playerCount = clamped,
                slots = merged
            )
        }
    }

    fun setLobbyDuration(duration: MatchDurationPreference) {
        audioManager.playButtonClick()
        _lobbyState.update {
            it.copy(duration = duration)
        }
    }

    fun toggleSeatControl(seatIndex: Int) {
        audioManager.playButtonClick()

        // First player is permanently HUMAN.
        if (seatIndex == 0) return

        _lobbyState.update { lobby ->
            val updated = lobby.slots.map { slot ->
                if (slot.seatIndex == seatIndex) {
                    val nextControl =
                        if (slot.control == PlayerControl.HUMAN) {
                            PlayerControl.AI
                        } else {
                            PlayerControl.HUMAN
                        }

                    val nextName =
                        if (nextControl == PlayerControl.AI &&
                            slot.name.isBlank()
                        ) {
                            "Bot ${slot.seatIndex + 1}"
                        } else {
                            slot.name
                        }

                    slot.copy(
                        control = nextControl,
                        name = nextName
                    )
                } else {
                    slot
                }
            }

            lobby.copy(slots = updated)
        }
    }

    fun updateSeatName(seatIndex: Int, newName: String) {
        // First player's name cannot be edited.
        if (seatIndex == 0) return

        val cleanName = newName.trim().take(16)
        if (cleanName.isBlank()) return

        _lobbyState.update { lobby ->
            val updated = lobby.slots.map { slot ->
                if (slot.seatIndex == seatIndex) {
                    slot.copy(name = cleanName)
                } else {
                    slot
                }
            }

            lobby.copy(slots = updated)
        }
    }

    fun startCustomMatch(): Boolean {
        audioManager.playButtonClick()

        val lobby = _lobbyState.value

        val safeSlots = lobby.slots.mapIndexed { index, slot ->
            if (index == 0) {
                slot.copy(
                    name = PlayerProgressRepository.FIRST_PLAYER_NAME,
                    control = PlayerControl.HUMAN
                )
            } else {
                slot
            }
        }

        val config = GameConfig(
            playerCount = lobby.playerCount,
            slots = safeSlots,
            duration = lobby.duration,
            isQuickPlay = false
        )

        launchMatch(config)
        return true
    }

    // --- Quick Play Flow ---

    fun openQuickPlay() {
        audioManager.playButtonClick()

        _quickPlayState.update {
            it.copy(
                isVisible = true,
                phase = QuickPlayPhase.CONFIG,
                playerCount = _lobbyState.value.playerCount
            )
        }
    }

    fun closeQuickPlay() {
        audioManager.playButtonClick()
        matchmakingJob?.cancel()

        _quickPlayState.update {
            it.copy(
                isVisible = false,
                phase = QuickPlayPhase.CONFIG
            )
        }
    }

    fun setQuickPlayPlayerCount(count: Int) {
        audioManager.playButtonClick()

        _quickPlayState.update {
            it.copy(playerCount = count.coerceIn(2, 6))
        }
    }

    fun setQuickPlayDuration(duration: MatchDurationPreference) {
        audioManager.playButtonClick()

        _quickPlayState.update {
            it.copy(duration = duration)
        }
    }

    fun startOnlineQuickPlaySearch() {
        audioManager.playButtonClick()
        matchmakingJob?.cancel()

        _quickPlayState.update {
            it.copy(phase = QuickPlayPhase.SEARCHING)
        }

        matchmakingJob = viewModelScope.launch {
            delay(1400L)

            // Online matchmaking needs Firebase/backend integration.
            _quickPlayState.update {
                it.copy(phase = QuickPlayPhase.ONLINE_UNAVAILABLE)
            }
        }
    }

    fun launchQuickPlayWithAi() {
        audioManager.playButtonClick()
        matchmakingJob?.cancel()

        val qp = _quickPlayState.value
        val p = profile.value

        val slots = LudoEngine.defaultSetupSlots(
            qp.playerCount,
            PlayerProgressRepository.FIRST_PLAYER_NAME,
            p.selectedAvatarId
        )

        val config = GameConfig(
            playerCount = qp.playerCount,
            slots = slots,
            duration = qp.duration,
            isQuickPlay = true
        )

        _quickPlayState.update {
            it.copy(
                isVisible = false,
                phase = QuickPlayPhase.CONFIG
            )
        }

        launchMatch(config)
    }

    private fun launchMatch(config: GameConfig) {
        aiTurnJob?.cancel()
        timerJob?.cancel()

        val safeSlots = config.slots.mapIndexed { index, slot ->
            if (index == 0) {
                slot.copy(
                    name = PlayerProgressRepository.FIRST_PLAYER_NAME,
                    control = PlayerControl.HUMAN
                )
            } else {
                slot
            }
        }

        val safeConfig = config.copy(slots = safeSlots)

        lastConfig = safeConfig
        _lastMatchCoins.value = 0

        val initial = LudoEngine.createGame(safeConfig)
        _gameState.value = initial

        audioManager.setMusicTrack(MusicTrack.GAME)
        audioManager.playTurnNotification()
        audioManager.announceVoice(
            "Match started. ${initial.currentPlayer.name}'s turn!"
        )

        startTimerIfNeeded()
        scheduleAiIfNeeded()
    }

    fun rematch() {
        val cfg = lastConfig ?: return
        audioManager.playButtonClick()
        launchMatch(cfg)
    }

    fun exitMatchToMenu() {
        audioManager.playButtonClick()

        aiTurnJob?.cancel()
        timerJob?.cancel()

        _gameState.value = null
        audioManager.setMusicTrack(MusicTrack.MENU)
    }

    private fun startTimerIfNeeded() {
        timerJob?.cancel()

        val initial = _gameState.value ?: return
        if (initial.remainingSeconds == null) return

        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)

                val current = _gameState.value ?: break
                if (current.turnPhase == TurnPhase.GAME_OVER) break

                val rem = current.remainingSeconds ?: break
                val next = (rem - 1).coerceAtLeast(0)

                if (next in 1..10) {
                    audioManager.playTimerTick(urgent = next <= 3)
                }

                if (next == 0) {
                    audioManager.playTimerTick(urgent = true)

                    val (finished, events) =
                        LudoEngine.finishByTimer(current)

                    _gameState.value = finished
                    handleGameEvents(events, finished)
                    break
                } else {
                    _gameState.update {
                        it?.copy(remainingSeconds = next)
                    }
                }
            }
        }
    }

    // --- Core Turn & Dice Execution ---

    fun rollDiceForHuman() {
        val state = _gameState.value ?: return

        if (state.turnPhase != TurnPhase.WAITING_FOR_ROLL) return
        if (state.currentPlayer.control != PlayerControl.HUMAN) return

        performDiceRoll()
    }

    private fun performDiceRoll() {
        val state = _gameState.value ?: return
        if (state.turnPhase != TurnPhase.WAITING_FOR_ROLL) return

        _gameState.update {
            it?.copy(turnPhase = TurnPhase.ROLLING_DICE)
        }

        _diceAnim.update {
            DiceAnimationState(
                isRolling = true,
                rollNonce = it.rollNonce + 1
            )
        }

        audioManager.playDiceRoll()

        viewModelScope.launch {
            delay(430L)

            val rolledValue = LudoEngine.rollDiceValue()

            _diceAnim.update {
                it.copy(isRolling = false)
            }

            audioManager.playDiceLand()

            val latest = _gameState.value ?: return@launch
            if (latest.turnPhase == TurnPhase.GAME_OVER) return@launch

            val (nextState, events) =
                LudoEngine.applyDiceRoll(latest, rolledValue)

            _gameState.value = nextState
            handleGameEvents(events, nextState)

            if (nextState.turnPhase == TurnPhase.SELECTING_TOKEN) {
                if (nextState.currentPlayer.control == PlayerControl.AI) {
                    delay(340L)

                    val aiToken =
                        LudoEngine.chooseBestAiMove(nextState)

                    animateAndApplyTokenMove(aiToken)
                } else {
                    val currentTokens = nextState.currentPlayer.tokens

                    val distinctProgress =
                        nextState.movableTokenIndices
                            .map { currentTokens[it].progress }
                            .distinct()

                    if (distinctProgress.size == 1) {
                        delay(260L)

                        animateAndApplyTokenMove(
                            nextState.movableTokenIndices.first()
                        )
                    }
                }
            } else {
                scheduleAiIfNeeded()
            }
        }
    }

    fun selectHumanToken(tokenIndex: Int) {
        val state = _gameState.value ?: return

        if (state.turnPhase != TurnPhase.SELECTING_TOKEN) return
        if (state.currentPlayer.control != PlayerControl.HUMAN) return
        if (tokenIndex !in state.movableTokenIndices) return

        viewModelScope.launch {
            animateAndApplyTokenMove(tokenIndex)
        }
    }

    private suspend fun animateAndApplyTokenMove(tokenIndex: Int) {
        val state = _gameState.value ?: return

        if (state.turnPhase != TurnPhase.SELECTING_TOKEN) return
        if (tokenIndex !in state.movableTokenIndices) return

        val currentSeat = state.currentTurnSeat
        val token = state.currentPlayer.tokens[tokenIndex]

        val startProgress = token.progress
        val endProgress =
            if (startProgress == -1) 0
            else startProgress + state.currentDiceValue

        _gameState.update {
            it?.copy(
                turnPhase = TurnPhase.ANIMATING_MOVE,
                movableTokenIndices = emptyList()
            )
        }

        if (startProgress == -1) {
            audioManager.playTokenStep(0)
            updateTokenProgressVisual(currentSeat, tokenIndex, 0)
            delay(170L)
        } else {
            for (step in (startProgress + 1)..endProgress) {
                audioManager.playTokenStep(step - startProgress)
                updateTokenProgressVisual(currentSeat, tokenIndex, step)
                delay(105L)
            }
        }

        // Restore token progress before applying the engine transition.
        updateTokenProgressVisual(
            currentSeat,
            tokenIndex,
            startProgress
        )

        val preTransition = _gameState.value ?: return

        val (resolvedState, events) = LudoEngine.applyTokenMove(
            preTransition.copy(
                turnPhase = TurnPhase.SELECTING_TOKEN,
                movableTokenIndices = listOf(tokenIndex)
            ),
            tokenIndex
        )

        _gameState.value = resolvedState
        handleGameEvents(events, resolvedState)

        if (resolvedState.turnPhase != TurnPhase.GAME_OVER) {
            maybeAiQuickReaction(events, resolvedState)
            scheduleAiIfNeeded()
        }
    }

    private fun updateTokenProgressVisual(
        seatIndex: Int,
        tokenIndex: Int,
        progress: Int
    ) {
        _gameState.update { current ->
            current?.copy(
                players = current.players.mapIndexed { index, player ->
                    if (index != seatIndex) {
                        player
                    } else {
                        player.copy(
                            tokens = player.tokens.map { token ->
                                if (token.tokenIndex == tokenIndex) {
                                    token.copy(progress = progress)
                                } else {
                                    token
                                }
                            }
                        )
                    }
                }
            )
        }
    }

    private fun scheduleAiIfNeeded() {
        aiTurnJob?.cancel()

        val state = _gameState.value ?: return
        if (state.turnPhase == TurnPhase.GAME_OVER) return
        if (state.currentPlayer.control != PlayerControl.AI) return

        aiTurnJob = viewModelScope.launch {
            delay(540L)

            val latest = _gameState.value ?: return@launch

            if (
                latest.turnPhase == TurnPhase.WAITING_FOR_ROLL &&
                latest.currentPlayer.control == PlayerControl.AI
            ) {
                performDiceRoll()
            }
        }
    }

    private fun handleGameEvents(
        events: List<LudoEvent>,
        resultingState: LudoGameState
    ) {
        for (event in events) {
            when (event) {
                is LudoEvent.DiceRolled -> Unit

                is LudoEvent.TokenMoved -> Unit

                is LudoEvent.TokenCaptured -> {
                    audioManager.playTokenCapture()
                }

                is LudoEvent.TokenEnteredHome -> {
                    audioManager.playTokenEnterHome()
                }

                is LudoEvent.TripleSixForfeit -> {
                    audioManager.playLoseSound()
                }

                is LudoEvent.TurnChanged -> {
                    audioManager.playTurnNotification()

                    if (event.isHuman) {
                        audioManager.announceVoice(
                            "${event.playerName}'s turn"
                        )
                    }
                }

                is LudoEvent.MatchFinished -> {
                    timerJob?.cancel()
                    aiTurnJob?.cancel()

                    if (event.humanWon) {
                        audioManager.playWinCelebration()
                    } else {
                        audioManager.playLoseSound()
                    }

                    audioManager.announceVoice(
                        "${event.winnerName} wins the match!"
                    )

                    recordFinishedMatch(
                        resultingState,
                        event.winnerName,
                        event.humanWon
                    )
                }
            }
        }
    }

    private fun recordFinishedMatch(
        state: LudoGameState,
        winnerName: String,
        humanWon: Boolean
    ) {
        val humanPlayers =
            state.players.filter {
                it.control == PlayerControl.HUMAN
            }

        val primaryHuman = humanPlayers.firstOrNull()

        val captures = primaryHuman?.capturesMade ?: 0
        val homed =
            primaryHuman?.finishedCount(state.topology.goalStep) ?: 0
        val sixes = primaryHuman?.sixesRolled ?: 0

        viewModelScope.launch {
            val earned = progressRepo.recordMatchResult(
                playerCount = state.playerCount,
                durationLabel = state.durationPreference.label,
                winnerName = winnerName,
                humanWon = humanWon,
                humanCaptures = captures,
                humanTokensHomed = homed,
                humanSixes = sixes
            )

            _lastMatchCoins.value = earned
        }
    }

    // --- Quick Chat & Emoji Reactions ---

    fun sendQuickChat(seatIndex: Int, text: String) {
        audioManager.playButtonClick()

        val now = System.currentTimeMillis()

        _gameState.update { state ->
            state?.copy(
                players = state.players.map { player ->
                    if (player.seatIndex == seatIndex) {
                        player.copy(
                            activeChat = ChatBubble(text, now)
                        )
                    } else {
                        player
                    }
                }
            )
        }

        viewModelScope.launch {
            delay(2800L)

            _gameState.update { state ->
                state?.copy(
                    players = state.players.map { player ->
                        if (
                            player.seatIndex == seatIndex &&
                            player.activeChat?.timestampMs == now
                        ) {
                            player.copy(activeChat = null)
                        } else {
                            player
                        }
                    }
                )
            }
        }
    }

    private fun maybeAiQuickReaction(
        events: List<LudoEvent>,
        state: LudoGameState
    ) {
        val capture =
            events.filterIsInstance<LudoEvent.TokenCaptured>()
                .firstOrNull()

        if (
            capture != null &&
            state.players[capture.attackerSeat].control == PlayerControl.AI
        ) {
            val lines = listOf(
                "🔥 Boom!",
                "😎 Gotcha!",
                "👑 Royal move!"
            )

            sendQuickChat(
                capture.attackerSeat,
                lines.random(Random)
            )
        }
    }

    // --- Profile, Shop, Daily Rewards, Audio Settings ---

    fun updatePlayerName(name: String) {
        audioManager.playButtonClick()

        // Nirmal Gupta is the locked first player name.
        viewModelScope.launch {
            progressRepo.ensureInitialized()
            showToast("First player name is locked.")
        }
    }

    fun selectOrBuyDiceSkin(skin: DiceSkin) {
        audioManager.playButtonClick()

        viewModelScope.launch {
            val ok = progressRepo.selectOrBuyDiceSkin(skin)

            showToast(
                if (ok) {
                    "${skin.title} equipped!"
                } else {
                    "Need ${skin.cost} coins for ${skin.title}"
                }
            )
        }
    }

    fun selectOrBuyTokenSkin(skin: TokenSkin) {
        audioManager.playButtonClick()

        viewModelScope.launch {
            val ok = progressRepo.selectOrBuyTokenSkin(skin)

            showToast(
                if (ok) {
                    "${skin.title} equipped!"
                } else {
                    "Need ${skin.cost} coins for ${skin.title}"
                }
            )
        }
    }

    fun selectOrBuyAvatar(avatar: AvatarOption) {
        audioManager.playButtonClick()

        viewModelScope.launch {
            val ok = progressRepo.selectOrBuyAvatar(avatar)

            showToast(
                if (ok) {
                    "${avatar.title} avatar selected!"
                } else {
                    "Need ${avatar.cost} coins for ${avatar.title}"
                }
            )
        }
    }

    fun openDailyRewards() {
        audioManager.playButtonClick()
        _showDailyRewards.value = true
    }

    fun closeDailyRewards() {
        audioManager.playButtonClick()
        _showDailyRewards.value = false
    }

    fun claimDailyReward() {
        viewModelScope.launch {
            val coins = progressRepo.claimDailyReward()

            if (coins > 0) {
                audioManager.playTokenEnterHome()
                showToast("Claimed +$coins Daily Coins!")
            } else {
                audioManager.playButtonClick()
                showToast("Today's reward already claimed!")
            }
        }
    }

    fun canClaimDailyReward(
        profile: PlayerProfileEntity
    ): Boolean {
        return progressRepo.canClaimDailyReward(profile)
    }

    fun openAudioSettings() {
        audioManager.playButtonClick()
        _showAudioSettings.value = true
    }

    fun closeAudioSettings() {
        audioManager.playButtonClick()
        _showAudioSettings.value = false
    }

    fun dismissToast() {
        _toastMessage.value = null
    }

    private fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    override fun onCleared() {
        super.onCleared()

        aiTurnJob?.cancel()
        timerJob?.cancel()
        matchmakingJob?.cancel()
    }
}

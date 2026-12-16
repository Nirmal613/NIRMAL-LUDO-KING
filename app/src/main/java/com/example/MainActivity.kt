package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ludo.audio.AudioSettingsRepository
import com.example.ludo.audio.LudoAudioManager
import com.example.ludo.audio.MusicTrack
import com.example.ludo.data.NirmalLudoDatabase
import com.example.ludo.data.PlayerProgressRepository
import com.example.ludo.engine.DiceSkin
import com.example.ludo.engine.TokenSkin
import com.example.ludo.ui.NirmalLudoViewModel
import com.example.ludo.ui.components.AudioSettingsDialog
import com.example.ludo.ui.screens.DailyRewardsDialog
import com.example.ludo.ui.screens.GameBoardScreen
import com.example.ludo.ui.screens.HomeScreen
import com.example.ludo.ui.screens.LeaderboardAndStatsScreen
import com.example.ludo.ui.screens.QuickPlayDialog
import com.example.ludo.ui.screens.RoyalVaultScreen
import com.example.ui.theme.NirmalLudoKingTheme
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalVelvet
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMuted

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NirmalLudoKingTheme {
                NirmalLudoAppRoot()
            }
        }
    }
}

@Composable
fun NirmalLudoAppRoot() {
    val viewModel: NirmalLudoViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = NirmalLudoDatabase.getInstance(app)
                val progressRepo = PlayerProgressRepository(db.ludoDao())
                val audioRepo = AudioSettingsRepository(app)
                val audioManager = LudoAudioManager(app, audioRepo)
                NirmalLudoViewModel(progressRepo, audioManager)
            }
        }
    )

    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val matchHistory by viewModel.matchHistory.collectAsStateWithLifecycle()
    val leaderboard by viewModel.leaderboard.collectAsStateWithLifecycle()
    val audioSettings by viewModel.audioSettings.collectAsStateWithLifecycle()
    val lobbyState by viewModel.lobbyState.collectAsStateWithLifecycle()
    val quickPlayState by viewModel.quickPlayState.collectAsStateWithLifecycle()
    val gameState by viewModel.gameState.collectAsStateWithLifecycle()
    val diceAnim by viewModel.diceAnim.collectAsStateWithLifecycle()
    val lastMatchCoins by viewModel.lastMatchCoins.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val showDailyRewards by viewModel.showDailyRewards.collectAsStateWithLifecycle()
    val showAudioSettings by viewModel.showAudioSettings.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissToast()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, gameState == null) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.audioManager.setMusicTrack(MusicTrack.NONE)
                Lifecycle.Event.ON_RESUME -> viewModel.audioManager.setMusicTrack(
                    if (gameState == null) MusicTrack.MENU else MusicTrack.GAME
                )
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedNavIndex by remember { mutableIntStateOf(0) }

    val selectedDiceSkin = DiceSkin.entries.firstOrNull { it.id == profile.selectedDiceSkinId } ?: DiceSkin.CLASSIC_IVORY
    val selectedTokenSkin = TokenSkin.entries.firstOrNull { it.id == profile.selectedTokenSkinId } ?: TokenSkin.CLASSIC_PAWN

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        if (event.changes.any { it.pressed }) {
                            viewModel.onUserInteraction()
                        }
                    }
                }
            }
    ) {
        val activeGame = gameState
        if (activeGame != null) {
            GameBoardScreen(
                gameState = activeGame,
                diceAnim = diceAnim,
                diceSkin = selectedDiceSkin,
                tokenSkin = selectedTokenSkin,
                audioSettings = audioSettings,
                coinsEarned = lastMatchCoins,
                onRollDice = viewModel::rollDiceForHuman,
                onTokenTap = viewModel::selectHumanToken,
                onSendQuickChat = viewModel::sendQuickChat,
                onToggleMuteAll = viewModel.audioManager::toggleMuteAll,
                onOpenAudioSettings = viewModel::openAudioSettings,
                onRematch = viewModel::rematch,
                onExitToMenu = viewModel::exitMatchToMenu
            )
        } else {
            Scaffold(
                containerColor = RoyalNavyDeep,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(containerColor = RoyalNavy) {
                        val navItems = listOf(
                            Triple("Play", Icons.Filled.Home, "nav_play"),
                            Triple("Vault", Icons.Filled.Palette, "nav_vault"),
                            Triple("Ranks", Icons.Filled.EmojiEvents, "nav_ranks")
                        )
                        navItems.forEachIndexed { idx, (label, icon, tag) ->
                            NavigationBarItem(
                                selected = selectedNavIndex == idx,
                                onClick = {
                                    viewModel.audioManager.playButtonClick()
                                    selectedNavIndex = idx
                                },
                                icon = { Icon(icon, contentDescription = label) },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = RoyalNavyDeep,
                                    selectedTextColor = RoyalGold,
                                    indicatorColor = RoyalGold,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag(tag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                when (selectedNavIndex) {
                    0 -> HomeScreen(
                        profile = profile,
                        lobbyState = lobbyState,
                        audioSettings = audioSettings,
                        canClaimDaily = viewModel.canClaimDailyReward(profile),
                        onQuickPlayClick = viewModel::openQuickPlay,
                        onSelectPlayerCount = viewModel::setLobbyPlayerCount,
                        onSelectDuration = viewModel::setLobbyDuration,
                        onToggleSeatControl = viewModel::toggleSeatControl,
                        onUpdateSeatName = viewModel::updateSeatName,
                        onStartCustomMatch = { viewModel.startCustomMatch() },
                        onOpenDailyRewards = viewModel::openDailyRewards,
                        onOpenAudioSettings = viewModel::openAudioSettings,
                        onToggleMuteAll = viewModel.audioManager::toggleMuteAll,
                        onUpdateProfileName = viewModel::updatePlayerName,
                        modifier = Modifier.padding(innerPadding)
                    )
                    1 -> RoyalVaultScreen(
                        profile = profile,
                        onSelectOrBuyDice = viewModel::selectOrBuyDiceSkin,
                        onSelectOrBuyToken = viewModel::selectOrBuyTokenSkin,
                        onSelectOrBuyAvatar = viewModel::selectOrBuyAvatar,
                        modifier = Modifier.padding(innerPadding)
                    )
                    else -> LeaderboardAndStatsScreen(
                        profile = profile,
                        leaderboard = leaderboard,
                        history = matchHistory,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }
        }

        QuickPlayDialog(
            state = quickPlayState,
            onSelectPlayerCount = viewModel::setQuickPlayPlayerCount,
            onSelectDuration = viewModel::setQuickPlayDuration,
            onStartSearch = viewModel::startOnlineQuickPlaySearch,
            onPlayWithAi = viewModel::launchQuickPlayWithAi,
            onDismiss = viewModel::closeQuickPlay
        )

        if (showDailyRewards) {
            DailyRewardsDialog(
                profile = profile,
                canClaim = viewModel.canClaimDailyReward(profile),
                onClaim = viewModel::claimDailyReward,
                onDismiss = viewModel::closeDailyRewards
            )
        }

        if (showAudioSettings) {
            AudioSettingsDialog(
                settings = audioSettings,
                onUpdateSettings = viewModel.audioManager::updateSettings,
                onToggleMuteAll = viewModel.audioManager::toggleMuteAll,
                onDismiss = viewModel::closeAudioSettings
            )
        }
    }
}

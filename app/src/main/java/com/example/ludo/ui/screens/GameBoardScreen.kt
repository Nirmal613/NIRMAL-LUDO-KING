package com.example.ludo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ludo.audio.AudioSettings
import com.example.ludo.engine.AvatarOption
import com.example.ludo.engine.DiceSkin
import com.example.ludo.engine.LudoGameState
import com.example.ludo.engine.PlayerControl
import com.example.ludo.engine.PlayerState
import com.example.ludo.engine.TokenSkin
import com.example.ludo.engine.TurnPhase
import com.example.ludo.ui.DiceAnimationState
import com.example.ludo.ui.components.AnimatedRoyalDice
import com.example.ludo.ui.components.LudoBoardCanvas
import com.example.ludo.ui.components.VictoryFireworksOverlay
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalVelvet
import com.example.ui.theme.RoyalVelvetElevated
import com.example.ui.theme.RubyAccent
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMuted

@Composable
fun GameBoardScreen(
    gameState: LudoGameState,
    diceAnim: DiceAnimationState,
    diceSkin: DiceSkin,
    tokenSkin: TokenSkin,
    audioSettings: AudioSettings,
    coinsEarned: Int,
    onRollDice: () -> Unit,
    onTokenTap: (Int) -> Unit,
    onSendQuickChat: (Int, String) -> Unit,
    onToggleMuteAll: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onRematch: () -> Unit,
    onExitToMenu: () -> Unit
) {
    var showExitConfirm by remember { mutableStateOf(false) }
    var showQuickChatDrawer by remember { mutableStateOf(false) }

    BackHandler {
        if (gameState.turnPhase == TurnPhase.GAME_OVER) {
            onExitToMenu()
        } else {
            showExitConfirm = true
        }
    }

    val currentPlayer = gameState.currentPlayer
    val canHumanRoll = gameState.turnPhase == TurnPhase.WAITING_FOR_ROLL &&
        currentPlayer.control == PlayerControl.HUMAN

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RoyalNavyDeep, RoyalNavy, RoyalNavyDeep)))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth > 680.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1.2f)
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LudoBoardCanvas(
                            gameState = gameState,
                            tokenSkin = tokenSkin,
                            onTokenTap = onTokenTap,
                            modifier = Modifier.widthIn(max = 560.dp)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        GameTopBar(
                            gameState = gameState,
                            audioSettings = audioSettings,
                            onBackClick = { showExitConfirm = true },
                            onToggleMuteAll = onToggleMuteAll,
                            onOpenAudioSettings = onOpenAudioSettings
                        )
                        PlayerHudGrid(gameState = gameState)
                        DiceAndChatDock(
                            gameState = gameState,
                            diceAnim = diceAnim,
                            diceSkin = diceSkin,
                            canHumanRoll = canHumanRoll,
                            showQuickChatDrawer = showQuickChatDrawer,
                            onToggleChatDrawer = { showQuickChatDrawer = !showQuickChatDrawer },
                            onRollDice = onRollDice,
                            onSendQuickChat = { msg ->
                                val humanSeat = gameState.players.firstOrNull { it.control == PlayerControl.HUMAN }?.seatIndex ?: 0
                                onSendQuickChat(humanSeat, msg)
                                showQuickChatDrawer = false
                            }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GameTopBar(
                        gameState = gameState,
                        audioSettings = audioSettings,
                        onBackClick = { showExitConfirm = true },
                        onToggleMuteAll = onToggleMuteAll,
                        onOpenAudioSettings = onOpenAudioSettings
                    )

                    PlayerHudGrid(gameState = gameState)

                    LudoBoardCanvas(
                        gameState = gameState,
                        tokenSkin = tokenSkin,
                        onTokenTap = onTokenTap,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 480.dp)
                    )

                    DiceAndChatDock(
                        gameState = gameState,
                        diceAnim = diceAnim,
                        diceSkin = diceSkin,
                        canHumanRoll = canHumanRoll,
                        showQuickChatDrawer = showQuickChatDrawer,
                        onToggleChatDrawer = { showQuickChatDrawer = !showQuickChatDrawer },
                        onRollDice = onRollDice,
                        onSendQuickChat = { msg ->
                            val humanSeat = gameState.players.firstOrNull { it.control == PlayerControl.HUMAN }?.seatIndex ?: 0
                            onSendQuickChat(humanSeat, msg)
                            showQuickChatDrawer = false
                        }
                    )
                }
            }
        }

        if (gameState.turnPhase == TurnPhase.GAME_OVER) {
            VictoryFireworksOverlay(
                gameState = gameState,
                coinsEarned = coinsEarned,
                onRematch = onRematch,
                onExitToMenu = onExitToMenu
            )
        }
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = RoyalNavy,
            title = { Text("Leave Match?", color = RoyalGold) },
            text = { Text("Your current game progress will end if you return to the lobby.", color = TextLight) },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        onExitToMenu()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RubyAccent, contentColor = TextLight)
                ) {
                    Text("Leave")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Keep Playing", color = RoyalGold)
                }
            }
        )
    }
}

@Composable
private fun GameTopBar(
    gameState: LudoGameState,
    audioSettings: AudioSettings,
    onBackClick: () -> Unit,
    onToggleMuteAll: () -> Unit,
    onOpenAudioSettings: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.testTag("game_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit Match", tint = TextLight)
            }
            Text(
                text = "${gameState.playerCount}P Ludo",
                style = MaterialTheme.typography.titleMedium,
                color = RoyalGold
            )
        }

        if (gameState.remainingSeconds != null) {
            val sec = gameState.remainingSeconds
            val mins = sec / 60
            val remSec = sec % 60
            val urgent = sec <= 15
            Surface(
                color = if (urgent) RubyAccent else RoyalVelvet,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("match_timer_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Timer, contentDescription = null, tint = TextLight, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "%02d:%02d".format(mins, remSec),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextLight
                    )
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleMuteAll, modifier = Modifier.testTag("game_mute_button")) {
                Icon(
                    imageVector = if (audioSettings.isMutedAll) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Mute Toggle",
                    tint = if (audioSettings.isMutedAll) RubyAccent else TextLight
                )
            }
            IconButton(onClick = onOpenAudioSettings, modifier = Modifier.testTag("game_audio_settings_button")) {
                Icon(Icons.Filled.Settings, contentDescription = "Audio Settings", tint = TextLight)
            }
        }
    }
}

@Composable
private fun PlayerHudGrid(gameState: LudoGameState) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        gameState.players.forEach { player ->
            PlayerChip(
                player = player,
                goalStep = gameState.topology.goalStep,
                isTurn = player.seatIndex == gameState.currentTurnSeat && gameState.turnPhase != TurnPhase.GAME_OVER
            )
        }
    }
}

@Composable
private fun PlayerChip(
    player: PlayerState,
    goalStep: Int,
    isTurn: Boolean
) {
    val avatarBadge = AvatarOption.entries.firstOrNull { it.id == player.avatarId }?.badge ?: "👑"
    val homed = player.finishedCount(goalStep)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(visible = player.activeChat != null) {
            Surface(
                color = RoyalGold,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.padding(bottom = 3.dp)
            ) {
                Text(
                    text = player.activeChat?.message.orEmpty(),
                    style = MaterialTheme.typography.labelSmall,
                    color = RoyalNavyDeep,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }

        Surface(
            color = if (isTurn) RoyalVelvetElevated else RoyalVelvet,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .border(
                    width = if (isTurn) 2.dp else 1.dp,
                    color = if (isTurn) player.color.primary else Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp)
                )
                .testTag("player_hud_${player.seatIndex}")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(player.color.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(avatarBadge, fontSize = 14.sp)
                }
                Spacer(Modifier.width(7.dp))
                Column {
                    Text(
                        text = player.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = TextLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$homed/4 Home • ${player.capturesMade}⚡",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isTurn) RoyalGold else TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun DiceAndChatDock(
    gameState: LudoGameState,
    diceAnim: DiceAnimationState,
    diceSkin: DiceSkin,
    canHumanRoll: Boolean,
    showQuickChatDrawer: Boolean,
    onToggleChatDrawer: () -> Unit,
    onRollDice: () -> Unit,
    onSendQuickChat: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AnimatedVisibility(visible = showQuickChatDrawer) {
            val chatItems = listOf("👍", "🔥", "😂", "👑", "Nice move!", "Good luck!", "Watch out!", "Oops!")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                chatItems.forEach { item ->
                    Surface(
                        color = RoyalVelvetElevated,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .clickable { onSendQuickChat(item) }
                            .testTag("quick_chat_item_$item")
                    ) {
                        Text(
                            text = item,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextLight,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }

        Surface(
            color = RoyalVelvet,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, gameState.currentPlayer.color.primary.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${gameState.currentPlayer.name}'s Turn",
                        style = MaterialTheme.typography.titleMedium,
                        color = gameState.currentPlayer.color.light
                    )
                    Text(
                        text = gameState.statusBanner,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                IconButton(
                    onClick = onToggleChatDrawer,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(RoyalNavy)
                        .testTag("quick_chat_toggle_button")
                ) {
                    Icon(Icons.Filled.ChatBubbleOutline, contentDescription = "Quick Chat", tint = RoyalGold)
                }

                Spacer(Modifier.width(10.dp))

                AnimatedRoyalDice(
                    value = gameState.currentDiceValue,
                    isRolling = diceAnim.isRolling,
                    rollNonce = diceAnim.rollNonce,
                    skin = diceSkin,
                    accentColor = gameState.currentPlayer.color,
                    enabled = canHumanRoll,
                    sizeDp = 64.dp,
                    onRollClick = onRollDice
                )
            }
        }
    }
}

Kotlin

package com.example.ludo.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ludo.data.FirebaseLudoRepository
import com.example.ludo.engine.MatchDurationPreference
import com.example.ludo.ui.QuickPlayPhase
import com.example.ludo.ui.QuickPlayUiState
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalVelvet
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMuted
import com.example.ludo.data.OnlineGameStateCodec
import com.example.ludo.engine.GameConfig
import com.example.ludo.engine.LudoEngine
import com.example.ludo.engine.PlayerControl

@Composable
fun QuickPlayDialog(
    state: QuickPlayUiState,
    onSelectPlayerCount: (Int) -> Unit,
    onSelectDuration: (MatchDurationPreference) -> Unit,
    onStartSearch: () -> Unit,
    onPlayWithAi: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!state.isVisible) return

    // Firebase configuration may not yet be injected into the APK.
    val repository = remember {
        runCatching { FirebaseLudoRepository() }.getOrNull()
    }

    var firebaseReady by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    var joinCode by remember { mutableStateOf("") }
    var playerName by remember { mutableStateOf("Player") }
    var activeRoomCode by remember { mutableStateOf<String?>(null) }
    var onlineRoom by remember {
        mutableStateOf<FirebaseLudoRepository.OnlineRoom?>(null)
    }

    LaunchedEffect(state.isVisible, repository) {
        if (repository == null) {
            message = "Firebase configuration APK mein abhi available nahi hai."
            return@LaunchedEffect
        }

        loading = true
        repository.signIn(
            onSuccess = {
                firebaseReady = true
                loading = false
                message = "Firebase connected. Online room ready hai."
            },
            onError = {
                loading = false
                message = it
            }
        )
    }

    DisposableEffect(activeRoomCode, repository) {
        val code = activeRoomCode
        val subscription =
            if (repository != null && !code.isNullOrBlank()) {
                repository.observeRoom(
                    roomCode = code,
                    onUpdate = { room ->
                        onlineRoom = room
                        if (room == null) {
                            message = "Room ab available nahi hai."
                        }
                    },
                    onError = { error ->
                        message = error
                    }
                )
            } else {
                null
            }

        onDispose {
            subscription?.remove()
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = RoyalNavy,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, RoyalGold, RoundedCornerShape(24.dp))
                .testTag("quick_play_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .heightIn(max = 650.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = RoyalGold,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "QUICK PLAY",
                        style = MaterialTheme.typography.headlineMedium,
                        color = RoyalGold
                    )
                }

                when (state.phase) {
                    QuickPlayPhase.CONFIG -> {
                        Text(
                            "Choose players and match duration.",
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            "Players",
                            color = TextLight,
                            modifier = Modifier.align(Alignment.Start)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (2..6).forEach { count ->
                                FilterChip(
                                    selected = state.playerCount == count,
                                    onClick = { onSelectPlayerCount(count) },
                                    label = { Text("${count}P") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RoyalGold,
                                        selectedLabelColor = RoyalNavyDeep,
                                        containerColor = RoyalVelvet,
                                        labelColor = TextLight
                                    ),
                                    modifier = Modifier.testTag(
                                        "quick_play_count_$count"
                                    )
                                )
                            }
                        }

                        Text(
                            "Match Duration",
                            color = TextLight,
                            modifier = Modifier.align(Alignment.Start)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MatchDurationPreference.entries.forEach { pref ->
                                FilterChip(
                                    selected = state.duration == pref,
                                    onClick = { onSelectDuration(pref) },
                                    label = { Text(pref.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldAccent,
                                        selectedLabelColor = RoyalNavyDeep,
                                        containerColor = RoyalVelvet,
                                        labelColor = TextLight
                                    )
                                )
                            }
                        }

                        Button(
                            onClick = onStartSearch,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RoyalGold,
                                contentColor = RoyalNavyDeep
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("quick_play_find_match_button")
                        ) {
                            Text(
                                "Find Players Now",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    QuickPlayPhase.SEARCHING -> {
                        CircularProgressIndicator(
                            color = RoyalGold,
                            modifier = Modifier.size(42.dp)
                        )
                        Text(
                            "Searching ${state.playerCount}-Player Arena...",
                            color = TextLight
                        )
                        Text(
                            "Use the Online Room section below to create or join a private room.",
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }

                    QuickPlayPhase.ONLINE_UNAVAILABLE -> {
                        Icon(
                            Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = RoyalGold,
                            modifier = Modifier.size(42.dp)
                        )
                        Text(
                            "Quick matchmaking is not connected yet.",
                            color = TextLight
                        )
                        Button(
                            onClick = onPlayWithAi,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldAccent,
                                contentColor = RoyalNavyDeep
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                Icons.Filled.SmartToy,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Play vs Computer")
                        }
                        OutlinedButton(
                            onClick = onStartSearch,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Retry",
                                color = TextLight
                            )
                        }
                    }
                }

                // ONLINE MULTIPLAYER ROOM
                Surface(
                    color = RoyalVelvet,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "ONLINE MULTIPLAYER",
                            color = RoyalGold,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            if (firebaseReady) {
                                "Firebase connected"
                            } else {
                                "Connecting to Firebase..."
                            },
                            color = if (firebaseReady) EmeraldAccent else TextMuted
                        )

                        if (loading) {
                            CircularProgressIndicator(
                                color = RoyalGold,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        if (activeRoomCode == null) {
                            Button(
                                onClick = {
                                    val repo = repository
                                    if (repo == null) {
                                        message = "Firebase configuration missing."
                                    } else if (!firebaseReady) {
                                        message = "Firebase login ka wait karein."
                                    } else {
                                        loading = true
                                        message = "Creating room..."

                                        repo.createRoom(
                                            playerName = "Nirmal Gupta",
                                            avatarId = "king",
                                            maxPlayers = state.playerCount,
                                            onSuccess = { code ->
                                                loading = false
                                                activeRoomCode = code
                                                message = "Room created successfully!"
                                            },
                                            onError = { error ->
                                                loading = false
                                                message = error
                                            }
                                        )
                                    }
                                },
                                enabled = firebaseReady && !loading,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RoyalGold,
                                    contentColor = RoyalNavyDeep
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Create Private Room")
                            }

                            Text(
                                "OR JOIN WITH ROOM CODE",
                                color = TextMuted,
                                style = MaterialTheme.typography.labelMedium
                            )

                            OutlinedTextField(
                                value = joinCode,
                                onValueChange = {
                                    joinCode = it.uppercase()
                                        .filter { ch ->
                                            ch.isLetterOrDigit()
                                        }
                                        .take(6)
                                },
                                label = { Text("6-character Room Code") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = playerName,
                                onValueChange = {
                                    playerName = it.take(16)
                                },
                                label = { Text("Your Player Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedButton(
                                onClick = {
                                    val repo = repository
                                    if (repo == null) {
                                        message = "Firebase configuration missing."
                                    } else if (!firebaseReady) {
                                        message = "Firebase login ka wait karein."
                                    } else if (joinCode.length != 6) {
                                        message = "6-character Room Code enter karein."
                                    } else {
                                        loading = true
                                        message = "Joining room..."

                                        repo.joinRoom(
                                            roomCode = joinCode,
                                            playerName = playerName,
                                            avatarId = "king",
                                            onSuccess = { code ->
                                                loading = false
                                                activeRoomCode = code
                                                message = "Room joined successfully!"
                                            },
                                            onError = { error ->
                                                loading = false
                                                message = error
                                            }
                                        )
                                    }
                                },
                                enabled = firebaseReady && !loading,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Join Room", color = TextLight)
                            }
                        } else {
                            Text(
                                "ROOM CODE",
                                color = TextMuted
                            )
                            Text(
                                activeRoomCode ?: "",
                                color = RoyalGold,
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.ExtraBold
                            )

                            Text(
                                "Share this code with friends.",
                                color = TextLight
                            )

                            val room = onlineRoom

                            if (room == null) {
                                CircularProgressIndicator(
                                    color = RoyalGold,
                                    modifier = Modifier.size(28.dp)
                                )
                            } else {
                                Text(
                                    "Players: ${room.players.size}/${room.maxPlayers}",
                                    color = RoyalGold,
                                    fontWeight = FontWeight.Bold
                                )

                                room.players.forEach { player ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement =
                                            Arrangement.SpaceBetween,
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${player.seat + 1}. ${player.name}",
                                            color = TextLight
                                        )
                                        Text(
                                            if (player.isReady) "READY" else "WAITING",
                                            color = if (player.isReady) {
                                                EmeraldAccent
                                            } else {
                                                TextMuted
                                            }
                                        )
                                    }
                                }

                                val myUid = repository?.currentUid
                                val myPlayer = room.players.firstOrNull {
                                    it.uid == myUid
                                }

                                if (myPlayer != null && myPlayer.seat != 0) {
                                    OutlinedButton(
                                        onClick = {
                                            repository?.setReady(
                                                roomCode = room.roomCode,
                                                ready = !myPlayer.isReady,
                                                onSuccess = {
                                                    message = if (myPlayer.isReady) {
                                                        "You are not ready."
                                                    } else {
                                                        "You are ready!"
                                                    }
                                                },
                                                onError = { message = it }
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            if (myPlayer.isReady) {
                                                "Cancel Ready"
                                            } else {
                                                "I'm Ready"
                                            },
                                            color = TextLight
                                        )
                                    }
                                }

                                if (room.hostUid == myUid) {
                                    Text(
                                        "You are the room host.",
                                        color = RoyalGold
                                        )

                                val allPlayersReady =
                                        room.players.size in 2..room.maxPlayers &&
                                        room.players.all { it.isReady } &&
                                        room.players.map { it.seat }.sorted() ==
                                        room.players.indices.toList()

                                  Button(
                            onClick = {
                                val repo = repository

                                if (repo == null) {
                                    message = "Firebase repository unavailable."
                            } else {
                                loading = true
                                message = "Starting game and saving initial state..."

                val sortedPlayers = room.players.sortedBy { it.seat }

                val defaultSlots = LudoEngine.defaultSetupSlots(
                    playerCount = sortedPlayers.size,
                    humanName = "Nirmal Gupta",
                    humanAvatarId = "king"
                )

                val onlineSlots = sortedPlayers.mapIndexed { index, player ->
                    defaultSlots[index].copy(
                        seatIndex = index,
                        name = player.name,
                        control = PlayerControl.HUMAN,
                        avatarId = player.avatarId
                    )
                }

                val config = GameConfig(
                    playerCount = sortedPlayers.size,
                    slots = onlineSlots,
                    duration = state.duration,
                    isQuickPlay = true
                )

                val initialGame = LudoEngine.createGame(config)
                val encodedState = OnlineGameStateCodec.encode(initialGame)

                repo.startRoom(
                    roomCode = room.roomCode,
                    initialGameState = encodedState,
                    onSuccess = {
                        loading = false
                        message = "Game started! Initial state Firebase mein save ho gayi."
                    },
                    onError = { error ->
                        loading = false
                        message = error
                    }
                )
            }
        },
        enabled = allPlayersReady &&
            !loading &&
            room.status == "waiting",
        colors = ButtonDefaults.buttonColors(
            containerColor = EmeraldAccent,
            contentColor = RoyalNavyDeep
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        Text(
            "START GAME",
            fontWeight = FontWeight.Bold
        )
    }

    if (!allPlayersReady) {
        Text(
            "Game start karne ke liye kam se kam 2 players aur sabhi ka Ready hona zaroori hai.",
            color = TextMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }

    Text(
        "Host controls the game start.",
        color = TextMuted,
        style = MaterialTheme.typography.bodySmall
    )
    }
                                    Text(
                                        "Room lobby is live. Turn-by-turn game synchronization will be connected in the next integration step.",
                                        color = TextMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    val repo = repository
                                    val code = activeRoomCode
                                    if (repo != null && code != null) {
                                        loading = true
                                        repo.leaveRoom(
                                            roomCode = code,
                                            onSuccess = {
                                                loading = false
                                                activeRoomCode = null
                                                onlineRoom = null
                                                message = "You left the room."
                                            },
                                            onError = {
                                                loading = false
                                                message = it
                                            }
                                        )
                                    }
                                },
                                enabled = !loading,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Leave Room", color = TextLight)
                            }
                        }

                        if (message.isNotBlank()) {
                            Text(
                                message,
                                color = RoyalGold,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("quick_play_close_button")
                ) {
                    Text("Close", color = TextMuted)
                }
            }
        }
    }
}

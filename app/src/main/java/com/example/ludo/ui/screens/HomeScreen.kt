package com.example.ludo.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ludo.audio.AudioSettings
import com.example.ludo.data.PlayerProfileEntity
import com.example.ludo.engine.AvatarOption
import com.example.ludo.engine.MatchDurationPreference
import com.example.ludo.engine.PlayerControl
import com.example.ludo.ui.LobbySetupState
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldBright
import com.example.ui.theme.RoyalGoldDeep
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalVelvet
import com.example.ui.theme.RoyalVelvetElevated
import com.example.ui.theme.RubyAccent
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMuted

@Composable
fun HomeScreen(
    profile: PlayerProfileEntity,
    lobbyState: LobbySetupState,
    audioSettings: AudioSettings,
    canClaimDaily: Boolean,
    onQuickPlayClick: () -> Unit,
    onSelectPlayerCount: (Int) -> Unit,
    onSelectDuration: (MatchDurationPreference) -> Unit,
    onToggleSeatControl: (Int) -> Unit,
    onUpdateSeatName: (Int, String) -> Unit,
    onStartCustomMatch: () -> Unit,
    onOpenDailyRewards: () -> Unit,
    onOpenAudioSettings: () -> Unit,
    onToggleMuteAll: () -> Unit,
    onUpdateProfileName: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNameDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(RoyalNavyDeep, RoyalNavy, RoyalNavyDeep)
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("home_lazy_column"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Top Status Header: Avatar + Name, Coins, Trophies, Daily Gift, Audio Controls
            item {
                val avatarBadge = AvatarOption.entries.firstOrNull { it.id == profile.selectedAvatarId }?.badge ?: "👑"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showNameDialog = true }
                            .padding(end = 6.dp, top = 4.dp, bottom = 4.dp)
                            .testTag("edit_profile_name_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(RoyalVelvetElevated)
                                .border(2.dp, RoyalGold, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(avatarBadge, fontSize = 22.sp)
                        }
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = profile.playerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextLight,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = "Edit Name",
                                    tint = RoyalGold,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${profile.coins}", style = MaterialTheme.typography.labelLarge, color = RoyalGold)
                                Spacer(Modifier.width(10.dp))
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("${profile.trophies}", style = MaterialTheme.typography.labelLarge, color = EmeraldAccent)
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box {
                            IconButton(
                                onClick = onOpenDailyRewards,
                                modifier = Modifier.testTag("daily_rewards_button")
                            ) {
                                Icon(
                                    Icons.Filled.CardGiftcard,
                                    contentDescription = "Daily Rewards",
                                    tint = if (canClaimDaily) RoyalGoldBright else TextMuted
                                )
                            }
                            if (canClaimDaily) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(RubyAccent)
                                        .align(Alignment.TopEnd)
                                )
                            }
                        }

                        IconButton(
                            onClick = onToggleMuteAll,
                            modifier = Modifier.testTag("quick_mute_button")
                        ) {
                            Icon(
                                imageVector = if (audioSettings.isMutedAll) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (audioSettings.isMutedAll) "Unmute All" else "Mute All",
                                tint = if (audioSettings.isMutedAll) RubyAccent else TextLight
                            )
                        }

                        IconButton(
                            onClick = onOpenAudioSettings,
                            modifier = Modifier.testTag("audio_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Audio Settings", tint = TextLight)
                        }
                    }
                }
            }

            // 2. Hero Banner + Title
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = RoyalVelvet),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, RoyalGoldDeep, RoundedCornerShape(24.dp))
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(168.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_royal_banner_1797096811780),
                            contentDescription = "Nirmal Ludo King Royal Table",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color(0x220B1124), Color(0xCC0B1124))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Text(
                                text = "NIRMAL LUDO KING",
                                style = MaterialTheme.typography.displaySmall,
                                color = RoyalGoldBright
                            )
                            Text(
                                text = "2 to 6 Players • Balanced Star & Cross Boards",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextLight
                            )
                        }
                    }
                }
            }

            // 3. Prominent QUICK PLAY CTA
            item {
                Button(
                    onClick = onQuickPlayClick,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalGold,
                        contentColor = RoyalNavyDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                        .testTag("quick_play_button")
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "QUICK PLAY",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        color = RoyalNavyDeep.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "2–6P • Instant",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // 4. Player Count Selection (2, 3, 4, 5, 6 Players) + Custom Match Builder
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = RoyalVelvet),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Select Players (2–6)",
                                style = MaterialTheme.typography.titleLarge,
                                color = RoyalGold,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                color = RoyalNavyDeep,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (lobbyState.playerCount >= 5) "${lobbyState.playerCount}-Arm Star Board" else "Classic Cross Board",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldAccent,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("board_layout_badge")
                                )
                            }
                        }

                        // Dedicated Player Selection Buttons: 2 Players .. 6 Players
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (2..6).forEach { count ->
                                val selected = lobbyState.playerCount == count
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectPlayerCount(count) },
                                    label = {
                                        Text(
                                            text = "$count Players",
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RoyalGold,
                                        selectedLabelColor = RoyalNavyDeep,
                                        containerColor = RoyalNavy,
                                        labelColor = TextLight
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("player_count_$count")
                                )
                            }
                        }

                        // Match Timer Preference (5 Min, 10 Min, 15 Min, Classic)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(18.dp))
                            MatchDurationPreference.entries.forEach { pref ->
                                val selected = lobbyState.duration == pref
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectDuration(pref) },
                                    label = { Text(pref.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RoyalVelvetElevated,
                                        selectedLabelColor = RoyalGoldBright,
                                        containerColor = RoyalNavy,
                                        labelColor = TextMuted
                                    ),
                                    modifier = Modifier.testTag("duration_${pref.name}")
                                )
                            }
                        }

                        // Seat List: Human vs Computer combinations
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            lobbyState.slots.forEach { slot ->
                                Surface(
                                    color = RoyalNavy,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .clip(CircleShape)
                                                    .background(slot.color.primary)
                                                    .border(1.5.dp, Color.White, CircleShape)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = slot.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = TextLight
                                                )
                                                Text(
                                                    text = "${slot.color.displayName} • 4 Tokens",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextMuted
                                                )
                                            }
                                        }

                                        FilterChip(
                                            selected = slot.control == PlayerControl.HUMAN,
                                            onClick = { onToggleSeatControl(slot.seatIndex) },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (slot.control == PlayerControl.HUMAN) Icons.Filled.Person else Icons.Filled.SmartToy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = {
                                                Text(if (slot.control == PlayerControl.HUMAN) "Human" else "Computer")
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = EmeraldAccent.copy(alpha = 0.22f),
                                                selectedLabelColor = EmeraldAccent,
                                                selectedLeadingIconColor = EmeraldAccent,
                                                containerColor = RoyalVelvetElevated,
                                                labelColor = TextMuted
                                            ),
                                            modifier = Modifier.testTag("seat_toggle_${slot.seatIndex}")
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = onStartCustomMatch,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldAccent,
                                contentColor = RoyalNavyDeep
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("start_custom_match_button")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Start ${lobbyState.playerCount}-Player Match",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 5. Compact Match Stats Strip
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = RoyalVelvet),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatBadge("Matches", "${profile.matchesPlayed}")
                        StatBadge("Wins", "${profile.matchesWon}")
                        StatBadge("Win %", "${profile.winRatePercent}%")
                        StatBadge("Captures", "${profile.totalCaptures}")
                        StatBadge("Best Streak", "${profile.bestWinStreak}")
                    }
                }
            }
        }
    }

    if (showNameDialog) {
        var draft by remember(profile.playerName) { mutableStateOf(profile.playerName) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = RoyalNavy,
            title = { Text("Your Royal Name", color = RoyalGold) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 18) draft = it },
                    label = { Text("Player Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfileName(draft)
                        showNameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNameDialog = false }) {
                    Text("Cancel", color = TextMuted)
                }
            }
        )
    }
}

@Composable
private fun StatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = RoyalGold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

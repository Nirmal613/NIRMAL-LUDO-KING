package com.example.ludo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ludo.data.LeaderboardEntryEntity
import com.example.ludo.data.MatchHistoryEntity
import com.example.ludo.data.PlayerProfileEntity
import com.example.ludo.engine.AvatarOption
import com.example.ludo.engine.DiceSkin
import com.example.ludo.engine.TokenSkin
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
fun RoyalVaultScreen(
    profile: PlayerProfileEntity,
    onSelectOrBuyDice: (DiceSkin) -> Unit,
    onSelectOrBuyToken: (TokenSkin) -> Unit,
    onSelectOrBuyAvatar: (AvatarOption) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Dice Skins", "Token Skins", "Avatars")

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RoyalNavyDeep, RoyalNavy, RoyalNavyDeep))),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Royal Vault", style = MaterialTheme.typography.headlineMedium, color = RoyalGold)
                Surface(color = RoyalVelvet, shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.MonetizationOn, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("${profile.coins}", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = RoyalVelvet,
                contentColor = RoyalGold
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title) },
                        modifier = Modifier.testTag("vault_tab_$idx")
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                when (selectedTab) {
                    0 -> {
                        items(DiceSkin.entries.size) { idx ->
                            val skin = DiceSkin.entries[idx]
                            val unlocked = skin.id in profile.unlockedDiceSkins
                            val equipped = profile.selectedDiceSkinId == skin.id
                            VaultItemCard(
                                badge = "🎲",
                                title = skin.title,
                                subtitle = skin.subtitle,
                                cost = skin.cost,
                                unlocked = unlocked,
                                equipped = equipped,
                                tag = "dice_skin_${skin.id}",
                                onClick = { onSelectOrBuyDice(skin) }
                            )
                        }
                    }
                    1 -> {
                        items(TokenSkin.entries.size) { idx ->
                            val skin = TokenSkin.entries[idx]
                            val unlocked = skin.id in profile.unlockedTokenSkins
                            val equipped = profile.selectedTokenSkinId == skin.id
                            VaultItemCard(
                                badge = "♟️",
                                title = skin.title,
                                subtitle = skin.subtitle,
                                cost = skin.cost,
                                unlocked = unlocked,
                                equipped = equipped,
                                tag = "token_skin_${skin.id}",
                                onClick = { onSelectOrBuyToken(skin) }
                            )
                        }
                    }
                    else -> {
                        items(AvatarOption.entries.size) { idx ->
                            val avatar = AvatarOption.entries[idx]
                            val unlocked = avatar.id in profile.unlockedAvatars
                            val equipped = profile.selectedAvatarId == avatar.id
                            VaultItemCard(
                                badge = avatar.badge,
                                title = avatar.title,
                                subtitle = "Royal Player Emblem",
                                cost = avatar.cost,
                                unlocked = unlocked,
                                equipped = equipped,
                                tag = "avatar_option_${avatar.id}",
                                onClick = { onSelectOrBuyAvatar(avatar) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultItemCard(
    badge: String,
    title: String,
    subtitle: String,
    cost: Int,
    unlocked: Boolean,
    equipped: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RoyalVelvet),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (equipped) 2.dp else 1.dp,
                color = if (equipped) RoyalGold else RoyalVelvetElevated,
                shape = RoundedCornerShape(18.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(RoyalNavyDeep),
                    contentAlignment = Alignment.Center
                ) {
                    Text(badge, fontSize = 24.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = TextLight)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                }
            }

            Button(
                onClick = onClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        equipped -> EmeraldAccent
                        unlocked -> RoyalVelvetElevated
                        else -> RoyalGold
                    },
                    contentColor = if (equipped || !unlocked) RoyalNavyDeep else TextLight
                ),
                modifier = Modifier
                    .height(44.dp)
                    .testTag(tag)
            ) {
                when {
                    equipped -> {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Equipped", fontWeight = FontWeight.Bold)
                    }
                    unlocked -> Text("Equip")
                    else -> Text("🪙 $cost", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun LeaderboardAndStatsScreen(
    profile: PlayerProfileEntity,
    leaderboard: List<LeaderboardEntryEntity>,
    history: List<MatchHistoryEntity>,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RoyalNavyDeep, RoyalNavy, RoyalNavyDeep))),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Royal Leaderboard", style = MaterialTheme.typography.headlineMedium, color = RoyalGold)
            }

            itemsIndexed(leaderboard) { index, entry ->
                val avatarBadge = AvatarOption.entries.firstOrNull { it.id == entry.avatarId }?.badge ?: "👑"
                Surface(
                    color = if (entry.isSelf) RoyalVelvetElevated else RoyalVelvet,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (entry.isSelf) 1.5.dp else 0.dp,
                            color = if (entry.isSelf) RoyalGold else RoyalVelvet,
                            shape = RoundedCornerShape(16.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "#${index + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (index < 3) RoyalGold else TextMuted
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(avatarBadge, fontSize = 22.sp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (entry.isSelf) "${entry.displayName} (You)" else entry.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextLight
                                )
                                Text(
                                    text = "${entry.wins} Wins • ${entry.coins} Coins",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${entry.trophies}", style = MaterialTheme.typography.titleMedium, color = RoyalGold)
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(4.dp))
                Text("Match Statistics", style = MaterialTheme.typography.titleLarge, color = RoyalGold)
                Spacer(Modifier.height(6.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = RoyalVelvet),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatLine("Matches Played", "${profile.matchesPlayed}")
                        StatLine("Matches Won", "${profile.matchesWon} (${profile.winRatePercent}%)")
                        StatLine("Total Captures", "${profile.totalCaptures}")
                        StatLine("Tokens Entered Home", "${profile.tokensHomed}")
                        StatLine("Sixes Rolled", "${profile.sixesRolled}")
                        StatLine("Best Win Streak", "${profile.bestWinStreak}")
                    }
                }
            }

            item {
                Text("Recent Matches", style = MaterialTheme.typography.titleLarge, color = RoyalGold)
            }

            if (history.isEmpty()) {
                item {
                    Surface(color = RoyalVelvet, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Play your first match to see your match history here!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(history.size) { idx ->
                    val m = history[idx]
                    Surface(color = RoyalVelvet, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${m.playerCount}P (${m.durationLabel}) • Winner: ${m.winnerName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextLight
                                )
                                Text(
                                    text = if (m.humanWon) "Victory • ${m.capturesMade} Captures" else "Finished • ${m.capturesMade} Captures",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (m.humanWon) EmeraldAccent else TextMuted
                                )
                            }
                            Text(
                                text = "+${m.coinsEarned} 🪙",
                                style = MaterialTheme.typography.labelLarge,
                                color = RoyalGold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = TextMuted)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = TextLight)
    }
}

@Composable
fun DailyRewardsDialog(
    profile: PlayerProfileEntity,
    canClaim: Boolean,
    onClaim: () -> Unit,
    onDismiss: () -> Unit
) {
    val rewards = listOf(100, 150, 225, 300, 400, 550, 1000)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = RoyalNavy,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, RoyalGold, RoundedCornerShape(24.dp))
                .testTag("daily_rewards_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(40.dp))
                Text("Daily Royal Rewards", style = MaterialTheme.typography.headlineMedium, color = RoyalGold)
                Text(
                    text = "Current Streak: Day ${profile.dailyStreakDay}/7",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    rewards.forEachIndexed { idx, amount ->
                        val dayNum = idx + 1
                        val claimed = dayNum <= profile.dailyStreakDay
                        Surface(
                            color = if (claimed) EmeraldAccent.copy(alpha = 0.2f) else RoyalVelvet,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Day $dayNum", style = MaterialTheme.typography.labelLarge, color = TextLight)
                                Text(
                                    text = if (claimed) "Claimed ✓" else "+$amount Coins 🪙",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (claimed) EmeraldAccent else RoyalGold
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = onClaim,
                    enabled = canClaim,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = RoyalGold,
                        contentColor = RoyalNavyDeep,
                        disabledContainerColor = RoyalVelvetElevated,
                        disabledContentColor = TextMuted
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("claim_daily_reward_button")
                ) {
                    Text(if (canClaim) "Claim Today's Coins" else "Already Claimed Today", fontWeight = FontWeight.Bold)
                }

                TextButton(onClick = onDismiss) {
                    Text("Close", color = TextMuted)
                }
            }
        }
    }
}

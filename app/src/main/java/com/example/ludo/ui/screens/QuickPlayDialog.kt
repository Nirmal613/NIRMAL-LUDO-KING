package com.example.ludo.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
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
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Bolt, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("QUICK PLAY", style = MaterialTheme.typography.headlineMedium, color = RoyalGold)
                }

                when (state.phase) {
                    QuickPlayPhase.CONFIG -> {
                        Text(
                            text = "Choose player count & match timer for instant matchmaking.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )

                        Text("Players", style = MaterialTheme.typography.labelLarge, color = TextLight, modifier = Modifier.align(Alignment.Start))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (2..6).forEach { count ->
                                val selected = state.playerCount == count
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectPlayerCount(count) },
                                    label = { Text("${count}P") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = RoyalGold,
                                        selectedLabelColor = RoyalNavyDeep,
                                        containerColor = RoyalVelvet,
                                        labelColor = TextLight
                                    ),
                                    modifier = Modifier.testTag("quick_play_count_$count")
                                )
                            }
                        }

                        Text("Match Duration", style = MaterialTheme.typography.labelLarge, color = TextLight, modifier = Modifier.align(Alignment.Start))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MatchDurationPreference.entries.forEach { pref ->
                                val selected = state.duration == pref
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectDuration(pref) },
                                    label = { Text(pref.label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldAccent,
                                        selectedLabelColor = RoyalNavyDeep,
                                        containerColor = RoyalVelvet,
                                        labelColor = TextLight
                                    ),
                                    modifier = Modifier.testTag("quick_play_duration_${pref.name}")
                                )
                            }
                        }

                        Button(
                            onClick = onStartSearch,
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("quick_play_find_match_button")
                        ) {
                            Text("Find Players Now", fontWeight = FontWeight.Bold)
                        }
                    }

                    QuickPlayPhase.SEARCHING -> {
                        Spacer(Modifier.height(8.dp))
                        CircularProgressIndicator(color = RoyalGold, modifier = Modifier.size(48.dp))
                        Text(
                            text = "Searching ${state.playerCount}-Player Arena (${state.duration.label})...",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextLight,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Looking for available online players",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }

                    QuickPlayPhase.ONLINE_UNAVAILABLE -> {
                        Icon(
                            Icons.Filled.CloudOff,
                            contentDescription = "Online Matchmaking Unavailable",
                            tint = RoyalGold,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Online Players Unavailable",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextLight
                        )
                        Text(
                            text = "Live online rooms require cloud sync, which is currently disabled. Start immediately with ${state.playerCount - 1} smart computer opponents!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onPlayWithAi,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = RoyalNavyDeep),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("quick_play_start_ai_button")
                        ) {
                            Icon(Icons.Filled.SmartToy, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Play vs ${state.playerCount - 1} Computer Opponents", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onStartSearch,
                            modifier = Modifier.fillMaxWidth().height(46.dp)
                        ) {
                            Text("Retry Online Search", color = TextLight)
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

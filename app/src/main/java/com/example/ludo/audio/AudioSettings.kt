
package com.example.ludo.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ludo.audio.AudioSettings
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalVelvet
import com.example.ui.theme.RubyAccent
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMuted

@Composable
fun AudioSettingsDialog(
    settings: AudioSettings,
    onUpdateSettings: ((AudioSettings) -> AudioSettings) -> Unit,
    onToggleMuteAll: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = RoyalNavy,
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("audio_settings_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Audio & Haptics",
                        style = MaterialTheme.typography.headlineMedium,
                        color = RoyalGold
                    )

                    Button(
                        onClick = onToggleMuteAll,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (settings.isMutedAll) {
                                RubyAccent
                            } else {
                                RoyalVelvet
                            },
                            contentColor = TextLight
                        ),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("mute_all_button")
                    ) {
                        Icon(
                            imageVector = if (settings.isMutedAll) {
                                Icons.AutoMirrored.Filled.VolumeOff
                            } else {
                                Icons.AutoMirrored.Filled.VolumeUp
                            },
                            contentDescription = "Mute All"
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (settings.isMutedAll) "Muted" else "Mute All"
                        )
                    }
                }

                AudioSliderCategory(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    title = "Master Volume",
                    volume = settings.masterVolume,
                    enabled = settings.masterEnabled && !settings.isMutedAll,
                    switchTag = "switch_master_audio",
                    sliderTag = "slider_master_audio",
                    onToggle = { checked ->
                        onUpdateSettings {
                            it.copy(
                                masterEnabled = checked,
                                isMutedAll = false
                            )
                        }
                    },
                    onVolumeChange = { value ->
                        onUpdateSettings {
                            it.copy(
                                masterVolume = value,
                                isMutedAll = false
                            )
                        }
                    }
                )

                AudioSliderCategory(
                    icon = Icons.Filled.MusicNote,
                    title = "Background Music",
                    volume = settings.musicVolume,
                    enabled = settings.musicEnabled && !settings.isMutedAll,
                    switchTag = "switch_music_audio",
                    sliderTag = "slider_music_audio",
                    onToggle = { checked ->
                        onUpdateSettings {
                            it.copy(musicEnabled = checked)
                        }
                    },
                    onVolumeChange = { value ->
                        onUpdateSettings {
                            it.copy(musicVolume = value)
                        }
                    }
                )

                AudioSliderCategory(
                    icon = Icons.Filled.NotificationsActive,
                    title = "Sound Effects",
                    volume = settings.sfxVolume,
                    enabled = settings.sfxEnabled && !settings.isMutedAll,
                    switchTag = "switch_sfx_audio",
                    sliderTag = "slider_sfx_audio",
                    onToggle = { checked ->
                        onUpdateSettings {
                            it.copy(sfxEnabled = checked)
                        }
                    },
                    onVolumeChange = { value ->
                        onUpdateSettings {
                            it.copy(sfxVolume = value)
                        }
                    }
                )

                AudioSliderCategory(
                    icon = Icons.Filled.RecordVoiceOver,
                    title = "Voice Announcements",
                    volume = settings.voiceVolume,
                    enabled = settings.voiceEnabled && !settings.isMutedAll,
                    switchTag = "switch_voice_audio",
                    sliderTag = "slider_voice_audio",
                    onToggle = { checked ->
                        onUpdateSettings {
                            it.copy(voiceEnabled = checked)
                        }
                    },
                    onVolumeChange = { value ->
                        onUpdateSettings {
                            it.copy(voiceVolume = value)
                        }
                    }
                )

                Surface(
                    color = RoyalVelvet,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Voice Language / आवाज़ की भाषा",
                            color = TextLight,
                            style = MaterialTheme.typography.titleMedium
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(voiceLanguage = "hi-IN")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (
                                        settings.voiceLanguage == "hi-IN"
                                    ) RoyalGold else RoyalNavyDeep,
                                    contentColor = if (
                                        settings.voiceLanguage == "hi-IN"
                                    ) RoyalNavyDeep else TextLight
                                )
                            ) {
                                Text("हिन्दी")
                            }

                            Button(
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(voiceLanguage = "en-IN")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (
                                        settings.voiceLanguage == "en-IN"
                                    ) RoyalGold else RoyalNavyDeep,
                                    contentColor = if (
                                        settings.voiceLanguage == "en-IN"
                                    ) RoyalNavyDeep else TextLight
                                )
                            ) {
                                Text("English")
                            }
                        }
                    }
                }

                AudioToggleRow(
                    icon = Icons.Filled.Timer,
                    title = "Countdown & Timer Sounds",
                    checked = settings.timerSoundsEnabled && !settings.isMutedAll,
                    switchTag = "switch_timer_audio",
                    onCheckedChange = { checked ->
                        onUpdateSettings {
                            it.copy(timerSoundsEnabled = checked)
                        }
                    }
                )

                AudioToggleRow(
                    icon = Icons.Filled.Vibration,
                    title = "Vibration Feedback",
                    checked = settings.vibrationEnabled,
                    switchTag = "switch_vibration",
                    onCheckedChange = { checked ->
                        onUpdateSettings {
                            it.copy(vibrationEnabled = checked)
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag(
                            "close_audio_settings_button"
                        )
                    ) {
                        Text(
                            "Done",
                            color = RoyalGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioSliderCategory(
    icon: ImageVector,
    title: String,
    volume: Float,
    enabled: Boolean,
    switchTag: String,
    sliderTag: String,
    onToggle: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    Surface(
        color = RoyalVelvet,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = 14.dp,
                vertical = 10.dp
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = RoyalGold
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextLight
                    )
                }

                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = RoyalNavyDeep,
                        checkedTrackColor = RoyalGold
                    ),
                    modifier = Modifier.testTag(switchTag)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Slider(
                    value = volume,
                    onValueChange = onVolumeChange,
                    enabled = enabled,
                    colors = SliderDefaults.colors(
                        thumbColor = RoyalGold,
                        activeTrackColor = RoyalGold,
                        inactiveTrackColor = RoyalNavyDeep
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag(sliderTag)
                )

                Spacer(Modifier.width(8.dp))

                Text(
                    text = "${(volume * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
private fun AudioToggleRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    switchTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = RoyalVelvet,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = RoyalGold
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextLight
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = RoyalNavyDeep,
                    checkedTrackColor = RoyalGold
                ),
                modifier = Modifier.testTag(switchTag)
            )
        }
    }
}

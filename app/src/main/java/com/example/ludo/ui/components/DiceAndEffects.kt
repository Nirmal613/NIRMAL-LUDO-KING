package com.example.ludo.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ludo.engine.DiceSkin
import com.example.ludo.engine.LudoGameState
import com.example.ludo.engine.PlayerColor
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.RoyalGold
import com.example.ui.theme.RoyalGoldDeep
import com.example.ui.theme.RoyalNavy
import com.example.ui.theme.RoyalNavyDeep
import com.example.ui.theme.RoyalVelvet
import com.example.ui.theme.TextLight
import com.example.ui.theme.TextMuted
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun AnimatedRoyalDice(
    value: Int,
    isRolling: Boolean,
    rollNonce: Int,
    skin: DiceSkin,
    accentColor: PlayerColor,
    enabled: Boolean,
    sizeDp: Dp = 68.dp,
    onRollClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotationZ = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val tiltX = remember { Animatable(0f) }

    LaunchedEffect(rollNonce, isRolling) {
        if (isRolling) {
            rotationZ.snapTo(0f)
            scale.animateTo(1.26f, tween(140))
            rotationZ.animateTo(720f, tween(400, easing = LinearEasing))
        } else if (rollNonce > 0) {
            // Squash and bounce on landing
            tiltX.snapTo(18f)
            scale.animateTo(0.86f, tween(70))
            scale.animateTo(1.06f, tween(90))
            scale.animateTo(1.0f, tween(100))
            tiltX.animateTo(0f, tween(140))
        }
    }

    val displayedValue = if (isRolling) ((rollNonce + 2) % 6) + 1 else value

    val (bodyColor, borderColor, pipColor) = when (skin) {
        DiceSkin.CLASSIC_IVORY -> Triple(Color(0xFFFAF5E8), accentColor.primary, Color(0xFF1A2238))
        DiceSkin.ROYAL_GOLD -> Triple(Color(0xFFF5C451), Color(0xFFFFF1C1), Color(0xFF7B1113))
        DiceSkin.EMERALD_JADE -> Triple(Color(0xFF167A5B), Color(0xFF8FFFD7), Color(0xFFFFF8E1))
        DiceSkin.OBSIDIAN_NEON -> Triple(Color(0xFF13192B), Color(0xFF3DA5FF), Color(0xFF3DA5FF))
        DiceSkin.RUBY_CRYSTAL -> Triple(Color(0xFF9E1B32), RoyalGold, RoyalGold)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizeDp)
            .graphicsLayer {
                this.rotationZ = rotationZ.value
                this.scaleX = scale.value
                this.scaleY = scale.value
                this.rotationX = tiltX.value
            }
            .shadow(if (enabled) 14.dp else 4.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(bodyColor)
            .border(if (enabled) 3.dp else 1.5.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(enabled = enabled) { onRollClick() }
            .testTag("roll_dice_button")
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val w = this.size.width
            val h = this.size.height
            val pipR = w * 0.105f

            val coords = mapOf(
                1 to listOf(0.5f to 0.5f),
                2 to listOf(0.25f to 0.25f, 0.75f to 0.75f),
                3 to listOf(0.25f to 0.25f, 0.5f to 0.5f, 0.75f to 0.75f),
                4 to listOf(0.25f to 0.25f, 0.75f to 0.25f, 0.25f to 0.75f, 0.75f to 0.75f),
                5 to listOf(0.25f to 0.25f, 0.75f to 0.25f, 0.5f to 0.5f, 0.25f to 0.75f, 0.75f to 0.75f),
                6 to listOf(0.25f to 0.22f, 0.75f to 0.22f, 0.25f to 0.5f, 0.75f to 0.5f, 0.25f to 0.78f, 0.75f to 0.78f)
            )
            val points = coords[displayedValue.coerceIn(1, 6)].orEmpty()
            for ((px, py) in points) {
                drawCircle(
                    color = pipColor,
                    radius = pipR,
                    center = Offset(px * w, py * h)
                )
            }
        }
    }
}

private data class ConfettiPiece(
    val xFrac: Float,
    val speed: Float,
    val phase: Float,
    val sizeDp: Float,
    val color: Color
)

@Composable
fun VictoryFireworksOverlay(
    gameState: LudoGameState,
    coinsEarned: Int,
    onRematch: () -> Unit,
    onExitToMenu: () -> Unit
) {
    val winnerSeat = gameState.winnerSeat ?: 0
    val winner = gameState.players[winnerSeat]

    val confetti = remember {
        val palette = listOf(
            RoyalGold, Color(0xFFFF5A5F), Color(0xFF2FD07A),
            Color(0xFF3DA5FF), Color(0xFFCE6BFF), Color.White
        )
        List(54) { idx ->
            val rng = Random(idx * 31 + 7)
            ConfettiPiece(
                xFrac = rng.nextFloat(),
                speed = 0.45f + rng.nextFloat() * 0.75f,
                phase = rng.nextFloat(),
                sizeDp = 6f + rng.nextFloat() * 7f,
                color = palette[idx % palette.size]
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "victory_fx")
    val tick by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "fx_tick"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f))
            .testTag("victory_overlay"),
        contentAlignment = Alignment.Center
    ) {
        // Fireworks + Confetti Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Falling confetti ribbons
            for (c in confetti) {
                val yNorm = ((tick * c.speed + c.phase) % 1f)
                val x = c.xFrac * size.width + sin((yNorm * 10f).toDouble()).toFloat() * 18f
                val y = yNorm * size.height
                drawRoundRect(
                    color = c.color.copy(alpha = 0.9f),
                    topLeft = Offset(x, y),
                    size = Size(c.sizeDp * 1.4f, c.sizeDp * 0.85f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }

            // Dual radial fireworks bursts
            val bursts = listOf(
                Triple(0.22f, 0.22f, RoyalGold),
                Triple(0.78f, 0.24f, Color(0xFF3DA5FF)),
                Triple(0.50f, 0.16f, Color(0xFFFF5A5F))
            )
            bursts.forEachIndexed { bIdx, (bx, by, bColor) ->
                val localT = ((tick + bIdx * 0.33f) % 1f)
                val radius = localT * size.minDimension * 0.24f
                val alpha = (1f - localT).coerceIn(0f, 1f)
                val center = Offset(bx * size.width, by * size.height)
                for (ray in 0 until 14) {
                    val angle = ray * (2.0 * PI / 14.0)
                    val pt = Offset(
                        center.x + radius * cos(angle).toFloat(),
                        center.y + radius * sin(angle).toFloat()
                    )
                    drawCircle(color = bColor.copy(alpha = alpha), radius = 5.5f, center = pt)
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = RoyalNavy),
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .border(2.dp, RoyalGold, RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(RoyalGold, RoyalGoldDeep))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = "Winner Trophy",
                        tint = RoyalNavyDeep,
                        modifier = Modifier.size(36.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "ROYAL VICTORY!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = RoyalGold
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${winner.name} claims the Crown!",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextLight
                )
                if (coinsEarned > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "+$coinsEarned Coins Earned",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldAccent
                    )
                }
                Spacer(Modifier.height(14.dp))

                // Standings podium
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    gameState.rankings.forEachIndexed { rankIdx, seat ->
                        val p = gameState.players[seat]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(RoyalVelvet)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "#${rankIdx + 1}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (rankIdx == 0) RoyalGold else TextMuted
                                )
                                Spacer(Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(p.color.primary)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextLight
                                )
                            }
                            Text(
                                text = "${p.finishedCount(gameState.topology.goalStep)}/4 Home • ${p.capturesMade} Cap",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExitToMenu,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("victory_lobby_button")
                    ) {
                        Text("Lobby", color = TextLight)
                    }
                    Button(
                        onClick = onRematch,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalNavyDeep),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("victory_rematch_button")
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Quick Rematch", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

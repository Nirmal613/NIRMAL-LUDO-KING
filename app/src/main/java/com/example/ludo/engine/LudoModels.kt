package com.example.ludo.engine

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.PlayerBlue
import com.example.ui.theme.PlayerBlueLight
import com.example.ui.theme.PlayerGreen
import com.example.ui.theme.PlayerGreenLight
import com.example.ui.theme.PlayerPurple
import com.example.ui.theme.PlayerPurpleLight
import com.example.ui.theme.PlayerRed
import com.example.ui.theme.PlayerRedLight
import com.example.ui.theme.PlayerTeal
import com.example.ui.theme.PlayerTealLight
import com.example.ui.theme.PlayerYellow
import com.example.ui.theme.PlayerYellowLight

enum class PlayerColor(
    val displayName: String,
    val primary: Color,
    val light: Color
) {
    RED("Crimson Red", PlayerRed, PlayerRedLight),
    GREEN("Emerald Green", PlayerGreen, PlayerGreenLight),
    YELLOW("Royal Gold", PlayerYellow, PlayerYellowLight),
    BLUE("Sapphire Blue", PlayerBlue, PlayerBlueLight),
    PURPLE("Imperial Purple", PlayerPurple, PlayerPurpleLight),
    TEAL("Jade Teal", PlayerTeal, PlayerTealLight)
}

enum class PlayerControl {
    HUMAN,
    AI
}

enum class MatchDurationPreference(val label: String, val minutes: Int?) {
    FIVE_MIN("5 Min", 5),
    TEN_MIN("10 Min", 10),
    FIFTEEN_MIN("15 Min", 15),
    UNLIMITED("Classic", null)
}

enum class DiceSkin(val id: String, val title: String, val subtitle: String, val cost: Int) {
    CLASSIC_IVORY("classic_ivory", "Classic Ivory", "Polished cream bone & ebony pips", 0),
    ROYAL_GOLD("royal_gold", "Royal Gold", "24K brushed gold with crimson pips", 250),
    EMERALD_JADE("emerald_jade", "Emerald Jade", "Translucent jade with champagne pips", 400),
    OBSIDIAN_NEON("obsidian_neon", "Obsidian Neon", "Midnight onyx with electric cyan pips", 600),
    RUBY_CRYSTAL("ruby_crystal", "Ruby Crown", "Faceted ruby die with gold pips", 850)
}

enum class TokenSkin(val id: String, val title: String, val subtitle: String, val cost: Int) {
    CLASSIC_PAWN("classic_pawn", "Classic Pawn", "Glossy sculpted tournament piece", 0),
    CROWNED_KING("crowned_king", "Royal Crown", "Crowned crest with golden rim", 300),
    GEM_ORB("gem_orb", "Gemstone Orb", "Faceted jewel core & halo", 450),
    STAR_SHIELD("star_shield", "Star Guardian", "8-point royal star medallion", 650),
    IMPERIAL_LOTUS("imperial_lotus", "Imperial Lotus", "Ornate lotus emblem token", 900)
}

enum class AvatarOption(val id: String, val title: String, val badge: String, val cost: Int) {
    KING("king", "Maharaja", "👑", 0),
    QUEEN("queen", "Empress", "👸", 0),
    KNIGHT("knight", "Royal Knight", "🛡️", 0),
    TIGER("tiger", "Bengal Tiger", "🐯", 150),
    PHOENIX("phoenix", "Solar Phoenix", "🦅", 250),
    DRAGON("dragon", "Jade Dragon", "🐉", 350),
    WIZARD("wizard", "Grand Sage", "🧙", 450),
    DIAMOND("diamond", "Crown Ace", "💎", 500)
}

data class PlayerSetupSlot(
    val seatIndex: Int,
    val color: PlayerColor,
    val name: String,
    val control: PlayerControl,
    val avatarId: String
)

data class ChatBubble(
    val message: String,
    val timestampMs: Long
)

data class TokenState(
    val tokenIndex: Int,
    val progress: Int = -1 // -1 = yard, 0..lastOuterStep = main track, >lastOuterStep..goalStep-1 = home stretch, goalStep = finished
) {
    val isInYard: Boolean get() = progress == -1
}

data class PlayerState(
    val seatIndex: Int,
    val armIndex: Int,
    val color: PlayerColor,
    val name: String,
    val control: PlayerControl,
    val avatarId: String,
    val tokens: List<TokenState>,
    val finishedRank: Int? = null,
    val capturesMade: Int = 0,
    val sixesRolled: Int = 0,
    val activeChat: ChatBubble? = null
) {
    fun finishedCount(goalStep: Int): Int = tokens.count { it.progress >= goalStep }
    fun totalProgress(goalStep: Int): Int = tokens.sumOf { if (it.progress < 0) 0 else it.progress.coerceAtMost(goalStep) }
}

enum class TurnPhase {
    WAITING_FOR_ROLL,
    ROLLING_DICE,
    SELECTING_TOKEN,
    ANIMATING_MOVE,
    GAME_OVER
}

data class GameConfig(
    val playerCount: Int,
    val slots: List<PlayerSetupSlot>,
    val duration: MatchDurationPreference,
    val isQuickPlay: Boolean
)

data class LudoGameState(
    val playerCount: Int,
    val topology: BoardTopology,
    val players: List<PlayerState>,
    val currentTurnSeat: Int = 0,
    val turnPhase: TurnPhase = TurnPhase.WAITING_FOR_ROLL,
    val currentDiceValue: Int = 6,
    val consecutiveSixes: Int = 0,
    val movableTokenIndices: List<Int> = emptyList(),
    val statusBanner: String = "Tap the dice to roll!",
    val durationPreference: MatchDurationPreference = MatchDurationPreference.UNLIMITED,
    val remainingSeconds: Int? = null,
    val isQuickPlay: Boolean = false,
    val winnerSeat: Int? = null,
    val rankings: List<Int> = emptyList(), // ordered seatIndices from 1st to last
    val totalTurns: Int = 0
) {
    val currentPlayer: PlayerState get() = players[currentTurnSeat]
}

sealed interface LudoEvent {
    data class DiceRolled(val seat: Int, val value: Int) : LudoEvent
    data class TokenMoved(val seat: Int, val tokenIndex: Int, val fromProgress: Int, val toProgress: Int) : LudoEvent
    data class TokenCaptured(val attackerSeat: Int, val victimSeat: Int, val victimTokenIndex: Int) : LudoEvent
    data class TokenEnteredHome(val seat: Int, val tokenIndex: Int) : LudoEvent
    data class TripleSixForfeit(val seat: Int) : LudoEvent
    data class TurnChanged(val newSeat: Int, val playerName: String, val isHuman: Boolean) : LudoEvent
    data class MatchFinished(val winnerSeat: Int, val winnerName: String, val humanWon: Boolean) : LudoEvent
}

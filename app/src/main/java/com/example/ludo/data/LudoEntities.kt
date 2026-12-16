package com.example.ludo.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.ludo.engine.AvatarOption
import com.example.ludo.engine.DiceSkin
import com.example.ludo.engine.TokenSkin

@Entity(tableName = "player_profile")
data class PlayerProfileEntity(
    @PrimaryKey val id: Int = 1,
    val playerName: String = "Nirmal",
    val coins: Int = 500,
    val trophies: Int = 100,
    val matchesPlayed: Int = 0,
    val matchesWon: Int = 0,
    val totalCaptures: Int = 0,
    val tokensHomed: Int = 0,
    val sixesRolled: Int = 0,
    val currentWinStreak: Int = 0,
    val bestWinStreak: Int = 0,
    val selectedDiceSkinId: String = DiceSkin.CLASSIC_IVORY.id,
    val selectedTokenSkinId: String = TokenSkin.CLASSIC_PAWN.id,
    val selectedAvatarId: String = AvatarOption.KING.id,
    val unlockedDiceSkinsCsv: String = DiceSkin.CLASSIC_IVORY.id,
    val unlockedTokenSkinsCsv: String = TokenSkin.CLASSIC_PAWN.id,
    val unlockedAvatarsCsv: String = "${AvatarOption.KING.id},${AvatarOption.QUEEN.id},${AvatarOption.KNIGHT.id}",
    val dailyStreakDay: Int = 0,
    val lastDailyClaimEpochDay: Long = -1L
) {
    val unlockedDiceSkins: Set<String>
        get() = unlockedDiceSkinsCsv.split(",").filter { it.isNotBlank() }.toSet()

    val unlockedTokenSkins: Set<String>
        get() = unlockedTokenSkinsCsv.split(",").filter { it.isNotBlank() }.toSet()

    val unlockedAvatars: Set<String>
        get() = unlockedAvatarsCsv.split(",").filter { it.isNotBlank() }.toSet()

    val winRatePercent: Int
        get() = if (matchesPlayed == 0) 0 else ((matchesWon * 100f) / matchesPlayed).toInt()
}

@Entity(tableName = "match_history")
data class MatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playerCount: Int,
    val durationLabel: String,
    val winnerName: String,
    val humanWon: Boolean,
    val coinsEarned: Int,
    val capturesMade: Int,
    val playedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "leaderboard_entries")
data class LeaderboardEntryEntity(
    @PrimaryKey val entryId: String,
    val displayName: String,
    val avatarId: String,
    val trophies: Int,
    val wins: Int,
    val coins: Int,
    val isSelf: Boolean = false
)

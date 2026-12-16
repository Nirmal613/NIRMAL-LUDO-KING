
package com.example.ludo.data

import com.example.ludo.engine.AvatarOption
import com.example.ludo.engine.DiceSkin
import com.example.ludo.engine.TokenSkin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PlayerProgressRepository(private val dao: LudoDao) {

    companion object {
        const val FIRST_PLAYER_NAME = "Nirmal Gupta"
    }

    val profileFlow: Flow<PlayerProfileEntity> =
        dao.observeProfile().map {
            it ?: PlayerProfileEntity(playerName = FIRST_PLAYER_NAME)
        }

    val matchHistoryFlow: Flow<List<MatchHistoryEntity>> =
        dao.observeMatchHistory()

    val leaderboardFlow: Flow<List<LeaderboardEntryEntity>> =
        dao.observeLeaderboard()

    suspend fun ensureInitialized() {
        val existing = dao.getProfileOnce()

        // Existing profile ka baaki data safe rakhkar sirf naam lock karein.
        val profile = when {
            existing == null -> {
                PlayerProfileEntity(playerName = FIRST_PLAYER_NAME)
                    .also { dao.upsertProfile(it) }
            }

            existing.playerName != FIRST_PLAYER_NAME -> {
                existing.copy(playerName = FIRST_PLAYER_NAME)
                    .also { dao.upsertProfile(it) }
            }

            else -> existing
        }

        val seededRivals = listOf(
            LeaderboardEntryEntity(
                "rival_1", "Maharaja Arjun",
                AvatarOption.DRAGON.id, 940, 42, 4850, false
            ),
            LeaderboardEntryEntity(
                "rival_2", "Queen Meera",
                AvatarOption.PHOENIX.id, 780, 35, 3920, false
            ),
            LeaderboardEntryEntity(
                "rival_3", "Duke Vikram",
                AvatarOption.TIGER.id, 620, 27, 3100, false
            ),
            LeaderboardEntryEntity(
                "rival_4", "Empress Priya",
                AvatarOption.DIAMOND.id, 470, 21, 2400, false
            ),
            LeaderboardEntryEntity(
                "rival_5", "Prince Kabir",
                AvatarOption.WIZARD.id, 310, 14, 1750, false
            ),
            LeaderboardEntryEntity(
                "rival_6", "Baroness Zoya",
                AvatarOption.KNIGHT.id, 180, 8, 980, false
            ),
            LeaderboardEntryEntity(
                entryId = "player_self",
                displayName = FIRST_PLAYER_NAME,
                avatarId = profile.selectedAvatarId,
                trophies = profile.trophies,
                wins = profile.matchesWon,
                coins = profile.coins,
                isSelf = true
            )
        )

        dao.upsertLeaderboardEntries(seededRivals)
    }

    // First player's name is permanently locked.
    suspend fun updatePlayerName(newName: String) {
        ensureInitialized()
    }

    suspend fun selectOrBuyDiceSkin(skin: DiceSkin): Boolean {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity(
            playerName = FIRST_PLAYER_NAME
        )
        val unlocked = current.unlockedDiceSkins

        return if (skin.id in unlocked) {
            dao.upsertProfile(current.copy(selectedDiceSkinId = skin.id))
            true
        } else if (current.coins >= skin.cost) {
            val updated = current.copy(
                coins = current.coins - skin.cost,
                selectedDiceSkinId = skin.id,
                unlockedDiceSkinsCsv = (unlocked + skin.id).joinToString(",")
            )
            dao.upsertProfile(updated)
            syncSelfLeaderboard(updated)
            true
        } else {
            false
        }
    }

    suspend fun selectOrBuyTokenSkin(skin: TokenSkin): Boolean {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity(
            playerName = FIRST_PLAYER_NAME
        )
        val unlocked = current.unlockedTokenSkins

        return if (skin.id in unlocked) {
            dao.upsertProfile(current.copy(selectedTokenSkinId = skin.id))
            true
        } else if (current.coins >= skin.cost) {
            val updated = current.copy(
                coins = current.coins - skin.cost,
                selectedTokenSkinId = skin.id,
                unlockedTokenSkinsCsv = (unlocked + skin.id).joinToString(",")
            )
            dao.upsertProfile(updated)
            syncSelfLeaderboard(updated)
            true
        } else {
            false
        }
    }

    suspend fun selectOrBuyAvatar(avatar: AvatarOption): Boolean {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity(
            playerName = FIRST_PLAYER_NAME
        )
        val unlocked = current.unlockedAvatars

        return if (avatar.id in unlocked) {
            val updated = current.copy(selectedAvatarId = avatar.id)
            dao.upsertProfile(updated)
            syncSelfLeaderboard(updated)
            true
        } else if (current.coins >= avatar.cost) {
            val updated = current.copy(
                coins = current.coins - avatar.cost,
                selectedAvatarId = avatar.id,
                unlockedAvatarsCsv = (unlocked + avatar.id).joinToString(",")
            )
            dao.upsertProfile(updated)
            syncSelfLeaderboard(updated)
            true
        } else {
            false
        }
    }

    fun currentEpochDay(): Long =
        System.currentTimeMillis() / 86_400_000L

    fun canClaimDailyReward(
        profile: PlayerProfileEntity,
        todayEpoch: Long = currentEpochDay()
    ): Boolean {
        return profile.lastDailyClaimEpochDay < todayEpoch
    }

    fun dailyRewardCoinsForDay(dayIndexZeroBased: Int): Int {
        val schedule = listOf(100, 150, 225, 300, 400, 550, 1000)
        return schedule[dayIndexZeroBased.coerceIn(0, schedule.lastIndex)]
    }

    suspend fun claimDailyReward(
        todayEpoch: Long = currentEpochDay()
    ): Int {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity(
            playerName = FIRST_PLAYER_NAME
        )

        if (!canClaimDailyReward(current, todayEpoch)) return 0

        val nextDay =
            if (current.lastDailyClaimEpochDay == todayEpoch - 1L) {
                (current.dailyStreakDay % 7) + 1
            } else {
                1
            }

        val reward = dailyRewardCoinsForDay(nextDay - 1)

        val updated = current.copy(
            playerName = FIRST_PLAYER_NAME,
            coins = current.coins + reward,
            dailyStreakDay = nextDay,
            lastDailyClaimEpochDay = todayEpoch
        )

        dao.upsertProfile(updated)
        syncSelfLeaderboard(updated)
        return reward
    }

    suspend fun recordMatchResult(
        playerCount: Int,
        durationLabel: String,
        winnerName: String,
        humanWon: Boolean,
        humanCaptures: Int,
        humanTokensHomed: Int,
        humanSixes: Int
    ): Int {
        val current = dao.getProfileOnce() ?: PlayerProfileEntity(
            playerName = FIRST_PLAYER_NAME
        )

        val baseWinCoins =
            if (humanWon) 120 + (playerCount * 35)
            else 35 + (humanTokensHomed * 10)

        val captureBonus = humanCaptures * 15
        val coinsEarned = baseWinCoins + captureBonus
        val trophyDelta =
            if (humanWon) 35 + (playerCount * 5) else -10

        val nextStreak =
            if (humanWon) current.currentWinStreak + 1 else 0

        val updated = current.copy(
            playerName = FIRST_PLAYER_NAME,
            coins = current.coins + coinsEarned,
            trophies = (current.trophies + trophyDelta).coerceAtLeast(0),
            matchesPlayed = current.matchesPlayed + 1,
            matchesWon = current.matchesWon + if (humanWon) 1 else 0,
            totalCaptures = current.totalCaptures + humanCaptures,
            tokensHomed = current.tokensHomed + humanTokensHomed,
            sixesRolled = current.sixesRolled + humanSixes,
            currentWinStreak = nextStreak,
            bestWinStreak = maxOf(current.bestWinStreak, nextStreak)
        )

        dao.upsertProfile(updated)

        dao.insertMatchHistory(
            MatchHistoryEntity(
                playerCount = playerCount,
                durationLabel = durationLabel,
                winnerName = winnerName,
                humanWon = humanWon,
                coinsEarned = coinsEarned,
                capturesMade = humanCaptures
            )
        )

        syncSelfLeaderboard(updated)
        return coinsEarned
    }

    private suspend fun syncSelfLeaderboard(
        profile: PlayerProfileEntity
    ) {
        dao.upsertLeaderboardEntries(
            listOf(
                LeaderboardEntryEntity(
                    entryId = "player_self",
                    displayName = FIRST_PLAYER_NAME,
                    avatarId = profile.selectedAvatarId,
                    trophies = profile.trophies,
                    wins = profile.matchesWon,
                    coins = profile.coins,
                    isSelf = true
                )
            )
        )
    }
}

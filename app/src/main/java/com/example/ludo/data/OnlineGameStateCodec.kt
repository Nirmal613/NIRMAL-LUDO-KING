package com.example.ludo.data

import com.example.ludo.engine.ChatBubble
import com.example.ludo.engine.LudoGameState
import com.example.ludo.engine.PlayerColor
import com.example.ludo.engine.PlayerControl
import com.example.ludo.engine.PlayerState
import com.example.ludo.engine.TokenState
import com.example.ludo.engine.TurnPhase
import com.example.ludo.engine.MatchDurationPreference

/**
 * Converts LudoGameState to Firestore-safe data and back.
 * Board topology is retained from the locally-created base state.
 */
object OnlineGameStateCodec {

    fun encode(state: LudoGameState): Map<String, Any?> {
        return mapOf(
            "version" to 1,
            "playerCount" to state.playerCount,
            "currentTurnSeat" to state.currentTurnSeat,
            "turnPhase" to state.turnPhase.name,
            "currentDiceValue" to state.currentDiceValue,
            "consecutiveSixes" to state.consecutiveSixes,
            "movableTokenIndices" to state.movableTokenIndices,
            "statusBanner" to state.statusBanner,
            "durationPreference" to state.durationPreference.name,
            "remainingSeconds" to state.remainingSeconds,
            "isQuickPlay" to state.isQuickPlay,
            "winnerSeat" to state.winnerSeat,
            "rankings" to state.rankings,
            "totalTurns" to state.totalTurns,
            "players" to state.players.map { player ->
                mapOf(
                    "seatIndex" to player.seatIndex,
                    "name" to player.name,
                    "control" to player.control.name,
                    "avatarId" to player.avatarId,
                    "color" to player.color.name,
                    "armIndex" to player.armIndex,
                    "tokens" to player.tokens.map { token ->
                        mapOf(
                            "tokenIndex" to token.tokenIndex,
                            "progress" to token.progress
                        )
                    },
                    "finishedRank" to player.finishedRank,
                    "capturesMade" to player.capturesMade,
                    "sixesRolled" to player.sixesRolled,
                    "activeChat" to player.activeChat?.let {
                        mapOf(
                            "message" to it.message,
                            "timestampMs" to it.timestampMs
                        )
                    }
                )
            }
        )
    }

    fun decode(
        data: Map<String, Any?>,
        base: LudoGameState
    ): LudoGameState? {
        return try {
            val remotePlayers = data["players"] as? List<*>
                ?: return null

            val players = remotePlayers.mapIndexed { index, raw ->
                val item = raw as? Map<*, *> ?: return null
                val seat = item.int("seatIndex", index)

                val original = base.players.getOrNull(seat)
                    ?: return null

                val color = item.string("color")
                    ?.let { runCatching { PlayerColor.valueOf(it) }.getOrNull() }
                    ?: original.color

                val control = item.string("control")
                    ?.let { runCatching { PlayerControl.valueOf(it) }.getOrNull() }
                    ?: original.control

                val tokensRaw = item["tokens"] as? List<*>
                    ?: return null

                val tokens = tokensRaw.mapNotNull { tokenRaw ->
                    val token = tokenRaw as? Map<*, *> ?: return@mapNotNull null
                    TokenState(
                        tokenIndex = token.int("tokenIndex", 0),
                        progress = token.int("progress", -1)
                    )
                }

                if (tokens.size != 4) return null

                val chatRaw = item["activeChat"] as? Map<*, *>
                val chat = chatRaw?.let {
                    ChatBubble(
                        message = it.string("message") ?: "",
                        timestampMs = it.long("timestampMs", 0L)
                    )
                }

                PlayerState(
                    seatIndex = seat,
                    armIndex = item.int("armIndex", original.armIndex),
                    color = color,
                    name = item.string("name") ?: original.name,
                    control = control,
                    avatarId = item.string("avatarId") ?: original.avatarId,
                    tokens = tokens,
                    finishedRank = item.nullableInt("finishedRank"),
                    capturesMade = item.int("capturesMade", 0),
                    sixesRolled = item.int("sixesRolled", 0),
                    activeChat = chat
                )
            }.sortedBy { it.seatIndex }

            if (players.size != base.playerCount) return null

            val phase = data.string("turnPhase")
                ?.let { runCatching { TurnPhase.valueOf(it) }.getOrNull() }
                ?: return null

            val duration = data.string("durationPreference")
                ?.let {
                    runCatching {
                        MatchDurationPreference.valueOf(it)
                    }.getOrNull()
                } ?: base.durationPreference

            base.copy(
                playerCount = data.int("playerCount", base.playerCount),
                players = players,
                currentTurnSeat = data.int("currentTurnSeat", 0)
                    .coerceIn(0, players.lastIndex),
                turnPhase = phase,
                currentDiceValue = data.int("currentDiceValue", 6)
                    .coerceIn(1, 6),
                consecutiveSixes = data.int("consecutiveSixes", 0),
                movableTokenIndices =
                    (data["movableTokenIndices"] as? List<*>)
                        ?.mapNotNull { (it as? Number)?.toInt() }
                        ?: emptyList(),
                statusBanner = data.string("statusBanner")
                    ?: base.statusBanner,
                durationPreference = duration,
                remainingSeconds = data.nullableInt("remainingSeconds"),
                isQuickPlay = data.boolean("isQuickPlay", false),
                winnerSeat = data.nullableInt("winnerSeat"),
                rankings = (data["rankings"] as? List<*>)
                    ?.mapNotNull { (it as? Number)?.toInt() }
                    ?: emptyList(),
                totalTurns = data.int("totalTurns", 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun Map<*, *>.string(key: String): String? =
        this[key] as? String

    private fun Map<*, *>.int(
        key: String,
        default: Int
    ): Int = (this[key] as? Number)?.toInt() ?: default

    private fun Map<*, *>.long(
        key: String,
        default: Long
    ): Long = (this[key] as? Number)?.toLong() ?: default

    private fun Map<*, *>.boolean(
        key: String,
        default: Boolean
    ): Boolean = this[key] as? Boolean ?: default

    private fun Map<*, *>.nullableInt(key: String): Int? =
        (this[key] as? Number)?.toInt()
}

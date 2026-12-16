package com.example.ludo.engine

import kotlin.random.Random

object LudoEngine {

    fun defaultSetupSlots(playerCount: Int, humanName: String, humanAvatarId: String): List<PlayerSetupSlot> {
        val colors = PlayerColor.entries.take(playerCount)
        val defaultAiNames = listOf(
            humanName.ifBlank { "You" },
            "Raja Vikram",
            "Queen Aria",
            "Duke Kabir",
            "Prince Zayn",
            "Baroness Maya"
        )
        val defaultAvatars = listOf(
            humanAvatarId,
            AvatarOption.KING.id,
            AvatarOption.QUEEN.id,
            AvatarOption.KNIGHT.id,
            AvatarOption.TIGER.id,
            AvatarOption.PHOENIX.id
        )
        return colors.mapIndexed { index, color ->
            PlayerSetupSlot(
                seatIndex = index,
                color = color,
                name = defaultAiNames[index],
                control = if (index == 0) PlayerControl.HUMAN else PlayerControl.AI,
                avatarId = defaultAvatars[index]
            )
        }
    }

    fun createGame(config: GameConfig): LudoGameState {
        val count = config.playerCount.coerceIn(2, 6)
        val topology = BoardTopology(count)
        val normalizedSlots = if (config.slots.size == count) {
            config.slots
        } else {
            defaultSetupSlots(count, "You", AvatarOption.KING.id)
        }
        val players = normalizedSlots.mapIndexed { idx, slot ->
            PlayerState(
                seatIndex = idx,
                armIndex = topology.activeArms[idx],
                color = slot.color,
                name = slot.name.ifBlank { "Player ${idx + 1}" },
                control = slot.control,
                avatarId = slot.avatarId,
                tokens = (0..3).map { TokenState(tokenIndex = it, progress = -1) }
            )
        }
        val initialSeconds = config.duration.minutes?.times(60)
        return LudoGameState(
            playerCount = count,
            topology = topology,
            players = players,
            currentTurnSeat = 0,
            turnPhase = TurnPhase.WAITING_FOR_ROLL,
            currentDiceValue = 6,
            consecutiveSixes = 0,
            movableTokenIndices = emptyList(),
            statusBanner = "${players[0].name}'s turn — Roll the dice!",
            durationPreference = config.duration,
            remainingSeconds = initialSeconds,
            isQuickPlay = config.isQuickPlay
        )
    }

    fun legalTokenMoves(state: LudoGameState, diceValue: Int): List<Int> {
        val player = state.currentPlayer
        val goal = state.topology.goalStep
        return player.tokens.filter { token ->
            when {
                token.progress == -1 -> diceValue == 6
                token.progress >= goal -> false
                else -> token.progress + diceValue <= goal
            }
        }.map { it.tokenIndex }
    }

    fun rollDiceValue(random: Random = Random.Default): Int = random.nextInt(1, 7)

    fun applyDiceRoll(state: LudoGameState, diceValue: Int): Pair<LudoGameState, List<LudoEvent>> {
        if (state.turnPhase == TurnPhase.GAME_OVER) return state to emptyList()
        val events = mutableListOf<LudoEvent>(LudoEvent.DiceRolled(state.currentTurnSeat, diceValue))
        val current = state.currentPlayer

        val updatedSixesStat = if (diceValue == 6) current.sixesRolled + 1 else current.sixesRolled
        val newConsecutiveSixes = if (diceValue == 6) state.consecutiveSixes + 1 else 0

        // Triple-6 rule: rolling three 6s in a row forfeits turn
        if (newConsecutiveSixes >= 3) {
            events += LudoEvent.TripleSixForfeit(state.currentTurnSeat)
            val playersUpdated = state.players.mapIndexed { idx, p ->
                if (idx == state.currentTurnSeat) p.copy(sixesRolled = updatedSixesStat) else p
            }
            val nextSeat = nextActiveSeat(playersUpdated, state.currentTurnSeat, state.topology.goalStep)
            val nextPlayer = playersUpdated[nextSeat]
            events += LudoEvent.TurnChanged(nextSeat, nextPlayer.name, nextPlayer.control == PlayerControl.HUMAN)
            return state.copy(
                players = playersUpdated,
                currentTurnSeat = nextSeat,
                turnPhase = TurnPhase.WAITING_FOR_ROLL,
                currentDiceValue = diceValue,
                consecutiveSixes = 0,
                movableTokenIndices = emptyList(),
                statusBanner = "Triple 6! ${current.name}'s turn skipped. ${nextPlayer.name}'s turn!",
                totalTurns = state.totalTurns + 1
            ) to events
        }

        val playersUpdated = state.players.mapIndexed { idx, p ->
            if (idx == state.currentTurnSeat) p.copy(sixesRolled = updatedSixesStat) else p
        }
        val stateWithDice = state.copy(
            players = playersUpdated,
            currentDiceValue = diceValue,
            consecutiveSixes = newConsecutiveSixes
        )
        val legal = legalTokenMoves(stateWithDice, diceValue)
        if (legal.isEmpty()) {
            val nextSeat = nextActiveSeat(playersUpdated, state.currentTurnSeat, state.topology.goalStep)
            val nextPlayer = playersUpdated[nextSeat]
            events += LudoEvent.TurnChanged(nextSeat, nextPlayer.name, nextPlayer.control == PlayerControl.HUMAN)
            return stateWithDice.copy(
                currentTurnSeat = nextSeat,
                turnPhase = TurnPhase.WAITING_FOR_ROLL,
                consecutiveSixes = 0,
                movableTokenIndices = emptyList(),
                statusBanner = "${current.name} rolled $diceValue — No legal moves. ${nextPlayer.name}'s turn!",
                totalTurns = state.totalTurns + 1
            ) to events
        }

        val banner = if (diceValue == 6) {
            "${current.name} rolled a 6! Select a token to move."
        } else {
            "${current.name} rolled $diceValue — Pick a highlighted token."
        }
        return stateWithDice.copy(
            turnPhase = TurnPhase.SELECTING_TOKEN,
            movableTokenIndices = legal,
            statusBanner = banner
        ) to events
    }

    fun applyTokenMove(state: LudoGameState, tokenIndex: Int): Pair<LudoGameState, List<LudoEvent>> {
        if (state.turnPhase == TurnPhase.GAME_OVER) return state to emptyList()
        if (tokenIndex !in state.movableTokenIndices) return state to emptyList()

        val topology = state.topology
        val goal = topology.goalStep
        val current = state.currentPlayer
        val token = current.tokens[tokenIndex]
        val fromProgress = token.progress
        val toProgress = if (fromProgress == -1) 0 else fromProgress + state.currentDiceValue

        val events = mutableListOf<LudoEvent>(
            LudoEvent.TokenMoved(state.currentTurnSeat, tokenIndex, fromProgress, toProgress)
        )

        var mutablePlayers = state.players.toMutableList()
        var captureCountDelta = 0
        var capturedBonus = false

        // Check captures on main outer track (only on non-safe cells)
        if (toProgress <= topology.lastOuterStep) {
            val targetTrackIdx = topology.toTrackIndex(current.armIndex, toProgress)
            if (targetTrackIdx != null && !topology.isSafeTrackIndex(targetTrackIdx)) {
                mutablePlayers = mutablePlayers.mapIndexed { seatIdx, otherPlayer ->
                    if (seatIdx == state.currentTurnSeat) {
                        otherPlayer
                    } else {
                        var capturedAny = false
                        val newTokens = otherPlayer.tokens.map { otherToken ->
                            val otherTrackIdx = topology.toTrackIndex(otherPlayer.armIndex, otherToken.progress)
                            if (otherTrackIdx == targetTrackIdx) {
                                capturedAny = true
                                events += LudoEvent.TokenCaptured(state.currentTurnSeat, seatIdx, otherToken.tokenIndex)
                                captureCountDelta++
                                capturedBonus = true
                                otherToken.copy(progress = -1)
                            } else {
                                otherToken
                            }
                        }
                        if (capturedAny) otherPlayer.copy(tokens = newTokens) else otherPlayer
                    }
                }.toMutableList()
            }
        }

        val enteredHome = toProgress == goal
        if (enteredHome) {
            events += LudoEvent.TokenEnteredHome(state.currentTurnSeat, tokenIndex)
        }

        val updatedCurrentTokens = mutablePlayers[state.currentTurnSeat].tokens.map {
            if (it.tokenIndex == tokenIndex) it.copy(progress = toProgress) else it
        }
        val finishedAll = updatedCurrentTokens.all { it.progress >= goal }
        val existingFinishedCount = mutablePlayers.count { it.finishedRank != null }
        val assignedRank = if (finishedAll && mutablePlayers[state.currentTurnSeat].finishedRank == null) {
            existingFinishedCount + 1
        } else {
            mutablePlayers[state.currentTurnSeat].finishedRank
        }

        mutablePlayers[state.currentTurnSeat] = mutablePlayers[state.currentTurnSeat].copy(
            tokens = updatedCurrentTokens,
            capturesMade = mutablePlayers[state.currentTurnSeat].capturesMade + captureCountDelta,
            finishedRank = assignedRank
        )

        // Check win condition: first player to finish all 4 tokens claims the Royal Crown!
        if (finishedAll) {
            val rankings = computeFinalRankings(mutablePlayers, goal)
            val winnerSeat = rankings.first()
            val winner = mutablePlayers[winnerSeat]
            val humanWon = winner.control == PlayerControl.HUMAN
            events += LudoEvent.MatchFinished(winnerSeat, winner.name, humanWon)
            return state.copy(
                players = mutablePlayers,
                turnPhase = TurnPhase.GAME_OVER,
                movableTokenIndices = emptyList(),
                winnerSeat = winnerSeat,
                rankings = rankings,
                statusBanner = "${winner.name} wins the Royal Crown!",
                totalTurns = state.totalTurns + 1
            ) to events
        }

        val bonusRoll = state.currentDiceValue == 6 || capturedBonus || enteredHome
        return if (bonusRoll) {
            val reason = when {
                capturedBonus -> "Capture bonus!"
                enteredHome -> "Token home!"
                else -> "Rolled a 6!"
            }
            state.copy(
                players = mutablePlayers,
                turnPhase = TurnPhase.WAITING_FOR_ROLL,
                movableTokenIndices = emptyList(),
                statusBanner = "$reason ${current.name} gets a bonus roll!",
                totalTurns = state.totalTurns + 1
            ) to events
        } else {
            val nextSeat = nextActiveSeat(mutablePlayers, state.currentTurnSeat, goal)
            val nextPlayer = mutablePlayers[nextSeat]
            events += LudoEvent.TurnChanged(nextSeat, nextPlayer.name, nextPlayer.control == PlayerControl.HUMAN)
            state.copy(
                players = mutablePlayers,
                currentTurnSeat = nextSeat,
                turnPhase = TurnPhase.WAITING_FOR_ROLL,
                consecutiveSixes = 0,
                movableTokenIndices = emptyList(),
                statusBanner = "${nextPlayer.name}'s turn!",
                totalTurns = state.totalTurns + 1
            ) to events
        }
    }

    fun finishByTimer(state: LudoGameState): Pair<LudoGameState, List<LudoEvent>> {
        if (state.turnPhase == TurnPhase.GAME_OVER) return state to emptyList()
        val rankings = computeFinalRankings(state.players, state.topology.goalStep)
        val winnerSeat = rankings.first()
        val winner = state.players[winnerSeat]
        val event = LudoEvent.MatchFinished(winnerSeat, winner.name, winner.control == PlayerControl.HUMAN)
        return state.copy(
            turnPhase = TurnPhase.GAME_OVER,
            movableTokenIndices = emptyList(),
            remainingSeconds = 0,
            winnerSeat = winnerSeat,
            rankings = rankings,
            statusBanner = "Time's up! ${winner.name} leads the board!"
        ) to listOf(event)
    }

    fun computeFinalRankings(players: List<PlayerState>, goalStep: Int): List<Int> {
        return players.sortedWith(
            compareBy<PlayerState> { it.finishedRank ?: Int.MAX_VALUE }
                .thenByDescending { it.finishedCount(goalStep) }
                .thenByDescending { it.totalProgress(goalStep) }
                .thenByDescending { it.capturesMade }
                .thenBy { it.seatIndex }
        ).map { it.seatIndex }
    }

    fun chooseBestAiMove(state: LudoGameState): Int {
        val legal = state.movableTokenIndices
        if (legal.isEmpty()) return 0
        if (legal.size == 1) return legal.first()

        val topology = state.topology
        val current = state.currentPlayer
        val goal = topology.goalStep
        val dice = state.currentDiceValue

        return legal.maxByOrNull { tokenIdx ->
            val token = current.tokens[tokenIdx]
            val from = token.progress
            val to = if (from == -1) 0 else from + dice
            var score = 0

            // 1. Entering yard -> board on 6
            if (from == -1) score += 260

            // 2. Reaching exact goal
            if (to == goal) score += 520

            // 3. Entering safe home stretch
            if (from <= topology.lastOuterStep && to > topology.lastOuterStep && to < goal) {
                score += 340
            }

            // 4. Outer track tactical evaluation
            if (to <= topology.lastOuterStep) {
                val targetTrack = topology.toTrackIndex(current.armIndex, to)!!
                val isSafe = topology.isSafeTrackIndex(targetTrack)
                if (isSafe) score += 210

                // Capture check
                if (!isSafe) {
                    val hitsOpponent = state.players.any { other ->
                        other.seatIndex != current.seatIndex && other.tokens.any { ot ->
                            topology.toTrackIndex(other.armIndex, ot.progress) == targetTrack
                        }
                    }
                    if (hitsOpponent) score += 580
                }

                // Danger of leaving a safe cell
                if (from in 0..topology.lastOuterStep) {
                    val fromTrack = topology.toTrackIndex(current.armIndex, from)!!
                    if (topology.isSafeTrackIndex(fromTrack)) score -= 70
                    if (isThreatenedAt(state, current.seatIndex, fromTrack)) score += 160
                }

                // Danger at destination
                if (!isSafe && isThreatenedAt(state, current.seatIndex, targetTrack)) {
                    score -= 110
                }
            }

            // 5. General forward momentum
            score += to * 2
            score
        } ?: legal.first()
    }

    private fun isThreatenedAt(state: LudoGameState, mySeat: Int, trackIdx: Int): Boolean {
        val topology = state.topology
        return state.players.any { other ->
            other.seatIndex != mySeat && other.tokens.any { ot ->
                if (ot.progress < 0 || ot.progress > topology.lastOuterStep) false
                else {
                    val otherTrack = topology.toTrackIndex(other.armIndex, ot.progress) ?: return@any false
                    val dist = (trackIdx - otherTrack + topology.trackSize) % topology.trackSize
                    dist in 1..6 && (ot.progress + dist) <= topology.lastOuterStep
                }
            }
        }
    }

    private fun nextActiveSeat(players: List<PlayerState>, currentSeat: Int, goalStep: Int): Int {
        val count = players.size
        for (offset in 1..count) {
            val candidate = (currentSeat + offset) % count
            if (players[candidate].finishedCount(goalStep) < 4) {
                return candidate
            }
        }
        return (currentSeat + 1) % count
    }
}

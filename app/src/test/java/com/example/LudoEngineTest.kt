package com.example

import com.example.ludo.audio.SoundSynthesizer
import com.example.ludo.engine.AvatarOption
import com.example.ludo.engine.BoardTopology
import com.example.ludo.engine.GameConfig
import com.example.ludo.engine.LudoEngine
import com.example.ludo.engine.LudoEvent
import com.example.ludo.engine.MatchDurationPreference
import com.example.ludo.engine.PlayerControl
import com.example.ludo.engine.TurnPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LudoEngineTest {

    @Test
    fun `all player counts 2 through 6 create balanced boards and unique colors`() {
        for (count in 2..6) {
            val slots = LudoEngine.defaultSetupSlots(count, "Nirmal", AvatarOption.KING.id)
            val state = LudoEngine.createGame(
                GameConfig(
                    playerCount = count,
                    slots = slots,
                    duration = MatchDurationPreference.TEN_MIN,
                    isQuickPlay = false
                )
            )
            assertEquals(count, state.players.size)
            assertEquals(count, state.players.map { it.color }.distinct().size)
            assertEquals(count, state.players.map { it.armIndex }.distinct().size)
            state.players.forEach { p ->
                assertEquals(4, p.tokens.size)
                assertTrue(p.tokens.all { it.isInYard })
            }
            assertEquals(600, state.remainingSeconds)

            // Verify every track cell & home stretch point stays within [0, 1]
            val topo = state.topology
            for (idx in 0 until topo.trackSize) {
                val pt = topo.outerCellCenter(idx)
                assertTrue(pt.x in 0f..1f && pt.y in 0f..1f)
            }
            for (arm in 0 until topo.armCount) {
                for (step in 0..4) {
                    val hp = topo.homeStretchCenter(arm, step)
                    assertTrue(hp.x in 0f..1f && hp.y in 0f..1f)
                }
            }
        }
    }

    @Test
    fun `5 player and 6 player boards have symmetric arm counts and track lengths`() {
        val t5 = BoardTopology(5)
        assertTrue(t5.isRadialBoard)
        assertEquals(65, t5.trackSize)
        assertEquals(69, t5.goalStep)
        assertEquals(5, t5.radialYards.size)

        val t6 = BoardTopology(6)
        assertTrue(t6.isRadialBoard)
        assertEquals(78, t6.trackSize)
        assertEquals(82, t6.goalStep)
        assertEquals(6, t6.radialYards.size)
    }

    @Test
    fun `rolling 6 exits yard and grants bonus roll while triple 6 skips turn`() {
        val slots = LudoEngine.defaultSetupSlots(4, "Nirmal", AvatarOption.KING.id)
        var state = LudoEngine.createGame(GameConfig(4, slots, MatchDurationPreference.UNLIMITED, false))

        // First 6 -> legal to move out of yard
        val (s1, _) = LudoEngine.applyDiceRoll(state, 6)
        assertEquals(TurnPhase.SELECTING_TOKEN, s1.turnPhase)
        assertEquals(listOf(0, 1, 2, 3), s1.movableTokenIndices)

        val (s1Moved, _) = LudoEngine.applyTokenMove(s1, 0)
        assertEquals(0, s1Moved.players[0].tokens[0].progress)
        assertEquals(0, s1Moved.currentTurnSeat) // Bonus roll kept seat 0

        // Second 6
        val (s2, _) = LudoEngine.applyDiceRoll(s1Moved, 6)
        val (s2Moved, _) = LudoEngine.applyTokenMove(s2, 0)
        assertEquals(6, s2Moved.players[0].tokens[0].progress)
        assertEquals(0, s2Moved.currentTurnSeat)

        // Third 6 -> Triple 6 forfeit!
        val (s3, events3) = LudoEngine.applyDiceRoll(s2Moved, 6)
        assertTrue(events3.any { it is LudoEvent.TripleSixForfeit })
        assertEquals(1, s3.currentTurnSeat)
        assertEquals(0, s3.consecutiveSixes)
    }

    @Test
    fun `capture on non safe square resets opponent token and protects safe stars`() {
        val slots = LudoEngine.defaultSetupSlots(2, "Nirmal", AvatarOption.KING.id)
        var state = LudoEngine.createGame(GameConfig(2, slots, MatchDurationPreference.UNLIMITED, false))
        // Place Player 0 token 0 at progress 1 (non-safe cell index 1),
        // and Player 1 (arm 2, startTrack = 26) token 0 at progress 26 (trackIndex = (26 + 26) % 52 = 0, wait: progress 26 + 1 = 27 -> track 1!)
        // Actually let's test Player 0 token 0 at progress 2 (track 2, non-safe) and Player 1 token 0 at progress 28 -> (26+28)%52 = 2!
        val players = state.players.mapIndexed { idx, p ->
            when (idx) {
                0 -> p.copy(tokens = p.tokens.map { if (it.tokenIndex == 0) it.copy(progress = 1) else it })
                else -> p.copy(tokens = p.tokens.map { if (it.tokenIndex == 0) it.copy(progress = 28) else it })
            }
        }
        state = state.copy(players = players, currentTurnSeat = 0, turnPhase = TurnPhase.WAITING_FOR_ROLL)
        val (rolled, _) = LudoEngine.applyDiceRoll(state, 1) // 1 + 1 = progress 2 -> track 2!
        val (moved, events) = LudoEngine.applyTokenMove(rolled, 0)

        assertTrue(events.any { it is LudoEvent.TokenCaptured })
        assertEquals(-1, moved.players[1].tokens[0].progress) // Captured back to yard
        assertEquals(1, moved.players[0].capturesMade)
        assertEquals(0, moved.currentTurnSeat) // Bonus roll on capture!

        // Now verify safe star protects Player 1
        assertTrue(state.topology.isSafeTrackIndex(8))
        val safePlayers = state.players.mapIndexed { idx, p ->
            when (idx) {
                0 -> p.copy(tokens = p.tokens.map { if (it.tokenIndex == 0) it.copy(progress = 6) else it })
                else -> p.copy(tokens = p.tokens.map { if (it.tokenIndex == 0) it.copy(progress = 34) else it }) // (26+34)%52 = 8 (SAFE STAR)
            }
        }
        val safeState = state.copy(players = safePlayers, currentTurnSeat = 0)
        val (safeRolled, _) = LudoEngine.applyDiceRoll(safeState, 2) // 6+2=8
        val (safeMoved, safeEvents) = LudoEngine.applyTokenMove(safeRolled, 0)
        assertFalse(safeEvents.any { it is LudoEvent.TokenCaptured })
        assertEquals(34, safeMoved.players[1].tokens[0].progress)
    }

    @Test
    fun `completing all 4 tokens triggers win and timer finish ranks properly`() {
        val slots = LudoEngine.defaultSetupSlots(6, "Nirmal", AvatarOption.KING.id)
        val state = LudoEngine.createGame(GameConfig(6, slots, MatchDurationPreference.FIVE_MIN, true))
        val goal = state.topology.goalStep

        // Seat 0 has 3 tokens at goal, 1 token 2 steps away
        val nearWinPlayers = state.players.mapIndexed { idx, p ->
            if (idx == 0) {
                p.copy(
                    tokens = listOf(
                        p.tokens[0].copy(progress = goal),
                        p.tokens[1].copy(progress = goal),
                        p.tokens[2].copy(progress = goal),
                        p.tokens[3].copy(progress = goal - 2)
                    )
                )
            } else p
        }
        val nearWin = state.copy(players = nearWinPlayers, currentTurnSeat = 0)
        val (rolled, _) = LudoEngine.applyDiceRoll(nearWin, 2)
        val (won, events) = LudoEngine.applyTokenMove(rolled, 3)

        assertEquals(TurnPhase.GAME_OVER, won.turnPhase)
        assertEquals(0, won.winnerSeat)
        assertTrue(events.any { it is LudoEvent.MatchFinished && it.humanWon })
        assertEquals(6, won.rankings.size)

        // Timer expiration test
        val (timedOut, timerEvents) = LudoEngine.finishByTimer(nearWin)
        assertEquals(TurnPhase.GAME_OVER, timedOut.turnPhase)
        assertNotNull(timedOut.winnerSeat)
        assertTrue(timerEvents.any { it is LudoEvent.MatchFinished })
    }

    @Test
    fun `procedural audio synthesizer produces non-empty waveforms for all sounds`() {
        assertTrue(SoundSynthesizer.synthesizeButtonClick().isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeDiceRoll().isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeDiceLand().isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeTokenStep(2).isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeTokenCapture().isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeTokenHome().isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeTurnNotify().isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeTimerTick(true).isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeWinFanfare().isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeLoseEffect().isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeMenuMusicLoop().isNotEmpty())
        assertTrue(SoundSynthesizer.synthesizeGameMusicLoop().isNotEmpty())
    }
}

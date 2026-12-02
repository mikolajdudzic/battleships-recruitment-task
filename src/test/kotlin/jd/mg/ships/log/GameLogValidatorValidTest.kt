package jd.mg.ships.log

import jd.mg.ships.rules.RulesConfig
import kotlin.test.Test
import kotlin.test.assertEquals

/** The sample log of the task and the hand-written golden logs (see GameLogGoldenTest for their configurations). */
class GameLogValidatorValidTest {
    private val noProblems: List<LogProblem> = emptyList()

    @Test
    fun `the sample log is valid on the default rules`() {
        assertEquals(noProblems, problemList(RulesConfig.DEFAULT, sampleLog()))
    }

    @Test
    fun `golden small game won by player 1 is valid`() {
        assertEquals(noProblems, problemList(TINY, goldenLog("small-game-player1-wins.log")))
    }

    @Test
    fun `golden small game won by player 2 who shoots first is valid`() {
        assertEquals(noProblems, problemList(TINY, goldenLog("small-game-player2-wins.log")))
    }

    @Test
    fun `golden forfeit by timeout during shooting is valid`() {
        assertEquals(noProblems, problemList(TINY, goldenLog("forfeit-shooting-timeout.log")))
    }

    @Test
    fun `golden forfeit by invalid moves during shooting is valid`() {
        assertEquals(noProblems, problemList(TINY, goldenLog("forfeit-shooting-invalid-moves.log")))
    }

    @Test
    fun `golden forfeit during placement of player 1 is valid`() {
        assertEquals(noProblems, problemList(TWO_SHIPS, goldenLog("forfeit-placement-player1.log")))
    }

    @Test
    fun `golden forfeit during placement of player 2 is valid`() {
        assertEquals(noProblems, problemList(TWO_SHIPS, goldenLog("forfeit-placement-player2.log")))
    }

    @Test
    fun `golden onShotResult timeout of player 1 is valid`() {
        assertEquals(noProblems, problemList(TINY, goldenLog("shot-result-timeout-player1.log")))
    }

    @Test
    fun `golden onShotResult timeout of player 2 is valid`() {
        assertEquals(noProblems, problemList(TINY, goldenLog("shot-result-timeout-player2.log")))
    }
}

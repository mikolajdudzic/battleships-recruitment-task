package jd.mg.ships.log

import jd.mg.ships.log.ProblemKind.RESULT_MISMATCH
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * RESULT_MISMATCH (spec 8.1.5 and the interpretation for forfeits): a replay that sinks a fleet fixes the result;
 * a forfeit during shooting accepts either result; after a forfeit during placement player 1's incomplete fleet
 * means `loss` and player 2's incomplete fleet (with player 1 complete) means `win`.
 */
class GameLogValidatorResultTest {
    @Test
    fun `player 1 fleet sunk but result win is a result mismatch`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "enemy-shot: pos=(0,0) result=hit",
            "shot: pos=(0,0) result=miss",
            "enemy-shot: pos=(1,0) result=sunk ship-size=2",
            "game-over: result=win total-shots=1 enemy-total-shots=2",
            "enemy-ship: size=2 pos=(3,2) dir=horizontal",
        )

        assertOnlyProblem(TINY, logOf(eventList), RESULT_MISMATCH, 5)
    }

    @Test
    fun `player 2 fleet sunk but result loss is a result mismatch`() {
        val gameOver = "game-over: result=loss total-shots=4 enemy-total-shots=3"
        val text = logOf(replaceEventList(BASE_EVENT_LIST, 10, gameOver))

        assertOnlyProblem(TWO_SHIPS, text, RESULT_MISMATCH, 10)
    }

    @Test
    fun `an incomplete fleet of player 1 with result win is a result mismatch`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "game-over: result=win total-shots=0 enemy-total-shots=0",
        )

        assertOnlyProblem(TWO_SHIPS, logOf(eventList), RESULT_MISMATCH, 2)
    }

    @Test
    fun `an incomplete fleet of player 2 with a complete fleet of player 1 and result loss is a result mismatch`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "place-ship: size=2 pos=(0,2) dir=horizontal",
            "game-over: result=loss total-shots=0 enemy-total-shots=0",
            "enemy-ship: size=2 pos=(3,0) dir=horizontal",
        )

        assertOnlyProblem(TWO_SHIPS, logOf(eventList), RESULT_MISMATCH, 3)
    }

    @Test
    fun `a forfeit during shooting is valid with result win`() {
        assertEquals(emptyList(), problemList(TINY, goldenLog("forfeit-shooting-timeout.log")))
    }

    @Test
    fun `a forfeit during shooting is valid with result loss`() {
        val text = goldenLog("forfeit-shooting-timeout.log").replace("result=win", "result=loss")

        assertEquals(emptyList(), problemList(TINY, text))
    }
}

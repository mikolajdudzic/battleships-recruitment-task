package jd.mg.ships.log

import jd.mg.ships.log.ProblemKind.SHOT_AFTER_FINAL_SINK
import jd.mg.ships.log.ProblemKind.SHOT_COUNT_MISMATCH
import jd.mg.ships.log.ProblemKind.WRONG_SHOT_RESULT
import kotlin.test.Test

/**
 * WRONG_SHOT_RESULT, SHOT_AFTER_FINAL_SINK and SHOT_COUNT_MISMATCH (spec 8.1.3 and 8.1.4). Player 1's ship is
 * (0,0) horizontal and player 2's is (3,2) horizontal in the [tinyLog] games.
 */
class GameLogValidatorReplayTest {
    @Test
    fun `a logged miss on a ship cell is a wrong result`() {
        assertOnlyProblem(TINY, tinyLog("shot: pos=(3,2) result=miss"), WRONG_SHOT_RESULT, 2)
    }

    @Test
    fun `a logged miss of player 2 on a ship cell is a wrong result`() {
        assertOnlyProblem(TINY, tinyLog("enemy-shot: pos=(0,0) result=miss"), WRONG_SHOT_RESULT, 2)
    }

    @Test
    fun `a logged hit on the last cell of a ship is a wrong result`() {
        val text = tinyLog(
            "shot: pos=(3,2) result=hit",
            "enemy-shot: pos=(4,2) result=miss",
            "shot: pos=(4,2) result=hit",
            result = "win",
        )

        assertOnlyProblem(TINY, text, WRONG_SHOT_RESULT, 4)
    }

    @Test
    fun `a sunk with the wrong ship size is a wrong result`() {
        val text = goldenLog("small-game-player1-wins.log").replace("sunk ship-size=2", "sunk ship-size=3")

        assertOnlyProblem(TINY, text, WRONG_SHOT_RESULT, 6)
    }

    @Test
    fun `a logged sunk on a ship that still has unhit cells is a wrong result`() {
        val text = logOf(replaceEventList(BASE_EVENT_LIST, 3, "shot: pos=(3,0) result=sunk ship-size=2"))

        assertOnlyProblem(TWO_SHIPS, text, WRONG_SHOT_RESULT, 3)
    }

    @Test
    fun `a shot of player 1 after player 2 sank the last ship is a shot after the final sink`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(2,1) dir=vertical",
            "enemy-shot: pos=(2,1) result=hit",
            "shot: pos=(0,0) result=miss",
            "enemy-shot: pos=(2,2) result=sunk ship-size=2",
            "shot: pos=(1,1) result=miss",
            "game-over: result=loss total-shots=2 enemy-total-shots=2",
            "enemy-ship: size=2 pos=(4,0) dir=vertical",
        )

        assertOnlyProblem(TINY, logOf(eventList), SHOT_AFTER_FINAL_SINK, 5)
    }

    @Test
    fun `a shot of player 2 after player 1 sank the last ship is a shot after the final sink`() {
        val extraShot = insertEventList(BASE_EVENT_LIST, 10, "enemy-shot: pos=(3,1) result=miss")
        val text = logOf(replaceEventList(extraShot, 11, "game-over: result=win total-shots=4 enemy-total-shots=4"))

        assertOnlyProblem(TWO_SHIPS, text, SHOT_AFTER_FINAL_SINK, 10)
    }

    @Test
    fun `total-shots that is not the number of shot lines is a count mismatch`() {
        val gameOver = "game-over: result=win total-shots=5 enemy-total-shots=3"
        val text = logOf(replaceEventList(BASE_EVENT_LIST, 10, gameOver))

        assertOnlyProblem(TWO_SHIPS, text, SHOT_COUNT_MISMATCH, 10)
    }

    @Test
    fun `enemy-total-shots that is not the number of enemy-shot lines is a count mismatch`() {
        val gameOver = "game-over: result=win total-shots=4 enemy-total-shots=4"
        val text = logOf(replaceEventList(BASE_EVENT_LIST, 10, gameOver))

        assertOnlyProblem(TWO_SHIPS, text, SHOT_COUNT_MISMATCH, 10)
    }
}

package jd.mg.ships.log

import jd.mg.ships.log.ProblemKind.INVALID_SHOT
import jd.mg.ships.log.ProblemKind.NOT_ALTERNATING
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * INVALID_SHOT and NOT_ALTERNATING (spec 8.1.3). The board is 5 x 3, so `x == 5` and `y == 3` are the first cells
 * off the board and a swap of width and height is caught.
 */
class GameLogValidatorShotTest {
    @Test
    fun `a shot of player 1 with x equal to the board width is invalid`() {
        assertOnlyProblem(TINY, tinyLog("shot: pos=(5,0) result=miss"), INVALID_SHOT, 2)
    }

    @Test
    fun `a shot of player 1 with y equal to the board height is invalid`() {
        assertOnlyProblem(TINY, tinyLog("shot: pos=(0,3) result=miss"), INVALID_SHOT, 2)
    }

    @Test
    fun `a shot of player 2 with x equal to the board width is invalid`() {
        assertOnlyProblem(TINY, tinyLog("enemy-shot: pos=(5,0) result=miss"), INVALID_SHOT, 2)
    }

    @Test
    fun `a shot of player 2 with y equal to the board height is invalid`() {
        assertOnlyProblem(TINY, tinyLog("enemy-shot: pos=(0,3) result=miss"), INVALID_SHOT, 2)
    }

    @Test
    fun `player 1 shooting the same position twice is invalid at the second shot`() {
        val text =
            tinyLog("shot: pos=(0,0) result=miss", "enemy-shot: pos=(4,2) result=miss", "shot: pos=(0,0) result=miss")

        assertOnlyProblem(TINY, text, INVALID_SHOT, 4)
    }

    @Test
    fun `player 2 shooting the same position twice is invalid at the second shot`() {
        val text = logOf(replaceEventList(BASE_EVENT_LIST, 8, "enemy-shot: pos=(2,0) result=miss"))

        assertOnlyProblem(TWO_SHIPS, text, INVALID_SHOT, 8)
    }

    @Test
    fun `the last column and the last row are on the board`() {
        val text = tinyLog("shot: pos=(4,2) result=hit", "enemy-shot: pos=(4,2) result=miss")

        assertEquals(emptyList(), problemList(TINY, text))
    }

    @Test
    fun `two shots of player 1 in a row are not alternating at the second one`() {
        val text = tinyLog("shot: pos=(0,0) result=miss", "shot: pos=(1,0) result=miss")

        assertOnlyProblem(TINY, text, NOT_ALTERNATING, 3)
    }

    @Test
    fun `player 2 shooting first and then player 1 twice is not alternating at the third shot`() {
        // Shot lines 3 to 9 become E S S E S E S: only line 5 follows a shot of the same player.
        val firstTwoSwapped = replaceEventList(BASE_EVENT_LIST, 3, BASE_EVENT_LIST[3])
        val text = logOf(replaceEventList(firstTwoSwapped, 4, BASE_EVENT_LIST[2]))

        assertOnlyProblem(TWO_SHIPS, text, NOT_ALTERNATING, 5)
    }
}

package jd.mg.ships.log

import jd.mg.ships.log.ProblemKind.FLEET_MISMATCH
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * FLEET_MISMATCH (spec 8.1.2 and the interpretation for forfeits during placement): a fleet that is not the
 * configured one, unless the game was forfeited during placement, and then no shot lines and, when player 1's
 * fleet is incomplete, no enemy-ship lines. A changed fleet may legitimately cause other kinds as well (the
 * result, the replay, an invalid placement of a size not in the fleet), so most tests only require FLEET_MISMATCH.
 */
class GameLogValidatorFleetTest {
    private fun assertFleetMismatch(text: String) {
        val kindList: List<ProblemKind> = problemList(TWO_SHIPS, text).map { it.kind }

        assertTrue(FLEET_MISMATCH in kindList, "problems: $kindList")
    }

    @Test
    fun `shots with an incomplete fleet of player 1 are a fleet mismatch`() {
        assertFleetMismatch(logOf(removeEventList(BASE_EVENT_LIST, 2)))
    }

    @Test
    fun `a third ship of size 2 in a fleet of two is a fleet mismatch`() {
        assertFleetMismatch(logOf(insertEventList(BASE_EVENT_LIST, 3, "place-ship: size=2 pos=(3,1) dir=horizontal")))
    }

    @Test
    fun `an enemy fleet of other sizes than the configured one is a fleet mismatch`() {
        assertFleetMismatch(logOf(replaceEventList(BASE_EVENT_LIST, 12, "enemy-ship: size=3 pos=(2,2) dir=horizontal")))
    }

    @Test
    fun `shots with an incomplete enemy fleet are a fleet mismatch`() {
        assertFleetMismatch(logOf(removeEventList(BASE_EVENT_LIST, 12)))
    }

    @Test
    fun `a full game with one enemy-ship line dropped is only a fleet mismatch of the whole file`() {
        assertOnlyProblem(TWO_SHIPS, logOf(removeEventList(BASE_EVENT_LIST, 11)), FLEET_MISMATCH, null)
    }

    @Test
    fun `enemy-ship lines after an incomplete fleet of player 1 are the only problem`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "game-over: result=loss total-shots=0 enemy-total-shots=0",
            "enemy-ship: size=2 pos=(3,0) dir=horizontal",
        )

        val kindList: List<ProblemKind> = problemList(TWO_SHIPS, logOf(eventList)).map { it.kind }

        assertEquals(listOf(FLEET_MISMATCH), kindList)
    }

    @Test
    fun `a shot in a game forfeited during placement is a fleet mismatch`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "place-ship: size=2 pos=(0,2) dir=horizontal",
            "shot: pos=(3,1) result=miss",
            "game-over: result=win total-shots=1 enemy-total-shots=0",
            "enemy-ship: size=2 pos=(3,0) dir=horizontal",
        )

        assertFleetMismatch(logOf(eventList))
    }
}

package jd.mg.ships.log

import jd.mg.ships.log.ProblemKind.INVALID_PLACEMENT
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * INVALID_PLACEMENT (spec 3.2, 8.1.2) on the 5 x 3 board, from the base game with its second ship (line 2) changed.
 * Player 1's first ship is (0,0) horizontal, cells (0,0) and (1,0). When the bad ship is not counted as accepted
 * the fleet is also incomplete, so these tests only require the INVALID_PLACEMENT problem at the line.
 */
class GameLogValidatorPlacementTest {
    private fun withSecondShip(ship: String): String = logOf(replaceEventList(BASE_EVENT_LIST, 2, "place-ship: $ship"))

    @Test
    fun `a ship that overlaps an earlier ship is invalid`() {
        val text = withSecondShip("size=2 pos=(1,0) dir=vertical")

        assertHasProblem(TWO_SHIPS, text, INVALID_PLACEMENT, 2)
    }

    @Test
    fun `a ship side by side with an earlier ship shares an edge and is invalid`() {
        val text = withSecondShip("size=2 pos=(0,1) dir=horizontal")

        assertHasProblem(TWO_SHIPS, text, INVALID_PLACEMENT, 2)
    }

    @Test
    fun `a ship end to end with an earlier ship shares an edge and is invalid`() {
        // (2,0) is the next cell of the first ship, so the enemy-shot on it must be a hit to keep the replay right.
        val shotHits = replaceEventList(BASE_EVENT_LIST, 4, "enemy-shot: pos=(2,0) result=hit")
        val text = logOf(replaceEventList(shotHits, 2, "place-ship: size=2 pos=(2,0) dir=horizontal"))

        assertHasProblem(TWO_SHIPS, text, INVALID_PLACEMENT, 2)
    }

    @Test
    fun `a horizontal ship that sticks out to the right of the 5 x 3 board is invalid`() {
        val text = withSecondShip("size=2 pos=(4,2) dir=horizontal")

        assertHasProblem(TWO_SHIPS, text, INVALID_PLACEMENT, 2)
    }

    @Test
    fun `a vertical ship that sticks out below the 5 x 3 board is invalid`() {
        val text = withSecondShip("size=2 pos=(0,2) dir=vertical")

        assertHasProblem(TWO_SHIPS, text, INVALID_PLACEMENT, 2)
    }

    @Test
    fun `a ship of a size that is not in the fleet is invalid even when it fits`() {
        val text = withSecondShip("size=3 pos=(4,0) dir=vertical")

        assertHasProblem(TWO_SHIPS, text, INVALID_PLACEMENT, 2)
    }

    @Test
    fun `an enemy ship that overlaps another enemy ship is invalid`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "place-ship: size=2 pos=(0,2) dir=horizontal",
            "game-over: result=win total-shots=0 enemy-total-shots=0",
            "enemy-ship: size=2 pos=(3,0) dir=horizontal",
            "enemy-ship: size=2 pos=(4,0) dir=vertical",
        )

        assertOnlyProblem(TWO_SHIPS, logOf(eventList), INVALID_PLACEMENT, 5)
    }

    @Test
    fun `ships of player 1 that touch by a corner are valid`() {
        // The second ship (2,1) horizontal touches (1,0) by the corner; the enemy-shot on (2,1) is then a hit.
        val shotHits = replaceEventList(BASE_EVENT_LIST, 6, "enemy-shot: pos=(2,1) result=hit")
        val text = logOf(replaceEventList(shotHits, 2, "place-ship: size=2 pos=(2,1) dir=horizontal"))

        assertEquals(emptyList(), problemList(TWO_SHIPS, text))
    }

    @Test
    fun `enemy ships that touch by a corner are valid`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "place-ship: size=2 pos=(0,2) dir=horizontal",
            "game-over: result=win total-shots=0 enemy-total-shots=0",
            "enemy-ship: size=2 pos=(0,0) dir=horizontal",
            "enemy-ship: size=2 pos=(2,1) dir=horizontal",
        )

        assertEquals(emptyList(), problemList(TWO_SHIPS, logOf(eventList)))
    }
}

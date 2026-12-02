package jd.mg.ships.log

import jd.mg.ships.log.ProblemKind.INVALID_PLACEMENT
import jd.mg.ships.log.ProblemKind.INVALID_SHOT
import jd.mg.ships.rules.RulesConfig
import kotlin.test.Test
import kotlin.test.assertEquals

/** The verdict depends on the configuration given to the validator: the same log on a 5 x 3 and a 4 x 3 board. */
class GameLogValidatorConfigTest {
    private val fourByThree = RulesConfig(boardWidth = 4, boardHeight = 3, fleet = listOf(2))

    @Test
    fun `a shot in column 4 is valid on a 5 x 3 board and invalid on a 4 x 3 board`() {
        val text = tinyLog("shot: pos=(4,1) result=miss")

        assertEquals(emptyList(), problemList(TINY, text))
        assertHasProblem(fourByThree, text, INVALID_SHOT, 2)
    }

    @Test
    fun `a ship in columns 3 and 4 is valid on a 5 x 3 board and invalid on a 4 x 3 board`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(3,0) dir=horizontal",
            "game-over: result=win total-shots=0 enemy-total-shots=0",
        )
        val text = logOf(eventList)

        assertEquals(emptyList(), problemList(TINY, text))
        assertHasProblem(fourByThree, text, INVALID_PLACEMENT, 1)
    }

    @Test
    fun `an enemy ship in columns 3 and 4 is valid on a 5 x 3 board and invalid on a 4 x 3 board`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "game-over: result=win total-shots=0 enemy-total-shots=0",
            "enemy-ship: size=2 pos=(3,0) dir=horizontal",
        )
        val text = logOf(eventList)

        assertEquals(emptyList(), problemList(TINY, text))
        assertHasProblem(fourByThree, text, INVALID_PLACEMENT, 3)
    }

    @Test
    fun `a ship of size 3 is valid when the configured fleet has it and invalid when it has not`() {
        val withThree = RulesConfig(boardWidth = 5, boardHeight = 3, fleet = listOf(3))
        val eventList = listOf(
            "place-ship: size=3 pos=(0,0) dir=horizontal",
            "game-over: result=win total-shots=0 enemy-total-shots=0",
        )
        val text = logOf(eventList)

        assertEquals(emptyList(), problemList(withThree, text))
        assertHasProblem(TINY, text, INVALID_PLACEMENT, 1)
    }
}

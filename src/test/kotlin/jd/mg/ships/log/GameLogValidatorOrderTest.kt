package jd.mg.ships.log

import jd.mg.ships.log.ProblemKind.ORDER
import jd.mg.ships.log.ProblemKind.SYNTAX
import jd.mg.ships.log.ProblemKind.TIME_DECREASES
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * SYNTAX, ORDER and TIME_DECREASES (spec 8.1.1), built from the base game. The line of an ORDER problem is the
 * first line that cannot follow the line before it in the order place-ship, shots, game-over, enemy-ship.
 * A line order defect may legitimately cause other kinds too (for example a shot before the fleet is complete),
 * so those tests only require the ORDER problem at the line.
 */
class GameLogValidatorOrderTest {
    @Test
    fun `a line that breaks the grammar is the only problem and carries its line number`() {
        val eventList = replaceEventList(BASE_EVENT_LIST, 5, "shot: pos=(4,0) result=sunk")

        assertOnlyProblem(TWO_SHIPS, logOf(eventList), SYNTAX, 5)
    }

    @Test
    fun `a syntax error hides every other defect of the text`() {
        val eventList = replaceEventList(removeEventList(BASE_EVENT_LIST, 10), 3, "shot: pos=(3,0) result=maybe")

        assertOnlyProblem(TWO_SHIPS, logOf(eventList), SYNTAX, 3)
    }

    @Test
    fun `empty text is a syntax error`() {
        assertEquals(listOf(SYNTAX), problemList(TWO_SHIPS, "").map { it.kind })
    }

    @Test
    fun `a shot before the place-ship lines puts the first place-ship line out of order`() {
        val eventList = insertEventList(removeEventList(BASE_EVENT_LIST, 3), 1, "shot: pos=(3,0) result=hit")

        assertHasProblem(TWO_SHIPS, logOf(eventList), ORDER, 2)
    }

    @Test
    fun `a place-ship after a shot is out of order`() {
        val shotFirst = replaceEventList(BASE_EVENT_LIST, 2, "shot: pos=(3,0) result=hit")
        val eventList = replaceEventList(shotFirst, 3, "place-ship: size=2 pos=(0,2) dir=horizontal")

        assertHasProblem(TWO_SHIPS, logOf(eventList), ORDER, 3)
    }

    @Test
    fun `a second game-over is out of order`() {
        val eventList = insertEventList(BASE_EVENT_LIST, 11, "game-over: result=win total-shots=4 enemy-total-shots=3")

        assertHasProblem(TWO_SHIPS, logOf(eventList), ORDER, 11)
    }

    @Test
    fun `a log without game-over is a problem of the whole file`() {
        val eventList = BASE_EVENT_LIST.take(9)

        assertHasProblem(TWO_SHIPS, logOf(eventList), ORDER, null)
    }

    @Test
    fun `an enemy-ship before game-over is out of order`() {
        val gameOverLast = removeEventList(BASE_EVENT_LIST, 10)
        val eventList = insertEventList(gameOverLast, 11, BASE_EVENT_LIST[9])

        assertHasProblem(TWO_SHIPS, logOf(eventList), ORDER, 10)
    }

    @Test
    fun `a shot after game-over is out of order`() {
        val eventList = insertEventList(BASE_EVENT_LIST, 11, "enemy-shot: pos=(3,1) result=miss")

        assertHasProblem(TWO_SHIPS, logOf(eventList), ORDER, 11)
    }

    @Test
    fun `a time stamp earlier than the one before it is the only problem`() {
        val text = logOf(BASE_EVENT_LIST).replace("12:00:00.005 ", "12:00:00.002 ")

        assertOnlyProblem(TWO_SHIPS, text, TIME_DECREASES, 5)
    }

    @Test
    fun `a log that crosses midnight decreases in time because the stamps carry no date`() {
        val text = logOf(BASE_EVENT_LIST)
            .replace("12:00:00.00", "23:59:59.99")
            .replace("12:00:00.01", "00:00:00.00")

        assertOnlyProblem(TWO_SHIPS, text, TIME_DECREASES, 10)
    }
}

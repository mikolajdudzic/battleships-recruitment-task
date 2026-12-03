package jd.mg.ships.log

import kotlin.test.Test
import kotlin.test.assertEquals

/** Valid logs that differ from the base game: order of enemy ships, who shoots first, who wins, forfeit shapes. */
class GameLogValidatorVariantTest {
    private val noProblems: List<LogProblem> = emptyList()

    @Test
    fun `the base game is valid`() {
        assertEquals(noProblems, problemList(TWO_SHIPS, logOf(BASE_EVENT_LIST)))
    }

    @Test
    fun `enemy ships may be listed in any order`() {
        val swapped = removeEventList(BASE_EVENT_LIST, 12)
        val text = logOf(insertEventList(swapped, 11, "enemy-ship: size=2 pos=(3,2) dir=horizontal"))

        assertEquals(noProblems, problemList(TWO_SHIPS, text))
    }

    @Test
    fun `equal time stamps are valid because they must only not decrease`() {
        assertEquals(noProblems, problemList(TWO_SHIPS, logOf(BASE_EVENT_LIST, stepMillis = 0)))
    }

    @Test
    fun `player 2 shoots first and player 1 wins with its last shot`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "place-ship: size=2 pos=(0,2) dir=horizontal",
            "enemy-shot: pos=(2,0) result=miss",
            "shot: pos=(3,0) result=hit",
            "enemy-shot: pos=(2,1) result=miss",
            "shot: pos=(4,0) result=sunk ship-size=2",
            "enemy-shot: pos=(2,2) result=miss",
            "shot: pos=(3,2) result=hit",
            "enemy-shot: pos=(1,1) result=miss",
            "shot: pos=(4,2) result=sunk ship-size=2",
            "game-over: result=win total-shots=4 enemy-total-shots=4",
            "enemy-ship: size=2 pos=(3,0) dir=horizontal",
            "enemy-ship: size=2 pos=(3,2) dir=horizontal",
        )

        assertEquals(noProblems, problemList(TWO_SHIPS, logOf(eventList)))
    }

    @Test
    fun `player 2 wins although player 1 shot first`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "shot: pos=(4,0) result=miss",
            "enemy-shot: pos=(0,0) result=hit",
            "shot: pos=(4,1) result=miss",
            "enemy-shot: pos=(1,0) result=sunk ship-size=2",
            "game-over: result=loss total-shots=2 enemy-total-shots=2",
            "enemy-ship: size=2 pos=(3,2) dir=horizontal",
        )

        assertEquals(noProblems, problemList(TINY, logOf(eventList)))
    }

    @Test
    fun `both players may shoot the same position, each on the board of the other`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "shot: pos=(0,0) result=miss",
            "enemy-shot: pos=(0,0) result=hit",
            "game-over: result=loss total-shots=1 enemy-total-shots=1",
            "enemy-ship: size=2 pos=(3,2) dir=horizontal",
        )

        assertEquals(noProblems, problemList(TINY, logOf(eventList)))
    }

    @Test
    fun `a forfeit before the first ship of player 1 is a loss with only game-over`() {
        val eventList = listOf("game-over: result=loss total-shots=0 enemy-total-shots=0")

        assertEquals(noProblems, problemList(TWO_SHIPS, logOf(eventList)))
    }

    @Test
    fun `a forfeit after complete placement and before any shot is valid with result win`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "place-ship: size=2 pos=(0,2) dir=horizontal",
            "game-over: result=win total-shots=0 enemy-total-shots=0",
            "enemy-ship: size=2 pos=(3,0) dir=horizontal",
            "enemy-ship: size=2 pos=(3,2) dir=horizontal",
        )

        assertEquals(noProblems, problemList(TWO_SHIPS, logOf(eventList)))
    }

    @Test
    fun `a forfeit after complete placement and before any shot is valid with result loss`() {
        val eventList = listOf(
            "place-ship: size=2 pos=(0,0) dir=horizontal",
            "place-ship: size=2 pos=(0,2) dir=horizontal",
            "game-over: result=loss total-shots=0 enemy-total-shots=0",
            "enemy-ship: size=2 pos=(3,0) dir=horizontal",
            "enemy-ship: size=2 pos=(3,2) dir=horizontal",
        )

        assertEquals(noProblems, problemList(TWO_SHIPS, logOf(eventList)))
    }
}

package jd.mg.ships.log

import jd.mg.ships.rules.PlayerId.PLAYER_2
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** Parsing a whole text: line numbers, time of day, order of the entries and the sample log of the task. */
class GameLogParserTextTest {
    @Test
    fun `entries come in file order with line numbers from 1 and their own times`() {
        val text = lf(
            """
            19:59:48.680 place-ship: size=2 pos=(0,0) dir=horizontal
            19:59:48.681 shot: pos=(3,0) result=miss
            19:59:48.690 game-over: result=win total-shots=1 enemy-total-shots=0
            """,
        )

        val entryList = GameLogParser.parseEntryList(text)

        assertEquals(listOf(1, 2, 3), entryList.map { it.lineNumber })
        assertEquals(
            listOf(LocalTime.of(19, 59, 48, 680_000_000), LocalTime.of(19, 59, 48, 681_000_000)),
            entryList.take(2).map { it.time },
        )
    }

    @Test
    fun `time accepts the smallest and the largest value of a 24 h clock`() {
        val text = lf(
            """
            00:00:00.000 place-ship: size=2 pos=(0,0) dir=horizontal
            23:59:59.999 place-ship: size=2 pos=(0,2) dir=horizontal
            """,
        )

        val timeList = GameLogParser.parseEntryList(text).map { it.time }

        assertEquals(listOf(LocalTime.MIN, LocalTime.of(23, 59, 59, 999_000_000)), timeList)
    }

    @Test
    fun `numbers of several digits are read as one number`() {
        val text = lf("12:00:00.000 game-over: result=loss total-shots=100 enemy-total-shots=2147483647")

        val entry = GameLogParser.parseEntryList(text).single()

        assertEquals(GameOverEntry(1, LocalTime.NOON, PLAYER_2, 100, Int.MAX_VALUE), entry)
    }

    @Test
    fun `the sample log parses to 117 entries`() {
        assertEquals(117, GameLogParser.parseEntryList(sampleLog()).size)
    }

    @Test
    fun `the sample log has ten ships per side, 48 shots per side and one game-over on line 107`() {
        val entryList = GameLogParser.parseEntryList(sampleLog())

        assertEquals(10, entryList.filterIsInstance<PlaceShipEntry>().size)
        assertEquals(96, entryList.filterIsInstance<ShotEntry>().size)
        assertEquals(10, entryList.filterIsInstance<EnemyShipEntry>().size)
        assertEquals(
            listOf(GameOverEntry(107, LocalTime.of(19, 59, 48, 786_000_000), PLAYER_2, 48, 48)),
            entryList.filterIsInstance<GameOverEntry>(),
        )
    }
}

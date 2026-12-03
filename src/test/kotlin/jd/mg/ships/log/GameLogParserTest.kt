package jd.mg.ships.log

import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.tournament.api.Direction.HORIZONTAL
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.ShotResult.HIT
import jd.mg.ships.tournament.api.ShotResult.MISS
import jd.mg.ships.tournament.api.ShotResult.SUNK
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals

/** Each of the five line types of spec 8 parses to the right entry. */
class GameLogParserTest {
    private val time: LocalTime = LocalTime.of(19, 59, 48, 680_000_000)

    private fun parseOne(line: String): LogEntry = GameLogParser.parseEntryList(lf(line)).single()

    @Test
    fun `place-ship parses to the ship with its first cell and direction`() {
        val entry = parseOne("19:59:48.680 place-ship: size=5 pos=(9,3) dir=vertical")

        assertEquals(PlaceShipEntry(1, time, ShipPlacement(5, Position(9, 3), VERTICAL)), entry)
    }

    @Test
    fun `shot miss is a shot of player 1 without a sunk ship size`() {
        val entry = parseOne("19:59:48.680 shot: pos=(0,2) result=miss")

        assertEquals(ShotEntry(1, time, PLAYER_1, Position(0, 2), MISS, null), entry)
    }

    @Test
    fun `shot hit is a shot of player 1 without a sunk ship size`() {
        val entry = parseOne("19:59:48.680 shot: pos=(8,1) result=hit")

        assertEquals(ShotEntry(1, time, PLAYER_1, Position(8, 1), HIT, null), entry)
    }

    @Test
    fun `shot sunk carries the sunk ship size`() {
        val entry = parseOne("19:59:48.680 shot: pos=(4,2) result=sunk ship-size=3")

        assertEquals(ShotEntry(1, time, PLAYER_1, Position(4, 2), SUNK, 3), entry)
    }

    @Test
    fun `enemy-shot hit is a shot of player 2`() {
        val entry = parseOne("19:59:48.680 enemy-shot: pos=(5,5) result=hit")

        assertEquals(ShotEntry(1, time, PLAYER_2, Position(5, 5), HIT, null), entry)
    }

    @Test
    fun `enemy-shot sunk is a shot of player 2 with the sunk ship size`() {
        val entry = parseOne("19:59:48.680 enemy-shot: pos=(7,5) result=sunk ship-size=4")

        assertEquals(ShotEntry(1, time, PLAYER_2, Position(7, 5), SUNK, 4), entry)
    }

    @Test
    fun `game-over with result loss means player 2 won`() {
        val entry = parseOne("19:59:48.680 game-over: result=loss total-shots=48 enemy-total-shots=47")

        assertEquals(GameOverEntry(1, time, PLAYER_2, 48, 47), entry)
    }

    @Test
    fun `game-over with result win means player 1 won and keeps the two counts apart`() {
        val entry = parseOne("19:59:48.680 game-over: result=win total-shots=3 enemy-total-shots=12")

        assertEquals(GameOverEntry(1, time, PLAYER_1, 3, 12), entry)
    }

    @Test
    fun `enemy-ship parses to the ship with its first cell and direction`() {
        val entry = parseOne("19:59:48.680 enemy-ship: size=2 pos=(0,5) dir=horizontal")

        assertEquals(EnemyShipEntry(1, time, ShipPlacement(2, Position(0, 5), HORIZONTAL)), entry)
    }
}

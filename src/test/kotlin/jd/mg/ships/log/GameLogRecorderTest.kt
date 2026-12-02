package jd.mg.ships.log

import jd.mg.ships.engine.GameEvent
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.tournament.api.Direction.HORIZONTAL
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult.HIT
import jd.mg.ships.tournament.api.ShotResult.MISS
import jd.mg.ships.tournament.api.ShotResult.SUNK
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameLogRecorderTest {
    private val clock = SettableClock(SAMPLE_START, PLUS_TWO)
    private val recorder = GameLogRecorder(clock)

    private val ownShip = ShipPlacement(5, Position(9, 3), VERTICAL)
    private val enemyShipList = listOf(
        ShipPlacement(5, Position(0, 5), HORIZONTAL),
        ShipPlacement(3, Position(0, 7), VERTICAL),
        ShipPlacement(2, Position(9, 4), VERTICAL),
    )

    private fun feed(at: Instant, event: GameEvent) {
        clock.now = at
        recorder.onEvent(event)
    }

    private fun at(millis: Long): Instant = SAMPLE_START.plusMillis(millis)

    // which events produce a line

    @Test
    fun `a ship of player 1 becomes a place-ship line stamped at receipt`() {
        feed(at(0), GameEvent.ShipPlaced(PLAYER_1, ownShip))

        assertEquals(
            listOf(LogLine(at(0), "place-ship: size=5 pos=(9,3) dir=vertical")),
            recorder.lineList,
        )
    }

    @Test
    fun `a ship of player 2 produces no line`() {
        feed(at(0), GameEvent.ShipPlaced(PLAYER_2, enemyShipList[0]))

        assertTrue(recorder.lineList.isEmpty())
        assertNull(recorder.firstInstant)
    }

    @Test
    fun `a shot of player 1 becomes a shot line`() {
        feed(at(5), GameEvent.ShotFired(PLAYER_1, Shot(Position(0, 2), MISS)))

        assertEquals(listOf(LogLine(at(5), "shot: pos=(0,2) result=miss")), recorder.lineList)
    }

    @Test
    fun `a shot of player 2 becomes an enemy-shot line`() {
        feed(at(5), GameEvent.ShotFired(PLAYER_2, Shot(Position(5, 5), HIT)))

        assertEquals(listOf(LogLine(at(5), "enemy-shot: pos=(5,5) result=hit")), recorder.lineList)
    }

    @Test
    fun `a sunk ship is written with its size only, for both players`() {
        val sunkShip = ShipPlacement(2, Position(8, 0), HORIZONTAL)

        feed(at(1), GameEvent.ShotFired(PLAYER_1, Shot(Position(8, 0), SUNK, sunkShip)))
        feed(at(2), GameEvent.ShotFired(PLAYER_2, Shot(Position(7, 5), SUNK, ownShip)))

        assertEquals(
            listOf(
                LogLine(at(1), "shot: pos=(8,0) result=sunk ship-size=2"),
                LogLine(at(2), "enemy-shot: pos=(7,5) result=sunk ship-size=5"),
            ),
            recorder.lineList,
        )
    }

    // game-over and enemy-ship

    @Test
    fun `GameOver won by player 1 becomes a win line followed by the enemy ships in order`() {
        val result = resultOf(PLAYER_1, 3, 2, listOf(ownShip), enemyShipList)

        feed(at(40), GameEvent.GameOver(result))

        assertEquals(
            listOf(
                LogLine(at(40), "game-over: result=win total-shots=3 enemy-total-shots=2"),
                LogLine(at(40), "enemy-ship: size=5 pos=(0,5) dir=horizontal"),
                LogLine(at(40), "enemy-ship: size=3 pos=(0,7) dir=vertical"),
                LogLine(at(40), "enemy-ship: size=2 pos=(9,4) dir=vertical"),
            ),
            recorder.lineList,
        )
    }

    @Test
    fun `GameOver won by player 2 becomes a loss line, the counts keep their sides`() {
        val result = resultOf(PLAYER_2, player1ShotCount = 48, player2ShotCount = 49, player2Fleet = enemyShipList)

        feed(at(40), GameEvent.GameOver(result))

        assertEquals("game-over: result=loss total-shots=48 enemy-total-shots=49", recorder.lineList.first().text)
    }

    @Test
    fun `the fleet of player 1 is not repeated after game-over`() {
        val result = resultOf(PLAYER_1, player1Fleet = listOf(ownShip), player2Fleet = emptyList())

        feed(at(40), GameEvent.GameOver(result))

        assertEquals(
            listOf("game-over: result=win total-shots=0 enemy-total-shots=0"),
            recorder.lineList.map {
                it.text
            },
        )
    }

    @Test
    fun `game-over and every enemy-ship line carry the same instant, the end of the game`() {
        val steppingRecorder = GameLogRecorder(SteppingClock(SAMPLE_START, 1, PLUS_TWO))

        steppingRecorder.onEvent(GameEvent.ShipPlaced(PLAYER_1, ownShip))
        steppingRecorder.onEvent(GameEvent.ShotFired(PLAYER_1, Shot(Position(0, 2), MISS)))
        steppingRecorder.onEvent(GameEvent.GameOver(resultOf(PLAYER_1, 1, 0, listOf(ownShip), enemyShipList)))

        val instantList: List<Instant> = steppingRecorder.lineList.map { it.instant }

        assertEquals(6, instantList.size)
        assertEquals(1, instantList.drop(2).toSet().size)
        assertTrue(instantList[2] > instantList[1])
    }

    // stamping

    @Test
    fun `each line is stamped from the clock when its event is received`() {
        feed(at(0), GameEvent.ShipPlaced(PLAYER_1, ownShip))
        feed(at(10), GameEvent.ShotFired(PLAYER_1, Shot(Position(0, 2), MISS)))
        feed(at(25), GameEvent.ShotFired(PLAYER_2, Shot(Position(5, 5), HIT)))

        assertEquals(listOf(at(0), at(10), at(25)), recorder.lineList.map { it.instant })
    }

    @Test
    fun `distinct events get distinct instants from a clock that moves`() {
        val steppingRecorder = GameLogRecorder(SteppingClock(SAMPLE_START, 1, PLUS_TWO))

        steppingRecorder.onEvent(GameEvent.ShipPlaced(PLAYER_1, ownShip))
        steppingRecorder.onEvent(GameEvent.ShotFired(PLAYER_1, Shot(Position(0, 2), MISS)))
        steppingRecorder.onEvent(GameEvent.ShotFired(PLAYER_2, Shot(Position(5, 5), HIT)))

        val instantList: List<Instant> = steppingRecorder.lineList.map { it.instant }

        assertEquals(3, instantList.toSet().size)
        assertEquals(instantList.sorted(), instantList)
    }

    @Test
    fun `lines keep the order of the events`() {
        feed(at(0), GameEvent.ShipPlaced(PLAYER_1, ownShip))
        feed(at(1), GameEvent.ShotFired(PLAYER_2, Shot(Position(5, 5), HIT)))
        feed(at(2), GameEvent.ShotFired(PLAYER_1, Shot(Position(0, 2), MISS)))
        feed(at(3), GameEvent.ShotFired(PLAYER_2, Shot(Position(5, 4), MISS)))

        assertEquals(
            listOf(
                "place-ship: size=5 pos=(9,3) dir=vertical",
                "enemy-shot: pos=(5,5) result=hit",
                "shot: pos=(0,2) result=miss",
                "enemy-shot: pos=(5,4) result=miss",
            ),
            recorder.lineList.map { it.text },
        )
    }

    // firstInstant and zone

    @Test
    fun `firstInstant is null before any event`() {
        assertNull(recorder.firstInstant)
        assertTrue(recorder.lineList.isEmpty())
    }

    @Test
    fun `firstInstant is the instant of the first line and does not move later`() {
        feed(at(7), GameEvent.ShipPlaced(PLAYER_1, ownShip))
        feed(at(20), GameEvent.ShotFired(PLAYER_1, Shot(Position(0, 2), MISS)))

        assertEquals(at(7), recorder.firstInstant)
        assertEquals(recorder.lineList.first().instant, recorder.firstInstant)
    }

    @Test
    fun `an event without a line does not set firstInstant`() {
        feed(at(7), GameEvent.ShipPlaced(PLAYER_2, enemyShipList[0]))
        assertNull(recorder.firstInstant)

        feed(at(9), GameEvent.ShotFired(PLAYER_2, Shot(Position(5, 5), HIT)))
        assertEquals(at(9), recorder.firstInstant)
    }

    @Test
    fun `zone is the zone of the clock`() {
        assertEquals(PLUS_TWO, recorder.zone)
        assertEquals(ZoneOffset.UTC, GameLogRecorder(SettableClock(SAMPLE_START, ZoneOffset.UTC)).zone)
    }

    @Test
    fun `when player 1 placed no ship the first line is game-over`() {
        val result = resultOf(PLAYER_2, player2Fleet = listOf(enemyShipList[0]))

        feed(at(3), GameEvent.GameOver(result))

        assertEquals("game-over: result=loss total-shots=0 enemy-total-shots=0", recorder.lineList.first().text)
        assertEquals(at(3), recorder.firstInstant)
        assertEquals(2, recorder.lineList.size)
    }

    @Test
    fun `GameOver with no ships at all gives the single game-over line`() {
        feed(at(3), GameEvent.GameOver(resultOf(PLAYER_2)))

        assertEquals(
            listOf("game-over: result=loss total-shots=0 enemy-total-shots=0"),
            recorder.lineList.map {
                it.text
            },
        )
    }

    // text

    @Test
    fun `text writes the time of day in the zone of the clock, one line per event, each ended by LF`() {
        feed(at(0), GameEvent.ShipPlaced(PLAYER_1, ownShip))
        feed(at(10), GameEvent.ShotFired(PLAYER_1, Shot(Position(0, 2), MISS)))
        feed(at(11), GameEvent.ShotFired(PLAYER_2, Shot(Position(5, 5), HIT)))
        feed(at(21), GameEvent.GameOver(resultOf(PLAYER_2, 1, 1, listOf(ownShip), listOf(enemyShipList[0]))))

        assertEquals(
            "19:59:48.680 place-ship: size=5 pos=(9,3) dir=vertical\n" +
                "19:59:48.690 shot: pos=(0,2) result=miss\n" +
                "19:59:48.691 enemy-shot: pos=(5,5) result=hit\n" +
                "19:59:48.701 game-over: result=loss total-shots=1 enemy-total-shots=1\n" +
                "19:59:48.701 enemy-ship: size=5 pos=(0,5) dir=horizontal\n",
            recorder.text(),
        )
    }

    @Test
    fun `text uses the zone of the clock for the time of day, which can differ from the UTC date`() {
        val westClock = SettableClock(Instant.parse("2026-11-20T00:30:00.007Z"), ZoneOffset.ofHours(-5))
        val westRecorder = GameLogRecorder(westClock)

        westRecorder.onEvent(GameEvent.ShipPlaced(PLAYER_1, ownShip))

        assertEquals("19:30:00.007 place-ship: size=5 pos=(9,3) dir=vertical\n", westRecorder.text())
    }

    @Test
    fun `text has no carriage return, no double space and ends with exactly one newline`() {
        feed(at(0), GameEvent.ShipPlaced(PLAYER_1, ownShip))
        feed(at(1), GameEvent.GameOver(resultOf(PLAYER_1, 0, 0, listOf(ownShip), enemyShipList)))

        val text: String = recorder.text()

        assertFalse(text.contains('\r'))
        assertFalse(text.contains("  "))
        assertTrue(text.endsWith("\n"))
        assertFalse(text.endsWith("\n\n"))
        assertEquals(5, text.count { it == '\n' })
    }

    @Test
    fun `text is the same when asked twice`() {
        feed(at(0), GameEvent.ShipPlaced(PLAYER_1, ownShip))

        assertEquals(recorder.text(), recorder.text())
    }
}

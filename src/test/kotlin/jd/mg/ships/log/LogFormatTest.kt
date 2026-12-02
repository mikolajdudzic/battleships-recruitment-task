package jd.mg.ships.log

import jd.mg.ships.engine.EndReason
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Direction.HORIZONTAL
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult.HIT
import jd.mg.ships.tournament.api.ShotResult.MISS
import jd.mg.ships.tournament.api.ShotResult.SUNK
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class LogFormatTest {
    private fun placement(size: Int, x: Int, y: Int, direction: Direction) =
        ShipPlacement(size, Position(x, y), direction)

    // time

    @Test
    fun `time pads every field with zeros`() {
        assertEquals("05:07:09.004", LogFormat.time(LocalTime.of(5, 7, 9, 4_000_000)))
    }

    @Test
    fun `time at midnight`() {
        assertEquals("00:00:00.000", LogFormat.time(LocalTime.MIDNIGHT))
    }

    @Test
    fun `time at the last millisecond of the day uses a 24 hour clock`() {
        assertEquals("23:59:59.999", LogFormat.time(LocalTime.of(23, 59, 59, 999_000_000)))
    }

    @Test
    fun `time writes three digits of milliseconds`() {
        assertEquals("19:59:48.680", LogFormat.time(LocalTime.of(19, 59, 48, 680_000_000)))
        assertEquals("12:00:00.100", LogFormat.time(LocalTime.of(12, 0, 0, 100_000_000)))
        assertEquals("12:00:00.021", LogFormat.time(LocalTime.of(12, 0, 0, 21_000_000)))
    }

    @Test
    fun `time truncates digits finer than a millisecond instead of rounding`() {
        assertEquals("01:02:03.000", LogFormat.time(LocalTime.of(1, 2, 3, 999_999)))
        assertEquals("01:02:03.999", LogFormat.time(LocalTime.of(1, 2, 3, 999_999_999)))
    }

    // fileName

    @Test
    fun `fileName of the sample log instant seen in a zone`() {
        assertEquals("ships-game-20261119-195948.log", LogFormat.fileName(SAMPLE_START, PLUS_TWO))
    }

    @Test
    fun `fileName in UTC`() {
        assertEquals("ships-game-20261119-175948.log", LogFormat.fileName(SAMPLE_START, ZoneOffset.UTC))
    }

    @Test
    fun `fileName pads month, day and time with zeros`() {
        val instant = Instant.parse("2027-01-02T03:04:05Z")

        assertEquals("ships-game-20270102-030405.log", LogFormat.fileName(instant, ZoneOffset.UTC))
    }

    @Test
    fun `fileName of a non-UTC zone shifts the date as well as the time`() {
        val instant = Instant.parse("2026-12-31T23:30:15Z")

        assertEquals("ships-game-20261231-233015.log", LogFormat.fileName(instant, ZoneOffset.UTC))
        assertEquals("ships-game-20270101-013015.log", LogFormat.fileName(instant, PLUS_TWO))
        assertEquals("ships-game-20261231-180015.log", LogFormat.fileName(instant, ZoneOffset.ofHoursMinutes(-5, -30)))
    }

    @Test
    fun `fileName ignores the milliseconds`() {
        val instant = Instant.parse("2026-11-19T17:59:48.999Z")

        assertEquals("ships-game-20261119-195948.log", LogFormat.fileName(instant, PLUS_TWO))
    }

    // place-ship, enemy-ship

    @Test
    fun `placeShipLine horizontal, from the sample`() {
        assertEquals(
            "place-ship: size=4 pos=(0,6) dir=horizontal",
            LogFormat.placeShipLine(placement(4, 0, 6, HORIZONTAL)),
        )
    }

    @Test
    fun `placeShipLine vertical, from the sample`() {
        assertEquals("place-ship: size=5 pos=(9,3) dir=vertical", LogFormat.placeShipLine(placement(5, 9, 3, VERTICAL)))
    }

    @Test
    fun `placeShipLine writes x before y, so a swap shows on a non-square board`() {
        assertEquals(
            "place-ship: size=2 pos=(4,1) dir=horizontal",
            LogFormat.placeShipLine(placement(2, 4, 1, HORIZONTAL)),
        )
    }

    @Test
    fun `placeShipLine writes numbers of several digits without padding`() {
        assertEquals(
            "place-ship: size=12 pos=(10,11) dir=vertical",
            LogFormat.placeShipLine(placement(12, 10, 11, VERTICAL)),
        )
    }

    @Test
    fun `enemyShipLine horizontal and vertical, from the sample`() {
        assertEquals(
            "enemy-ship: size=5 pos=(0,5) dir=horizontal",
            LogFormat.enemyShipLine(placement(5, 0, 5, HORIZONTAL)),
        )
        assertEquals("enemy-ship: size=3 pos=(0,7) dir=vertical", LogFormat.enemyShipLine(placement(3, 0, 7, VERTICAL)))
    }

    // shot, enemy-shot

    @Test
    fun `shotLine miss`() {
        assertEquals("shot: pos=(0,2) result=miss", LogFormat.shotLine(Shot(Position(0, 2), MISS)))
    }

    @Test
    fun `shotLine hit`() {
        assertEquals("shot: pos=(7,2) result=hit", LogFormat.shotLine(Shot(Position(7, 2), HIT)))
    }

    @Test
    fun `shotLine sunk has only the ship size, no position and no direction`() {
        val sunkShip = placement(2, 8, 0, HORIZONTAL)

        assertEquals(
            "shot: pos=(8,0) result=sunk ship-size=2",
            LogFormat.shotLine(Shot(Position(8, 0), SUNK, sunkShip)),
        )
    }

    @Test
    fun `shotLine sunk takes the size from the sunk ship, whatever its direction`() {
        val sunkShip = placement(5, 9, 3, VERTICAL)

        assertEquals(
            "shot: pos=(9,7) result=sunk ship-size=5",
            LogFormat.shotLine(Shot(Position(9, 7), SUNK, sunkShip)),
        )
    }

    @Test
    fun `enemyShotLine miss and hit, from the sample`() {
        assertEquals("enemy-shot: pos=(5,4) result=miss", LogFormat.enemyShotLine(Shot(Position(5, 4), MISS)))
        assertEquals("enemy-shot: pos=(5,5) result=hit", LogFormat.enemyShotLine(Shot(Position(5, 5), HIT)))
    }

    @Test
    fun `enemyShotLine sunk has only the ship size, from the sample`() {
        val sunkShip = placement(4, 4, 5, HORIZONTAL)

        assertEquals(
            "enemy-shot: pos=(7,5) result=sunk ship-size=4",
            LogFormat.enemyShotLine(Shot(Position(7, 5), SUNK, sunkShip)),
        )
    }

    // game-over

    @Test
    fun `gameOverLine of a loss, from the sample`() {
        val result = resultOf(PLAYER_2, player1ShotCount = 48, player2ShotCount = 48)

        assertEquals("game-over: result=loss total-shots=48 enemy-total-shots=48", LogFormat.gameOverLine(result))
    }

    @Test
    fun `gameOverLine of a win is written from the perspective of player 1`() {
        val result = resultOf(PLAYER_1, player1ShotCount = 3, player2ShotCount = 2)

        assertEquals("game-over: result=win total-shots=3 enemy-total-shots=2", LogFormat.gameOverLine(result))
    }

    @Test
    fun `gameOverLine puts the shots of player 1 first and those of player 2 second`() {
        val result = resultOf(PLAYER_2, player1ShotCount = 1, player2ShotCount = 100)

        assertEquals("game-over: result=loss total-shots=1 enemy-total-shots=100", LogFormat.gameOverLine(result))
    }

    @Test
    fun `gameOverLine of a game without shots`() {
        assertEquals(
            "game-over: result=win total-shots=0 enemy-total-shots=0",
            LogFormat.gameOverLine(resultOf(PLAYER_1)),
        )
    }

    @Test
    fun `gameOverLine does not show why the game ended`() {
        val sunk = resultOf(PLAYER_2, 5, 6)
        val timeout = resultOf(PLAYER_2, 5, 6).copy(endReason = EndReason.TIMEOUT)
        val invalid = resultOf(PLAYER_2, 5, 6).copy(endReason = EndReason.INVALID_MOVES)

        assertEquals(LogFormat.gameOverLine(sunk), LogFormat.gameOverLine(timeout))
        assertEquals(LogFormat.gameOverLine(sunk), LogFormat.gameOverLine(invalid))
    }
}

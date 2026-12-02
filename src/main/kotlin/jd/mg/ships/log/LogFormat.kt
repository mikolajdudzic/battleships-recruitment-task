package jd.mg.ships.log

import jd.mg.ships.engine.GameResult
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * Pure formatting of the log lines of spec 8. Every `...Line` function returns the event text without the time
 * prefix and without the line feed; [GameLogRecorder] adds both.
 */
@Suppress("UnusedParameter") // skeleton: bodies are TODO() until the logic commit
internal object LogFormat {
    /** [time] as `HH:mm:ss.SSS`, 24 h clock. */
    fun time(time: LocalTime): String = TODO()

    /** The file name `ships-game-yyyyMMdd-HHmmss.log` for [instant] seen in [zone] (spec 8, D7). */
    fun fileName(instant: Instant, zone: ZoneId): String = TODO()

    /** `place-ship: size=n pos=(x,y) dir=...` */
    fun placeShipLine(ship: ShipPlacement): String = TODO()

    /** `shot: pos=(x,y) result=...` for a shot of player 1. */
    fun shotLine(shot: Shot): String = TODO()

    /** `enemy-shot: pos=(x,y) result=...` for a shot of player 2; `sunk` carries `ship-size` of `shot.sunkShip`. */
    fun enemyShotLine(shot: Shot): String = TODO()

    /** `game-over: result=win|loss total-shots=n enemy-total-shots=n`, from player 1's perspective. */
    fun gameOverLine(result: GameResult): String = TODO()

    /** `enemy-ship: size=n pos=(x,y) dir=...` */
    fun enemyShipLine(ship: ShipPlacement): String = TODO()
}

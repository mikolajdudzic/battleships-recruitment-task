package jd.mg.ships.log

import jd.mg.ships.engine.GameResult
import jd.mg.ships.rules.PlayerId
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Pure formatting of the log lines of spec 8. Every `...Line` function returns the event text without the time
 * prefix and without the line feed; [GameLogRecorder] adds both.
 */
internal object LogFormat {
    private val timeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private val fileNameFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

    /** [time] as `HH:mm:ss.SSS`, 24 h clock; finer digits are truncated, not rounded. */
    fun time(time: LocalTime): String = timeFormatter.format(time)

    /** The file name `ships-game-yyyyMMdd-HHmmss.log` for [instant] seen in [zone] (spec 8, D7). */
    fun fileName(instant: Instant, zone: ZoneId): String =
        "ships-game-${fileNameFormatter.format(instant.atZone(zone))}.log"

    /** `place-ship: size=n pos=(x,y) dir=...` */
    fun placeShipLine(ship: ShipPlacement): String = "place-ship: ${shipFields(ship)}"

    /** `shot: pos=(x,y) result=...` for a shot of player 1. */
    fun shotLine(shot: Shot): String = "shot: ${shotFields(shot)}"

    /** `enemy-shot: pos=(x,y) result=...` for a shot of player 2; `sunk` carries `ship-size` of `shot.sunkShip`. */
    fun enemyShotLine(shot: Shot): String = "enemy-shot: ${shotFields(shot)}"

    /** `game-over: result=win|loss total-shots=n enemy-total-shots=n`, from player 1's perspective. */
    fun gameOverLine(result: GameResult): String {
        val outcome: String = if (result.winner == PlayerId.PLAYER_1) "win" else "loss"

        return "game-over: result=$outcome total-shots=${result.player1ShotCount} " +
            "enemy-total-shots=${result.player2ShotCount}"
    }

    /** `enemy-ship: size=n pos=(x,y) dir=...` */
    fun enemyShipLine(ship: ShipPlacement): String = "enemy-ship: ${shipFields(ship)}"

    private fun shipFields(ship: ShipPlacement): String =
        "size=${ship.size} pos=${pos(ship.position)} dir=${ship.direction.name.lowercase()}"

    private fun shotFields(shot: Shot): String {
        val result: String = when (shot.result) {
            ShotResult.MISS -> "miss"
            ShotResult.HIT -> "hit"
            ShotResult.SUNK -> "sunk ship-size=${checkNotNull(shot.sunkShip) { "sunk shot without sunkShip" }.size}"
        }

        return "pos=${pos(shot.position)} result=$result"
    }

    private fun pos(position: Position): String = "(${position.x},${position.y})"
}

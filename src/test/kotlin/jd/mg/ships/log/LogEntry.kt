package jd.mg.ships.log

import jd.mg.ships.rules.PlayerId
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.ShotResult
import java.time.LocalTime

/** One parsed line of a game log (spec 8), from player 1's perspective. [lineNumber] counts from 1. */
internal sealed interface LogEntry {
    val lineNumber: Int
    val time: LocalTime
}

/** `place-ship: size=n pos=(x,y) dir=...`: a ship of player 1. */
internal data class PlaceShipEntry(
    override val lineNumber: Int,
    override val time: LocalTime,
    val ship: ShipPlacement,
) : LogEntry

/**
 * `shot:` ([shooter] is player 1) or `enemy-shot:` ([shooter] is player 2).
 * [sunkShipSize] is set only when [result] is `SUNK`; the log does not say where the sunk ship was.
 */
internal data class ShotEntry(
    override val lineNumber: Int,
    override val time: LocalTime,
    val shooter: PlayerId,
    val position: Position,
    val result: ShotResult,
    val sunkShipSize: Int?,
) : LogEntry

/** `game-over: result=win|loss total-shots=n enemy-total-shots=n`; [winner] is player 1 for `win`. */
internal data class GameOverEntry(
    override val lineNumber: Int,
    override val time: LocalTime,
    val winner: PlayerId,
    val player1ShotCount: Int,
    val player2ShotCount: Int,
) : LogEntry

/** `enemy-ship: size=n pos=(x,y) dir=...`: a ship of player 2. */
internal data class EnemyShipEntry(
    override val lineNumber: Int,
    override val time: LocalTime,
    val ship: ShipPlacement,
) : LogEntry

package jd.mg.ships.engine

import jd.mg.ships.rules.PlayerId
import jd.mg.ships.tournament.api.ShipPlacement

/** Why a game ended (spec 4, 6). */
internal enum class EndReason {
    /** The winner sank the loser's last ship (spec 4, rule 5). */
    FLEET_SUNK,

    /** The loser gave `maxConsecutiveInvalidMoves` invalid answers in a row (spec 6). */
    INVALID_MOVES,

    /** The loser exceeded `moveTimeLimit` or never returned (spec 6). */
    TIMEOUT,
}

/**
 * The outcome of one game (spec 4, 6, 8). The loser is `winner.opponent`.
 * Shot counts include valid shots only (spec 6, 8.1); fleets hold the ships accepted so far,
 * in acceptance order, so they are partial after a forfeit during placement (spec 8).
 */
internal data class GameResult(
    val winner: PlayerId,
    val endReason: EndReason,
    val player1ShotCount: Int,
    val player2ShotCount: Int,
    val player1Fleet: List<ShipPlacement>,
    val player2Fleet: List<ShipPlacement>,
)

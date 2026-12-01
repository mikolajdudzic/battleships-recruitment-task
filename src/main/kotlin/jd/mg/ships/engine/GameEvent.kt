package jd.mg.ships.engine

import jd.mg.ships.rules.PlayerId
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot

/**
 * A perspective-neutral fact of the game, reported by [Game] to its listener synchronously when the fact is
 * decided (ADR 0004, spec 8). Only valid actions are reported: invalid answers and timeouts emit nothing.
 */
internal sealed interface GameEvent {
    /** [player]'s [ship] was accepted by the placement validation (spec 3.2), in acceptance order. */
    data class ShipPlaced(val player: PlayerId, val ship: ShipPlacement) : GameEvent

    /** [shooter] made the valid [shot] (spec 4.1); emitted before `onShotResult` is called. */
    data class ShotFired(val shooter: PlayerId, val shot: Shot) : GameEvent

    /** The game ended with [result], the value `play()` returns; emitted once, as the last event. */
    data class GameOver(val result: GameResult) : GameEvent
}

package jd.mg.ships.engine

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot

/**
 * One side of a game as [Game] sees it; mirrors `Bot` method for method, each call returning an [Answer] (ADR 0004).
 * The bot guard (step 3) is the only adapter from `Bot` and the only trust boundary: [Game] never catches
 * exceptions or measures time, so an exception thrown by a [Player] is an engine bug and propagates.
 */
internal interface Player {
    /** Asks for the next ship, given the ships accepted so far and the sizes still to place (spec 3.3, 6). */
    fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): Answer<ShipPlacement>

    /** Asks for the next shot; a valid answer is one of [availablePositions] (spec 4.1, 6). */
    fun chooseShot(availablePositions: List<Position>): Answer<Position>

    /** Reports the result of this player's own valid shot; not a move (spec 4.2, 6). */
    fun onShotResult(shot: Shot): Answer<Unit>
}

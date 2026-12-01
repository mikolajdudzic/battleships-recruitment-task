package jd.mg.ships.rules

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot

/** The board of one player, shot at by the opponent: the accepted [fleet] and the shots made so far. */
internal class TargetBoard(config: RulesConfig, fleet: List<ShipPlacement>) {
    /** True when the fleet is not empty and every cell of every ship has been hit. */
    val isFleetSunk: Boolean
        get() = TODO()

    /** A shot is valid if the position is on the board and has not been shot before (spec 4.1). */
    fun isValidShot(position: Position): Boolean = TODO()

    /** Every position that is still a valid shot, row by row (`y` in the outer loop, `x` in the inner one). */
    fun unshotPositionList(): List<Position> = TODO()

    /** Shoots at [position], which must be a valid shot, and returns the result (spec 4.1 and 4.2). */
    fun shoot(position: Position): Shot = TODO()
}

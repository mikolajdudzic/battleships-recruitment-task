package jd.mg.ships.rules

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult

/**
 * The board of one player, shot at by the opponent: the [fleet] and the shots made so far.
 * The fleet must already be accepted by the placement validation (spec 3.2): ships on the board,
 * of size at least 1, without overlap. The board does not check this itself.
 */
internal class TargetBoard(config: RulesConfig, fleet: List<ShipPlacement>) {
    private val geometry = Geometry(config)
    private val fleet: List<ShipPlacement> = fleet.toList()
    private val shotSet: MutableSet<Position> = mutableSetOf()

    /** True when the fleet is not empty and every cell of every ship has been hit. */
    val isFleetSunk: Boolean
        get() = fleet.isNotEmpty() && fleet.all(::isSunk)

    /** A shot is valid if the position is on the board and has not been shot before (spec 4.1). */
    fun isValidShot(position: Position): Boolean = geometry.isOnBoard(position) && position !in shotSet

    /** Every position that is still a valid shot, row by row (`y` in the outer loop, `x` in the inner one). */
    fun unshotPositionList(): List<Position> = geometry.allPositionList().filter(::isValidShot)

    /**
     * Shoots at [position], which must be a valid shot, and returns the result (spec 4.1 and 4.2).
     * `sunkShip` is set only on `SUNK`.
     */
    fun shoot(position: Position): Shot {
        require(isValidShot(position)) { "Not a valid shot: $position" }

        val hitShip = fleet.firstOrNull { position in geometry.shipCellList(it) }

        shotSet.add(position)
        return when {
            hitShip == null -> Shot(position, ShotResult.MISS)
            isSunk(hitShip) -> Shot(position, ShotResult.SUNK, hitShip)
            else -> Shot(position, ShotResult.HIT)
        }
    }

    private fun isSunk(ship: ShipPlacement): Boolean = geometry.shipCellList(ship).all { it in shotSet }
}

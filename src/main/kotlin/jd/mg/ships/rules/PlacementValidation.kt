package jd.mg.ships.rules

import jd.mg.ships.tournament.api.ShipPlacement

/** Placement rules of spec 3.2 and 3.3 for the fleet and board given by [config]. */
internal class PlacementValidation(private val config: RulesConfig) {
    private val geometry = Geometry(config)

    /**
     * Sizes still to be placed: the fleet from the config minus one occurrence per accepted ship,
     * in the order of the configuration (spec 3.3).
     */
    fun remainingShipSizeList(accepted: List<ShipPlacement>): List<Int> {
        val remaining = config.fleet.toMutableList()
        accepted.forEach { remaining.remove(it.size) }
        return remaining
    }

    /** A placement is valid if and only if all four rules of spec 3.2 hold. */
    fun validatePlacement(accepted: List<ShipPlacement>, placement: ShipPlacement): Boolean =
        isSizeRemaining(accepted, placement) &&
            fitsOnBoard(placement) &&
            !overlapsAny(accepted, placement) &&
            !sharesEdgeWithAny(accepted, placement)

    /** Rule 1: the size is one of the sizes still to be placed. */
    fun isSizeRemaining(accepted: List<ShipPlacement>, placement: ShipPlacement): Boolean =
        placement.size in remainingShipSizeList(accepted)

    /** Rule 2: every cell lies on the board. */
    fun fitsOnBoard(placement: ShipPlacement): Boolean = geometry.shipCellList(placement).all { geometry.isOnBoard(it) }

    /** Rule 3: some cell is shared with an accepted ship. */
    fun overlapsAny(accepted: List<ShipPlacement>, placement: ShipPlacement): Boolean {
        val occupied = accepted.flatMap(geometry::shipCellList).toSet()
        return geometry.shipCellList(placement).any { it in occupied }
    }

    /** Rule 4: some cell is edge-adjacent to a cell of an accepted ship. Corner touch does not count. */
    fun sharesEdgeWithAny(accepted: List<ShipPlacement>, placement: ShipPlacement): Boolean {
        val occupied = accepted.flatMap(geometry::shipCellList).toSet()
        return geometry.shipCellList(placement).any { cell ->
            geometry.edgeNeighbourList(cell).any { it in occupied }
        }
    }
}

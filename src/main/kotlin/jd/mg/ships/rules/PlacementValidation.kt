package jd.mg.ships.rules

import jd.mg.ships.tournament.api.ShipPlacement

/**
 * Sizes still to be placed: the fleet from [config] minus one occurrence per accepted ship,
 * in the order of the configuration (spec 3.3).
 */
internal fun remainingShipSizes(config: RulesConfig, accepted: List<ShipPlacement>): List<Int> = TODO()

/** A placement is valid if and only if all four rules of spec 3.2 hold. */
internal fun validatePlacement(config: RulesConfig, accepted: List<ShipPlacement>, placement: ShipPlacement): Boolean =
    TODO()

/** Rule 1: the size is one of the sizes still to be placed. */
internal fun isSizeRemaining(config: RulesConfig, accepted: List<ShipPlacement>, placement: ShipPlacement): Boolean =
    TODO()

/** Rule 2: every cell lies on the board. */
internal fun fitsOnBoard(config: RulesConfig, placement: ShipPlacement): Boolean = TODO()

/** Rule 3: some cell is shared with an accepted ship. */
internal fun overlapsAny(accepted: List<ShipPlacement>, placement: ShipPlacement): Boolean = TODO()

/** Rule 4: some cell is edge-adjacent to a cell of an accepted ship. Corner touch does not count. */
internal fun sharesEdgeWithAny(accepted: List<ShipPlacement>, placement: ShipPlacement): Boolean = TODO()

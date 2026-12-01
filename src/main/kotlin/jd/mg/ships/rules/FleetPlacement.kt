package jd.mg.ships.rules

import jd.mg.ships.tournament.api.ShipPlacement

/** State of one player's placement phase: accepted ships and sizes still to be placed. */
internal class FleetPlacement(private val config: RulesConfig) {
    private val acceptedShips = mutableListOf<ShipPlacement>()

    /** Accepted ships in acceptance order. */
    val accepted: List<ShipPlacement>
        get() = acceptedShips.toList()

    /** Sizes still to be placed, in the order of the configuration. */
    val remainingShipSizes: List<Int>
        get() = remainingShipSizes(config, acceptedShips)

    /** True when every ship of the fleet is accepted. */
    val isComplete: Boolean
        get() = remainingShipSizes.isEmpty()

    /** Accepts [placement] and returns true if it is valid; otherwise changes nothing and returns false. */
    fun place(placement: ShipPlacement): Boolean {
        val valid = validatePlacement(config, acceptedShips, placement)
        if (valid) acceptedShips += placement
        return valid
    }
}

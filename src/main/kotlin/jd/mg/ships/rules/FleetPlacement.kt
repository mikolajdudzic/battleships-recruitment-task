package jd.mg.ships.rules

import jd.mg.ships.tournament.api.ShipPlacement

/** State of one player's placement phase: accepted ships and sizes still to be placed. */
internal class FleetPlacement(private val config: RulesConfig) {
    /** Accepted ships in acceptance order. */
    val accepted: List<ShipPlacement>
        get() = TODO()

    /** Sizes still to be placed, in the order of the configuration. */
    val remainingShipSizes: List<Int>
        get() = TODO()

    /** True when every ship of the fleet is accepted. */
    val isComplete: Boolean
        get() = TODO()

    /** Accepts [placement] and returns true if it is valid; otherwise changes nothing and returns false. */
    fun place(placement: ShipPlacement): Boolean = TODO()
}

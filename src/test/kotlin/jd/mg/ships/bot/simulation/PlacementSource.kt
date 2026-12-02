package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.ShipPlacement

/** Where a player hides a fleet: a complete, valid fleet (spec 3) for a [RulesConfig], decided by a seed alone. */
internal fun interface PlacementSource {
    /** The same fleet for the same [config] and [seed]. */
    fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement>
}

/** The planner of the tournament bot, asked for a ship at a time like the engine does (uniform draws today). */
internal object PlannerPlacementSource : PlacementSource {
    override fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement> = TODO()
}

/** The baseline `RandomBot`, driven like the engine does: an independent uniform reference. */
internal object RandomBotPlacementSource : PlacementSource {
    override fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement> = TODO()
}

/**
 * A deliberately different source, to calibrate the harness: every ship is drawn from the valid placements with a
 * weight of `borderFactor ^ (number of its cells on the border)`. Above 1 the ships hug the border, below 1 they
 * keep to the middle, 1 is uniform over the placements of each ship.
 */
internal class BorderBiasedPlacementSource(private val borderFactor: Double) : PlacementSource {
    override fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement> = TODO()

    companion object {
        val edgeHugging = BorderBiasedPlacementSource(EDGE_FACTOR)
        val centreHugging = BorderBiasedPlacementSource(1.0 / EDGE_FACTOR)

        private const val EDGE_FACTOR = 3.0
    }
}

/** [inner] asked with `seed + seedOffset`, so two uniform sources can be compared on different random streams. */
internal class ShiftedSeedPlacementSource(private val inner: PlacementSource, private val seedOffset: Int) :
    PlacementSource {
    override fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement> = TODO()
}

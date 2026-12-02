package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.ShipPlacement

/**
 * How much more (above 1) or less (below 1) a candidate [ship] is wanted than a neutral one (weight 1), given the
 * ships already [accepted]. The soft weights of ADR 0006 are rules of this kind.
 */
internal fun interface PlacementWeight {
    fun weight(config: RulesConfig, accepted: List<ShipPlacement>, ship: ShipPlacement): Double
}

/** The soft placement weights of ADR 0006 (tips 1, 4 and 5 of the page), each as a [PlacementWeight]. */
@Suppress("UnusedParameter") // API skeleton, the logic follows in the next commit
internal object PlacementWeights {
    /** [factor] for a vertical ship of more than one cell, 1 for the others (tip 4). */
    fun vertical(factor: Double): PlacementWeight = PlacementWeight { _, _, _ -> TODO() }

    /** `factor ^ (number of ship cells in the first, the middle and the last column)` (tip 1). */
    fun columns(factor: Double): PlacementWeight = PlacementWeight { _, _, _ -> TODO() }

    /** [factor] for a ship with a cell within two cells (Chebyshev distance) of an accepted ship, else 1 (tip 5). */
    fun grouped(factor: Double): PlacementWeight = PlacementWeight { _, _, _ -> TODO() }

    /** The product of the weights of [ruleList]. */
    fun product(ruleList: List<PlacementWeight>): PlacementWeight = PlacementWeight { _, _, _ -> TODO() }
}

/**
 * A fleet drawn largest ship first, each ship from the valid placements with the weight of [rule]; a dead end starts
 * the fleet again. The same [config] and seed give the same fleet. It measures a weight on its own, away from the
 * planner of the bot.
 */
@Suppress("UnusedPrivateProperty") // API skeleton, the logic follows in the next commit
internal class WeightedPlacementSource(private val rule: PlacementWeight) : PlacementSource {
    override fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement> = TODO()

    companion object {
        /** Each weight pushes by this factor, or by its inverse for the opposite tendency. */
        private const val FACTOR = 3.0

        val vertical = WeightedPlacementSource(PlacementWeights.vertical(FACTOR))
        val horizontal = WeightedPlacementSource(PlacementWeights.vertical(1.0 / FACTOR))
        val avoidingColumns = WeightedPlacementSource(PlacementWeights.columns(1.0 / FACTOR))
        val preferringColumns = WeightedPlacementSource(PlacementWeights.columns(FACTOR))
        val grouped = WeightedPlacementSource(PlacementWeights.grouped(FACTOR))
        val spread = WeightedPlacementSource(PlacementWeights.grouped(1.0 / FACTOR))
        val allTips = WeightedPlacementSource(
            PlacementWeights.product(
                listOf(
                    PlacementWeights.vertical(FACTOR),
                    PlacementWeights.columns(1.0 / FACTOR),
                    PlacementWeights.grouped(FACTOR),
                ),
            ),
        )
    }
}

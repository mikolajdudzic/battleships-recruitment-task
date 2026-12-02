package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.Geometry
import jd.mg.ships.rules.PlacementValidation
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.math.abs
import kotlin.math.pow
import kotlin.random.Random

/**
 * How much more (above 1) or less (below 1) a candidate [ship] is wanted than a neutral one (weight 1), given the
 * ships already [accepted]. The soft weights of ADR 0006 are rules of this kind.
 */
internal fun interface PlacementWeight {
    fun weight(config: RulesConfig, accepted: List<ShipPlacement>, ship: ShipPlacement): Double
}

/** The soft placement weights of ADR 0006 (tips 1, 4 and 5 of the page), each as a [PlacementWeight]. */
internal object PlacementWeights {
    private const val GROUPING_DISTANCE = 2

    /** [factor] for a vertical ship of more than one cell, 1 for the others (tip 4). */
    fun vertical(factor: Double): PlacementWeight = PlacementWeight { _, _, ship ->
        if (ship.size > 1 && ship.direction == Direction.VERTICAL) factor else 1.0
    }

    /** `factor ^ (number of ship cells in the first, the middle and the last column)` (tip 1). */
    fun columns(factor: Double): PlacementWeight = PlacementWeight { config, _, ship ->
        val columnSet: Set<Int> = setOf(0, (config.boardWidth - 1) / 2, config.boardWidth - 1)

        factor.pow(cellList(config, ship).count { it.x in columnSet })
    }

    /** [factor] for a ship with a cell within two cells (Chebyshev distance) of an accepted ship, else 1 (tip 5). */
    fun grouped(factor: Double): PlacementWeight = PlacementWeight { config, accepted, ship ->
        val acceptedCellList: List<Position> = accepted.flatMap { cellList(config, it) }
        val isClose: Boolean = cellList(config, ship).any { cell ->
            acceptedCellList.any { chebyshevDistance(cell, it) <= GROUPING_DISTANCE }
        }

        if (isClose) factor else 1.0
    }

    /** The product of the weights of [ruleList]. */
    fun product(ruleList: List<PlacementWeight>): PlacementWeight = PlacementWeight { config, accepted, ship ->
        ruleList.fold(1.0) { product, rule -> product * rule.weight(config, accepted, ship) }
    }

    private fun cellList(config: RulesConfig, ship: ShipPlacement): List<Position> = Geometry(config).shipCellList(ship)

    private fun chebyshevDistance(a: Position, b: Position): Int = maxOf(abs(a.x - b.x), abs(a.y - b.y))
}

/**
 * A fleet drawn largest ship first, each ship from the valid placements with the weight of [rule]; a dead end starts
 * the fleet again. The same [config] and seed give the same fleet. It measures a weight on its own, away from the
 * planner of the bot.
 */
internal class WeightedPlacementSource(private val rule: PlacementWeight) : PlacementSource {
    override fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement> =
        WeightedDrawing(config, rule, seed).fleetList()

    companion object {
        /** Each weight pushes by this factor, or by its inverse for the opposite tendency. */
        private const val FACTOR = 3.0

        /** No weight: each ship uniform over its valid placements, the reference of the weighted sources. */
        val neutral = WeightedPlacementSource(PlacementWeights.product(emptyList()))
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

/** One draw of a fleet by [WeightedPlacementSource]: the rules and the random stream of one seed. */
internal class WeightedDrawing(
    private val config: RulesConfig,
    private val rule: PlacementWeight,
    private val seed: Int,
) {
    private val random = Random(seed)
    private val geometry = Geometry(config)
    private val validation = PlacementValidation(config)

    fun fleetList(): List<ShipPlacement> {
        val sizeList: List<Int> = config.fleet.sortedDescending()

        for (attempt in 1..MAX_ATTEMPT_COUNT) {
            val fleetList: List<ShipPlacement>? = attempt(sizeList)

            if (fleetList != null) return fleetList
        }
        error("no complete fleet in $MAX_ATTEMPT_COUNT attempts, seed $seed, $config")
    }

    /** All ships of [sizeList] in order, or `null` when a ship has no valid placement left. */
    private fun attempt(sizeList: List<Int>): List<ShipPlacement>? {
        var accepted: List<ShipPlacement> = emptyList()

        for (size in sizeList) {
            val validList: List<ShipPlacement> = candidateList(size).filter {
                validation.validatePlacement(accepted, it)
            }

            if (validList.isEmpty()) return null

            accepted = accepted + draw(accepted, validList)
        }
        return accepted
    }

    private fun candidateList(size: Int): List<ShipPlacement> =
        geometry.allPositionList().flatMap { directionCandidateList(size, it) }

    private fun directionCandidateList(size: Int, position: Position): List<ShipPlacement> {
        val directionList: List<Direction> = if (size == 1) listOf(Direction.HORIZONTAL) else Direction.entries

        return directionList.map { ShipPlacement(size, position, it) }
    }

    private fun draw(accepted: List<ShipPlacement>, validList: List<ShipPlacement>): ShipPlacement {
        val weightList: List<Double> = validList.map { rule.weight(config, accepted, it) }
        val target: Double = random.nextDouble() * weightList.sum()
        val cumulativeList: List<Double> = weightList.runningFold(0.0) { sum, weight -> sum + weight }.drop(1)
        val index: Int = cumulativeList.indexOfFirst { it > target }

        return validList[if (index < 0) validList.lastIndex else index]
    }

    private companion object {
        const val MAX_ATTEMPT_COUNT = 1_000
    }
}

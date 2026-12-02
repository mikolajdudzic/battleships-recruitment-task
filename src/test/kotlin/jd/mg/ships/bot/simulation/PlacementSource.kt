package jd.mg.ships.bot.simulation

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.bot.BotBoard
import jd.mg.ships.bot.PlacementPlanner
import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.Geometry
import jd.mg.ships.rules.PlacementValidation
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.math.pow
import kotlin.random.Random

/** Where a player hides a fleet: a complete, valid fleet (spec 3) for a [RulesConfig], decided by a seed alone. */
internal fun interface PlacementSource {
    /** The same fleet for the same [config] and [seed]. */
    fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement>
}

/** What the engine asks of a player: the next ship, given the accepted ships and the sizes still to place. */
private fun interface ShipChooser {
    fun next(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement
}

/** The fleet [chooser] builds when asked for one ship at a time, like the engine does (spec 3.3). */
private fun engineFleetList(config: RulesConfig, chooser: ShipChooser, description: String): List<ShipPlacement> {
    val fleet = FleetPlacement(config)

    repeat(config.fleet.size) { fleet.place(chooser.next(fleet.accepted, fleet.remainingShipSizes)) }
    check(fleet.isComplete) { "$description did not complete the fleet, $config" }
    return fleet.accepted
}

/**
 * The planner of the tournament bot, asked for a ship at a time like the engine does (`FleetPlacement`, then
 * `planner.next(ownFleet, remainingShipSizes)`). It is the reference "uniform" source as long as the planner draws
 * uniformly; when weights come into the planner, this source measures the weighted planner and the neutral reference
 * is [RandomBotPlacementSource]. It uses the planner directly, not `TournamentBot`, which has the 10 x 10 board only.
 */
internal object PlannerPlacementSource : PlacementSource {
    override fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement> {
        val planner = PlacementPlanner(BotBoard(config.boardWidth, config.boardHeight), Random(seed))

        return engineFleetList(config, ShipChooser(planner::next), "the planner, seed $seed")
    }
}

/** The baseline `RandomBot`, driven like the engine does: an independent uniform reference. */
internal object RandomBotPlacementSource : PlacementSource {
    override fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement> {
        val bot = RandomBot(config, Random(seed))

        return engineFleetList(config, ShipChooser(bot::placeShip), "the random bot, seed $seed")
    }
}

/**
 * A deliberately different source, to calibrate the harness: the ships are placed largest first, each drawn from the
 * valid placements with a weight of `borderFactor ^ (number of its cells on the border)`. Above 1 the ships hug the
 * border, below 1 they keep to the middle, 1 is uniform over the placements of each ship. A dead end starts the fleet
 * again.
 */
internal class BorderBiasedPlacementSource(private val borderFactor: Double) : PlacementSource {
    override fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement> =
        BorderDrawing(config, borderFactor, seed).fleetList()

    companion object {
        val edgeHugging = BorderBiasedPlacementSource(EDGE_FACTOR)
        val centreHugging = BorderBiasedPlacementSource(1.0 / EDGE_FACTOR)

        private const val EDGE_FACTOR = 3.0
    }
}

/** One draw of a fleet by [BorderBiasedPlacementSource]: the rules and the random stream of one seed. */
private class BorderDrawing(private val config: RulesConfig, private val borderFactor: Double, private val seed: Int) {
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
            val candidateList: List<ShipPlacement> = candidateList(size)
            val validList: List<ShipPlacement> = candidateList.filter { validation.validatePlacement(accepted, it) }

            if (validList.isEmpty()) return null

            accepted = accepted + draw(validList)
        }
        return accepted
    }

    private fun candidateList(size: Int): List<ShipPlacement> =
        geometry.allPositionList().flatMap { directionCandidateList(size, it) }

    private fun directionCandidateList(size: Int, position: Position): List<ShipPlacement> {
        val directionList: List<Direction> = if (size == 1) listOf(Direction.HORIZONTAL) else Direction.entries

        return directionList.map { ShipPlacement(size, position, it) }
    }

    private fun draw(validList: List<ShipPlacement>): ShipPlacement {
        val weightList: List<Double> = validList.map(::weight)
        val target: Double = random.nextDouble() * weightList.sum()
        val cumulativeList: List<Double> = weightList.runningFold(0.0) { sum, weight -> sum + weight }.drop(1)
        val index: Int = cumulativeList.indexOfFirst { it > target }

        return validList[if (index < 0) validList.lastIndex else index]
    }

    private fun weight(ship: ShipPlacement): Double {
        val cellList: List<Position> = geometry.shipCellList(ship)

        return borderFactor.pow(cellList.count(::isBorder))
    }

    private fun isBorder(position: Position): Boolean = position.x == 0 ||
        position.y == 0 ||
        position.x == config.boardWidth - 1 ||
        position.y == config.boardHeight - 1

    private companion object {
        const val MAX_ATTEMPT_COUNT = 1_000
    }
}

/** [inner] asked with `seed + seedOffset`, so two uniform sources can be compared on different random streams. */
internal class ShiftedSeedPlacementSource(private val inner: PlacementSource, private val seedOffset: Int) :
    PlacementSource {
    override fun fleetList(config: RulesConfig, seed: Int): List<ShipPlacement> =
        inner.fleetList(config, seed + seedOffset)
}

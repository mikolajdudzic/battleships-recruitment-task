package jd.mg.ships.bot.simulation

import jd.mg.ships.bot.TournamentBot
import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every source gives a complete, valid fleet, decided by the seed; the biased ones really are biased. */
class PlacementSourceTest {
    private val configList: List<RulesConfig> = listOf(
        RulesConfig.DEFAULT,
        RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2)),
        RulesConfig(boardWidth = 5, boardHeight = 5, fleet = listOf(5, 5, 5)),
    )

    private val sourceMap: Map<String, PlacementSource> = mapOf(
        "planner" to PlannerPlacementSource,
        "random bot" to RandomBotPlacementSource,
        "edge hugging" to BorderBiasedPlacementSource.edgeHugging,
        "centre hugging" to BorderBiasedPlacementSource.centreHugging,
        "neutral" to WeightedPlacementSource.neutral,
        "vertical" to WeightedPlacementSource.vertical,
        "horizontal" to WeightedPlacementSource.horizontal,
        "avoiding columns" to WeightedPlacementSource.avoidingColumns,
        "preferring columns" to WeightedPlacementSource.preferringColumns,
        "grouped" to WeightedPlacementSource.grouped,
        "spread" to WeightedPlacementSource.spread,
        "all tips" to WeightedPlacementSource.allTips,
        "shifted" to ShiftedSeedPlacementSource(PlannerPlacementSource, 1000),
    )

    @Test
    fun `every source gives a complete valid fleet of the configured sizes, on every configuration`() {
        for ((name, source) in sourceMap) {
            for (config in configList) {
                for (seed in 0 until SEED_COUNT) assertCompleteValidFleet(source, config, seed, "$name, seed $seed")
            }
        }
    }

    private fun assertCompleteValidFleet(source: PlacementSource, config: RulesConfig, seed: Int, message: String) {
        val fleetList: List<ShipPlacement> = source.fleetList(config, seed)
        val fleet = FleetPlacement(config)

        for (ship in fleetList) assertTrue(fleet.place(ship), "$ship is invalid: $message, $config")
        assertTrue(fleet.isComplete, "$message, $config")
        assertEquals(config.fleet.sorted(), fleetList.map { it.size }.sorted(), "$message, $config")
    }

    @Test
    fun `the same seed gives the same fleet and different seeds give different fleets`() {
        for ((name, source) in sourceMap) {
            val fleetSet: Set<List<ShipPlacement>> = (0 until DISTINCT_SEED_COUNT).map {
                assertEquals(source.fleetList(RulesConfig.DEFAULT, it), source.fleetList(RulesConfig.DEFAULT, it), name)
                source.fleetList(RulesConfig.DEFAULT, it)
            }.toSet()

            assertTrue(fleetSet.size > DISTINCT_SEED_COUNT / 2, "$name: ${fleetSet.size} distinct fleets")
        }
    }

    @Test
    fun `the planner source is the tournament bot placing like the engine does`() {
        for (seed in 0 until SEED_COUNT) {
            val bot = TournamentBot(Random(seed))
            val fleet = FleetPlacement(RulesConfig.DEFAULT)

            repeat(RulesConfig.DEFAULT.fleet.size) {
                fleet.place(bot.placeShip(fleet.accepted, fleet.remainingShipSizes))
            }

            assertEquals(fleet.accepted, PlannerPlacementSource.fleetList(RulesConfig.DEFAULT, seed), "seed $seed")
        }
    }

    @Test
    fun `the shifted source asks the inner source with the shifted seed`() {
        val shifted = ShiftedSeedPlacementSource(PlannerPlacementSource, 1000)

        for (seed in 0 until SEED_COUNT) {
            val expected: List<ShipPlacement> = PlannerPlacementSource.fleetList(RulesConfig.DEFAULT, seed + 1000)

            assertEquals(expected, shifted.fleetList(RulesConfig.DEFAULT, seed), "seed $seed")
        }
    }

    @Test
    fun `edge hugging puts more ship cells on the border than uniform, and centre hugging fewer`() {
        val edge: Double = meanBorderCellCount(BorderBiasedPlacementSource.edgeHugging)
        val uniform: Double = meanBorderCellCount(PlannerPlacementSource)
        val centre: Double = meanBorderCellCount(BorderBiasedPlacementSource.centreHugging)

        assertTrue(edge > uniform + MARGIN, "edge $edge, uniform $uniform")
        assertTrue(uniform > centre + MARGIN, "uniform $uniform, centre $centre")
    }

    @Test
    fun `vertical gives more vertical ships than uniform, and horizontal fewer`() {
        val vertical: Double = meanOf(WeightedPlacementSource.vertical, ::verticalShipCount)
        val uniform: Double = meanOf(PlannerPlacementSource, ::verticalShipCount)
        val horizontal: Double = meanOf(WeightedPlacementSource.horizontal, ::verticalShipCount)

        assertTrue(vertical > uniform + SHIP_MARGIN, "vertical $vertical, uniform $uniform")
        assertTrue(uniform > horizontal + SHIP_MARGIN, "uniform $uniform, horizontal $horizontal")
    }

    @Test
    fun `avoiding columns puts fewer cells in the first, middle and last column than uniform, preferring more`() {
        val avoiding: Double = meanOf(WeightedPlacementSource.avoidingColumns, ::guessedColumnCellCount)
        val uniform: Double = meanOf(PlannerPlacementSource, ::guessedColumnCellCount)
        val preferring: Double = meanOf(WeightedPlacementSource.preferringColumns, ::guessedColumnCellCount)

        assertTrue(avoiding < uniform - MARGIN, "avoiding $avoiding, uniform $uniform")
        assertTrue(uniform < preferring - MARGIN, "uniform $uniform, preferring $preferring")
    }

    @Test
    fun `grouped puts more pairs of ships close to each other than uniform, and spread fewer`() {
        val grouped: Double = meanOf(WeightedPlacementSource.grouped, ::closePairCount)
        val uniform: Double = meanOf(PlannerPlacementSource, ::closePairCount)
        val spread: Double = meanOf(WeightedPlacementSource.spread, ::closePairCount)

        assertTrue(grouped > uniform + PAIR_MARGIN, "grouped $grouped, uniform $uniform")
        assertTrue(uniform > spread + PAIR_MARGIN, "uniform $uniform, spread $spread")
    }

    private fun meanOf(source: PlacementSource, measure: (List<ShipPlacement>) -> Int): Double =
        (0 until BIAS_SEED_COUNT).map { measure(source.fleetList(RulesConfig.DEFAULT, it)) }.average()

    private fun verticalShipCount(fleetList: List<ShipPlacement>): Int =
        fleetList.count { it.size > 1 && it.direction == Direction.VERTICAL }

    private fun guessedColumnCellCount(fleetList: List<ShipPlacement>): Int =
        fleetList.flatMap { cellList(it) }.count { it.x in GUESSED_COLUMN_SET }

    /**
     * Pairs of ships with a cell within two cells (Chebyshev distance) of a cell of the other. It counts pairs, not
     * ships: on a 10 x 10 board nearly every ship is close to some other one, so a count of ships saturates.
     */
    private fun closePairCount(fleetList: List<ShipPlacement>): Int = fleetList.indices.sumOf { i ->
        (i + 1 until fleetList.size).count { areClose(fleetList[i], fleetList[it]) }
    }

    private fun areClose(ship: ShipPlacement, other: ShipPlacement): Boolean {
        val otherCellList: List<Position> = cellList(other)

        return cellList(ship).any { cell -> otherCellList.any { chebyshevDistance(cell, it) <= 2 } }
    }

    private fun chebyshevDistance(a: Position, b: Position): Int = maxOf(abs(a.x - b.x), abs(a.y - b.y))

    private fun meanBorderCellCount(source: PlacementSource): Double {
        val config: RulesConfig = RulesConfig.DEFAULT
        val countList: List<Int> = (0 until BIAS_SEED_COUNT).map {
            borderCellCount(config, source.fleetList(config, it))
        }

        return countList.average()
    }

    private fun borderCellCount(config: RulesConfig, fleetList: List<ShipPlacement>): Int {
        val cellList: List<Position> = fleetList.flatMap { cellList(it) }

        return cellList.count { isBorder(config, it) }
    }

    private fun cellList(ship: ShipPlacement): List<Position> = List(ship.size) { i ->
        if (ship.direction == Direction.HORIZONTAL) {
            Position(ship.position.x + i, ship.position.y)
        } else {
            Position(ship.position.x, ship.position.y + i)
        }
    }

    private fun isBorder(config: RulesConfig, position: Position): Boolean = position.x == 0 ||
        position.y == 0 ||
        position.x == config.boardWidth - 1 ||
        position.y == config.boardHeight - 1

    private companion object {
        const val SEED_COUNT = 20
        const val DISTINCT_SEED_COUNT = 10
        const val BIAS_SEED_COUNT = 300
        const val MARGIN = 2.0
        const val SHIP_MARGIN = 0.5
        const val PAIR_MARGIN = 0.4
        val GUESSED_COLUMN_SET: Set<Int> = setOf(0, 4, 9)
    }
}

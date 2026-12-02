package jd.mg.ships.bot

import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.PlacementValidation
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * The placement plan of ADR 0006 against spec 3: every answer is valid by 3.2 (checked by the engine's own
 * [FleetPlacement]) and the fleet always gets complete, also on a dense board (3.3), however the engine
 * answers (accepts, rejects, accepts another ship than the planned one).
 */
class PlacementPlannerTest {
    private val seedRange: IntRange = 0 until SEED_COUNT
    private val fewSeedRange: IntRange = 0 until FEW_SEED_COUNT

    /** 5 x 5 with three ships of size 5: by hand only the rows 0, 2, 4 work, or only the columns 0, 2, 4. */
    private val denseConfig = RulesConfig(boardWidth = 5, boardHeight = 5, fleet = listOf(5, 5, 5))

    /** 10 x 10 with five ships of size 10: five parallel full rows (or columns), two empty lines apart at least. */
    private val lineConfig = RulesConfig(boardWidth = 10, boardHeight = 10, fleet = List(5) { 10 })

    private val configList: List<RulesConfig> = listOf(
        RulesConfig.DEFAULT,
        RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2)),
        RulesConfig(boardWidth = 4, boardHeight = 6, fleet = listOf(3, 2, 2)),
        RulesConfig(boardWidth = 5, boardHeight = 3, fleet = listOf(2)),
        RulesConfig(boardWidth = 7, boardHeight = 7, fleet = List(4) { 7 }),
        denseConfig,
        lineConfig,
    )

    /** The row of a horizontal ship, the column of a vertical one. */
    private fun lineOf(ship: ShipPlacement): Int =
        if (ship.direction == Direction.HORIZONTAL) ship.position.y else ship.position.x

    private fun planner(config: RulesConfig, seed: Int) =
        PlacementPlanner(BotBoard(config.boardWidth, config.boardHeight), Random(seed))

    /**
     * Plays the placement phase like the engine: asks for a ship, accepts it if valid. Starts from [start] (ships the
     * engine already holds). Fails on the first invalid answer.
     */
    private fun placedFleetList(
        config: RulesConfig,
        seed: Int,
        start: List<ShipPlacement> = emptyList(),
    ): List<ShipPlacement> {
        val planner: PlacementPlanner = planner(config, seed)
        val fleet = FleetPlacement(config)

        start.forEach { assertTrue(fleet.place(it), "start $it") }
        while (!fleet.isComplete) {
            val placement: ShipPlacement = planner.next(fleet.accepted, fleet.remainingShipSizes)

            assertTrue(fleet.place(placement), "invalid $placement after ${fleet.accepted}, seed $seed, $config")
        }
        return fleet.accepted
    }

    @Test
    fun `every answer is valid and the fleet is complete, on every configuration`() {
        for (config in configList) {
            for (seed in seedRange) {
                val fleet: List<ShipPlacement> = placedFleetList(config, seed)

                assertEquals(config.fleet.sorted(), fleet.map { it.size }.sorted(), "seed $seed, $config")
            }
        }
    }

    @Test
    fun `on 5 x 5 with three ships of size 5 the ships are three parallel lines`() {
        for (seed in seedRange) {
            val fleet: List<ShipPlacement> = placedFleetList(denseConfig, seed)
            val lineSet: Set<Int> = fleet.map(::lineOf).toSet()

            assertEquals(1, fleet.map { it.direction }.toSet().size, "seed $seed: $fleet")
            assertEquals(setOf(0, 2, 4), lineSet, "seed $seed: $fleet")
        }
    }

    @Test
    fun `on 10 x 10 with five ships of size 10 the ships are five parallel lines`() {
        for (seed in seedRange) {
            val fleet: List<ShipPlacement> = placedFleetList(lineConfig, seed)

            assertEquals(1, fleet.map { it.direction }.toSet().size, "seed $seed: $fleet")
        }
    }

    @Test
    fun `the same seed gives the same fleet and different seeds give different fleets`() {
        val fleetList: List<List<ShipPlacement>> = fewSeedRange.map { placedFleetList(RulesConfig.DEFAULT, it) }

        for (seed in fewSeedRange) {
            assertEquals(fleetList[seed], placedFleetList(RulesConfig.DEFAULT, seed), "seed $seed")
        }
        assertTrue(fleetList.toSet().size > FEW_SEED_COUNT / 2, "only ${fleetList.toSet().size} different fleets")
    }

    @Test
    fun `the first ship is drawn uniformly over its placements`() {
        // 4 x 2, fleet [2]: horizontal (4 - 2 + 1) * 2 = 6, vertical (2 - 2 + 1) * 4 = 4.
        // Ten placements, about 100 each.
        val board = BotBoard(width = 4, height = 2)
        val firstList: List<ShipPlacement> =
            (0 until UNIFORM_SEED_COUNT).map { PlacementPlanner(board, Random(it)).next(emptyList(), listOf(2)) }
        val countMap: Map<ShipPlacement, Int> = firstList.groupingBy { it }.eachCount()

        assertEquals(10, countMap.size)
        assertTrue(countMap.values.all { it > MIN_UNIFORM_COUNT }, "counts: $countMap")
        assertTrue(countMap.values.all { it < MAX_UNIFORM_COUNT }, "counts: $countMap")
    }

    @Test
    fun `the answers do not depend on the order of the remaining sizes`() {
        val config: RulesConfig = RulesConfig.DEFAULT

        for (seed in fewSeedRange) {
            val planner: PlacementPlanner = planner(config, seed)
            val fleet = FleetPlacement(config)

            repeat(config.fleet.size) {
                val shuffled: List<Int> = fleet.remainingShipSizes.shuffled(Random(seed + it))

                assertTrue(fleet.place(planner.next(fleet.accepted, shuffled)), "seed $seed")
            }
            assertTrue(fleet.isComplete, "seed $seed")
        }
    }

    @Test
    fun `a fleet that the engine already holds is completed, whoever placed it`() {
        val config: RulesConfig = RulesConfig.DEFAULT
        val handMadeList: List<ShipPlacement> = listOf(
            ShipPlacement(5, Position(0, 0), Direction.HORIZONTAL),
            ShipPlacement(4, Position(0, 2), Direction.HORIZONTAL),
            ShipPlacement(3, Position(9, 0), Direction.VERTICAL),
        )

        for (seed in seedRange) {
            val fleet: List<ShipPlacement> = placedFleetList(config, seed, handMadeList)

            assertEquals(config.fleet.sorted(), fleet.map { it.size }.sorted(), "seed $seed")
        }
    }

    @Test
    fun `a dense fleet is completed from the only ship that leaves a completion`() {
        // 5 x 5, [5, 5, 5]: with a ship in row 2 the other two can only be rows 0 and 4. By hand.
        val middle = ShipPlacement(5, Position(0, 2), Direction.HORIZONTAL)

        for (seed in fewSeedRange) {
            val fleet: List<ShipPlacement> = placedFleetList(denseConfig, seed, listOf(middle))

            assertEquals(setOf(0, 2, 4), fleet.map { it.position.y }.toSet(), "seed $seed: $fleet")
        }
    }

    @Test
    fun `the ship that the engine accepts instead of the planned one is built into the new plan`() {
        val config: RulesConfig = RulesConfig.DEFAULT
        val optionList: List<ShipPlacement> = listOf(
            ShipPlacement(2, Position(0, 0), Direction.HORIZONTAL),
            ShipPlacement(2, Position(8, 9), Direction.HORIZONTAL),
        )

        for (seed in seedRange) {
            val planner: PlacementPlanner = planner(config, seed)
            val fleet = FleetPlacement(config)
            val planned: ShipPlacement = planner.next(fleet.accepted, fleet.remainingShipSizes)

            assertTrue(fleet.place(optionList.first { it != planned }))
            while (!fleet.isComplete) {
                val placement: ShipPlacement = planner.next(fleet.accepted, fleet.remainingShipSizes)

                assertTrue(fleet.place(placement), "invalid $placement after ${fleet.accepted}, seed $seed")
            }
        }
    }

    @Test
    fun `on a dense board the engine may accept another ship than the planned one and the fleet still gets complete`() {
        val optionList: List<ShipPlacement> = listOf(
            ShipPlacement(5, Position(0, 2), Direction.HORIZONTAL),
            ShipPlacement(5, Position(0, 4), Direction.HORIZONTAL),
        )

        for (seed in seedRange) {
            val planner: PlacementPlanner = planner(denseConfig, seed)
            val fleet = FleetPlacement(denseConfig)
            val planned: ShipPlacement = planner.next(fleet.accepted, fleet.remainingShipSizes)

            assertTrue(fleet.place(optionList.first { it != planned }))
            while (!fleet.isComplete) {
                val placement: ShipPlacement = planner.next(fleet.accepted, fleet.remainingShipSizes)

                assertTrue(fleet.place(placement), "invalid $placement after ${fleet.accepted}, seed $seed")
            }
        }
    }

    @Test
    fun `a call with the same fleet is a retry, every answer is valid and no answer repeats`() {
        val config: RulesConfig = RulesConfig.DEFAULT
        val validation = PlacementValidation(config)

        for (seed in fewSeedRange) {
            val planner: PlacementPlanner = planner(config, seed)
            val answerList: List<ShipPlacement> = List(RETRY_COUNT) { planner.next(emptyList(), config.fleet) }

            assertEquals(RETRY_COUNT, answerList.toSet().size, "seed $seed: $answerList")
            assertTrue(answerList.all { validation.validatePlacement(emptyList(), it) }, "seed $seed: $answerList")
        }
    }

    @Test
    fun `the same ships in another order are the same fleet, so the call is a retry`() {
        val config: RulesConfig = RulesConfig.DEFAULT
        val first = ShipPlacement(5, Position(0, 0), Direction.HORIZONTAL)
        val second = ShipPlacement(4, Position(0, 2), Direction.HORIZONTAL)
        val remaining: List<Int> = listOf(4, 3, 3, 3, 2, 2, 2, 2)

        for (seed in fewSeedRange) {
            val planner: PlacementPlanner = planner(config, seed)
            val answer: ShipPlacement = planner.next(listOf(first, second), remaining)

            assertNotEquals(answer, planner.next(listOf(second, first), remaining), "seed $seed")
        }
    }

    /**
     * Plays the placement phase, but the engine rejects the first [rejectCount] answers asked when [rejectAt] ships
     * are accepted (its own rule that the bot does not know). Returns the rejected answers and the final fleet.
     */
    private fun rejectedAndFleet(
        config: RulesConfig,
        seed: Int,
        rejectAt: Int,
        rejectCount: Int,
    ): Pair<List<ShipPlacement>, List<ShipPlacement>> {
        val planner: PlacementPlanner = planner(config, seed)
        val fleet = FleetPlacement(config)
        val validation = PlacementValidation(config)
        var rejectedList: List<ShipPlacement> = emptyList()

        while (!fleet.isComplete) {
            val placement: ShipPlacement = planner.next(fleet.accepted, fleet.remainingShipSizes)

            assertTrue(validation.validatePlacement(fleet.accepted, placement), "invalid $placement, seed $seed")
            if (fleet.accepted.size == rejectAt && rejectedList.size < rejectCount) {
                rejectedList = rejectedList + placement
            } else {
                assertTrue(fleet.place(placement))
            }
        }
        return Pair(rejectedList, fleet.accepted)
    }

    @Test
    fun `answers rejected one after another are all different and none is offered again later`() {
        val config: RulesConfig = RulesConfig.DEFAULT

        for (rejectAt in listOf(0, 4, 9)) {
            for (seed in seedRange) {
                val (rejectedList: List<ShipPlacement>, fleet: List<ShipPlacement>) =
                    rejectedAndFleet(config, seed, rejectAt, rejectCount = 5)

                assertEquals(5, rejectedList.toSet().size, "seed $seed, at $rejectAt: $rejectedList")
                assertEquals(emptyList(), fleet.filter { it in rejectedList }, "seed $seed, at $rejectAt")
                assertEquals(config.fleet.sorted(), fleet.map { it.size }.sorted(), "seed $seed, at $rejectAt")
            }
        }
    }

    @Test
    fun `when the plan dead-ends the answer is any valid placement`() {
        // 7 x 1, [2, 2], a ship in the cells 2 and 3: the cells 1 and 4 are blocked, so the only valid placement
        // is (5,0) horizontal, although no second ship fits after it. By hand.
        val board = BotBoard(width = 7, height = 1)
        val own = ShipPlacement(2, Position(2, 0), Direction.HORIZONTAL)

        for (seed in fewSeedRange) {
            val answer: ShipPlacement = PlacementPlanner(board, Random(seed)).next(listOf(own), listOf(2, 2))

            assertEquals(ShipPlacement(2, Position(5, 0), Direction.HORIZONTAL), answer, "seed $seed")
        }
    }

    @Test
    fun `nothing valid is left, nothing remains or a size fits nowhere, and still some ship is returned`() {
        val board = BotBoard(width = 4, height = 2)
        val blocking = ShipPlacement(2, Position(1, 0), Direction.HORIZONTAL)
        val offBoard = ShipPlacement(3, Position(9, 9), Direction.VERTICAL)
        val overlapping: List<ShipPlacement> = listOf(blocking, blocking)

        for (seed in fewSeedRange) {
            val planner = PlacementPlanner(board, Random(seed))

            assertEquals(2, planner.next(listOf(blocking), listOf(2)).size, "no valid cell is left")
            assertTrue(PlacementPlanner(board, Random(seed)).next(emptyList(), emptyList()).size >= 1)
            assertEquals(9, PlacementPlanner(board, Random(seed)).next(emptyList(), listOf(9)).size)
            assertEquals(2, PlacementPlanner(board, Random(seed)).next(listOf(offBoard), listOf(2)).size)
            assertEquals(2, PlacementPlanner(board, Random(seed)).next(overlapping, listOf(2)).size)
        }
    }

    @Test
    fun `a board where no completion exists still gives a ship of a remaining size`() {
        // 5 x 5, [5, 5, 5], a ship in row 1: rows 3 and 4 touch, so no completion exists. By hand.
        val first = ShipPlacement(5, Position(0, 1), Direction.HORIZONTAL)

        for (seed in fewSeedRange) {
            val answer: ShipPlacement = planner(denseConfig, seed).next(listOf(first), listOf(5, 5))

            assertEquals(5, answer.size, "seed $seed")
        }
    }

    @Test
    fun `a ship may touch another one by a corner and never by an edge`() {
        // 4 x 2, fleet [2, 2], first ship at (0,0)-(1,0): by hand, only (2,1) horizontal and (3,0) vertical are valid.
        val board = BotBoard(width = 4, height = 2)
        val first = ShipPlacement(2, Position(0, 0), Direction.HORIZONTAL)
        val cornerTouch = ShipPlacement(2, Position(2, 1), Direction.HORIZONTAL)
        val apart = ShipPlacement(2, Position(3, 0), Direction.VERTICAL)
        val answerList: List<ShipPlacement> =
            fewSeedRange.map { PlacementPlanner(board, Random(it)).next(listOf(first), listOf(2)) }

        assertTrue(answerList.all { it == cornerTouch || it == apart }, "answers: ${answerList.toSet()}")
        assertTrue(cornerTouch in answerList, "a corner touch is legal, but was never chosen")
        assertTrue(apart in answerList)
    }

    private companion object {
        const val SEED_COUNT = 200
        const val FEW_SEED_COUNT = 40
        const val UNIFORM_SEED_COUNT = 1000
        const val MIN_UNIFORM_COUNT = 55
        const val MAX_UNIFORM_COUNT = 150
        const val RETRY_COUNT = 8
    }
}

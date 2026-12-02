package jd.mg.ships.bot

import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The hard cases of the placement plan (spec 7: at most 50 ms per call, a retry never repeats the last answer):
 * a state that has no completion at all, the answers when only the last resort is left, and the re-plan after the
 * engine disagrees.
 */
class PlacementPlannerWorstCaseTest {
    private val fewSeedRange: IntRange = 0 until FEW_SEED_COUNT

    /** The default fleet and four more ships: 49 of 100 cells, and no complete fleet exists (the search must fail). */
    private val noCompletionFleet: List<Int> = RulesConfig.DEFAULT.fleet + listOf(5, 5, 5, 4)

    private fun millisSince(start: Long): Double = (System.nanoTime() - start) / NANOS_PER_MILLI

    @Test
    fun `when no complete fleet exists every call of the planner stays far under 50 ms, retries included`() {
        var slowestMillis = 0.0

        for (seed in fewSeedRange) {
            val planner = PlacementPlanner(BotBoard(), Random(seed))

            repeat(RETRY_COUNT) {
                val start: Long = System.nanoTime()

                planner.next(emptyList(), noCompletionFleet)
                slowestMillis = maxOf(slowestMillis, millisSince(start))
            }
        }
        assertTrue(slowestMillis < LIMIT_MILLIS, "the slowest call took $slowestMillis ms")
    }

    @Test
    fun `the first placeShip of a fresh bot is under 50 ms also when no complete fleet exists`() {
        var slowestMillis = 0.0

        for (seed in fewSeedRange) {
            val bot = TournamentBot(Random(seed))
            val start: Long = System.nanoTime()

            bot.placeShip(emptyList(), noCompletionFleet)
            slowestMillis = maxOf(slowestMillis, millisSince(start))
        }
        assertTrue(slowestMillis < LIMIT_MILLIS, "the slowest first call took $slowestMillis ms")
    }

    @Test
    fun `a retry never repeats an answer while an unrejected placement exists, down to the last resort`() {
        // 5 x 5, [5, 5, 5], a ship in row 1: only the rows 3 and 4 are valid, and no completion exists. By hand.
        // After those two, no valid placement is left: the answer is a placement that the engine rejects, but the
        // ten placements of size 5 on the board are only used up after ten answers.
        val board = BotBoard(width = 5, height = 5)
        val first = ShipPlacement(5, Position(0, 1), Direction.HORIZONTAL)
        val validSet: Set<ShipPlacement> = setOf(
            ShipPlacement(5, Position(0, 3), Direction.HORIZONTAL),
            ShipPlacement(5, Position(0, 4), Direction.HORIZONTAL),
        )

        for (seed in fewSeedRange) {
            val planner = PlacementPlanner(board, Random(seed))
            val answerList: List<ShipPlacement> = List(ANSWER_COUNT) { planner.next(listOf(first), listOf(5, 5)) }

            assertEquals(validSet, answerList.take(2).toSet(), "seed $seed: $answerList")
            assertEquals(ANSWER_COUNT, answerList.toSet().size, "seed $seed: $answerList")
        }
    }

    @Test
    fun `a retry in a state with a single valid placement does not repeat it`() {
        // 7 x 1, [2, 2], a ship in the cells 2 and 3: (5,0) is the only valid placement, then only rejected ones.
        val board = BotBoard(width = 7, height = 1)
        val own = ShipPlacement(2, Position(2, 0), Direction.HORIZONTAL)
        val only = ShipPlacement(2, Position(5, 0), Direction.HORIZONTAL)

        for (seed in fewSeedRange) {
            val planner = PlacementPlanner(board, Random(seed))
            val answerList: List<ShipPlacement> = List(RETRY_COUNT) { planner.next(listOf(own), listOf(2, 2)) }

            assertEquals(only, answerList.first(), "seed $seed")
            assertEquals(RETRY_COUNT, answerList.toSet().size, "seed $seed: $answerList")
        }
    }

    @Test
    fun `the re-plan after the engine disagrees is deterministic, whatever the seed`() {
        // A fleet of four different sizes: the plan holds exactly one ship of the size of the first answer, so a
        // ship of that size at another place is a disagreement, never a ship of the plan.
        val fleet: List<Int> = listOf(5, 4, 3, 2)
        val optionList: List<Position> = listOf(Position(0, 0), Position(0, 9))
        val replanList: List<Pair<ShipPlacement, ShipPlacement>> = (0 until MANY_SEED_COUNT).map { seed ->
            val planner = PlacementPlanner(BotBoard(), Random(seed))
            val planned: ShipPlacement = planner.next(emptyList(), fleet)
            val accepted =
                ShipPlacement(planned.size, optionList.first { it != planned.position }, Direction.HORIZONTAL)

            Pair(accepted, planner.next(listOf(accepted), fleet - planned.size))
        }
        val answerSetMap: Map<ShipPlacement, Set<ShipPlacement>> =
            replanList.groupBy({ it.first }, { it.second }).mapValues { it.value.toSet() }

        assertTrue(answerSetMap.values.all { it.size == 1 }, "answers by accepted ship: $answerSetMap")
        assertTrue(replanList.count { it.first == replanList.first().first } >= FEW_SEED_COUNT)
    }

    /**
     * Plays the placement phase, but the engine rejects the first answer (its own rule that the bot does not know).
     * The next plan is the deterministic search, which has to find a completion again from the rejected state.
     */
    private fun isCompletedAfterOneRejection(config: RulesConfig, seed: Int): Boolean {
        val planner = PlacementPlanner(BotBoard(config.boardWidth, config.boardHeight), Random(seed))
        val fleet = FleetPlacement(config)

        planner.next(fleet.accepted, fleet.remainingShipSizes)
        while (!fleet.isComplete) {
            val placement: ShipPlacement = planner.next(fleet.accepted, fleet.remainingShipSizes)

            if (!fleet.place(placement)) return false
        }
        return true
    }

    @Test
    fun `a dense board with several equal ships gets a complete fleet after a rejected answer, on the first seeds`() {
        // Five ships of size 3 on 5 x 6, six of size 3 on 9 x 4: complete fleets exist, but a search that tries every
        // order of the equal ships runs out of tries before it finds one. The node limit is bounded on purpose (ADR
        // 0006), so on 9 x 4 about 3 % of the seeds still end incomplete: only the first seeds are pinned here.
        val configList: List<RulesConfig> = listOf(
            RulesConfig(boardWidth = 5, boardHeight = 6, fleet = List(5) { 3 }),
            RulesConfig(boardWidth = 9, boardHeight = 4, fleet = List(6) { 3 }),
        )

        for (config in configList) {
            for (seed in fewSeedRange) {
                assertTrue(isCompletedAfterOneRejection(config, seed), "seed $seed, $config")
            }
        }
    }

    private companion object {
        const val FEW_SEED_COUNT = 10
        const val MANY_SEED_COUNT = 40
        const val RETRY_COUNT = 5
        const val ANSWER_COUNT = 5
        const val LIMIT_MILLIS = 50.0
        const val NANOS_PER_MILLI = 1_000_000.0
    }
}

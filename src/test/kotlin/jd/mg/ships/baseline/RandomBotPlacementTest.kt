package jd.mg.ships.baseline

import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Placement of [RandomBot] against the rules of spec 3: every answer is valid and the fleet always gets complete. */
class RandomBotPlacementTest {
    private val seedRange: IntRange = 0 until SEED_COUNT
    private val fewSeedRange: IntRange = 0 until FEW_SEED_COUNT

    private val denseConfig = RulesConfig(boardWidth = 5, boardHeight = 5, fleet = listOf(5, 5, 5))

    private val configList: List<RulesConfig> = listOf(
        RulesConfig.DEFAULT,
        RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2)),
        RulesConfig(boardWidth = 4, boardHeight = 6, fleet = listOf(3, 2, 2)),
        RulesConfig(boardWidth = 5, boardHeight = 3, fleet = listOf(2)),
        denseConfig,
    )

    /** Plays the placement phase like the engine does and returns the fleet; fails on the first invalid answer. */
    private fun placedFleetList(config: RulesConfig, seed: Int): List<ShipPlacement> {
        val bot = RandomBot(config, Random(seed))
        val fleet = FleetPlacement(config)

        repeat(config.fleet.size) {
            val placement: ShipPlacement = bot.placeShip(fleet.accepted, fleet.remainingShipSizes)

            assertTrue(fleet.place(placement), "invalid $placement after ${fleet.accepted}, seed $seed, $config")
        }
        return fleet.accepted
    }

    @Test
    fun `every placement is valid and the fleet is complete, on every configuration`() {
        for (config in configList) {
            for (seed in seedRange) {
                val fleet: List<ShipPlacement> = placedFleetList(config, seed)

                assertEquals(config.fleet.sorted(), fleet.map { it.size }.sorted(), "seed $seed, $config")
            }
        }
    }

    @Test
    fun `a board where a greedy random fleet often dead-ends is still filled completely`() {
        // 5x5 with three ships of size 5: only the rows 0, 2 and 4 work, so one vertical ship is a dead end.
        for (seed in seedRange) {
            val fleet: List<ShipPlacement> = placedFleetList(denseConfig, seed)

            assertEquals(listOf(5, 5, 5), fleet.map { it.size }, "seed $seed")
        }
    }

    @Test
    fun `the same seed gives the same fleet`() {
        for (seed in fewSeedRange) {
            assertEquals(
                placedFleetList(RulesConfig.DEFAULT, seed),
                placedFleetList(RulesConfig.DEFAULT, seed),
                "seed $seed",
            )
        }
    }

    @Test
    fun `different seeds give different fleets`() {
        val fleetSet: Set<List<ShipPlacement>> = fewSeedRange.map { placedFleetList(RulesConfig.DEFAULT, it) }.toSet()

        assertTrue(
            fleetSet.size > FEW_SEED_COUNT / 2,
            "only ${fleetSet.size} different fleets in $FEW_SEED_COUNT seeds",
        )
    }

    @Test
    fun `ships are spread over the board, not packed into one corner`() {
        val leftHalfCount: Int = fewSeedRange.count { seed ->
            placedFleetList(RulesConfig.DEFAULT, seed).first().position.x < RulesConfig.DEFAULT.boardWidth / 2
        }

        assertNotEquals(0, leftHalfCount)
        assertNotEquals(FEW_SEED_COUNT, leftHalfCount)
    }

    @Test
    fun `the first call places a ship of a size from the remaining sizes`() {
        for (seed in seedRange) {
            val config: RulesConfig = RulesConfig.DEFAULT
            val placement: ShipPlacement = RandomBot(config, Random(seed)).placeShip(emptyList(), config.fleet)

            assertTrue(placement.size in config.fleet, "size ${placement.size}, seed $seed")
        }
    }

    @Test
    fun `a bot with no arguments places a valid fleet on the default rules`() {
        val bot = RandomBot()
        val fleet = FleetPlacement(RulesConfig.DEFAULT)

        repeat(RulesConfig.DEFAULT.fleet.size) {
            assertTrue(fleet.place(bot.placeShip(fleet.accepted, fleet.remainingShipSizes)))
        }
        assertTrue(fleet.isComplete)
    }

    @Test
    fun `the answers do not depend on the order of the remaining sizes`() {
        val config: RulesConfig = RulesConfig.DEFAULT

        for (seed in fewSeedRange) {
            val bot = RandomBot(config, Random(seed))
            val fleet = FleetPlacement(config)

            repeat(config.fleet.size) {
                val shuffled: List<Int> = fleet.remainingShipSizes.shuffled(Random(seed + it))

                assertTrue(fleet.place(bot.placeShip(fleet.accepted, shuffled)), "seed $seed")
            }
            assertTrue(fleet.isComplete, "seed $seed")
        }
    }

    @Test
    fun `a fleet that the engine already holds is completed, whoever placed it`() {
        val config: RulesConfig = RulesConfig.DEFAULT
        val handMade: List<ShipPlacement> = listOf(
            ShipPlacement(5, Position(0, 0), Direction.HORIZONTAL),
            ShipPlacement(4, Position(0, 2), Direction.HORIZONTAL),
            ShipPlacement(3, Position(9, 0), Direction.VERTICAL),
        )

        for (seed in fewSeedRange) {
            val bot = RandomBot(config, Random(seed))
            val fleet = FleetPlacement(config)

            handMade.forEach { assertTrue(fleet.place(it)) }
            while (!fleet.isComplete) {
                val shuffled: List<Int> = fleet.remainingShipSizes.shuffled(Random(seed))

                assertTrue(fleet.place(bot.placeShip(fleet.accepted, shuffled)), "seed $seed")
            }
        }
    }

    @Test
    fun `a ship may touch another one by a corner and never by an edge`() {
        // 4x2, fleet [2, 2], first ship at (0,0)-(1,0): by hand, only (2,1) horizontal and (3,0) vertical are valid.
        val config = RulesConfig(boardWidth = 4, boardHeight = 2, fleet = listOf(2, 2))
        val first = ShipPlacement(2, Position(0, 0), Direction.HORIZONTAL)
        val cornerTouch = ShipPlacement(2, Position(2, 1), Direction.HORIZONTAL)
        val apart = ShipPlacement(2, Position(3, 0), Direction.VERTICAL)
        val answerList: List<ShipPlacement> = fewSeedRange.map {
            RandomBot(config, Random(it)).placeShip(listOf(first), listOf(2))
        }

        assertTrue(answerList.all { it == cornerTouch || it == apart }, "answers: ${answerList.toSet()}")
        assertTrue(cornerTouch in answerList, "a corner touch is legal, but was never chosen")
        assertTrue(apart in answerList)
    }

    @Test
    fun `placeShip never throws, even when nothing can be placed`() {
        val config = RulesConfig(boardWidth = 4, boardHeight = 2, fleet = listOf(2, 2))
        val blocking = ShipPlacement(2, Position(1, 0), Direction.HORIZONTAL)
        val bot = RandomBot(config, Random(0))

        // Dead end: no valid cell is left for the second ship.
        assertEquals(2, bot.placeShip(listOf(blocking), listOf(2)).size)
        // Nothing remains to be placed.
        assertTrue(bot.placeShip(emptyList(), emptyList()).size >= 1)
    }

    private companion object {
        const val SEED_COUNT = 200
        const val FEW_SEED_COUNT = 40
    }
}

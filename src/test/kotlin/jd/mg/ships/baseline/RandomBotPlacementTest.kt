package jd.mg.ships.baseline

import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Placement of [RandomBot] against the rules of spec 3: every answer is valid and the fleet always gets complete. */
class RandomBotPlacementTest {
    private val seedRange: IntRange = 0 until SEED_COUNT

    private val denseConfig = RulesConfig(boardWidth = 5, boardHeight = 5, fleet = listOf(5, 5, 5))

    private val configList: List<RulesConfig> = listOf(
        RulesConfig.DEFAULT,
        RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2)),
        RulesConfig(boardWidth = 4, boardHeight = 6, fleet = listOf(3, 2, 2)),
        RulesConfig(boardWidth = 5, boardHeight = 3, fleet = listOf(2)),
        denseConfig,
    )

    /** Plays the placement phase like the engine does and returns the fleet; fails on the first invalid answer. */
    private fun placeFleet(config: RulesConfig, seed: Int): List<ShipPlacement> {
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
                val fleet: List<ShipPlacement> = placeFleet(config, seed)

                assertEquals(config.fleet.sorted(), fleet.map { it.size }.sorted(), "seed $seed, $config")
            }
        }
    }

    @Test
    fun `a board where a greedy random fleet often dead-ends is still filled completely`() {
        // 5x5 with three ships of size 5: only the rows 0, 2 and 4 work, so one vertical ship is a dead end.
        for (seed in seedRange) {
            val fleet: List<ShipPlacement> = placeFleet(denseConfig, seed)

            assertEquals(listOf(5, 5, 5), fleet.map { it.size }, "seed $seed")
        }
    }

    @Test
    fun `the same seed gives the same fleet`() {
        for (seed in seedRange) {
            assertEquals(placeFleet(RulesConfig.DEFAULT, seed), placeFleet(RulesConfig.DEFAULT, seed), "seed $seed")
        }
    }

    @Test
    fun `different seeds give different fleets`() {
        val fleetSet: Set<List<ShipPlacement>> = seedRange.map { placeFleet(RulesConfig.DEFAULT, it) }.toSet()

        assertTrue(fleetSet.size > SEED_COUNT / 2, "only ${fleetSet.size} different fleets in $SEED_COUNT seeds")
    }

    @Test
    fun `ships are spread over the board, not packed into one corner`() {
        val leftHalfCount: Int = seedRange.count { seed ->
            placeFleet(RulesConfig.DEFAULT, seed).first().position.x < RulesConfig.DEFAULT.boardWidth / 2
        }

        assertNotEquals(0, leftHalfCount)
        assertNotEquals(SEED_COUNT, leftHalfCount)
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

    private companion object {
        const val SEED_COUNT = 200
    }
}

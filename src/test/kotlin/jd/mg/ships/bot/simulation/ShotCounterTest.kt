package jd.mg.ships.bot.simulation

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.bot.BotBoard
import jd.mg.ships.bot.ShotChooser
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.rules.TargetBoard
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The metric of ADR 0006: the shots a shooter needs to sink a whole fleet it cannot see. */
class ShotCounterTest {
    private val smallConfig = RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2))

    @Test
    fun `a ship that fills the board needs one shot per cell, for both shooters`() {
        val config = RulesConfig(boardWidth = 5, boardHeight = 1, fleet = listOf(5))
        val fleet: List<ShipPlacement> = listOf(ShipPlacement(5, Position(0, 0), Direction.HORIZONTAL))

        for (seed in 0 until SEED_COUNT) {
            assertEquals(5, ShotCounter.densityShotCount(config, fleet, seed), "density, seed $seed")
            assertEquals(5, ShotCounter.randomShotCount(config, fleet, seed), "random, seed $seed")
        }
    }

    @Test
    fun `a single cell board needs one shot`() {
        val config = RulesConfig(boardWidth = 1, boardHeight = 1, fleet = listOf(1))
        val fleet: List<ShipPlacement> = listOf(ShipPlacement(1, Position(0, 0), Direction.HORIZONTAL))

        assertEquals(1, ShotCounter.densityShotCount(config, fleet, 0))
        assertEquals(1, ShotCounter.randomShotCount(config, fleet, 0))
    }

    @Test
    fun `the density shooter shoots the middle first, then a neighbour, so 2 or 3 shots on a strip`() {
        // 3 x 1, one ship of size 2 at x = 0..1: the density is 1, 2, 1, so the first shot is x = 1 and hits. The
        // second shot is x = 0 (sunk, 2 shots) or x = 2 (a miss, then x = 0, 3 shots), chosen at random.
        val config = RulesConfig(boardWidth = 3, boardHeight = 1, fleet = listOf(2))
        val fleet: List<ShipPlacement> = listOf(ShipPlacement(2, Position(0, 0), Direction.HORIZONTAL))
        val countSet: Set<Int> = (0 until SEED_COUNT).map { ShotCounter.densityShotCount(config, fleet, it) }.toSet()

        assertEquals(setOf(2, 3), countSet)
    }

    @Test
    fun `the count is between the cells of the fleet and the cells of the board, and the same for the same seed`() {
        val fleetCellCount: Int = smallConfig.fleet.sum()
        val boardCellCount: Int = smallConfig.boardWidth * smallConfig.boardHeight

        for (seed in 0 until SEED_COUNT) {
            val fleet: List<ShipPlacement> = PlannerPlacementSource.fleetList(smallConfig, seed)
            val density: Int = ShotCounter.densityShotCount(smallConfig, fleet, seed)
            val random: Int = ShotCounter.randomShotCount(smallConfig, fleet, seed)

            assertTrue(density in fleetCellCount..boardCellCount, "density $density, seed $seed")
            assertTrue(random in fleetCellCount..boardCellCount, "random $random, seed $seed")
            assertEquals(density, ShotCounter.densityShotCount(smallConfig, fleet, seed), "seed $seed")
            assertEquals(random, ShotCounter.randomShotCount(smallConfig, fleet, seed), "seed $seed")
        }
    }

    @Test
    fun `the density shooter draws from its own stream, the seed xor the mask, not from the placement seed`() {
        for (seed in 0 until SEED_COUNT) {
            val fleet: List<ShipPlacement> = PlannerPlacementSource.fleetList(smallConfig, seed)
            val stream = Random(seed xor ShotCounter.SHOOTER_STREAM_MASK)
            val chooser =
                ShotChooser(BotBoard(smallConfig.boardWidth, smallConfig.boardHeight), smallConfig.fleet, stream)
            val target = TargetBoard(smallConfig, fleet)
            var count = 0

            while (!target.isFleetSunk) {
                val shot: Shot = target.shoot(chooser.choose(target.unshotPositionList()))

                chooser.record(shot)
                count++
            }
            assertEquals(count, ShotCounter.densityShotCount(smallConfig, fleet, seed), "seed $seed")
        }
    }

    @Test
    fun `the random shooter draws from its own stream, the seed xor the mask`() {
        for (seed in 0 until SEED_COUNT) {
            val fleet: List<ShipPlacement> = PlannerPlacementSource.fleetList(smallConfig, seed)
            val bot = RandomBot(smallConfig, Random(seed xor ShotCounter.SHOOTER_STREAM_MASK))
            val target = TargetBoard(smallConfig, fleet)
            var count = 0

            while (!target.isFleetSunk) {
                bot.onShotResult(target.shoot(bot.chooseShot(target.unshotPositionList())))
                count++
            }
            assertEquals(count, ShotCounter.randomShotCount(smallConfig, fleet, seed), "seed $seed")
        }
    }

    @Test
    fun `the density shooter needs far fewer shots than a random one on the default board`() {
        var densityTotal = 0
        var randomTotal = 0

        for (seed in 0 until SEED_COUNT) {
            val fleet: List<ShipPlacement> = PlannerPlacementSource.fleetList(RulesConfig.DEFAULT, seed)

            densityTotal += ShotCounter.densityShotCount(RulesConfig.DEFAULT, fleet, seed)
            randomTotal += ShotCounter.randomShotCount(RulesConfig.DEFAULT, fleet, seed)
        }

        assertTrue(densityTotal * 3 < randomTotal * 2, "density $densityTotal, random $randomTotal")
    }

    @Test
    fun `the parity shooter needs one shot per cell of a ship that fills the board`() {
        val config = RulesConfig(boardWidth = 5, boardHeight = 1, fleet = listOf(5))
        val fleet: List<ShipPlacement> = listOf(ShipPlacement(5, Position(0, 0), Direction.HORIZONTAL))

        for (seed in 0 until SEED_COUNT) {
            assertEquals(5, ShotCounter.parityShotCount(config, fleet, seed), "seed $seed")
        }
    }

    @Test
    fun `the parity count is between the cells of the fleet and the cells of the board, and the same for the same seed`() {
        val fleetCellCount: Int = smallConfig.fleet.sum()
        val boardCellCount: Int = smallConfig.boardWidth * smallConfig.boardHeight

        for (seed in 0 until SEED_COUNT) {
            val fleet: List<ShipPlacement> = PlannerPlacementSource.fleetList(smallConfig, seed)
            val parity: Int = ShotCounter.parityShotCount(smallConfig, fleet, seed)

            assertTrue(parity in fleetCellCount..boardCellCount, "parity $parity, seed $seed")
            assertEquals(parity, ShotCounter.parityShotCount(smallConfig, fleet, seed), "seed $seed")
        }
    }

    @Test
    fun `the parity shooter draws from its own stream, the seed xor the mask`() {
        for (seed in 0 until SEED_COUNT) {
            val fleet: List<ShipPlacement> = PlannerPlacementSource.fleetList(smallConfig, seed)
            val bot = ParityHuntBot(smallConfig, Random(seed xor ShotCounter.SHOOTER_STREAM_MASK))
            val target = TargetBoard(smallConfig, fleet)
            var count = 0

            while (!target.isFleetSunk) {
                bot.onShotResult(target.shoot(bot.chooseShot(target.unshotPositionList())))
                count++
            }
            assertEquals(count, ShotCounter.parityShotCount(smallConfig, fleet, seed), "seed $seed")
        }
    }

    @Test
    fun `the parity shooter needs clearly fewer shots than a random one on the default board`() {
        var parityTotal = 0
        var randomTotal = 0

        for (seed in 0 until SEED_COUNT) {
            val fleet: List<ShipPlacement> = PlannerPlacementSource.fleetList(RulesConfig.DEFAULT, seed)

            parityTotal += ShotCounter.parityShotCount(RulesConfig.DEFAULT, fleet, seed)
            randomTotal += ShotCounter.randomShotCount(RulesConfig.DEFAULT, fleet, seed)
        }

        // About 63 against 97 shots a game: the bound leaves a wide margin, it only proves that the opponent is stronger.
        assertTrue(parityTotal * 5 < randomTotal * 4, "parity $parityTotal, random $randomTotal")
    }

    private companion object {
        const val SEED_COUNT = 30
    }
}

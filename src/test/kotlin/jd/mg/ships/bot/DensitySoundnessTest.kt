package jd.mg.ships.bot

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.rules.TargetBoard
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The strongest check of the deductions (ADR 0006): against a real, random, valid enemy fleet, shot in a random
 * order, the true placement of no unsunk ship is ever dropped, and its cells always have a density above 0.
 * It assumes an opponent that follows the rules and truthful results. It proves only that nothing is dropped wrongly
 * (a density that dropped nothing would pass it); `DensityMapTest` pins what is dropped.
 */
class DensitySoundnessTest {
    private val configList: List<RulesConfig> = listOf(
        RulesConfig.DEFAULT,
        RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2)),
        RulesConfig(boardWidth = 5, boardHeight = 5, fleet = listOf(5, 5, 5)),
    )

    private fun placedFleetList(config: RulesConfig, seed: Int): List<ShipPlacement> {
        val bot = RandomBot(config, Random(seed))
        val fleet = FleetPlacement(config)

        repeat(config.fleet.size) { fleet.place(bot.placeShip(fleet.accepted, fleet.remainingShipSizes)) }
        assertTrue(fleet.isComplete, "the baseline bot dead-ended, seed $seed, $config")
        return fleet.accepted
    }

    @Test
    fun `no unsunk ship is ever excluded, on every shot of every game`() {
        for (config in configList) {
            for (seed in 0 until SEED_COUNT) {
                playGame(config, seed)
            }
        }
    }

    private fun playGame(config: RulesConfig, seed: Int) {
        val board = BotBoard(config.boardWidth, config.boardHeight)
        val density = DensityMap()
        val fleet: List<ShipPlacement> = placedFleetList(config, seed)
        val target = TargetBoard(config, fleet)
        var knowledge = ShotKnowledge(board, config.fleet)
        val order: List<Position> = board.allPositionList().shuffled(Random(seed))

        for (position in order) {
            if (target.isFleetSunk) break

            val shot: Shot = target.shoot(position)

            knowledge = knowledge.after(shot)
            assertAllUnsunkShipsPossible(density, knowledge, fleet, "seed $seed, shot $shot, $config")
        }
    }

    private fun assertAllUnsunkShipsPossible(
        density: DensityMap,
        knowledge: ShotKnowledge,
        fleet: List<ShipPlacement>,
        message: String,
    ) {
        val countMap: Map<Position, Int> = density.countMap(knowledge)
        val unsunkList: List<ShipPlacement> = fleet - knowledge.sunkShipList.toSet()

        for (ship in unsunkList) {
            assertTrue(density.isPossible(ship, knowledge), "$ship was dropped: $message")
            assertTrue(
                knowledge.board.shipCellList(ship).all { (countMap[it] ?: 0) > 0 },
                "$ship has a cell of density 0: $message",
            )
        }
    }

    private companion object {
        const val SEED_COUNT = 60
    }
}

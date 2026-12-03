package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.Geometry
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.rules.TargetBoard
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The shooter of [ParityHuntBot]: the contract of spec 6 and 7, then checkerboard hunt and finishing along the axis. */
class ParityHuntBotTest {
    private val config: RulesConfig = RulesConfig.DEFAULT
    private val allList: List<Position> = Geometry(config).allPositionList()

    @Test
    fun `it places a complete valid fleet, one ship per call, like the engine asks`() {
        for (seed in 0 until SEED_COUNT) {
            val bot = ParityHuntBot(config, Random(seed))
            val fleet = FleetPlacement(config)

            repeat(config.fleet.size) {
                val accepted: Boolean = fleet.place(bot.placeShip(fleet.accepted, fleet.remainingShipSizes))

                assertTrue(accepted, "a ship was rejected, seed $seed")
            }
            assertTrue(fleet.isComplete, "seed $seed")
        }
    }

    @Test
    fun `without a hit it hunts on one colour of the checkerboard`() {
        for (seed in 0 until SEED_COUNT) {
            val shot: Position = ParityHuntBot(config, Random(seed)).chooseShot(allList)

            assertEquals(0, (shot.x + shot.y) % 2, "$shot, seed $seed")
        }
    }

    @Test
    fun `when no cell of the colour is left it still shoots one of the available positions`() {
        val available: List<Position> = allList.filter { (it.x + it.y) % 2 == 1 }.take(3)

        for (seed in 0 until SEED_COUNT) {
            assertTrue(ParityHuntBot(config, Random(seed)).chooseShot(available) in available, "seed $seed")
        }
    }

    @Test
    fun `after a hit it shoots a neighbour of the hit`() {
        val hit = Position(4, 4)
        val available: List<Position> = allList - hit

        for (seed in 0 until SEED_COUNT) {
            val bot = ParityHuntBot(config, Random(seed))

            bot.onShotResult(Shot(hit, ShotResult.HIT))
            assertTrue(bot.chooseShot(available) in neighbourList(hit), "seed $seed")
        }
    }

    @Test
    fun `after two hits in a row it continues along the row`() {
        val available: List<Position> = allList - Position(4, 4) - Position(5, 4)

        for (seed in 0 until SEED_COUNT) {
            val bot = ParityHuntBot(config, Random(seed))

            bot.onShotResult(Shot(Position(4, 4), ShotResult.HIT))
            bot.onShotResult(Shot(Position(5, 4), ShotResult.HIT))
            assertTrue(bot.chooseShot(available) in listOf(Position(3, 4), Position(6, 4)), "seed $seed")
        }
    }

    @Test
    fun `after two hits in a column it continues along the column`() {
        val available: List<Position> = allList - Position(4, 4) - Position(4, 5)

        for (seed in 0 until SEED_COUNT) {
            val bot = ParityHuntBot(config, Random(seed))

            bot.onShotResult(Shot(Position(4, 4), ShotResult.HIT))
            bot.onShotResult(Shot(Position(4, 5), ShotResult.HIT))
            assertTrue(bot.chooseShot(available) in listOf(Position(4, 3), Position(4, 6)), "seed $seed")
        }
    }

    @Test
    fun `after hits on two ships it still shoots next to one of them`() {
        val first = Position(1, 1)
        val second = Position(8, 8)
        val available: List<Position> = allList - first - second

        for (seed in 0 until SEED_COUNT) {
            val bot = ParityHuntBot(config, Random(seed))

            bot.onShotResult(Shot(first, ShotResult.HIT))
            bot.onShotResult(Shot(second, ShotResult.HIT))
            assertTrue(bot.chooseShot(available) in neighbourList(first) + neighbourList(second), "seed $seed")
        }
    }

    @Test
    fun `a hit in the corner whose neighbours are gone goes back to hunting`() {
        val available: List<Position> = listOf(Position(3, 3), Position(3, 4))

        for (seed in 0 until SEED_COUNT) {
            val bot = ParityHuntBot(config, Random(seed))

            bot.onShotResult(Shot(Position(0, 0), ShotResult.HIT))
            assertEquals(Position(3, 3), bot.chooseShot(available), "seed $seed")
        }
    }

    @Test
    fun `after a sunk ship it goes back to hunting on the checkerboard, not next to the sunk ship`() {
        val sunk = ShipPlacement(2, Position(4, 4), Direction.HORIZONTAL)
        // (3, 4) is next to the sunk ship and on the other colour; (0, 0) is the only cell of the hunting colour.
        val available: List<Position> = listOf(Position(3, 4), Position(0, 0))

        for (seed in 0 until SEED_COUNT) {
            val bot = ParityHuntBot(config, Random(seed))

            bot.onShotResult(Shot(Position(4, 4), ShotResult.HIT))
            bot.onShotResult(Shot(Position(5, 4), ShotResult.SUNK, sunk))
            assertEquals(Position(0, 0), bot.chooseShot(available), "seed $seed")
        }
    }

    @Test
    fun `a sunk ship removes only its own hits, an older hit on another ship is still finished`() {
        val sunk = ShipPlacement(2, Position(4, 4), Direction.HORIZONTAL)
        val other = Position(1, 1)
        val available: List<Position> = allList - other - Position(4, 4) - Position(5, 4)

        for (seed in 0 until SEED_COUNT) {
            val bot = ParityHuntBot(config, Random(seed))

            bot.onShotResult(Shot(other, ShotResult.HIT))
            bot.onShotResult(Shot(Position(4, 4), ShotResult.HIT))
            bot.onShotResult(Shot(Position(5, 4), ShotResult.SUNK, sunk))
            assertTrue(bot.chooseShot(available) in neighbourList(other), "seed $seed")
        }
    }

    @Test
    fun `a sunk result without a ship does not throw and the next answer is still an available position`() {
        val available: List<Position> = allList - Position(2, 2)
        val bot = ParityHuntBot(config, Random(0))

        bot.onShotResult(Shot(Position(2, 2), ShotResult.SUNK, null))
        assertTrue(bot.chooseShot(available) in available)
    }

    @Test
    fun `against a hidden fleet every shot is a new position and the fleet is sunk within the board`() {
        for (seed in 0 until SEED_COUNT) {
            val fleet: List<ShipPlacement> = PlannerPlacementSource.fleetList(config, seed)
            val target = TargetBoard(config, fleet)
            val bot = ParityHuntBot(config, Random(seed))
            var count = 0

            while (!target.isFleetSunk) {
                val available: List<Position> = target.unshotPositionList()
                val position: Position = bot.chooseShot(available)

                assertTrue(position in available, "$position was shot twice, seed $seed")
                bot.onShotResult(target.shoot(position))
                count++
            }
            assertTrue(count in config.fleet.sum()..allList.size, "$count shots, seed $seed")
        }
    }

    private fun neighbourList(position: Position): List<Position> = listOf(
        Position(position.x - 1, position.y),
        Position(position.x + 1, position.y),
        Position(position.x, position.y - 1),
        Position(position.x, position.y + 1),
    )

    private companion object {
        const val SEED_COUNT = 30
    }
}

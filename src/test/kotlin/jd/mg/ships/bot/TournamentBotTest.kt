package jd.mg.ships.bot

import jd.mg.ships.rules.FleetPlacement
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult
import java.lang.reflect.Constructor
import java.lang.reflect.Modifier
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** The contract of [TournamentBot] (spec 3.3, 4, 7, ADR 0006): construction, placement, the fleet it learns, shots. */
class TournamentBotTest {
    private val seedRange: IntRange = 0 until SEED_COUNT
    private val config: RulesConfig = RulesConfig.DEFAULT

    /** Plays the placement phase like the engine does; fails on the first invalid answer. */
    private fun placedFleetList(bot: Bot, rules: RulesConfig = config): List<ShipPlacement> {
        val fleet = FleetPlacement(rules)

        while (!fleet.isComplete) {
            val placement: ShipPlacement = bot.placeShip(fleet.accepted, fleet.remainingShipSizes)

            assertTrue(fleet.place(placement), "invalid $placement after ${fleet.accepted}")
        }
        return fleet.accepted
    }

    @Test
    fun `the class is public and has a public constructor without arguments`() {
        val botClass: Class<*> = Class.forName("jd.mg.ships.bot.TournamentBot")
        val constructor: Constructor<*> = botClass.getConstructor()
        val bot: Any = constructor.newInstance()

        assertTrue(Modifier.isPublic(botClass.modifiers))
        assertTrue(Modifier.isPublic(constructor.modifiers))
        assertTrue(bot is Bot)
        assertEquals(config.fleet.sorted(), placedFleetList(bot as Bot).map { it.size }.sorted())
    }

    @Test
    fun `the bot made without arguments places a valid fleet on the default rules`() {
        repeat(FEW_SEED_COUNT) {
            val fleet: List<ShipPlacement> = placedFleetList(TournamentBot())

            assertEquals(config.fleet.sorted(), fleet.map { it.size }.sorted())
        }
    }

    @Test
    fun `the same seed gives the same fleet and the same first shot`() {
        val positionList: List<Position> = BotBoard().allPositionList()

        for (seed in 0 until FEW_SEED_COUNT) {
            val first = TournamentBot(Random(seed))
            val second = TournamentBot(Random(seed))

            assertEquals(placedFleetList(first), placedFleetList(second), "seed $seed")
            assertEquals(first.chooseShot(positionList), second.chooseShot(positionList), "seed $seed")
        }
    }

    @Test
    fun `different seeds give different fleets`() {
        val fleetSet: Set<List<ShipPlacement>> =
            (0 until FEW_SEED_COUNT).map { placedFleetList(TournamentBot(Random(it))) }.toSet()

        assertTrue(fleetSet.size > FEW_SEED_COUNT / 2, "only ${fleetSet.size} different fleets")
    }

    @Test
    fun `a retry of placeShip with the same fleet gets another answer`() {
        for (seed in seedRange) {
            val bot = TournamentBot(Random(seed))
            val first: ShipPlacement = bot.placeShip(emptyList(), config.fleet)

            assertNotEquals(first, bot.placeShip(emptyList(), config.fleet), "seed $seed")
        }
    }

    @Test
    fun `placeShip never throws on input that no engine would send`() {
        val bot = TournamentBot(Random(0))
        val offBoard = ShipPlacement(3, Position(50, -4), Direction.VERTICAL)

        assertTrue(bot.placeShip(emptyList(), emptyList()).size >= 1)
        bot.placeShip(emptyList(), listOf(0, -2, 99))
        bot.placeShip(listOf(offBoard, offBoard), listOf(2))
    }

    @Test
    fun `the fleet is learned from the first placeShip, from the own ships and from the remaining sizes`() {
        // Fleet [10]: a ship of size 10 fills a whole row or a whole column of the 10 x 10 board. A miss at (5, 5)
        // kills the row 5 and the column 5, so by hand every cell outside them has density 2, the others 1: the shot
        // is outside the row 5 and the column 5. A bot that had not learned the fleet would shoot at random.
        val own = ShipPlacement(10, Position(0, 0), Direction.HORIZONTAL)
        val available: List<Position> = BotBoard().allPositionList() - Position(5, 5)

        for (seed in seedRange) {
            val learnedFromOwn = TournamentBot(Random(seed))
            val learnedFromRemaining = TournamentBot(Random(seed))

            val learnedFromBoth = TournamentBot(Random(seed))

            learnedFromOwn.placeShip(listOf(own), emptyList())
            learnedFromRemaining.placeShip(emptyList(), listOf(10))
            // Fleet [1, 10]: the ship of size 1 adds 1 to every cell, so the order of the densities is the same.
            learnedFromBoth.placeShip(listOf(ShipPlacement(1, Position(0, 0), Direction.HORIZONTAL)), listOf(10))

            for (bot in listOf(learnedFromOwn, learnedFromRemaining, learnedFromBoth)) {
                bot.onShotResult(Shot(Position(5, 5), ShotResult.MISS))

                val shot: Position = bot.chooseShot(available)

                assertTrue(shot.x != 5 && shot.y != 5, "seed $seed, $shot")
            }
        }
    }

    @Test
    fun `a result of a shot is recorded, so the cells next to a sunk ship are not shot while others remain`() {
        // Fleet [2, 2]: a sunk ship at (1, 0)-(2, 0) makes (0, 0), (3, 0), (1, 1) and (2, 1) known empty (spec 5), so
        // their density is 0. The corner (9, 9) has a low density, but a positive one: it is the only possible answer.
        val sunk = ShipPlacement(2, Position(1, 0), Direction.HORIZONTAL)
        val available: List<Position> =
            listOf(Position(0, 0), Position(3, 0), Position(1, 1), Position(2, 1), Position(9, 9))

        for (seed in seedRange) {
            val bot = TournamentBot(Random(seed))

            bot.placeShip(emptyList(), listOf(2, 2))
            bot.onShotResult(Shot(Position(1, 0), ShotResult.HIT))
            bot.onShotResult(Shot(Position(2, 0), ShotResult.SUNK, sunk))

            assertEquals(Position(9, 9), bot.chooseShot(available), "seed $seed")
        }
    }

    @Test
    fun `chooseShot returns an available position and a retry gets another one`() {
        val positionList: List<Position> = BotBoard().allPositionList()

        for (seed in seedRange) {
            val bot = TournamentBot(Random(seed))

            bot.placeShip(emptyList(), config.fleet)

            val first: Position = bot.chooseShot(positionList)
            val second: Position = bot.chooseShot(positionList)

            assertTrue(first in positionList, "seed $seed")
            assertTrue(second in positionList, "seed $seed")
            assertNotEquals(first, second, "seed $seed")
        }
    }

    @Test
    fun `before the first placeShip chooseShot still answers with an available position`() {
        val availableList: List<Position> = listOf(Position(2, 1), Position(7, 3), Position(0, 9))

        for (seed in seedRange) {
            val bot = TournamentBot(Random(seed))

            assertTrue(bot.chooseShot(availableList) in availableList, "seed $seed")
        }
    }

    @Test
    fun `before the first placeShip a result is accepted and the game can go on`() {
        val bot = TournamentBot(Random(0))

        bot.onShotResult(Shot(Position(1, 1), ShotResult.MISS))
        bot.onShotResult(Shot(Position(2, 1), ShotResult.SUNK))

        assertEquals(config.fleet.sorted(), placedFleetList(bot).map { it.size }.sorted())
        assertEquals(Position(5, 5), bot.chooseShot(listOf(Position(5, 5))))
    }

    @Test
    fun `chooseShot never throws when nothing is available, and onShotResult not on a sunk shot without a ship`() {
        val bot = TournamentBot(Random(0))

        bot.chooseShot(emptyList())
        bot.placeShip(emptyList(), config.fleet)
        bot.chooseShot(emptyList())
        bot.onShotResult(Shot(Position(1, 1), ShotResult.SUNK))
        bot.onShotResult(Shot(Position(99, 99), ShotResult.HIT))
        assertEquals(Position(3, 3), bot.chooseShot(listOf(Position(3, 3))))
    }

    private companion object {
        const val SEED_COUNT = 100
        const val FEW_SEED_COUNT = 20
    }
}

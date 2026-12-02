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
    fun `the placement follows the board it was given, also a board that is not square`() {
        val rules = RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2))

        for (seed in seedRange) {
            val bot = TournamentBot(BotBoard(width = 6, height = 4), Random(seed))

            assertEquals(rules.fleet.sorted(), placedFleetList(bot, rules).map { it.size }.sorted(), "seed $seed")
        }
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
    fun `the fleet is learned from the first placeShip, own ships and remaining sizes together`() {
        // 6 x 1, fleet [2, 3] (an own ship of size 2 and a remaining 3), a miss at (3,0): by hand the size 3 fits
        // only in the cells 0..2 and the size 2 in 0-1, 1-2 and 4-5, so (1,0) has the highest density (2 + 1)
        // and every other cell less. A fleet of [3] alone would tie the cells 0, 1 and 2.
        val board = BotBoard(width = 6, height = 1)
        val available: List<Position> = board.allPositionList() - Position(3, 0)
        val own = ShipPlacement(2, Position(4, 0), Direction.HORIZONTAL)

        for (seed in seedRange) {
            val bot = TournamentBot(board, Random(seed))

            bot.placeShip(listOf(own), listOf(3))
            bot.onShotResult(Shot(Position(3, 0), ShotResult.MISS))

            assertEquals(Position(1, 0), bot.chooseShot(available), "seed $seed")
        }
    }

    @Test
    fun `a result of a shot is recorded, so the cells next to a sunk ship are not shot while others remain`() {
        // 6 x 1, fleet [2, 2]: a sunk ship at (1,0)-(2,0) makes (0,0) and (3,0) known empty (spec 5).
        val board = BotBoard(width = 6, height = 1)
        val sunk = ShipPlacement(2, Position(1, 0), Direction.HORIZONTAL)
        val available: List<Position> = listOf(Position(0, 0), Position(3, 0), Position(4, 0), Position(5, 0))

        for (seed in seedRange) {
            val bot = TournamentBot(board, Random(seed))

            bot.placeShip(emptyList(), listOf(2, 2))
            bot.onShotResult(Shot(Position(1, 0), ShotResult.HIT))
            bot.onShotResult(Shot(Position(2, 0), ShotResult.SUNK, sunk))

            assertTrue(bot.chooseShot(available) in listOf(Position(4, 0), Position(5, 0)), "seed $seed")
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

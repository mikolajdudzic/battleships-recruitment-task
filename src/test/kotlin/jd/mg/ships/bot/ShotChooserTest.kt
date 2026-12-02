package jd.mg.ships.bot

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.rules.FleetPlacement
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
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Hunt and the retry rule of ADR 0006, and the contract: a member of `availablePositions`, never an exception. */
class ShotChooserTest {
    private val strip = BotBoard(width = 7, height = 1)
    private val stripPositionList: List<Position> = strip.allPositionList()

    private fun chooser(board: BotBoard, fleet: List<Int>, seed: Int) = ShotChooser(board, fleet, Random(seed))

    @Test
    fun `the shot is the cell of the highest density`() {
        val board = BotBoard(width = 5, height = 1)

        for (seed in 0 until SEED_COUNT) {
            assertEquals(Position(2, 0), chooser(board, listOf(3), seed).choose(board.allPositionList()), "seed $seed")
        }
    }

    @Test
    fun `cells of equal density are chosen at random, each of them sometimes`() {
        // 7 x 1, one ship of size 3: densities 1, 2, 3, 3, 3, 2, 1, so the cells 2, 3 and 4 tie.
        val chosenSet: Set<Position> = (0 until SEED_COUNT).map {
            chooser(strip, listOf(3), it).choose(stripPositionList)
        }.toSet()

        assertEquals(setOf(Position(2, 0), Position(3, 0), Position(4, 0)), chosenSet)
    }

    @Test
    fun `known empty cells are not shot while other cells remain`() {
        val board = BotBoard(width = 6, height = 1)
        val sunk = ShipPlacement(2, Position(1, 0), Direction.HORIZONTAL)

        for (seed in 0 until SEED_COUNT) {
            val chooser: ShotChooser = chooser(board, listOf(2, 2), seed)

            chooser.record(Shot(Position(1, 0), ShotResult.HIT))
            chooser.record(Shot(Position(2, 0), ShotResult.SUNK, sunk))

            val available = listOf(Position(0, 0), Position(3, 0), Position(4, 0), Position(5, 0))

            assertTrue(chooser.choose(available) in listOf(Position(4, 0), Position(5, 0)), "seed $seed")
        }
    }

    @Test
    fun `after a result the next call is a fresh hunt on the new knowledge`() {
        for (seed in 0 until SEED_COUNT) {
            val chooser: ShotChooser = chooser(strip, listOf(3), seed)
            val first: Position = chooser.choose(stripPositionList)

            chooser.record(Shot(first, ShotResult.MISS))

            val available: List<Position> = stripPositionList - first
            val knowledge: ShotKnowledge = ShotKnowledge(strip, listOf(3)).after(Shot(first, ShotResult.MISS))
            val countMap: Map<Position, Int> = DensityMap().countMap(knowledge)
            val best: Int = available.maxOf { countMap[it] ?: 0 }
            val second: Position = chooser.choose(available)

            assertEquals(best, countMap[second] ?: 0, "seed $seed")
        }
    }

    @Test
    fun `a retry never repeats an answer of the same turn`() {
        val board = BotBoard(width = 4, height = 2)
        val available: List<Position> = board.allPositionList()

        for (seed in 0 until SEED_COUNT) {
            val chooser: ShotChooser = chooser(board, listOf(2), seed)
            val first: Position = chooser.choose(available)
            val second: Position = chooser.choose(available)
            val third: Position = chooser.choose(available)

            assertNotEquals(first, second, "seed $seed")
            assertNotEquals(first, third, "seed $seed")
            assertNotEquals(second, third, "seed $seed")
        }
    }

    @Test
    fun `a retry with one cell left returns that cell`() {
        val only = Position(3, 0)
        val chooser: ShotChooser = chooser(strip, listOf(3), seed = 0)

        assertEquals(only, chooser.choose(listOf(only)))
        assertEquals(only, chooser.choose(listOf(only)))
    }

    @Test
    fun `the answer is one of the available positions, whatever hits and misses were reported`() {
        val board = BotBoard()
        val fleet: List<Int> = listOf(5, 4, 4, 3, 3, 3, 2, 2, 2, 2)

        for (seed in 0 until SEED_COUNT) {
            val random = Random(seed)
            val chooser = ShotChooser(board, fleet, random)
            var available: List<Position> = board.allPositionList()

            repeat(SHOTS_PER_GAME) {
                val shot: Position = chooser.choose(available)

                assertTrue(shot in available, "$shot not available, seed $seed")
                chooser.record(Shot(shot, if (random.nextInt(RESULT_ODDS) == 0) ShotResult.HIT else ShotResult.MISS))
                available = available - shot
            }
        }
    }

    @Test
    fun `no available position gives the first cell and does not throw`() {
        assertEquals(Position(0, 0), chooser(strip, listOf(3), seed = 0).choose(emptyList()))
    }

    @Test
    fun `a sunk shot without the ship does not break the next choice`() {
        val chooser: ShotChooser = chooser(strip, listOf(3), seed = 0)

        val available: List<Position> = stripPositionList - Position(3, 0)

        chooser.record(Shot(Position(3, 0), ShotResult.SUNK))

        assertTrue(chooser.choose(available) in available)
    }

    @Test
    fun `a rejected answer can be chosen again once the turn is over`() {
        val board = BotBoard(width = 3, height = 1)
        val all: List<Position> = board.allPositionList()
        var chosenAgain = 0

        for (seed in 0 until SEED_COUNT) {
            val chooser: ShotChooser = chooser(board, listOf(1), seed)
            val first: Position = chooser.choose(all)
            val retry: Position = chooser.choose(all)

            chooser.record(Shot(retry, ShotResult.MISS))
            // All cells weigh 1, so the next answer is a random one of the two that are left; the rejected first
            // answer must be among its candidates again.
            if (chooser.choose(all - retry) == first) chosenAgain++
        }
        assertTrue(chosenAgain in 1 until SEED_COUNT, "the first answer was chosen again $chosenAgain times")
    }

    @Test
    fun `a last answer that is no longer available starts a fresh hunt, even without a result`() {
        // 7 x 1, one ship of size 3: the cells 2, 3 and 4 tie; take away the answer, the other two still tie.
        for (seed in 0 until SEED_COUNT) {
            val chooser: ShotChooser = chooser(strip, listOf(3), seed)
            val first: Position = chooser.choose(stripPositionList)
            val second: Position = chooser.choose(stripPositionList - first)
            val bestSet: Set<Position> = setOf(Position(2, 0), Position(3, 0), Position(4, 0)) - first

            assertTrue(second in bestSet, "seed $seed: $second after $first")
        }
    }

    @Test
    fun `when every available cell has density 0 a random available cell is returned`() {
        val board = BotBoard(width = 3, height = 1)
        val sunk = ShipPlacement(1, Position(1, 0), Direction.HORIZONTAL)
        val available: List<Position> = listOf(Position(0, 0), Position(2, 0))
        val answerSet: Set<Position> = (0 until SEED_COUNT).map {
            val chooser: ShotChooser = chooser(board, listOf(1), it)

            chooser.record(Shot(Position(1, 0), ShotResult.SUNK, sunk))
            chooser.choose(available)
        }.toSet()

        assertEquals(available.toSet(), answerSet)
    }

    @Test
    fun `whole games against random fleets end with every answer available, hits, sunk ships and all`() {
        val configList: List<RulesConfig> = listOf(
            RulesConfig.DEFAULT,
            RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2)),
            RulesConfig(boardWidth = 5, boardHeight = 5, fleet = listOf(5, 5, 5)),
        )

        for (config in configList) {
            for (seed in 0 until GAME_COUNT) {
                val shotCount: Int = playGame(config, seed)

                assertTrue(shotCount <= config.boardWidth * config.boardHeight, "seed $seed, $config")
            }
        }
    }

    @Test
    fun `every choice of whole default games, the first one of a cold chooser included, takes under 50 ms`() {
        val slowest: Long = (0 until TIMED_GAME_COUNT).maxOf { timedGame(RulesConfig.DEFAULT, it) }

        assertTrue(slowest < MAX_CALL_NANOS, "the slowest call took ${slowest / NANOS_PER_MILLI} ms")
    }

    @Test
    fun `a sunk ship of an odd size does not break the next choice`() {
        val chooser: ShotChooser = chooser(strip, listOf(3), seed = 0)
        val odd = ShipPlacement(9, Position(3, 0), Direction.HORIZONTAL)

        val available: List<Position> = stripPositionList - Position(3, 0)

        chooser.record(Shot(Position(3, 0), ShotResult.SUNK, odd))

        assertTrue(chooser.choose(available) in available)
    }

    /** Plays one game and returns the longest time of one `choose` call, in nanoseconds. */
    private fun timedGame(config: RulesConfig, seed: Int): Long {
        val bot = RandomBot(config, Random(seed))
        val placement = FleetPlacement(config)

        repeat(config.fleet.size) { placement.place(bot.placeShip(placement.accepted, placement.remainingShipSizes)) }

        val target = TargetBoard(config, placement.accepted)
        val chooser = ShotChooser(BotBoard(config.boardWidth, config.boardHeight), config.fleet, Random(seed))
        var slowest = 0L

        while (!target.isFleetSunk) {
            val available: List<Position> = target.unshotPositionList()
            val start: Long = System.nanoTime()
            val position: Position = chooser.choose(available)

            slowest = maxOf(slowest, System.nanoTime() - start)
            chooser.record(target.shoot(position))
        }
        return slowest
    }

    /** Plays one game to the end; every answer must be available. Returns the number of shots. */
    private fun playGame(config: RulesConfig, seed: Int): Int {
        val bot = RandomBot(config, Random(seed))
        val placement = FleetPlacement(config)

        repeat(config.fleet.size) { placement.place(bot.placeShip(placement.accepted, placement.remainingShipSizes)) }
        assertTrue(placement.isComplete, "the baseline bot dead-ended, seed $seed, $config")

        val target = TargetBoard(config, placement.accepted)
        val chooser = ShotChooser(BotBoard(config.boardWidth, config.boardHeight), config.fleet, Random(seed))
        var shotCount = 0

        while (!target.isFleetSunk) {
            val available: List<Position> = target.unshotPositionList()
            val position: Position = chooser.choose(available)

            assertTrue(position in available, "$position not available, seed $seed, $config")
            chooser.record(target.shoot(position))
            shotCount++
        }
        return shotCount
    }

    private companion object {
        const val SEED_COUNT = 40
        const val GAME_COUNT = 30
        const val SHOTS_PER_GAME = 60
        const val RESULT_ODDS = 4
        const val TIMED_GAME_COUNT = 20
        const val MAX_CALL_NANOS = 50_000_000L
        const val NANOS_PER_MILLI = 1_000_000L
    }
}

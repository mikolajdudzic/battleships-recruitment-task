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
import kotlin.math.abs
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

    /** The cells chosen after [hitList] were hit and [missList] missed, over every seed, on [board]. */
    private fun targetAnswerSet(
        board: BotBoard,
        fleet: List<Int>,
        hitList: List<Position>,
        missList: List<Position>,
    ): Set<Position> = (0 until SEED_COUNT).map { seed ->
        val chooser: ShotChooser = chooser(board, fleet, seed)

        hitList.forEach { chooser.record(Shot(it, ShotResult.HIT)) }
        missList.forEach { chooser.record(Shot(it, ShotResult.MISS)) }
        chooser.choose(board.allPositionList() - hitList.toSet() - missList.toSet())
    }.toSet()

    @Test
    fun `target mode after one hit in a gap shoots a neighbour of the hit, each of them sometimes`() {
        // 7 x 1, one ship of size 2: placements 2-3 and 3-4 cover the hit at 3; hunt would shoot a far cell.
        val answerSet: Set<Position> = targetAnswerSet(strip, listOf(2), listOf(Position(3, 0)), emptyList())

        assertEquals(setOf(Position(2, 0), Position(4, 0)), answerSet)
    }

    @Test
    fun `target mode after one hit on an open board shoots one of the four neighbours`() {
        val board = BotBoard()
        val hit = Position(5, 5)
        val neighbourSet: Set<Position> = board.edgeNeighbourList(hit).toSet()

        assertEquals(neighbourSet, targetAnswerSet(board, listOf(3), listOf(hit), emptyList()))
    }

    @Test
    fun `target mode after two hits in a row continues the axis`() {
        val board = BotBoard()
        val hitList: List<Position> = listOf(Position(4, 5), Position(5, 5))

        assertEquals(setOf(Position(3, 5), Position(6, 5)), targetAnswerSet(board, listOf(3), hitList, emptyList()))
    }

    @Test
    fun `target mode after two vertical hits continues the axis`() {
        val board = BotBoard()
        val hitList: List<Position> = listOf(Position(2, 6), Position(2, 7))

        assertEquals(setOf(Position(2, 5), Position(2, 8)), targetAnswerSet(board, listOf(3), hitList, emptyList()))
    }

    @Test
    fun `target mode with a miss beside the hit shoots the other side`() {
        val answerSet: Set<Position> = targetAnswerSet(
            strip,
            listOf(2),
            listOf(Position(2, 0)),
            listOf(Position(3, 0)),
        )

        assertEquals(setOf(Position(1, 0)), answerSet)
    }

    @Test
    fun `target mode with a hit at the edge shoots the only neighbour on the board`() {
        assertEquals(setOf(Position(1, 0)), targetAnswerSet(strip, listOf(2), listOf(Position(0, 0)), emptyList()))
    }

    @Test
    fun `target mode with a hit in a corner shoots one of the two neighbours`() {
        val board = BotBoard(width = 10, height = 10)
        val answerSet: Set<Position> = targetAnswerSet(board, listOf(2), listOf(Position(9, 9)), emptyList())

        assertEquals(setOf(Position(8, 9), Position(9, 8)), answerSet)
    }

    @Test
    fun `target mode goes back to hunt once the ship is sunk`() {
        val board = BotBoard(width = 9, height = 1)
        val sunk = ShipPlacement(2, Position(0, 0), Direction.HORIZONTAL)
        val available: List<Position> = board.allPositionList() - setOf(Position(0, 0), Position(1, 0))

        for (seed in 0 until SEED_COUNT) {
            val chooser: ShotChooser = chooser(board, listOf(2, 3), seed)

            chooser.record(Shot(Position(0, 0), ShotResult.HIT))
            chooser.record(Shot(Position(1, 0), ShotResult.SUNK, sunk))

            // Cells 0-2 are blocked; the placements 3-5, 4-6, 5-7 and 6-8 give the density 1, 2, 3, 3, 2, 1.
            assertTrue(chooser.choose(available) in listOf(Position(5, 0), Position(6, 0)), "seed $seed")
        }
    }

    @Test
    fun `after a sunk ship a new hit elsewhere is the next target`() {
        val board = BotBoard(width = 9, height = 1)
        val sunk = ShipPlacement(2, Position(0, 0), Direction.HORIZONTAL)

        for (seed in 0 until SEED_COUNT) {
            val chooser: ShotChooser = chooser(board, listOf(2, 2), seed)

            chooser.record(Shot(Position(0, 0), ShotResult.HIT))
            chooser.record(Shot(Position(1, 0), ShotResult.SUNK, sunk))
            chooser.record(Shot(Position(5, 0), ShotResult.HIT))

            val available: List<Position> =
                board.allPositionList() - setOf(Position(0, 0), Position(1, 0), Position(5, 0))

            assertTrue(chooser.choose(available) in listOf(Position(4, 0), Position(6, 0)), "seed $seed")
        }
    }

    @Test
    fun `a hit that is still unsunk keeps the target after another ship was sunk`() {
        val board = BotBoard(width = 12, height = 1)
        val sunk = ShipPlacement(1, Position(0, 0), Direction.HORIZONTAL)

        for (seed in 0 until SEED_COUNT) {
            val chooser: ShotChooser = chooser(board, listOf(1, 3), seed)

            chooser.record(Shot(Position(5, 0), ShotResult.HIT))
            chooser.record(Shot(Position(0, 0), ShotResult.SUNK, sunk))

            val available: List<Position> = board.allPositionList() - setOf(Position(0, 0), Position(5, 0))

            assertTrue(chooser.choose(available) in listOf(Position(4, 0), Position(6, 0)), "seed $seed")
        }
    }

    @Test
    fun `a retry in target mode does not repeat the rejected answer`() {
        val board = BotBoard(width = 7, height = 1)

        for (seed in 0 until SEED_COUNT) {
            val chooser: ShotChooser = chooser(board, listOf(3), seed)

            chooser.record(Shot(Position(3, 0), ShotResult.HIT))

            val available: List<Position> = board.allPositionList() - Position(3, 0)
            val first: Position = chooser.choose(available)
            val retry: Position = chooser.choose(available)

            assertNotEquals(first, retry, "seed $seed")
            assertTrue(retry in available, "seed $seed")
        }
    }

    @Test
    fun `an inconsistent state, where no placement covers the hit, falls back to the hunt density`() {
        val board = BotBoard(width = 6, height = 1)
        // The hit at 0 has a miss at 1: no ship covers it. Hunt density of the rest: 0, 0, 1, 2, 2, 1.
        val answerSet: Set<Position> =
            targetAnswerSet(board, listOf(2), listOf(Position(0, 0)), listOf(Position(1, 0)))

        assertEquals(setOf(Position(3, 0), Position(4, 0)), answerSet)
    }

    @Test
    fun `a hit whose placements have no available cell falls back to the hunt density`() {
        val board = BotBoard(width = 5, height = 1)
        // Only a ship of size 1 at the hit would cover it, but then it would have been reported as sunk. Hunt density
        // of the available cells: 1 at the cells 0 and 4 (the cells 1 and 3 touch the hit).
        val answerSet: Set<Position> = targetAnswerSet(board, listOf(1), listOf(Position(2, 0)), emptyList())

        assertEquals(setOf(Position(0, 0), Position(4, 0)), answerSet)
    }

    @Test
    fun `target mode answers stay available whatever hits and misses are reported`() {
        val board = BotBoard()
        val fleet: List<Int> = listOf(5, 4, 4, 3, 3, 3, 2, 2, 2, 2)

        for (seed in 0 until SEED_COUNT) {
            val random = Random(seed)
            val chooser = ShotChooser(board, fleet, random)
            var available: List<Position> = board.allPositionList()

            while (available.isNotEmpty()) {
                val shot: Position = chooser.choose(available)

                assertTrue(shot in available, "$shot not available, seed $seed")
                chooser.record(Shot(shot, if (random.nextInt(2) == 0) ShotResult.HIT else ShotResult.MISS))
                available = available - shot
            }
        }
    }

    @Test
    fun `in whole games an answer in target mode lies in line with an unsunk hit, within reach of the longest ship`() {
        val config: RulesConfig = RulesConfig.DEFAULT

        for (seed in 0 until GAME_COUNT) {
            assertTargetAnswersInLine(config, seed)
        }
    }

    /** Plays one game; while a hit is unsunk, each answer shares a row or column with a hit, within reach of a ship. */
    private fun assertTargetAnswersInLine(config: RulesConfig, seed: Int) {
        val bot = RandomBot(config, Random(seed))
        val placement = FleetPlacement(config)

        repeat(config.fleet.size) { placement.place(bot.placeShip(placement.accepted, placement.remainingShipSizes)) }

        val target = TargetBoard(config, placement.accepted)
        val board = BotBoard(config.boardWidth, config.boardHeight)
        val chooser = ShotChooser(board, config.fleet, Random(seed))
        var knowledge = ShotKnowledge(board, config.fleet)

        while (!target.isFleetSunk) {
            val position: Position = chooser.choose(target.unshotPositionList())

            if (knowledge.unsunkHitSet.isNotEmpty()) {
                assertTrue(
                    knowledge.unsunkHitSet.any { inReach(it, position, config.fleet.max()) },
                    "$position is out of reach of ${knowledge.unsunkHitSet}, seed $seed",
                )
            }

            val shot: Shot = target.shoot(position)

            chooser.record(shot)
            knowledge = knowledge.after(shot)
        }
    }

    private fun inReach(hit: Position, cell: Position, maxSize: Int): Boolean {
        val sameRow: Boolean = hit.y == cell.y && abs(hit.x - cell.x) < maxSize
        val sameColumn: Boolean = hit.x == cell.x && abs(hit.y - cell.y) < maxSize

        return sameRow || sameColumn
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

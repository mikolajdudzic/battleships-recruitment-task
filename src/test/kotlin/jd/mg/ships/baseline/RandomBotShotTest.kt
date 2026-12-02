package jd.mg.ships.baseline

import jd.mg.ships.rules.Geometry
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Shooting of [RandomBot]: a purely random strategy that ignores every result (plan step 5). */
class RandomBotShotTest {
    private val config = RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2))
    private val positionList: List<Position> = Geometry(config).allPositionList()

    @Test
    fun `the shot is one of the available positions`() {
        for (seed in 0 until SEED_COUNT) {
            val available: List<Position> = positionList.shuffled(Random(seed)).take(seed % positionList.size + 1)
            val shot: Position = RandomBot(config, Random(seed)).chooseShot(available)

            assertTrue(shot in available, "$shot is not in $available, seed $seed")
        }
    }

    @Test
    fun `the only available position is the shot`() {
        val only = Position(5, 3)

        assertEquals(only, RandomBot(config, Random(0)).chooseShot(listOf(only)))
    }

    @Test
    fun `shooting until nothing is left visits every position exactly once`() {
        for (seed in 0 until SEED_COUNT) {
            val bot = RandomBot(config, Random(seed))
            var available: List<Position> = positionList
            var visited: List<Position> = emptyList()

            while (available.isNotEmpty()) {
                val shot: Position = bot.chooseShot(available)

                visited = visited + shot
                available = available - shot
            }
            assertEquals(positionList.toSet(), visited.toSet(), "seed $seed")
            assertEquals(positionList.size, visited.size, "seed $seed")
        }
    }

    @Test
    fun `every position is chosen sometimes and none is favoured`() {
        val countMap: Map<Position, Int> = (0 until SAMPLE_COUNT)
            .map { RandomBot(config, Random(it)).chooseShot(positionList) }
            .groupingBy { it }
            .eachCount()
        val expected: Int = SAMPLE_COUNT / positionList.size

        assertEquals(positionList.toSet(), countMap.keys)
        assertTrue(countMap.values.all { it > expected / 2 && it < expected * 2 }, "uneven counts: $countMap")
    }

    @Test
    fun `a bot without arguments shoots at an available position`() {
        val only = Position(1, 2)

        assertEquals(only, RandomBot().chooseShot(listOf(only)))
    }

    @Test
    fun `chooseShot never throws, even with no position available`() {
        assertEquals(Position(0, 0), RandomBot(config, Random(0)).chooseShot(emptyList()))
    }

    @Test
    fun `the same seed gives the same shots`() {
        val first: List<Position> = shotList(seed = 7, resultList = emptyList())
        val second: List<Position> = shotList(seed = 7, resultList = emptyList())

        assertEquals(first, second)
    }

    @Test
    fun `results of earlier shots do not change the next shots`() {
        val resultList: List<ShotResult> = listOf(ShotResult.HIT, ShotResult.MISS, ShotResult.SUNK)

        for (seed in 0 until SEED_COUNT) {
            assertEquals(shotList(seed, emptyList()), shotList(seed, resultList), "seed $seed")
        }
    }

    /** Three shots in a row; after each one the bot is told [resultList] (empty means no `onShotResult` call). */
    private fun shotList(seed: Int, resultList: List<ShotResult>): List<Position> {
        val bot = RandomBot(config, Random(seed))
        var available: List<Position> = positionList

        return List(SHOTS_PER_RUN) {
            val shot: Position = bot.chooseShot(available)

            available = available - shot
            resultList.forEach { bot.onShotResult(shotWith(shot, it)) }
            shot
        }
    }

    private fun shotWith(position: Position, result: ShotResult): Shot {
        val sunkShip: ShipPlacement? =
            if (result == ShotResult.SUNK) ShipPlacement(1, position, Direction.HORIZONTAL) else null

        return Shot(position, result, sunkShip)
    }

    private companion object {
        const val SEED_COUNT = 100
        const val SAMPLE_COUNT = 2400
        const val SHOTS_PER_RUN = 3
    }
}

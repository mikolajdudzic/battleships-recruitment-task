package jd.mg.ships.baseline

import jd.mg.ships.engine.EndReason
import jd.mg.ships.engine.Game
import jd.mg.ships.engine.GameEvent
import jd.mg.ships.engine.GameListener
import jd.mg.ships.engine.GameResult
import jd.mg.ships.engine.GuardedBot
import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.rules.RulesConfig
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Two [RandomBot]s play through the real [Game] and [GuardedBot]: no forfeit, a winner every time.
 * The move time limit is generous, so a slow machine cannot turn a game into a timeout.
 */
class RandomBotGameTest {
    private val ignoreEvents = GameListener { _: GameEvent -> }

    private val defaultConfig: RulesConfig = RulesConfig(moveTimeLimit = GENEROUS_LIMIT_SECONDS.seconds)

    private fun play(config: RulesConfig, seed: Int): GameResult {
        val random = Random(seed)
        val bot1 = GuardedBot(RandomBot(config, random), config.moveTimeLimit)
        val bot2 = GuardedBot(RandomBot(config, random), config.moveTimeLimit)

        try {
            return Game(config, bot1, bot2, random, ignoreEvents).play()
        } finally {
            bot1.close()
            bot2.close()
        }
    }

    @Test
    fun `every game of two random bots ends with a sunk fleet, on every configuration`() {
        val configList: List<RulesConfig> = listOf(
            defaultConfig,
            defaultConfig.copy(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2)),
            defaultConfig.copy(boardWidth = 5, boardHeight = 5, fleet = listOf(5, 5, 5)),
        )

        for (config in configList) {
            for (seed in 0 until GAME_COUNT) {
                val result: GameResult = play(config, seed)

                assertEquals(EndReason.FLEET_SUNK, result.endReason, "seed $seed, $config")
                assertEquals(config.fleet.size, result.player1Fleet.size, "seed $seed, $config")
                assertEquals(config.fleet.size, result.player2Fleet.size, "seed $seed, $config")
            }
        }
    }

    @Test
    fun `both bots win some games, so neither seat has an advantage built in`() {
        val winnerList: List<PlayerId> = (0 until GAME_COUNT).map { play(defaultConfig, it).winner }

        assertTrue(PLAYER_1 in winnerList)
        assertTrue(PLAYER_2 in winnerList)
    }

    private companion object {
        const val GAME_COUNT = 50
        const val GENEROUS_LIMIT_SECONDS = 10
    }
}

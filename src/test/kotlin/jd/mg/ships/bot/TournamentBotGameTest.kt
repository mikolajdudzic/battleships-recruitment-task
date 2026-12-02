package jd.mg.ships.bot

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.engine.EndReason
import jd.mg.ships.engine.Game
import jd.mg.ships.engine.GameResult
import jd.mg.ships.engine.GuardedBot
import jd.mg.ships.log.GameLogRecorder
import jd.mg.ships.log.GameLogValidator
import jd.mg.ships.log.PLUS_TWO
import jd.mg.ships.log.SAMPLE_START
import jd.mg.ships.log.SteppingClock
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * [TournamentBot] against [RandomBot] through the real [Game] and [GuardedBot] (spec 4, 6, 7): no forfeit, no
 * invalid move, every call far under the limit of 50 ms, and the log of every game is valid (spec 8.1).
 */
class TournamentBotGameTest {
    private val generousConfig: RulesConfig = RulesConfig(moveTimeLimit = GENEROUS_LIMIT_SECONDS.seconds)

    private val configList: List<RulesConfig> = listOf(
        generousConfig,
        generousConfig.copy(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2)),
        generousConfig.copy(boardWidth = 4, boardHeight = 6, fleet = listOf(3, 2, 2)),
        generousConfig.copy(boardWidth = 5, boardHeight = 5, fleet = listOf(5, 5, 5)),
        generousConfig.copy(boardWidth = 5, boardHeight = 3, fleet = listOf(2)),
    )

    private class Played(val result: GameResult, val bot: CheckedBot, val log: String)

    /** Player 1 is a [TournamentBot] on the board of [config]; [player2] is made from [random] if it is `null`. */
    private fun play(config: RulesConfig, seed: Int, player2: Bot? = null, player1: Bot? = null): Played {
        val random = Random(seed)
        val board = BotBoard(config.boardWidth, config.boardHeight)
        val checked = CheckedBot(player1 ?: TournamentBot(board, random), config)
        val guard1 = GuardedBot(checked, config.moveTimeLimit)
        val guard2 = GuardedBot(player2 ?: RandomBot(config, random), config.moveTimeLimit)
        val recorder = GameLogRecorder(SteppingClock(SAMPLE_START, 1, PLUS_TWO))

        try {
            val result: GameResult = Game(config, guard1, guard2, random, recorder).play()

            return Played(result, checked, recorder.text())
        } finally {
            guard1.close()
            guard2.close()
        }
    }

    @Test
    fun `every game ends with a sunk fleet and the bot makes no invalid move, on every configuration`() {
        for (config in configList) {
            for (seed in 0 until GAME_COUNT) {
                val played: Played = play(config, seed)
                val message = "seed $seed, $config"

                assertEquals(EndReason.FLEET_SUNK, played.result.endReason, message)
                assertEquals(config.fleet.size, played.result.player1Fleet.size, message)
                assertEquals(config.fleet.size, played.bot.placeCallCount, message)
                assertEquals(played.result.player1ShotCount, played.bot.shotCallCount, message)
                assertEquals(0, played.bot.invalidPlacementCount, message)
                assertEquals(0, played.bot.invalidShotCount, message)
            }
        }
    }

    @Test
    fun `the log of every game is valid, on every configuration`() {
        for (config in configList) {
            for (seed in 0 until GAME_COUNT) {
                val played: Played = play(config, seed)

                assertEquals(EndReason.FLEET_SUNK, played.result.endReason, "seed $seed, $config")
                assertEquals(emptyList(), GameLogValidator(config).validate(played.log), "seed $seed, $config")
            }
        }
    }

    @Test
    fun `every call takes far less than 50 ms, the first one of a game included`() {
        for (config in configList) {
            for (seed in 0 until GAME_COUNT) {
                val played: Played = play(config, seed)

                assertEquals(config.fleet.size, played.bot.placeCallCount, "seed $seed: the bot was called")
                assertTrue(played.bot.slowestCallNanos < LIMIT_NANOS, "seed $seed: ${played.bot.slowestCallNanos} ns")
            }
        }
    }

    @Test
    fun `two tournament bots play each other without a forfeit`() {
        for (seed in 0 until GAME_COUNT) {
            val random = Random(seed)
            val played: Played = play(generousConfig, seed, player2 = TournamentBot(random))

            assertEquals(EndReason.FLEET_SUNK, played.result.endReason, "seed $seed")
            assertEquals(0, played.bot.invalidPlacementCount + played.bot.invalidShotCount, "seed $seed")
        }
    }

    @Test
    fun `the bot made without arguments plays under the real limit of 500 ms`() {
        for (seed in 0 until FEW_GAME_COUNT) {
            val played: Played = play(RulesConfig.DEFAULT, seed, player1 = TournamentBot())

            assertEquals(EndReason.FLEET_SUNK, played.result.endReason, "seed $seed")
            assertEquals(0, played.bot.invalidPlacementCount + played.bot.invalidShotCount, "seed $seed")
        }
    }

    private companion object {
        const val GAME_COUNT = 100
        const val FEW_GAME_COUNT = 20
        const val GENEROUS_LIMIT_SECONDS = 10
        const val LIMIT_NANOS = 50_000_000L
    }
}

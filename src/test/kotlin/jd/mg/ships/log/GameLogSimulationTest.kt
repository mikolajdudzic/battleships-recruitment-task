package jd.mg.ships.log

import jd.mg.ships.engine.EndReason
import jd.mg.ships.engine.Game
import jd.mg.ships.engine.GameResult
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.rules.RulesConfig
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Many seeded games through the real [Game] and [GameLogRecorder]: the validator is an independent check of what
 * the engine and the writer produce, so every log of every game must be valid (spec 8.1).
 */
class GameLogSimulationTest {
    private val seedRange: IntRange = 0 until GAME_COUNT

    private val configList: List<RulesConfig> = listOf(
        RulesConfig.DEFAULT,
        RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(3, 2, 2)),
        RulesConfig(boardWidth = 5, boardHeight = 3, fleet = listOf(2)),
    )

    private class Played(val result: GameResult, val log: String)

    private fun play(config: RulesConfig, seed: Int, mistakeChance: Double): Played {
        val random = Random(seed)
        val recorder = GameLogRecorder(SteppingClock(SAMPLE_START, 1, PLUS_TWO))
        val player1 = RandomPlayer(config, random, mistakeChance)
        val player2 = RandomPlayer(config, random, mistakeChance)
        val result: GameResult = Game(config, player1, player2, random, recorder).play()

        return Played(result, recorder.text())
    }

    @Test
    fun `the log of every game of valid random players is valid, on every configuration`() {
        for (config in configList) {
            for (seed in seedRange) {
                val played: Played = play(config, seed, mistakeChance = 0.0)

                assertEquals(emptyList(), GameLogValidator(config).problemList(played.log), "seed $seed of $config")
            }
        }
    }

    @Test
    fun `the log of every game that ends in a forfeit is valid`() {
        for (config in configList) {
            for (seed in seedRange) {
                val played: Played = play(config, seed, mistakeChance = FORFEIT_MISTAKE_CHANCE)

                assertEquals(emptyList(), GameLogValidator(config).problemList(played.log), "seed $seed of $config")
            }
        }
    }

    @Test
    fun `a simulated log with a flipped result is rejected, so the check is not vacuous`() {
        val played: Played = play(RulesConfig.DEFAULT, seed = 0, mistakeChance = 0.0)
        val flipped: String = if ("result=win" in played.log) {
            played.log.replace("result=win", "result=loss")
        } else {
            played.log.replace("result=loss", "result=win")
        }
        val kindList: List<ProblemKind> = GameLogValidator(RulesConfig.DEFAULT).problemList(flipped).map { it.kind }

        assertEquals(EndReason.FLEET_SUNK, played.result.endReason)
        assertEquals(listOf(ProblemKind.RESULT_MISMATCH), kindList)
    }

    @Test
    fun `both players win some of the simulated games, so the check covers both results`() {
        val winnerList = seedRange.map { play(RulesConfig.DEFAULT, it, mistakeChance = 0.0).result.winner }

        assertTrue(PLAYER_1 in winnerList)
        assertTrue(PLAYER_2 in winnerList)
    }

    @Test
    fun `some of the simulated games end in a forfeit, so the check covers forfeits`() {
        val forfeitList = seedRange.map { play(RulesConfig.DEFAULT, it, FORFEIT_MISTAKE_CHANCE).result.endReason }

        assertTrue(forfeitList.any { it != EndReason.FLEET_SUNK })
    }

    private companion object {
        const val GAME_COUNT = 100
        const val FORFEIT_MISTAKE_CHANCE = 0.4
    }
}

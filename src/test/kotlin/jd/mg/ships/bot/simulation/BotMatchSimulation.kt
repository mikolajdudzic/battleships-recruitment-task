package jd.mg.ships.bot.simulation

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.bot.BotBoard
import jd.mg.ships.bot.CheckedBot
import jd.mg.ships.bot.TournamentBot
import jd.mg.ships.engine.EndReason
import jd.mg.ships.engine.Game
import jd.mg.ships.engine.GameEvent
import jd.mg.ships.engine.GameListener
import jd.mg.ships.engine.GameResult
import jd.mg.ships.engine.GuardedBot
import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** Builds the opponent of one match: a new bot for [config], drawing from [random]. */
internal fun interface OpponentFactory {
    fun create(config: RulesConfig, random: Random): Bot
}

/** Player 2 of a simulated match: how it is built, and the metric that counts the shots it needs on a fleet. */
internal class Opponent(val name: String, val factory: OpponentFactory, val metric: ShotMetric) {
    companion object {
        val randomBot = Opponent(
            "random bot",
            { config, random -> RandomBot(config, random) },
            ShotCounter::randomShotCount,
        )
        val tournamentBot = Opponent(
            "tournament bot",
            { _, random -> TournamentBot(random) },
            ShotCounter::densityShotCount,
        )
        val parityHuntBot = Opponent(
            "parity hunt bot",
            { config, random -> ParityHuntBot(config, random) },
            ShotCounter::parityShotCount,
        )
    }
}

/** What many games of [TournamentBot] (player 1) against an [Opponent] (player 2) showed. */
@Suppress("LongParameterList") // a flat record of the numbers that one table row prints
internal class MatchSummary(
    val opponentName: String,
    val gameCount: Int,
    val botWinCount: Int,
    val forfeitCount: Int,
    val invalidMoveCount: Int,
    val botMeanShots: Double,
    val opponentMeanShots: Double,
) {
    val botWinPercentage: Double = 100.0 * botWinCount / gameCount
}

/**
 * Plays the tournament bot against `RandomBot` through the real engine, one game per seed. A game ends when a fleet
 * is sunk, so the losing side's shot count is cut short; `opponentMeanShots` is therefore not read from the games but
 * measured on the fleets the bot hid: the shots the opponent needs to sink them. The bot has the board of ADR 0002,
 * so [config] must have the default board; the move limit is generous, so a loaded machine does not forfeit a game.
 */
internal class BotMatchSimulation(
    private val config: RulesConfig = RulesConfig(moveTimeLimit = 10.seconds),
    private val opponent: Opponent = Opponent.randomBot,
) {
    private val ignoreEvents = GameListener { _: GameEvent -> }

    init {
        require(config.boardWidth == BotBoard.WIDTH && config.boardHeight == BotBoard.HEIGHT) {
            "the bot has the board of ADR 0002 (${BotBoard.WIDTH} x ${BotBoard.HEIGHT}), got $config"
        }
    }

    private class Played(val result: GameResult, val invalidMoveCount: Int)

    fun run(seedRange: IntRange): MatchSummary {
        val playedList: List<Played> = seedRange.map(::play)
        val opponentShotList: List<Int> = seedRange.zip(playedList).map { (seed, played) ->
            opponent.metric.shotCount(config, played.result.player1Fleet, seed)
        }

        return MatchSummary(
            opponentName = opponent.name,
            gameCount = playedList.size,
            botWinCount = playedList.count { it.result.winner == PlayerId.PLAYER_1 },
            forfeitCount = playedList.count { it.result.endReason != EndReason.FLEET_SUNK },
            invalidMoveCount = playedList.sumOf { it.invalidMoveCount },
            botMeanShots = playedList.map { it.result.player1ShotCount }.average(),
            opponentMeanShots = opponentShotList.average(),
        )
    }

    private fun play(seed: Int): Played {
        val random = Random(seed)
        val checked = CheckedBot(TournamentBot(random), config)
        val guard1 = GuardedBot(checked, config.moveTimeLimit)
        val guard2 = GuardedBot(opponent.factory.create(config, random), config.moveTimeLimit)

        try {
            val result: GameResult = Game(config, guard1, guard2, random, ignoreEvents).play()

            return Played(result, checked.invalidPlacementCount + checked.invalidShotCount)
        } finally {
            guard1.close()
            guard2.close()
        }
    }
}

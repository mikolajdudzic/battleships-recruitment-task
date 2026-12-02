package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.RulesConfig

/** What many games of [jd.mg.ships.bot.TournamentBot] (player 1) against `RandomBot` (player 2) showed. */
internal class MatchSummary(
    val gameCount: Int,
    val botWinCount: Int,
    val forfeitCount: Int,
    val invalidMoveCount: Int,
    val botMeanShots: Double,
    val randomMeanShots: Double,
) {
    val botWinPercentage: Double = TODO()
}

/**
 * Plays the tournament bot against `RandomBot` through the real engine, one game per seed. A game ends when a fleet
 * is sunk, so the losing side's shot count is cut short; `randomMeanShots` is therefore not read from the games but
 * measured on the fleets the bot hid: the shots a `RandomBot` needs to sink them.
 */
internal class BotMatchSimulation(private val config: RulesConfig = RulesConfig.DEFAULT) {
    fun run(seedRange: IntRange): MatchSummary = TODO()
}

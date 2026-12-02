package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.RulesConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * The tournament bot against `RandomBot` through the real engine, on a few seeds (the opt-in run uses many). Only what
 * is guaranteed is asserted.
 */
class BotMatchSimulationTest {
    @Test
    fun `every game is played to a sunk fleet, with no forfeit and no invalid move`() {
        assertEquals(GAME_COUNT, playedSummary.gameCount)
        assertEquals(0, playedSummary.forfeitCount)
        assertEquals(0, playedSummary.invalidMoveCount)
    }

    @Test
    fun `the win percentage is a share of the games`() {
        assertEquals(100.0 * playedSummary.botWinCount / GAME_COUNT, playedSummary.botWinPercentage, 1e-9)
    }

    @Test
    fun `the bot wins at least 95 percent of the games`() {
        // A loss needs a random shooter to find all 30 ship cells before the density shooter finishes, i.e. within
        // about 50 shots: the chance is about (0.5)^30, far below one game in a million, so even this bound is safe.
        assertTrue(playedSummary.botWinPercentage >= MIN_WIN_PERCENTAGE, "${playedSummary.botWinPercentage} %")
    }

    @Test
    fun `the bot needs clearly fewer shots than a random shooter needs against the same fleets`() {
        assertTrue(
            playedSummary.botMeanShots < MAX_SHOT_RATIO * playedSummary.randomMeanShots,
            "bot ${playedSummary.botMeanShots}, random ${playedSummary.randomMeanShots}",
        )
    }

    @Test
    fun `a board other than the one of the bot is rejected, the bot would place on its own board`() {
        assertFailsWith<IllegalArgumentException> { BotMatchSimulation(RulesConfig(boardWidth = 8, boardHeight = 10)) }
        assertFailsWith<IllegalArgumentException> { BotMatchSimulation(RulesConfig(boardWidth = 10, boardHeight = 8)) }
    }

    private companion object {
        /** Played once for all tests of the class: a game costs a few milliseconds, but a thread pair each. */
        val playedSummary: MatchSummary by lazy { BotMatchSimulation().run(0 until GAME_COUNT) }

        const val GAME_COUNT = 20
        const val MIN_WIN_PERCENTAGE = 95.0

        /** The density shooter needs about half the shots of a random one on the default board (it is measured). */
        const val MAX_SHOT_RATIO = 0.75
    }
}

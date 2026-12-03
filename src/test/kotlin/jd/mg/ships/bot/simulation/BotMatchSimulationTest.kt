package jd.mg.ships.bot.simulation

import jd.mg.ships.baseline.RandomBot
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
            playedSummary.botMeanShots < MAX_SHOT_RATIO * playedSummary.opponentMeanShots,
            "bot ${playedSummary.botMeanShots}, random ${playedSummary.opponentMeanShots}",
        )
    }

    @Test
    fun `a board other than the one of the bot is rejected, the bot would place on its own board`() {
        assertFailsWith<IllegalArgumentException> { BotMatchSimulation(RulesConfig(boardWidth = 8, boardHeight = 10)) }
        assertFailsWith<IllegalArgumentException> { BotMatchSimulation(RulesConfig(boardWidth = 10, boardHeight = 8)) }
    }

    @Test
    fun `the summary names the opponent and the opponent is built once per game`() {
        var builtCount = 0
        val counting = Opponent(
            "counting random bot",
            { config, random ->
                builtCount++
                RandomBot(config, random)
            },
            ShotCounter::randomShotCount,
        )
        val summary: MatchSummary = BotMatchSimulation(opponent = counting).run(0 until FEW_GAME_COUNT)

        assertEquals("counting random bot", summary.opponentName)
        assertEquals(FEW_GAME_COUNT, builtCount)
    }

    @Test
    fun `against the parity hunt bot every game is played to a sunk fleet with no forfeit and no invalid move`() {
        assertEquals("parity hunt bot", parityHuntSummary.opponentName)
        assertEquals(GAME_COUNT, parityHuntSummary.gameCount)
        assertEquals(0, parityHuntSummary.forfeitCount)
        assertEquals(0, parityHuntSummary.invalidMoveCount)
    }

    @Test
    fun `the parity hunt bot needs fewer shots than a random one on the same fleets, so it is the stronger opponent`() {
        assertTrue(
            parityHuntSummary.opponentMeanShots < MAX_PARITY_TO_RANDOM_RATIO * playedSummary.opponentMeanShots,
            "parity ${parityHuntSummary.opponentMeanShots}, random ${playedSummary.opponentMeanShots}",
        )
    }

    @Test
    fun `two tournament bots play every game to a sunk fleet with no forfeit and no invalid move`() {
        assertEquals("tournament bot", mirrorSummary.opponentName)
        assertEquals(GAME_COUNT, mirrorSummary.gameCount)
        assertEquals(0, mirrorSummary.forfeitCount)
        assertEquals(0, mirrorSummary.invalidMoveCount)
    }

    @Test
    fun `in a mirror match neither seat has a big edge`() {
        // The bots are the same and the first shooter is drawn at random: player 1 wins about half of the games. With
        // 20 games the standard error is 11 points, so this bound is far outside any fluke of the fixed seeds.
        assertTrue(mirrorSummary.botWinPercentage in MIRROR_MIN_WIN_PERCENTAGE..MIRROR_MAX_WIN_PERCENTAGE)
    }

    @Test
    fun `the tournament bot as an opponent is measured with the density shooter, far below a random one`() {
        assertTrue(
            mirrorSummary.opponentMeanShots < MAX_SHOT_RATIO * playedSummary.opponentMeanShots,
            "mirror ${mirrorSummary.opponentMeanShots}, random ${playedSummary.opponentMeanShots}",
        )
    }

    private companion object {
        val mirrorSummary: MatchSummary by lazy {
            BotMatchSimulation(opponent = Opponent.tournamentBot).run(0 until GAME_COUNT)
        }

        const val MIRROR_MIN_WIN_PERCENTAGE = 20.0
        const val MIRROR_MAX_WIN_PERCENTAGE = 80.0

        val parityHuntSummary: MatchSummary by lazy {
            BotMatchSimulation(opponent = Opponent.parityHuntBot).run(0 until GAME_COUNT)
        }

        const val FEW_GAME_COUNT = 5
        const val MAX_PARITY_TO_RANDOM_RATIO = 0.8

        /** Played once for all tests of the class: a game costs a few milliseconds, but a thread pair each. */
        val playedSummary: MatchSummary by lazy { BotMatchSimulation().run(0 until GAME_COUNT) }

        const val GAME_COUNT = 20
        const val MIN_WIN_PERCENTAGE = 95.0

        /** The density shooter needs about half the shots of a random one on the default board (it is measured). */
        const val MAX_SHOT_RATIO = 0.75
    }
}

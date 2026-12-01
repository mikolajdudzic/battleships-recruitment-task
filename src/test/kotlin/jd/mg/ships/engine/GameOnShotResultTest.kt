package jd.mg.ships.engine

import jd.mg.ships.engine.Answer.Answered
import jd.mg.ships.engine.Answer.Failed
import jd.mg.ships.engine.Answer.TimedOut
import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.tournament.api.Shot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameOnShotResultTest {
    private val fine = Answered(Unit)

    private fun reportedShotList(game: TestGame, player: PlayerId): List<Shot> =
        game.callLog.filterIsInstance<Call.OnShotResult>().filter { it.player == player }.map { it.shot }

    private fun firedShotList(game: TestGame, player: PlayerId): List<Shot> =
        game.events.filterIsInstance<GameEvent.ShotFired>().filter { it.shooter == player }.map { it.shot }

    /** Both players get the same results, so it does not matter who shoots first. */
    private fun gameWithResults(results: List<Answer<Unit>>, draw: Draw = Draw.ZEROS) = TestGame(
        draw = draw,
        player1Script = p1Script(results = results),
        player2Script = p2Script(results = results),
    )

    @Test
    fun `each player gets its own valid shots, once each, also the winning shot`() {
        val shots1 = answeredPositionList(listOf(OFF_BOARD_SHOT) + P1_WINNING_SHOTS)
        val shots2 = answeredPositionList(listOf(OFF_BOARD_SHOT) + P2_WINNING_SHOTS)
        for (draw in Draw.entries) {
            val game = TestGame(
                draw = draw,
                player1Script = p1Script(shots = shots1),
                player2Script = p2Script(shots = shots2),
            )

            game.play()

            val first = game.firstShooter()
            assertEquals(5, reportedShotList(game, first).size)
            assertEquals(firedShotList(game, PLAYER_1), reportedShotList(game, PLAYER_1))
            assertEquals(firedShotList(game, PLAYER_2), reportedShotList(game, PLAYER_2))
            assertEquals(P1_EXPECTED_SHOTS.take(firedShotList(game, PLAYER_1).size), reportedShotList(game, PLAYER_1))
            assertEquals(P2_EXPECTED_SHOTS.take(firedShotList(game, PLAYER_2).size), reportedShotList(game, PLAYER_2))
        }
    }

    @Test
    fun `Failed from onShotResult is ignored and is not an invalid move`() {
        val bad = Answered(OFF_BOARD_SHOT)
        val game = TestGame(
            player1Script = p1Script(
                shots = listOf(
                    Answered(P1_WINNING_SHOTS[0]),
                    bad,
                    bad,
                ) + answeredPositionList(P1_WINNING_SHOTS.drop(1)),
                results = listOf(Failed),
            ),
            player2Script = p2Script(
                shots = listOf(
                    Answered(P2_WINNING_SHOTS[0]),
                    bad,
                    bad,
                ) + answeredPositionList(P2_WINNING_SHOTS.drop(1)),
                results = listOf(Failed),
            ),
        )

        val result = game.play()

        assertEquals(EndReason.FLEET_SUNK, result.endReason)
    }

    @Test
    fun `TimedOut from onShotResult of a non-winning shot forfeits, the shot is already counted and logged`() {
        val game = gameWithResults(listOf(TimedOut))

        val result = game.play()

        val first = game.firstShooter()
        assertEquals(EndReason.TIMEOUT, result.endReason)
        assertEquals(first.opponent, result.winner)
        assertEquals(1, result.shotCountOf(first))
        assertEquals(0, result.shotCountOf(first.opponent))
        assertEquals(listOf(first), game.events.filterIsInstance<GameEvent.ShotFired>().map { it.shooter })
        assertTrue(game.events.last() is GameEvent.GameOver)
    }

    @Test
    fun `ShotFired is emitted before onShotResult is called (ADR 0004)`() {
        val game = gameWithResults(emptyList())

        game.play()

        val log = game.callLog
        val firedIndex = log.indexOfFirst { it is Call.Emitted && it.event is GameEvent.ShotFired }
        val reportIndex = log.indexOfFirst { it is Call.OnShotResult }
        assertTrue(firedIndex in 0 until reportIndex)
    }

    @Test
    fun `TimedOut in onShotResult of the winning shot still wins and counts the shot`() {
        val results = List(4) { fine } + TimedOut

        val game = gameWithResults(results)
        val result = game.play()

        val first = game.firstShooter()
        assertEquals(first, result.winner)
        assertEquals(EndReason.FLEET_SUNK, result.endReason)
        assertEquals(5, result.shotCountOf(first))
        assertEquals(4, result.shotCountOf(first.opponent))
    }

    @Test
    fun `Failed in onShotResult of the winning shot still wins and counts the shot`() {
        val results = List(4) { fine } + Failed

        val game = gameWithResults(results)
        val result = game.play()

        val first = game.firstShooter()
        assertEquals(first, result.winner)
        assertEquals(EndReason.FLEET_SUNK, result.endReason)
        assertEquals(5, result.shotCountOf(first))
    }

    @Test
    fun `TimedOut in onShotResult after a SUNK that is not the last one loses`() {
        val game = gameWithResults(listOf(fine, fine, TimedOut))

        val result = game.play()

        val first = game.firstShooter()
        assertEquals(EndReason.TIMEOUT, result.endReason)
        assertEquals(first.opponent, result.winner)
        assertEquals(3, result.shotCountOf(first))
        assertEquals(2, result.shotCountOf(first.opponent))
    }

    @Test
    fun `TimedOut from onShotResult of the second shooter on a non-winning shot loses, the first shooter wins`() {
        for (draw in Draw.entries) {
            val first = firstShooterOf(draw)
            val game = secondShooterTestGame(
                draw,
                shots = answeredPositionList(winningShotListOf(first.opponent)),
                results = listOf(TimedOut),
            )

            val result = game.play()

            assertEquals(first, result.winner)
            assertEquals(EndReason.TIMEOUT, result.endReason)
            assertEquals(1, result.shotCountOf(first))
            assertEquals(1, result.shotCountOf(first.opponent))
        }
    }
}

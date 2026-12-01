package jd.mg.ships.engine

import jd.mg.ships.rules.PlayerId
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShotResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class GameShootingTest {
    private fun shotListOf(game: TestGame, player: PlayerId) =
        game.events.filterIsInstance<GameEvent.ShotFired>().filter { it.shooter == player }.map { it.shot }

    private fun assertAvailablePositions(game: TestGame, player: PlayerId, validShots: List<Position>) {
        val calls = game.callLog.filterIsInstance<Call.ChooseShot>().filter { it.player == player }
        val validBefore = listOf(0, 1, 1, 2, 3, 4)

        assertEquals(SMALL_BOARD, calls.first().availablePositions)
        for ((call, count) in calls.zip(validBefore)) {
            assertEquals(SMALL_BOARD - validShots.take(count).toSet(), call.availablePositions)
        }
    }

    private fun assertTurnPassesAfter(result: ShotResult) {
        for (draw in Draw.entries) {
            val game = TestGame(draw = draw)

            game.play()

            val fired = game.events.filterIsInstance<GameEvent.ShotFired>()
            val chooser = game.callLog.filterIsInstance<Call.ChooseShot>().map { it.player }
            val indexList = fired.indices.filter { it < fired.lastIndex && fired[it].shot.result == result }
            assertEquals(9, fired.size)
            assertTrue(indexList.isNotEmpty())
            for (i in indexList) {
                assertEquals(fired[i].shooter.opponent, fired[i + 1].shooter, "event after $result at $i, $draw")
                assertEquals(fired[i].shooter.opponent, chooser[i + 1], "chooseShot after $result at $i, $draw")
            }
        }
    }

    @Test
    fun `the first shooter is drawn once, after the last placeShip and before the first chooseShot`() {
        val game = TestGame()

        game.play()

        val log = game.callLog
        val drawIndexList = log.indices.filter { log[it] is Call.RandomDraw }
        val lastPlace = log.indexOfLast { it is Call.PlaceShip }
        val firstChoose = log.indexOfFirst { it is Call.ChooseShot }
        assertTrue(drawIndexList.isNotEmpty())
        assertEquals((drawIndexList.first()..drawIndexList.last()).toList(), drawIndexList)
        assertTrue(lastPlace < drawIndexList.first())
        assertTrue(drawIndexList.last() < firstChoose)
    }

    @Test
    fun `all-zero and all-one random sources give different first shooters`() {
        val zeros = TestGame(draw = Draw.ZEROS)
        val ones = TestGame(draw = Draw.ONES)

        zeros.play()
        ones.play()

        assertNotEquals(zeros.firstShooter(), ones.firstShooter())
    }

    @Test
    fun `the first ShotFired is by the player who was asked first`() {
        for (draw in Draw.entries) {
            val game = TestGame(draw = draw)

            game.play()

            val first = game.events.filterIsInstance<GameEvent.ShotFired>().first()
            assertEquals(game.firstShooter(), first.shooter)
        }
    }

    @Test
    fun `the turn passes to the opponent after a MISS`() = assertTurnPassesAfter(ShotResult.MISS)

    @Test
    fun `the turn passes to the opponent after a HIT, no extra shot`() = assertTurnPassesAfter(ShotResult.HIT)

    @Test
    fun `the turn passes to the opponent after a SUNK that is not the last, no extra shot`() =
        assertTurnPassesAfter(ShotResult.SUNK)

    @Test
    fun `availablePositions is the unshot list on the opponent's board, row by row, per shooter`() {
        val shots1 = listOf(P1_WINNING_SHOTS[0], OFF_BOARD_SHOT) + P1_WINNING_SHOTS.drop(1)
        val shots2 = listOf(P2_WINNING_SHOTS[0], OFF_BOARD_SHOT) + P2_WINNING_SHOTS.drop(1)
        val game = TestGame(
            player1Script = p1Script(shots = answeredPositionList(shots1)),
            player2Script = p2Script(shots = answeredPositionList(shots2)),
        )

        game.play()

        assertAvailablePositions(game, PLAYER_1, P1_WINNING_SHOTS)
        assertAvailablePositions(game, PLAYER_2, P2_WINNING_SHOTS)
    }

    @Test
    fun `each shooter hits the opponent's board with the right results`() {
        for (draw in Draw.entries) {
            val game = TestGame(draw = draw)

            game.play()

            val first = game.firstShooter()
            assertEquals(P1_EXPECTED_SHOTS.take(if (first == PLAYER_1) 5 else 4), shotListOf(game, PLAYER_1))
            assertEquals(P2_EXPECTED_SHOTS.take(if (first == PLAYER_2) 5 else 4), shotListOf(game, PLAYER_2))
        }
    }

    @Test
    fun `sunkShip is set only on SUNK and contains the shot position`() {
        val game = TestGame()

        game.play()

        val shots = game.events.filterIsInstance<GameEvent.ShotFired>().map { it.shot }
        for (shot in shots) {
            assertEquals(shot.result == ShotResult.SUNK, shot.sunkShip != null)
        }
        assertTrue(shots.any { it.result == ShotResult.SUNK })
    }

    @Test
    fun `the game ends at the last sink, also for the first shooter, with no compensating shot`() {
        for (draw in Draw.entries) {
            val game = TestGame(draw = draw)

            val result = game.play()

            val first = game.firstShooter()
            val chooseCalls = game.callLog.filterIsInstance<Call.ChooseShot>()
            val lastFired = game.events.filterIsInstance<GameEvent.ShotFired>().last()
            assertEquals(first, result.winner)
            assertEquals(EndReason.FLEET_SUNK, result.endReason)
            assertEquals(first, lastFired.shooter)
            assertEquals(5, chooseCalls.count { it.player == first })
            assertEquals(4, chooseCalls.count { it.player == first.opponent })
            assertEquals(first, chooseCalls.last().player)
        }
    }

    @Test
    fun `shot counts include valid shots only, winning shot included`() {
        val shots1 = listOf(OFF_BOARD_SHOT, P1_WINNING_SHOTS[0], OFF_BOARD_SHOT) + P1_WINNING_SHOTS.drop(1)
        val shots2 = listOf(OFF_BOARD_SHOT, P2_WINNING_SHOTS[0], OFF_BOARD_SHOT) + P2_WINNING_SHOTS.drop(1)
        val game = TestGame(
            player1Script = p1Script(shots = answeredPositionList(shots1)),
            player2Script = p2Script(shots = answeredPositionList(shots2)),
        )

        val result = game.play()

        assertEquals(5, result.shotCountOf(result.winner))
        assertEquals(4, result.shotCountOf(result.winner.opponent))
    }
}

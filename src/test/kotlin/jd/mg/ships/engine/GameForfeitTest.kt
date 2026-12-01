package jd.mg.ships.engine

import jd.mg.ships.engine.Answer.Answered
import jd.mg.ships.engine.Answer.Failed
import jd.mg.ships.engine.Answer.TimedOut
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameForfeitTest {
    private val badShip = Answered(OFF_BOARD_SHIP)
    private val badShot = Answered(OFF_BOARD_SHOT)
    private val ownShips = answeredShipList(FLEET_1)

    private fun placementGame(placements: List<Answer<ShipPlacement>>, limit: Int = 3): Pair<TestGame, GameResult> {
        val game = TestGame(
            config = SMALL_CONFIG.copy(maxConsecutiveInvalidMoves = limit),
            player1Script = p1Script(placements = placements),
        )
        return game to game.play()
    }

    /** Both players get the same prefix before their winning shots, so it does not matter who shoots first. */
    private fun shootingGame(prefix: List<Answer<Position>>, limit: Int = 3): Pair<TestGame, GameResult> {
        val game = TestGame(
            config = SMALL_CONFIG.copy(maxConsecutiveInvalidMoves = limit),
            draw = Draw.ZEROS,
            player1Script = p1Script(shots = prefix + answeredPositionList(P1_WINNING_SHOTS)),
            player2Script = p2Script(shots = prefix + answeredPositionList(P2_WINNING_SHOTS)),
        )
        return game to game.play()
    }

    private fun shootingForfeitGame(prefix: List<Answer<Position>>, limit: Int = 3): Pair<TestGame, GameResult> {
        val game = TestGame(
            config = SMALL_CONFIG.copy(maxConsecutiveInvalidMoves = limit),
            player1Script = p1Script(shots = prefix),
            player2Script = p2Script(shots = prefix),
        )
        return game to game.play()
    }

    @Test
    fun `placement, invalid then invalid then valid continues`() {
        val (_, result) = placementGame(listOf(badShip, badShip) + ownShips)

        assertEquals(EndReason.FLEET_SUNK, result.endReason)
        assertEquals(FLEET_1, result.player1Fleet)
    }

    @Test
    fun `placement, three invalid in a row lose on the third`() {
        val (game, result) = placementGame(listOf(badShip, badShip, badShip))

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
        assertEquals(PLAYER_2, result.winner)
        assertEquals(3, game.callLog.filterIsInstance<Call.PlaceShip>().size)
    }

    @Test
    fun `placement, invalid valid invalid invalid valid continues`() {
        val placements = listOf(badShip, Answered(FLEET_1[0]), badShip, badShip, Answered(FLEET_1[1]))

        val (_, result) = placementGame(placements)

        assertEquals(EndReason.FLEET_SUNK, result.endReason)
        assertEquals(FLEET_1, result.player1Fleet)
    }

    @Test
    fun `placement, the limit comes from the configuration, one loses on the first invalid answer`() {
        val (game, result) = placementGame(listOf(badShip), limit = 1)

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
        assertEquals(1, game.callLog.filterIsInstance<Call.PlaceShip>().size)
    }

    @Test
    fun `placement, a limit of five survives four invalid answers and loses on the fifth`() {
        val (_, survived) = placementGame(List(4) { badShip } + ownShips, limit = 5)
        val (game, lost) = placementGame(List(5) { badShip }, limit = 5)

        assertEquals(EndReason.FLEET_SUNK, survived.endReason)
        assertEquals(EndReason.INVALID_MOVES, lost.endReason)
        assertEquals(5, game.callLog.filterIsInstance<Call.PlaceShip>().size)
    }

    @Test
    fun `placement, Failed counts like a rule-invalid answer`() {
        val (_, result) = placementGame(listOf(Failed, badShip, Failed))

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
        assertEquals(PLAYER_2, result.winner)
    }

    @Test
    fun `placement, Failed Failed then valid continues, Failed is not an immediate loss`() {
        val (game, result) = placementGame(listOf(Failed, Failed) + ownShips)

        assertEquals(EndReason.FLEET_SUNK, result.endReason)
        assertEquals(FLEET_1, result.player1Fleet)
        assertEquals(game.firstShooter(), result.winner)
    }

    @Test
    fun `placement, Failed Failed Failed loses on the third, after exactly three calls`() {
        val (game, result) = placementGame(listOf(Failed, Failed, Failed))

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
        assertEquals(PLAYER_2, result.winner)
        assertEquals(3, game.callLog.filterIsInstance<Call.PlaceShip>().size)
    }

    @Test
    fun `placement, TimedOut is an immediate loss without a retry`() {
        val (game, result) = placementGame(listOf(TimedOut))

        assertEquals(EndReason.TIMEOUT, result.endReason)
        assertEquals(PLAYER_2, result.winner)
        assertEquals(1, game.callLog.filterIsInstance<Call.PlaceShip>().size)
    }

    @Test
    fun `placement, invalid invalid TimedOut ends with TIMEOUT`() {
        val (_, result) = placementGame(listOf(badShip, badShip, TimedOut))

        assertEquals(EndReason.TIMEOUT, result.endReason)
    }

    @Test
    fun `a forfeit of player 1 during placement never calls player 2 and draws nobody`() {
        val (game, result) = placementGame(listOf(Answered(FLEET_1[0]), TimedOut))

        assertEquals(PLAYER_2, result.winner)
        assertEquals(FLEET_1.take(1), result.player1Fleet)
        assertEquals(emptyList(), result.player2Fleet)
        assertEquals(0 to 0, result.player1ShotCount to result.player2ShotCount)
        assertEquals(emptyList(), game.callListOf(PLAYER_2))
        assertTrue(game.callLog.none { it is Call.RandomDraw })
        assertTrue(game.events.none { it is GameEvent.ShotFired })
    }

    @Test
    fun `a forfeit of player 2 during placement leaves player 1 complete and the winner`() {
        val game = TestGame(player2Script = p2Script(placements = listOf(Answered(FLEET_2[0]), TimedOut)))

        val result = game.play()

        assertEquals(PLAYER_1, result.winner)
        assertEquals(EndReason.TIMEOUT, result.endReason)
        assertEquals(FLEET_1, result.player1Fleet)
        assertEquals(FLEET_2.take(1), result.player2Fleet)
        assertTrue(game.callLog.none { it is Call.RandomDraw || it is Call.ChooseShot })
        assertTrue(game.events.none { it is GameEvent.ShotFired })
    }

    @Test
    fun `placement, invalid answers and timeouts emit nothing but ShipPlaced and the final GameOver`() {
        val (game, result) = placementGame(listOf(Answered(FLEET_1[0]), badShip, Failed, TimedOut))

        assertEquals(listOf(GameEvent.ShipPlaced(PLAYER_1, FLEET_1[0]), GameEvent.GameOver(result)), game.events)
    }

    @Test
    fun `shooting, invalid then invalid then valid continues`() {
        val (_, result) = shootingGame(listOf(badShot, badShot))

        assertEquals(EndReason.FLEET_SUNK, result.endReason)
    }

    @Test
    fun `shooting, three invalid in a row lose on the third`() {
        val (game, result) = shootingForfeitGame(listOf(badShot, badShot, badShot))

        val first = game.firstShooter()
        assertEquals(EndReason.INVALID_MOVES, result.endReason)
        assertEquals(first.opponent, result.winner)
        assertEquals(3, game.callLog.filterIsInstance<Call.ChooseShot>().size)
        assertEquals(0, result.shotCountOf(first))
    }

    @Test
    fun `shooting, invalid valid invalid invalid valid continues`() {
        val shots = listOf(badShot, Answered(P1_WINNING_SHOTS[0]), badShot, badShot)
        val game = TestGame(
            player1Script = p1Script(shots = shots + answeredPositionList(P1_WINNING_SHOTS.drop(1))),
            player2Script = p2Script(
                shots = listOf(badShot, Answered(P2_WINNING_SHOTS[0]), badShot, badShot) +
                    answeredPositionList(P2_WINNING_SHOTS.drop(1)),
            ),
        )

        val result = game.play()

        assertEquals(EndReason.FLEET_SUNK, result.endReason)
    }

    @Test
    fun `shooting, a limit of one loses on the first invalid answer`() {
        val (_, result) = shootingForfeitGame(listOf(badShot), limit = 1)

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
    }

    @Test
    fun `shooting, a limit of five survives four invalid answers`() {
        val (_, survived) = shootingGame(List(4) { badShot }, limit = 5)
        val (_, lost) = shootingForfeitGame(List(5) { badShot }, limit = 5)

        assertEquals(EndReason.FLEET_SUNK, survived.endReason)
        assertEquals(EndReason.INVALID_MOVES, lost.endReason)
    }

    @Test
    fun `shooting, Failed counts like a rule-invalid answer`() {
        val (_, result) = shootingForfeitGame(listOf(Failed, badShot, Failed))

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
    }

    @Test
    fun `shooting, Failed Failed then valid continues, Failed is not an immediate loss`() {
        val (game, result) = shootingGame(listOf(Failed, Failed))

        assertEquals(EndReason.FLEET_SUNK, result.endReason)
        assertEquals(game.firstShooter(), result.winner)
    }

    @Test
    fun `shooting, Failed Failed Failed loses on the third, after exactly three calls`() {
        val (game, result) = shootingForfeitGame(listOf(Failed, Failed, Failed))

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
        assertEquals(game.firstShooter().opponent, result.winner)
        assertEquals(3, game.callLog.filterIsInstance<Call.ChooseShot>().size)
    }

    @Test
    fun `shooting, the second shooter with three invalid answers loses and the first shooter wins`() {
        for (draw in Draw.entries) {
            val game = secondShooterTestGame(draw, listOf(badShot, badShot, badShot))
            val result = game.play()

            val first = game.firstShooter()
            assertEquals(first, result.winner)
            assertEquals(EndReason.INVALID_MOVES, result.endReason)
            assertEquals(1, result.shotCountOf(first))
            assertEquals(0, result.shotCountOf(first.opponent))
            assertEquals(3, game.callLog.filterIsInstance<Call.ChooseShot>().count { it.player == first.opponent })
        }
    }

    @Test
    fun `shooting, the second shooter with Failed Failed Failed loses and the first shooter wins`() {
        for (draw in Draw.entries) {
            val game = secondShooterTestGame(draw, listOf(Failed, Failed, Failed))
            val result = game.play()

            assertEquals(game.firstShooter(), result.winner)
            assertEquals(EndReason.INVALID_MOVES, result.endReason)
        }
    }

    @Test
    fun `shooting, the second shooter with TimedOut in chooseShot loses and the first shooter wins`() {
        for (draw in Draw.entries) {
            val game = secondShooterTestGame(draw, listOf(TimedOut))
            val result = game.play()

            val first = game.firstShooter()
            assertEquals(first, result.winner)
            assertEquals(EndReason.TIMEOUT, result.endReason)
            assertEquals(1, game.callLog.filterIsInstance<Call.ChooseShot>().count { it.player == first.opponent })
        }
    }

    @Test
    fun `shooting, a shot with y beyond the height is invalid`() {
        val (_, result) = shootingForfeitGame(listOf(Answered(Position(0, 2))), limit = 1)

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
    }

    @Test
    fun `shooting, a shot with x beyond the width is invalid`() {
        val (_, result) = shootingForfeitGame(listOf(Answered(Position(4, 0))), limit = 1)

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
    }

    @Test
    fun `shooting, a shot at an already shot cell is invalid`() {
        val repeat = Answered(Position(3, 0))

        val (_, result) = shootingForfeitGame(listOf(repeat, repeat), limit = 1)

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
        assertEquals(1, result.player1ShotCount)
        assertEquals(1, result.player2ShotCount)
    }

    @Test
    fun `shooting, a retried chooseShot gets the same availablePositions`() {
        val (game, _) = shootingGame(listOf(badShot))

        val first = game.firstShooter()
        val calls = game.callLog.filterIsInstance<Call.ChooseShot>().filter { it.player == first }
        assertEquals(calls[0], calls[1])
    }

    @Test
    fun `shooting, TimedOut is an immediate loss without a retry`() {
        val (game, result) = shootingForfeitGame(listOf(TimedOut))

        assertEquals(EndReason.TIMEOUT, result.endReason)
        assertEquals(game.firstShooter().opponent, result.winner)
        assertEquals(1, game.callLog.filterIsInstance<Call.ChooseShot>().size)
    }

    @Test
    fun `shooting, invalid invalid TimedOut ends with TIMEOUT`() {
        val (_, result) = shootingForfeitGame(listOf(badShot, badShot, TimedOut))

        assertEquals(EndReason.TIMEOUT, result.endReason)
    }

    @Test
    fun `shooting, invalid answers and timeouts emit no shot event, GameOver comes last`() {
        val (game, result) = shootingForfeitGame(listOf(badShot, Failed, TimedOut))

        val expected = listOf(
            GameEvent.ShipPlaced(PLAYER_1, FLEET_1[0]),
            GameEvent.ShipPlaced(PLAYER_1, FLEET_1[1]),
            GameEvent.ShipPlaced(PLAYER_2, FLEET_2[0]),
            GameEvent.ShipPlaced(PLAYER_2, FLEET_2[1]),
            GameEvent.GameOver(result),
        )
        assertEquals(expected, game.events)
    }
}

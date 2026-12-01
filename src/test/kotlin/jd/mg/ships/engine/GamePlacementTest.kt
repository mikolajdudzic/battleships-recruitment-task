package jd.mg.ships.engine

import jd.mg.ships.engine.Answer.Answered
import jd.mg.ships.engine.Answer.TimedOut
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction.HORIZONTAL
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GamePlacementTest {
    private val limitOne = SMALL_CONFIG.copy(maxConsecutiveInvalidMoves = 1)

    private fun playWithPlayer1Placements(placements: List<Answer<ShipPlacement>>) =
        TestGame(config = limitOne, player1Script = p1Script(placements = placements)).play()

    @Test
    fun `player 1 places the whole fleet, then player 2, before any shot`() {
        val game = TestGame()

        game.play()

        val kinds = game.callLog.filter { it is Call.PlaceShip || it is Call.ChooseShot }
        val placers = game.callLog.filterIsInstance<Call.PlaceShip>().map { it.player }
        assertEquals(listOf(PLAYER_1, PLAYER_1, PLAYER_2, PLAYER_2), placers)
        assertTrue(kinds.take(4).all { it is Call.PlaceShip })
        assertTrue(kinds.drop(4).all { it is Call.ChooseShot })
    }

    @Test
    fun `placeShip gets the accepted ships and the remaining sizes in configuration order, each size removed once`() {
        val config = RulesConfig(boardWidth = 5, boardHeight = 5, fleet = listOf(3, 2, 3))
        val timeout = listOf(TimedOut)
        val a2 = ship(2, 0, 0, HORIZONTAL)
        val a3 = ship(3, 0, 2, HORIZONTAL)
        val a3b = ship(3, 0, 4, HORIZONTAL)
        val b3 = ship(3, 0, 0, VERTICAL)
        val b3b = ship(3, 2, 0, VERTICAL)
        val b2 = ship(2, 4, 0, VERTICAL)
        val game = TestGame(
            config = config,
            player1Script = p1Script(answeredShipList(listOf(a2, a3, a3b)), timeout),
            player2Script = p2Script(answeredShipList(listOf(b3, b3b, b2)), timeout),
        )

        game.play()

        val expected = listOf(
            Call.PlaceShip(PLAYER_1, emptyList(), listOf(3, 2, 3)),
            Call.PlaceShip(PLAYER_1, listOf(a2), listOf(3, 3)),
            Call.PlaceShip(PLAYER_1, listOf(a2, a3), listOf(3)),
            Call.PlaceShip(PLAYER_2, emptyList(), listOf(3, 2, 3)),
            Call.PlaceShip(PLAYER_2, listOf(b3), listOf(2, 3)),
            Call.PlaceShip(PLAYER_2, listOf(b3, b3b), listOf(2)),
        )
        assertEquals(expected, game.callLog.filterIsInstance<Call.PlaceShip>())
    }

    @Test
    fun `a retry after an invalid placement gets equal arguments`() {
        val placements = listOf(Answered(FLEET_1[0]), Answered(OFF_BOARD_SHIP), Answered(FLEET_1[1]))
        val game = TestGame(player1Script = p1Script(placements = placements))

        game.play()

        val calls = game.callLog.filterIsInstance<Call.PlaceShip>()
        assertEquals(Call.PlaceShip(PLAYER_1, FLEET_1.take(1), listOf(2)), calls[1])
        assertEquals(calls[1], calls[2])
    }

    @Test
    fun `one ShipPlaced event per accepted ship in acceptance order, none for rejected answers`() {
        val placements = listOf(Answered(OFF_BOARD_SHIP), Answered(FLEET_1[0]), Answered(OFF_BOARD_SHIP)) +
            answeredShipList(listOf(FLEET_1[1]))
        val game = TestGame(player1Script = p1Script(placements = placements))

        game.play()

        val placed = game.events.filterIsInstance<GameEvent.ShipPlaced>()
        val expected = listOf(
            GameEvent.ShipPlaced(PLAYER_1, FLEET_1[0]),
            GameEvent.ShipPlaced(PLAYER_1, FLEET_1[1]),
            GameEvent.ShipPlaced(PLAYER_2, FLEET_2[0]),
            GameEvent.ShipPlaced(PLAYER_2, FLEET_2[1]),
        )
        assertEquals(expected, placed)
    }

    @Test
    fun `a ship off the board is an invalid move`() {
        val result = playWithPlayer1Placements(listOf(Answered(OFF_BOARD_SHIP)))

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
        assertEquals(PLAYER_2, result.winner)
    }

    @Test
    fun `a ship vertical past the height is an invalid move on a non-square board`() {
        val result = playWithPlayer1Placements(listOf(Answered(ship(2, 0, 1, VERTICAL))))

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
    }

    @Test
    fun `a size that is not remaining is an invalid move`() {
        val result = playWithPlayer1Placements(listOf(Answered(ship(3, 0, 0, HORIZONTAL))))

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
    }

    @Test
    fun `an overlapping ship is an invalid move`() {
        val result = playWithPlayer1Placements(listOf(Answered(FLEET_1[0]), Answered(ship(2, 1, 0, VERTICAL))))

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
        assertEquals(FLEET_1.take(1), result.player1Fleet)
    }

    @Test
    fun `a ship sharing an edge with an accepted ship is an invalid move`() {
        val endToEnd = ship(2, 2, 0, HORIZONTAL)

        val result = playWithPlayer1Placements(listOf(Answered(FLEET_1[0]), Answered(endToEnd)))

        assertEquals(EndReason.INVALID_MOVES, result.endReason)
        assertEquals(FLEET_1.take(1), result.player1Fleet)
    }

    @Test
    fun `a ship touching an accepted ship only at a corner is valid`() {
        val result = playWithPlayer1Placements(answeredShipList(FLEET_1))

        assertEquals(EndReason.FLEET_SUNK, result.endReason)
        assertEquals(FLEET_1, result.player1Fleet)
    }
}

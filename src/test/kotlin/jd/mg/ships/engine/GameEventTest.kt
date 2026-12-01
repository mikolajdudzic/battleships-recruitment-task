package jd.mg.ships.engine

import jd.mg.ships.engine.Answer.Answered
import jd.mg.ships.rules.PlayerId.PLAYER_1
import jd.mg.ships.rules.PlayerId.PLAYER_2
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameEventTest {
    @Test
    fun `GameOver is emitted once, last, and carries the value play returns`() {
        for (draw in Draw.entries) {
            val game = TestGame(draw = draw)

            val result = game.play()

            val gameOvers = game.events.filterIsInstance<GameEvent.GameOver>()
            assertEquals(listOf(GameEvent.GameOver(result)), gameOvers)
            assertEquals(GameEvent.GameOver(result), game.events.last())
        }
    }

    @Test
    fun `no player is called after GameOver`() {
        for (draw in Draw.entries) {
            val game = TestGame(draw = draw)

            val result = game.play()

            assertEquals(Call.Emitted(GameEvent.GameOver(result)), game.callLog.last())
        }
    }

    @Test
    fun `no player is called after GameOver when the game ends by a forfeit`() {
        val game = TestGame(
            player1Script = p1Script(shots = listOf(Answer.TimedOut)),
            player2Script = p2Script(shots = listOf(Answer.TimedOut)),
        )

        val result = game.play()

        assertEquals(Call.Emitted(GameEvent.GameOver(result)), game.callLog.last())
        assertEquals(1, game.callLog.count { it is Call.Emitted && it.event is GameEvent.GameOver })
    }

    @Test
    fun `result holds the fleets in acceptance order and the shot counts`() {
        val game = TestGame()

        val result = game.play()

        assertEquals(FLEET_1, result.player1Fleet)
        assertEquals(FLEET_2, result.player2Fleet)
        assertEquals(setOf(4, 5), setOf(result.player1ShotCount, result.player2ShotCount))
    }

    @Test
    fun `a complete game on a 5 x 3 board with one ship of size 2 reports exactly these events`() {
        val config = RulesConfig(boardWidth = 5, boardHeight = 3, fleet = listOf(2))
        val fleet1 = ship(2, 0, 0)
        val fleet2 = ship(2, 3, 2)
        val shots1 = listOf(Answered(pos(3, 2)), Answered(pos(4, 2)))
        val shots2 = listOf(Answered(pos(2, 2)), Answered(pos(0, 0)))
        for (draw in Draw.entries) {
            val game = TestGame(
                config = config,
                draw = draw,
                player1Script = p1Script(placements = listOf(Answered(fleet1)), shots = shots1),
                player2Script = p2Script(placements = listOf(Answered(fleet2)), shots = shots2),
            )

            game.play()

            val p1Hit = GameEvent.ShotFired(PLAYER_1, Shot(pos(3, 2), ShotResult.HIT))
            val p1Sunk = GameEvent.ShotFired(PLAYER_1, Shot(pos(4, 2), ShotResult.SUNK, fleet2))
            val p2Miss = GameEvent.ShotFired(PLAYER_2, Shot(pos(2, 2), ShotResult.MISS))
            val p2Hit = GameEvent.ShotFired(PLAYER_2, Shot(pos(0, 0), ShotResult.HIT))
            val placed = listOf(GameEvent.ShipPlaced(PLAYER_1, fleet1), GameEvent.ShipPlaced(PLAYER_2, fleet2))
            val player1First = game.firstShooter() == PLAYER_1
            val shotEvents = if (player1First) listOf(p1Hit, p2Miss, p1Sunk) else listOf(p2Miss, p1Hit, p2Hit, p1Sunk)
            val counts = if (player1First) 2 to 1 else 2 to 2
            val over = GameEvent.GameOver(
                GameResult(PLAYER_1, EndReason.FLEET_SUNK, counts.first, counts.second, listOf(fleet1), listOf(fleet2)),
            )
            assertEquals(placed + shotEvents + over, game.events, "first shooter ${game.firstShooter()}")
            assertTrue(game.events.last() is GameEvent.GameOver)
        }
    }
}

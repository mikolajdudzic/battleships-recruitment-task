package jd.mg.ships.rules

import kotlin.test.Test
import kotlin.test.assertEquals

class TurnsTest {
    private val turns = Turns()

    @Test
    fun `the next shooter is the opponent for every shooter`() {
        for (shooter in PlayerId.entries) {
            assertEquals(shooter.opponent, turns.nextShooter(shooter), "shooter $shooter")
        }
    }

    @Test
    fun `player 1 is followed by player 2 and the other way round`() {
        assertEquals(PlayerId.PLAYER_2, turns.nextShooter(PlayerId.PLAYER_1))
        assertEquals(PlayerId.PLAYER_1, turns.nextShooter(PlayerId.PLAYER_2))
    }

    @Test
    fun `the opponent of player 1 is player 2`() {
        assertEquals(PlayerId.PLAYER_2, PlayerId.PLAYER_1.opponent)
    }

    @Test
    fun `the opponent of player 2 is player 1`() {
        assertEquals(PlayerId.PLAYER_1, PlayerId.PLAYER_2.opponent)
    }

    @Test
    fun `the opponent of the opponent is the player itself`() {
        for (player in PlayerId.entries) {
            assertEquals(player, player.opponent.opponent)
        }
    }
}

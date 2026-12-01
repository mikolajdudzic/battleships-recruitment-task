package jd.mg.ships.rules

import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerIdTest {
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

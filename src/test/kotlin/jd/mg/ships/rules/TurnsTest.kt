package jd.mg.ships.rules

import jd.mg.ships.tournament.api.ShotResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class TurnsTest {
    private val turns = Turns()

    @Test
    fun `a miss does not grant an extra shot`() {
        assertFalse(turns.grantsExtraShot(ShotResult.MISS))
    }

    @Test
    fun `a hit does not grant an extra shot`() {
        assertFalse(turns.grantsExtraShot(ShotResult.HIT))
    }

    @Test
    fun `a sunk ship does not grant an extra shot`() {
        assertFalse(turns.grantsExtraShot(ShotResult.SUNK))
    }

    @Test
    fun `the next shooter is the opponent for every shooter and every result`() {
        for (shooter in PlayerId.entries) {
            for (result in ShotResult.entries) {
                assertEquals(
                    shooter.opponent,
                    turns.nextShooter(shooter, result),
                    "shooter $shooter, result $result",
                )
            }
        }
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

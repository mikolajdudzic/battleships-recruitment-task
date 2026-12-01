package jd.mg.ships.rules

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class RulesConfigTest {
    @Test
    fun `default is 10x10 with the standard fleet and limits`() {
        val config = RulesConfig.DEFAULT
        assertEquals(10, config.boardWidth)
        assertEquals(10, config.boardHeight)
        assertEquals(listOf(5, 4, 4, 3, 3, 3, 2, 2, 2, 2), config.fleet)
        assertEquals(500.milliseconds, config.moveTimeLimit)
        assertEquals(3, config.maxConsecutiveInvalidMoves)
    }

    @Test
    fun `fleet keeps duplicates and given order`() {
        val config = RulesConfig(fleet = listOf(2, 3, 2, 5, 3))
        assertEquals(listOf(2, 3, 2, 5, 3), config.fleet)
    }

    @Test
    fun `non-square board with a custom fleet is accepted`() {
        val config = RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(5, 2))
        assertEquals(6, config.boardWidth)
        assertEquals(4, config.boardHeight)
    }

    @Test
    fun `width below 1 is rejected`() {
        assertFailsWith<IllegalArgumentException> { RulesConfig(boardWidth = 0, fleet = listOf(1)) }
        assertFailsWith<IllegalArgumentException> { RulesConfig(boardWidth = -3, fleet = listOf(1)) }
    }

    @Test
    fun `height below 1 is rejected`() {
        assertFailsWith<IllegalArgumentException> { RulesConfig(boardHeight = 0, fleet = listOf(1)) }
        assertFailsWith<IllegalArgumentException> { RulesConfig(boardHeight = -3, fleet = listOf(1)) }
    }

    @Test
    fun `1x1 board with a fleet of one ship of size 1 is accepted`() {
        RulesConfig(boardWidth = 1, boardHeight = 1, fleet = listOf(1))
    }

    @Test
    fun `empty fleet is rejected`() {
        assertFailsWith<IllegalArgumentException> { RulesConfig(fleet = emptyList()) }
    }

    @Test
    fun `ship size below 1 is rejected`() {
        assertFailsWith<IllegalArgumentException> { RulesConfig(fleet = listOf(3, 0)) }
        assertFailsWith<IllegalArgumentException> { RulesConfig(fleet = listOf(-1, 3)) }
    }

    @Test
    fun `ship size above the longer side is rejected on a square board`() {
        assertFailsWith<IllegalArgumentException> { RulesConfig(fleet = listOf(5, 11)) }
    }

    @Test
    fun `ship size equal to the board side is accepted`() {
        RulesConfig(fleet = listOf(10))
    }

    @Test
    fun `non-square board allows sizes up to the longer side only`() {
        RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(6))
        RulesConfig(boardWidth = 4, boardHeight = 6, fleet = listOf(6))
        assertFailsWith<IllegalArgumentException> {
            RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(7))
        }
        assertFailsWith<IllegalArgumentException> {
            RulesConfig(boardWidth = 4, boardHeight = 6, fleet = listOf(7))
        }
    }

    @Test
    fun `non-positive move time limit is rejected`() {
        assertFailsWith<IllegalArgumentException> { RulesConfig(moveTimeLimit = 0.milliseconds) }
        assertFailsWith<IllegalArgumentException> { RulesConfig(moveTimeLimit = (-1).seconds) }
    }

    @Test
    fun `non-positive limit of consecutive invalid moves is rejected`() {
        assertFailsWith<IllegalArgumentException> { RulesConfig(maxConsecutiveInvalidMoves = 0) }
        assertFailsWith<IllegalArgumentException> { RulesConfig(maxConsecutiveInvalidMoves = -1) }
    }

    @Test
    fun `maxShipSize is the longest ship of the configured fleet`() {
        assertEquals(5, RulesConfig.DEFAULT.maxShipSize)
        assertEquals(6, RulesConfig(fleet = listOf(2, 6, 3)).maxShipSize)
        assertEquals(1, RulesConfig(boardWidth = 1, boardHeight = 1, fleet = listOf(1)).maxShipSize)
    }
}

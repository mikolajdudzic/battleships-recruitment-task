package jd.mg.ships.rules

import jd.mg.ships.tournament.api.Direction.HORIZONTAL
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GeometryTest {
    private val small = RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(2))

    @Test
    fun `horizontal ship extends to the right in order from the first cell`() {
        val ship = ShipPlacement(3, Position(2, 5), HORIZONTAL)
        assertEquals(listOf(Position(2, 5), Position(3, 5), Position(4, 5)), cells(ship))
    }

    @Test
    fun `vertical ship extends downwards in order from the first cell`() {
        val ship = ShipPlacement(3, Position(2, 5), VERTICAL)
        assertEquals(listOf(Position(2, 5), Position(2, 6), Position(2, 7)), cells(ship))
    }

    @Test
    fun `ship of size 1 covers only its first cell in both directions`() {
        assertEquals(listOf(Position(4, 4)), cells(ShipPlacement(1, Position(4, 4), HORIZONTAL)))
        assertEquals(listOf(Position(4, 4)), cells(ShipPlacement(1, Position(4, 4), VERTICAL)))
    }

    @Test
    fun `cells near the right and bottom edge of a 6x4 board keep x and y apart`() {
        assertEquals(
            listOf(Position(1, 0), Position(2, 0), Position(3, 0), Position(4, 0), Position(5, 0)),
            cells(ShipPlacement(5, Position(1, 0), HORIZONTAL)),
        )
        assertEquals(
            listOf(Position(5, 0), Position(5, 1), Position(5, 2), Position(5, 3)),
            cells(ShipPlacement(4, Position(5, 0), VERTICAL)),
        )
    }

    @Test
    fun `edge neighbours are the four orthogonal cells and no diagonals`() {
        val neighbours = edgeNeighbours(Position(3, 3))
        assertEquals(4, neighbours.size)
        assertEquals(
            setOf(Position(2, 3), Position(4, 3), Position(3, 2), Position(3, 4)),
            neighbours.toSet(),
        )
        assertFalse(Position(2, 2) in neighbours)
        assertFalse(Position(4, 4) in neighbours)
        assertFalse(Position(3, 3) in neighbours)
    }

    @Test
    fun `edge neighbours include off-board cells`() {
        assertEquals(
            setOf(Position(-1, 0), Position(1, 0), Position(0, -1), Position(0, 1)),
            edgeNeighbours(Position(0, 0)).toSet(),
        )
    }

    @Test
    fun `corners of the 10x10 board are on the board`() {
        val config = RulesConfig.DEFAULT
        assertTrue(isOnBoard(config, Position(0, 0)))
        assertTrue(isOnBoard(config, Position(9, 9)))
        assertTrue(isOnBoard(config, Position(9, 0)))
        assertTrue(isOnBoard(config, Position(0, 9)))
    }

    @Test
    fun `positions past the 10x10 board or negative are off the board`() {
        val config = RulesConfig.DEFAULT
        assertFalse(isOnBoard(config, Position(10, 0)))
        assertFalse(isOnBoard(config, Position(0, 10)))
        assertFalse(isOnBoard(config, Position(-1, 0)))
        assertFalse(isOnBoard(config, Position(0, -1)))
        assertFalse(isOnBoard(config, Position(-1, -1)))
        assertFalse(isOnBoard(config, Position(10, 10)))
    }

    @Test
    fun `on a 6x4 board the bottom-right cell is 5,3 and 3,5 is off the board`() {
        assertTrue(isOnBoard(small, Position(5, 3)))
        assertFalse(isOnBoard(small, Position(3, 5)))
        assertFalse(isOnBoard(small, Position(6, 0)))
        assertFalse(isOnBoard(small, Position(0, 4)))
        assertTrue(isOnBoard(small, Position(0, 3)))
        assertTrue(isOnBoard(small, Position(5, 0)))
    }

    @Test
    fun `allPositions of the default board has 100 distinct cells all on the board`() {
        val all = allPositions(RulesConfig.DEFAULT)
        assertEquals(100, all.size)
        assertEquals(100, all.toSet().size)
        assertTrue(all.all { isOnBoard(RulesConfig.DEFAULT, it) })
    }

    @Test
    fun `allPositions of a 6x4 board goes row by row with y in the outer loop`() {
        val expected = (0 until 4).flatMap { y -> (0 until 6).map { x -> Position(x, y) } }
        val actual = allPositions(small)
        assertEquals(24, actual.size)
        assertEquals(expected, actual)
        assertEquals(Position(0, 0), actual.first())
        assertEquals(Position(1, 0), actual[1])
        assertEquals(Position(0, 1), actual[6])
        assertEquals(Position(5, 3), actual.last())
    }
}

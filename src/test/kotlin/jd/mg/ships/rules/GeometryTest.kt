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
    private val geometry = Geometry(RulesConfig.DEFAULT)
    private val smallGeometry = Geometry(RulesConfig(boardWidth = 6, boardHeight = 4, fleet = listOf(2)))

    @Test
    fun `horizontal ship extends to the right in order from the first cell`() {
        val ship = ShipPlacement(3, Position(2, 5), HORIZONTAL)
        assertEquals(listOf(Position(2, 5), Position(3, 5), Position(4, 5)), geometry.shipCellList(ship))
    }

    @Test
    fun `vertical ship extends downwards in order from the first cell`() {
        val ship = ShipPlacement(3, Position(2, 5), VERTICAL)
        assertEquals(listOf(Position(2, 5), Position(2, 6), Position(2, 7)), geometry.shipCellList(ship))
    }

    @Test
    fun `ship of size 1 covers only its first cell in both directions`() {
        assertEquals(listOf(Position(4, 4)), geometry.shipCellList(ShipPlacement(1, Position(4, 4), HORIZONTAL)))
        assertEquals(listOf(Position(4, 4)), geometry.shipCellList(ShipPlacement(1, Position(4, 4), VERTICAL)))
    }

    @Test
    fun `ship of a non-positive size has no cells`() {
        assertEquals(emptyList(), geometry.shipCellList(ShipPlacement(0, Position(0, 0), HORIZONTAL)))
        assertEquals(emptyList(), geometry.shipCellList(ShipPlacement(-1, Position(0, 0), VERTICAL)))
    }

    @Test
    fun `cells near the right and bottom edge of a 6x4 board keep x and y apart`() {
        assertEquals(
            listOf(Position(1, 0), Position(2, 0), Position(3, 0), Position(4, 0), Position(5, 0)),
            smallGeometry.shipCellList(ShipPlacement(5, Position(1, 0), HORIZONTAL)),
        )
        assertEquals(
            listOf(Position(5, 0), Position(5, 1), Position(5, 2), Position(5, 3)),
            smallGeometry.shipCellList(ShipPlacement(4, Position(5, 0), VERTICAL)),
        )
    }

    @Test
    fun `inner cell has four edge neighbours and no diagonals`() {
        val neighbours = geometry.edgeNeighbourList(Position(3, 3))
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
    fun `corner cell has only its two on-board edge neighbours`() {
        assertEquals(
            setOf(Position(1, 0), Position(0, 1)),
            geometry.edgeNeighbourList(Position(0, 0)).toSet(),
        )
        assertEquals(2, geometry.edgeNeighbourList(Position(0, 0)).size)
    }

    @Test
    fun `edge cell has only its three on-board edge neighbours`() {
        assertEquals(
            setOf(Position(1, 4), Position(0, 3), Position(0, 5)),
            geometry.edgeNeighbourList(Position(0, 4)).toSet(),
        )
        assertEquals(
            setOf(Position(9, 3), Position(8, 4), Position(9, 5)),
            geometry.edgeNeighbourList(Position(9, 4)).toSet(),
        )
    }

    @Test
    fun `edge neighbours on a 6x4 board keep x and y apart`() {
        assertEquals(
            setOf(Position(4, 3), Position(5, 2)),
            smallGeometry.edgeNeighbourList(Position(5, 3)).toSet(),
        )
        assertEquals(
            setOf(Position(4, 0), Position(5, 1)),
            smallGeometry.edgeNeighbourList(Position(5, 0)).toSet(),
        )
    }

    @Test
    fun `corners of the 10x10 board are on the board`() {
        assertTrue(geometry.isOnBoard(Position(0, 0)))
        assertTrue(geometry.isOnBoard(Position(9, 9)))
        assertTrue(geometry.isOnBoard(Position(9, 0)))
        assertTrue(geometry.isOnBoard(Position(0, 9)))
    }

    @Test
    fun `positions past the 10x10 board or negative are off the board`() {
        assertFalse(geometry.isOnBoard(Position(10, 0)))
        assertFalse(geometry.isOnBoard(Position(0, 10)))
        assertFalse(geometry.isOnBoard(Position(-1, 0)))
        assertFalse(geometry.isOnBoard(Position(0, -1)))
        assertFalse(geometry.isOnBoard(Position(-1, -1)))
        assertFalse(geometry.isOnBoard(Position(10, 10)))
    }

    @Test
    fun `on a 6x4 board the bottom-right cell is 5,3 and 3,5 is off the board`() {
        assertTrue(smallGeometry.isOnBoard(Position(5, 3)))
        assertFalse(smallGeometry.isOnBoard(Position(3, 5)))
        assertFalse(smallGeometry.isOnBoard(Position(6, 0)))
        assertFalse(smallGeometry.isOnBoard(Position(0, 4)))
        assertTrue(smallGeometry.isOnBoard(Position(0, 3)))
        assertTrue(smallGeometry.isOnBoard(Position(5, 0)))
    }

    @Test
    fun `allPositionList of the default board has 100 distinct cells all on the board`() {
        val all = geometry.allPositionList()
        assertEquals(100, all.size)
        assertEquals(100, all.toSet().size)
        assertTrue(all.all { geometry.isOnBoard(it) })
    }

    private fun rowOfSixCells(y: Int) = (0 until 6).map { x -> Position(x, y) }

    @Test
    fun `allPositionList of a 6x4 board goes row by row with y in the outer loop`() {
        val expected = rowOfSixCells(0) + rowOfSixCells(1) + rowOfSixCells(2) + rowOfSixCells(3)
        val actual = smallGeometry.allPositionList()
        assertEquals(24, actual.size)
        assertEquals(expected, actual)
        assertEquals(Position(0, 0), actual.first())
        assertEquals(Position(1, 0), actual[1])
        assertEquals(Position(0, 1), actual[6])
        assertEquals(Position(5, 3), actual.last())
    }
}

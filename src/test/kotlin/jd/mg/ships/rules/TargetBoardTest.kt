package jd.mg.ships.rules

import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Direction.HORIZONTAL
import jd.mg.ships.tournament.api.Direction.VERTICAL
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult.HIT
import jd.mg.ships.tournament.api.ShotResult.MISS
import jd.mg.ships.tournament.api.ShotResult.SUNK
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TargetBoardTest {
    private fun ship(size: Int, x: Int, y: Int, direction: Direction = HORIZONTAL) =
        ShipPlacement(size, Position(x, y), direction)

    private fun pos(x: Int, y: Int) = Position(x, y)

    private fun smallConfig(width: Int, height: Int, size: Int) = RulesConfig(width, height, listOf(size))

    private fun defaultBoard(vararg ships: ShipPlacement) = TargetBoard(RulesConfig.DEFAULT, ships.toList())

    private fun TargetBoard.shootList(positions: List<Position>): List<Shot> = positions.map { shoot(it) }

    @Test
    fun `positions on the board that were not shot are valid`() {
        val board = defaultBoard(ship(2, 0, 0))
        assertTrue(board.isValidShot(pos(0, 0)))
        assertTrue(board.isValidShot(pos(9, 9)))
        assertTrue(board.isValidShot(pos(9, 0)))
        assertTrue(board.isValidShot(pos(0, 9)))
        assertTrue(board.isValidShot(pos(5, 5)))
    }

    @Test
    fun `positions off the board are not valid`() {
        val board = defaultBoard(ship(2, 0, 0))
        assertFalse(board.isValidShot(pos(-1, 0)))
        assertFalse(board.isValidShot(pos(0, -1)))
        assertFalse(board.isValidShot(pos(10, 0)))
        assertFalse(board.isValidShot(pos(0, 10)))
        assertFalse(board.isValidShot(pos(-1, -1)))
        assertFalse(board.isValidShot(pos(10, 10)))
    }

    @Test
    fun `a cell shot before is not valid again`() {
        val board = defaultBoard(ship(2, 0, 0))
        board.shoot(pos(5, 5))
        assertFalse(board.isValidShot(pos(5, 5)))
        assertTrue(board.isValidShot(pos(5, 6)))
    }

    @Test
    fun `a cell that was a hit is not valid again`() {
        val board = defaultBoard(ship(3, 0, 0))
        board.shoot(pos(1, 0))
        assertFalse(board.isValidShot(pos(1, 0)))
    }

    @Test
    fun `cells next to a sunk ship are still valid shots`() {
        val board = defaultBoard(ship(2, 4, 4))
        board.shootList(listOf(pos(4, 4), pos(5, 4)))
        assertTrue(board.isValidShot(pos(3, 4)))
        assertTrue(board.isValidShot(pos(6, 4)))
        assertTrue(board.isValidShot(pos(4, 3)))
        assertTrue(board.isValidShot(pos(5, 5)))
        assertTrue(board.isValidShot(pos(3, 3)))
        assertTrue(board.isValidShot(pos(6, 5)))
    }

    @Test
    fun `validity uses the configured width and height, not swapped`() {
        val board = TargetBoard(smallConfig(6, 4, 2), listOf(ship(2, 0, 0)))
        assertTrue(board.isValidShot(pos(5, 3)))
        assertFalse(board.isValidShot(pos(3, 5)))
        assertFalse(board.isValidShot(pos(6, 0)))
        assertFalse(board.isValidShot(pos(0, 4)))
    }

    @Test
    fun `a fresh default board has 100 unshot positions`() {
        val board = defaultBoard(ship(2, 0, 0))
        assertEquals(100, board.unshotPositionList().size)
        assertEquals(100, board.unshotPositionList().toSet().size)
    }

    @Test
    fun `unshot positions shrink by each shot and exclude the shot cell`() {
        val board = defaultBoard(ship(2, 0, 0))
        board.shoot(pos(3, 3))
        board.shoot(pos(0, 0))
        val unshot = board.unshotPositionList()
        assertEquals(98, unshot.size)
        assertFalse(unshot.contains(pos(3, 3)))
        assertFalse(unshot.contains(pos(0, 0)))
        assertTrue(unshot.contains(pos(1, 0)))
    }

    @Test
    fun `unshot positions go row by row with y outer and x inner`() {
        val board = defaultBoard(ship(2, 0, 0))
        val unshot = board.unshotPositionList()
        assertEquals(pos(0, 0), unshot[0])
        assertEquals(pos(1, 0), unshot[1])
        assertEquals(pos(9, 0), unshot[9])
        assertEquals(pos(0, 1), unshot[10])
        assertEquals(pos(9, 9), unshot[99])
    }

    /**
     * A non-square 6x4 board (width 6, height 4), 24 cells in row-major order.
     *
     * ```
     *   x 012345
     * y0  ......
     * y1  ......
     * y2  ......
     * y3  ......
     * ```
     */
    @Test
    fun `unshot positions on a non-square board are listed in exact row-major order`() {
        val board = TargetBoard(smallConfig(6, 4, 2), listOf(ship(2, 0, 0)))
        val expected =
            listOf(
                pos(0, 0), pos(1, 0), pos(2, 0), pos(3, 0), pos(4, 0), pos(5, 0),
                pos(0, 1), pos(1, 1), pos(2, 1), pos(3, 1), pos(4, 1), pos(5, 1),
                pos(0, 2), pos(1, 2), pos(2, 2), pos(3, 2), pos(4, 2), pos(5, 2),
                pos(0, 3), pos(1, 3), pos(2, 3), pos(3, 3), pos(4, 3), pos(5, 3),
            )
        assertEquals(24, expected.size)
        assertEquals(expected, board.unshotPositionList())
    }

    @Test
    fun `a miss returns a shot with result MISS and no sunk ship`() {
        val board = defaultBoard(ship(3, 0, 0))
        val shot = board.shoot(pos(5, 5))
        assertEquals(Shot(pos(5, 5), MISS, null), shot)
        assertNull(shot.sunkShip)
    }

    @Test
    fun `a hit on a ship that still has unhit cells returns HIT and no sunk ship`() {
        val board = defaultBoard(ship(3, 0, 0))
        val shot = board.shoot(pos(1, 0))
        assertEquals(Shot(pos(1, 0), HIT, null), shot)
    }

    @Test
    fun `hitting the last cell of a horizontal ship returns SUNK with the exact placement`() {
        val placement = ship(3, 2, 4, HORIZONTAL)
        val board = defaultBoard(placement)
        val shots = board.shootList(listOf(pos(2, 4), pos(4, 4), pos(3, 4)))
        assertEquals(listOf(HIT, HIT, SUNK), shots.map { it.result })
        assertEquals(Shot(pos(3, 4), SUNK, placement), shots.last())
    }

    @Test
    fun `hitting the last cell of a vertical ship returns SUNK with the exact placement`() {
        val placement = ship(4, 7, 2, VERTICAL)
        val board = defaultBoard(placement)
        val shots = board.shootList(listOf(pos(7, 5), pos(7, 2), pos(7, 4), pos(7, 3)))
        assertEquals(listOf(HIT, HIT, HIT, SUNK), shots.map { it.result })
        assertEquals(placement, shots.last().sunkShip)
        assertEquals(pos(7, 3), shots.last().position)
    }

    @Test
    fun `a ship of size one is sunk by a single shot`() {
        val placement = ship(1, 4, 4)
        val board = TargetBoard(smallConfig(10, 10, 1), listOf(placement))
        val shot = board.shoot(pos(4, 4))
        assertEquals(Shot(pos(4, 4), SUNK, placement), shot)
        assertTrue(board.isFleetSunk)
    }

    @Test
    fun `the sunk ship placement contains the shot position`() {
        val placement = ship(2, 3, 3, VERTICAL)
        val board = defaultBoard(placement)
        val shots = board.shootList(listOf(pos(3, 3), pos(3, 4)))
        val sunk = shots.last().sunkShip
        assertEquals(placement, sunk)
        assertEquals(pos(3, 4), shots.last().position)
        assertTrue(shots.last().position in Geometry(RulesConfig.DEFAULT).shipCellList(placement))
    }

    @Test
    fun `sinking one of two ships reports SUNK but the fleet is not sunk yet`() {
        val first = ship(2, 0, 0)
        val second = ship(2, 0, 2)
        val board = defaultBoard(first, second)
        val shots = board.shootList(listOf(pos(0, 0), pos(1, 0)))
        assertEquals(Shot(pos(1, 0), SUNK, first), shots.last())
        assertFalse(board.isFleetSunk)
    }

    @Test
    fun `sinking the second ship sinks the fleet and reports that ship`() {
        val first = ship(2, 0, 0)
        val second = ship(2, 0, 2)
        val board = defaultBoard(first, second)
        board.shootList(listOf(pos(0, 0), pos(1, 0), pos(0, 2)))
        assertFalse(board.isFleetSunk)
        val last = board.shoot(pos(1, 2))
        assertEquals(Shot(pos(1, 2), SUNK, second), last)
        assertTrue(board.isFleetSunk)
    }

    @Test
    fun `a vertical ship along the long edge of a 6x4 board is sunk cell by cell`() {
        val placement = ship(4, 5, 0, VERTICAL)
        val board = TargetBoard(smallConfig(6, 4, 4), listOf(placement))
        val shots = board.shootList(listOf(pos(5, 3), pos(5, 0), pos(5, 2), pos(5, 1)))
        assertEquals(listOf(HIT, HIT, HIT, SUNK), shots.map { it.result })
        assertEquals(placement, shots.last().sunkShip)
        assertTrue(board.isFleetSunk)
    }

    @Test
    fun `unshot positions on a 6x4 board keep row-major order when cells are missing`() {
        val board = TargetBoard(smallConfig(6, 4, 2), listOf(ship(2, 0, 0)))
        board.shootList(listOf(pos(1, 0), pos(5, 3), pos(0, 2)))
        val unshot = board.unshotPositionList()
        assertEquals(21, unshot.size)
        assertEquals(listOf(pos(0, 0), pos(2, 0)), unshot.take(2))
        assertEquals(listOf(pos(0, 1), pos(1, 1)), unshot.drop(5).take(2))
        assertEquals(pos(1, 2), unshot[11])
        assertEquals(pos(4, 3), unshot.last())
    }

    @Test
    fun `changing the fleet list after construction does not change the board`() {
        val fleet = mutableListOf(ship(2, 0, 0))
        val board = TargetBoard(RulesConfig.DEFAULT, fleet)
        fleet.clear()
        val shots = board.shootList(listOf(pos(0, 0), pos(1, 0)))
        assertEquals(SUNK, shots.last().result)
        assertTrue(board.isFleetSunk)
    }

    /**
     * Ships touching at a corner, (1,0) and (2,1). Cells around the sunk ship that hold no ship
     * are a MISS, they are not known empty in advance.
     *
     * ```
     *   x 01234
     * y0  22...
     * y1  ..3..
     * y2  ..3..
     * ```
     */
    @Test
    fun `edge neighbours of a sunk ship that hold no ship are a miss`() {
        val first = ship(2, 0, 0)
        val second = ship(2, 2, 1, VERTICAL)
        val board = defaultBoard(first, second)
        board.shootList(listOf(pos(0, 0), pos(1, 0)))
        assertEquals(Shot(pos(2, 0), MISS, null), board.shoot(pos(2, 0)))
        assertEquals(Shot(pos(0, 1), MISS, null), board.shoot(pos(0, 1)))
    }

    @Test
    fun `a diagonal cell of a sunk ship that holds a ship of its own is a hit`() {
        val first = ship(2, 0, 0)
        val second = ship(2, 2, 1, VERTICAL)
        val board = defaultBoard(first, second)
        board.shootList(listOf(pos(0, 0), pos(1, 0)))
        assertEquals(Shot(pos(2, 1), HIT, null), board.shoot(pos(2, 1)))
    }

    @Test
    fun `the fleet is not sunk at the start`() {
        assertFalse(defaultBoard(ship(2, 0, 0), ship(3, 0, 2)).isFleetSunk)
    }

    @Test
    fun `the fleet is not sunk after only a hit or a miss`() {
        val board = defaultBoard(ship(2, 0, 0))
        board.shoot(pos(5, 5))
        assertFalse(board.isFleetSunk)
        board.shoot(pos(0, 0))
        assertFalse(board.isFleetSunk)
    }

    @Test
    fun `the fleet is sunk only after the last cell of the last ship`() {
        val board = defaultBoard(ship(2, 0, 0), ship(1, 5, 5))
        board.shootList(listOf(pos(0, 0), pos(1, 0)))
        assertFalse(board.isFleetSunk)
        board.shoot(pos(5, 5))
        assertTrue(board.isFleetSunk)
    }

    @Test
    fun `an empty fleet is never sunk`() {
        val board = TargetBoard(RulesConfig.DEFAULT, emptyList())
        assertFalse(board.isFleetSunk)
        board.shoot(pos(0, 0))
        assertFalse(board.isFleetSunk)
    }

    @Test
    fun `shooting off the board throws and leaves the state unchanged`() {
        val board = defaultBoard(ship(2, 0, 0))
        assertFailsWith<IllegalArgumentException> { board.shoot(pos(10, 0)) }
        assertFailsWith<IllegalArgumentException> { board.shoot(pos(0, -1)) }
        assertEquals(100, board.unshotPositionList().size)
        assertFalse(board.isFleetSunk)
    }

    @Test
    fun `shooting the same cell twice throws and leaves the state unchanged`() {
        val board = defaultBoard(ship(2, 0, 0))
        board.shoot(pos(0, 0))
        val before = board.unshotPositionList()
        assertFailsWith<IllegalArgumentException> { board.shoot(pos(0, 0)) }
        assertEquals(before, board.unshotPositionList())
        assertFalse(board.isFleetSunk)
        assertEquals(Shot(pos(1, 0), SUNK, ship(2, 0, 0)), board.shoot(pos(1, 0)))
    }

    /**
     * Scripted game: 5x3 board, one ship of size 2 at (1,1), horizontal.
     *
     * ```
     *   x 01234
     * y0  .....
     * y1  .22..
     * y2  .....
     * ```
     *
     * Script: (0,0) miss, (1,1) hit, (4,2) miss, (2,1) sunk. The fleet is sunk only after the last shot.
     */
    @Test
    fun `scripted game on a 5x3 board with one ship of size 2`() {
        val placement = ship(2, 1, 1)
        val board = TargetBoard(smallConfig(5, 3, 2), listOf(placement))
        val script = listOf(pos(0, 0), pos(1, 1), pos(4, 2), pos(2, 1))
        val expected =
            listOf(
                Shot(pos(0, 0), MISS, null),
                Shot(pos(1, 1), HIT, null),
                Shot(pos(4, 2), MISS, null),
                Shot(pos(2, 1), SUNK, placement),
            )
        val sunkAfterEachShot = script.map { position -> board.shoot(position) to board.isFleetSunk }
        assertEquals(expected, sunkAfterEachShot.map { it.first })
        assertEquals(listOf(false, false, false, true), sunkAfterEachShot.map { it.second })
        assertEquals(11, board.unshotPositionList().size)
    }
}

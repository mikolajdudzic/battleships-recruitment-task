package jd.mg.ships.bot

import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The bot's own board (ADR 0002). A 6 x 4 board, so that a swap of x and y or of width and height shows. */
class BotBoardTest {
    private val board = BotBoard(width = 6, height = 4)

    private fun fits(ship: ShipPlacement): Boolean {
        val cellList: List<Position> = board.shipCellList(ship)

        return cellList.all(board::isOnBoard)
    }

    @Test
    fun `the constants agree with the default rules of the engine`() {
        assertEquals(RulesConfig.DEFAULT.boardWidth, BotBoard.WIDTH)
        assertEquals(RulesConfig.DEFAULT.boardHeight, BotBoard.HEIGHT)
        assertEquals(BotBoard.WIDTH, BotBoard().width)
        assertEquals(BotBoard.HEIGHT, BotBoard().height)
    }

    @Test
    fun `a cell is on the board when x is below the width and y below the height`() {
        assertTrue(board.isOnBoard(Position(0, 0)))
        assertTrue(board.isOnBoard(Position(5, 3)))
        assertFalse(board.isOnBoard(Position(6, 0)))
        assertFalse(board.isOnBoard(Position(0, 4)))
        assertFalse(board.isOnBoard(Position(3, 5)))
        assertFalse(board.isOnBoard(Position(-1, 0)))
        assertFalse(board.isOnBoard(Position(0, -1)))
    }

    @Test
    fun `edge neighbours are the orthogonal cells on the board`() {
        assertEquals(setOf(Position(1, 0), Position(0, 1)), board.edgeNeighbourList(Position(0, 0)).toSet())
        assertEquals(setOf(Position(4, 3), Position(5, 2)), board.edgeNeighbourList(Position(5, 3)).toSet())
        assertEquals(
            setOf(Position(1, 2), Position(3, 2), Position(2, 1), Position(2, 3)),
            board.edgeNeighbourList(Position(2, 2)).toSet(),
        )
    }

    @Test
    fun `a horizontal ship extends to the right and a vertical one downwards`() {
        val horizontal = ShipPlacement(3, Position(1, 2), Direction.HORIZONTAL)
        val vertical = ShipPlacement(3, Position(1, 1), Direction.VERTICAL)

        assertEquals(listOf(Position(1, 2), Position(2, 2), Position(3, 2)), board.shipCellList(horizontal))
        assertEquals(listOf(Position(1, 1), Position(1, 2), Position(1, 3)), board.shipCellList(vertical))
    }

    @Test
    fun `all positions come row by row`() {
        val positionList: List<Position> = board.allPositionList()

        assertEquals(24, positionList.size)
        assertEquals(Position(0, 0), positionList[0])
        assertEquals(Position(1, 0), positionList[1])
        assertEquals(Position(0, 1), positionList[6])
        assertEquals(Position(5, 3), positionList.last())
    }

    @Test
    fun `the placements of a ship are all and only those that fit the board`() {
        val placementList: List<ShipPlacement> = board.placementList(3)

        // horizontal: (6 - 3 + 1) * 4 = 16, vertical: (4 - 3 + 1) * 6 = 12
        assertEquals(28, placementList.size)
        assertEquals(16, placementList.count { it.direction == Direction.HORIZONTAL })
        assertTrue(placementList.all { fits(it) })
        assertEquals(placementList.size, placementList.toSet().size)
    }

    @Test
    fun `horizontal placements come before vertical ones`() {
        val placementList: List<ShipPlacement> = board.placementList(3)

        assertEquals(ShipPlacement(3, Position(0, 0), Direction.HORIZONTAL), placementList.first())
        assertEquals(Direction.VERTICAL, placementList.last().direction)
        assertEquals(placementList.sortedBy { it.direction }, placementList)
    }

    @Test
    fun `a ship longer than the height has only horizontal placements`() {
        val placementList: List<ShipPlacement> = board.placementList(5)

        assertEquals(8, placementList.size)
        assertTrue(placementList.all { it.direction == Direction.HORIZONTAL })
    }

    @Test
    fun `a ship longer than both sides has no placement`() {
        assertEquals(emptyList(), board.placementList(7))
    }

    @Test
    fun `a ship of size 1 has one placement per cell`() {
        assertEquals(24, board.placementList(1).size)
    }

    @Test
    fun `a ship of an absurd size has no placement and its size does not overflow`() {
        val board = BotBoard()

        assertEquals(emptyList(), board.placementList(Int.MAX_VALUE))
        assertEquals(emptyList(), board.placementList(Int.MAX_VALUE - 1))
        assertEquals(emptyList(), board.placementList(BotBoard.WIDTH + 1))
    }
}

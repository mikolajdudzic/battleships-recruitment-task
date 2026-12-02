package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement

/**
 * The board and the adjacency rule as the bot knows them (ADR 0002, ADR 0006). The bot learns the board size from
 * no one before it must place its ships, so the size is a constant here; the parameters exist so that tests can use
 * a board that is not square. A neighbour is always an edge neighbour: the one rule of spec 3.2 the bot relies on.
 */
internal class BotBoard(val width: Int = WIDTH, val height: Int = HEIGHT) {
    /** `x in 0 until width` and `y in 0 until height`. */
    fun isOnBoard(position: Position): Boolean = position.x in 0 until width && position.y in 0 until height

    /** The orthogonal neighbours of [position] that lie on the board. */
    fun edgeNeighbourList(position: Position): List<Position> = listOf(
        Position(position.x - 1, position.y),
        Position(position.x + 1, position.y),
        Position(position.x, position.y - 1),
        Position(position.x, position.y + 1),
    ).filter(::isOnBoard)

    /** Cells covered by [ship]: `HORIZONTAL` extends to the right, `VERTICAL` downwards (spec 3.1). */
    fun shipCellList(ship: ShipPlacement): List<Position> = List(maxOf(ship.size, 0)) { i ->
        when (ship.direction) {
            Direction.HORIZONTAL -> Position(ship.position.x + i, ship.position.y)
            Direction.VERTICAL -> Position(ship.position.x, ship.position.y + i)
        }
    }

    /** Every cell of the board, row by row: `y` in the outer loop, `x` in the inner one. */
    fun allPositionList(): List<Position> = (0 until height).flatMap(::rowPositionList)

    /**
     * Every placement of a ship of [size] that lies on the board, horizontal ones first. A ship of size 1 has one
     * placement per cell, not two.
     */
    fun placementList(size: Int): List<ShipPlacement> {
        if (size < 1) return emptyList()

        val horizontalList: List<ShipPlacement> = placementList(size, Direction.HORIZONTAL)
        val verticalList: List<ShipPlacement> = if (size == 1) emptyList() else placementList(size, Direction.VERTICAL)

        return horizontalList + verticalList
    }

    private fun placementList(size: Int, direction: Direction): List<ShipPlacement> =
        allPositionList().map { ShipPlacement(size, it, direction) }.filter(::fits)

    private fun fits(ship: ShipPlacement): Boolean = when (ship.direction) {
        Direction.HORIZONTAL -> ship.size <= width - ship.position.x
        Direction.VERTICAL -> ship.size <= height - ship.position.y
    }

    private fun rowPositionList(y: Int): List<Position> = (0 until width).map { x -> Position(x, y) }

    companion object {
        const val WIDTH = 10
        const val HEIGHT = 10
    }
}

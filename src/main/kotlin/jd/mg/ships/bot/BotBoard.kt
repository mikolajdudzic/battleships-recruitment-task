package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement

/**
 * The board and the adjacency rule as the bot knows them (ADR 0002, ADR 0006). The bot learns the board size from
 * no one before it must place its ships, so the size is a constant here; the parameters exist so that tests can use
 * a board that is not square. A neighbour is always an edge neighbour: the one rule of spec 3.2 the bot relies on.
 */
internal class BotBoard(val width: Int = WIDTH, val height: Int = HEIGHT) {
    /** `x in 0 until width` and `y in 0 until height`. */
    fun isOnBoard(position: Position): Boolean = TODO()

    /** The orthogonal neighbours of [position] that lie on the board. */
    fun edgeNeighbourList(position: Position): List<Position> = TODO()

    /** Cells covered by [ship]: `HORIZONTAL` extends to the right, `VERTICAL` downwards (spec 3.1). */
    fun shipCellList(ship: ShipPlacement): List<Position> = TODO()

    /** Every cell of the board, row by row: `y` in the outer loop, `x` in the inner one. */
    fun allPositionList(): List<Position> = TODO()

    /**
     * Every placement of a ship of [size] that lies on the board, horizontal ones first. A ship of size 1 has one
     * placement per cell, not two.
     */
    fun placementList(size: Int): List<ShipPlacement> = TODO()

    companion object {
        const val WIDTH = 10
        const val HEIGHT = 10
    }
}

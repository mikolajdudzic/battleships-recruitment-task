package jd.mg.ships.rules

import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement

/** Board geometry for the board size given by [config]. */
internal class Geometry(private val config: RulesConfig) {
    /**
     * Cells covered by [ship]: `HORIZONTAL` extends to the right, `VERTICAL` downwards (spec 3.1).
     * A ship of a non-positive size has no cells; rule 1 of the placement validation rejects such a size.
     */
    fun shipCellList(ship: ShipPlacement): List<Position> = List(maxOf(ship.size, 0)) { i ->
        when (ship.direction) {
            Direction.HORIZONTAL -> Position(ship.position.x + i, ship.position.y)
            Direction.VERTICAL -> Position(ship.position.x, ship.position.y + i)
        }
    }

    /** The orthogonal neighbours of [position] (Manhattan distance 1) that lie on the board. */
    fun edgeNeighbourList(position: Position): List<Position> = listOf(
        Position(position.x - 1, position.y),
        Position(position.x + 1, position.y),
        Position(position.x, position.y - 1),
        Position(position.x, position.y + 1),
    ).filter(::isOnBoard)

    /** `x in 0 until boardWidth` and `y in 0 until boardHeight`. */
    fun isOnBoard(position: Position): Boolean =
        position.x in 0 until config.boardWidth && position.y in 0 until config.boardHeight

    /** Every cell of the board, row by row: `y` in the outer loop, `x` in the inner one. */
    fun allPositionList(): List<Position> = (0 until config.boardHeight).flatMap(::rowPositionList)

    private fun rowPositionList(y: Int): List<Position> = (0 until config.boardWidth).map { x -> Position(x, y) }
}

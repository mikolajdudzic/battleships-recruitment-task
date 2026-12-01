package jd.mg.ships.rules

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement

/** Cells covered by [ship]: `HORIZONTAL` extends to the right, `VERTICAL` downwards (spec 3.1). */
internal fun cells(ship: ShipPlacement): List<Position> = TODO()

/** The orthogonal neighbours of [position] (Manhattan distance 1), including off-board ones. */
internal fun edgeNeighbours(position: Position): List<Position> = TODO()

/** `x in 0 until boardWidth` and `y in 0 until boardHeight`. */
internal fun isOnBoard(config: RulesConfig, position: Position): Boolean = TODO()

/** Every cell of the board, row by row: `y` in the outer loop, `x` in the inner one. */
internal fun allPositions(config: RulesConfig): List<Position> = TODO()

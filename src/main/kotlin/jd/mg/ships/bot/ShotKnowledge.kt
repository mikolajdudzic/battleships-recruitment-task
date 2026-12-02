package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult

/**
 * What the bot knows about the enemy board from its own shots (spec 4.2, 5). Immutable: [after] returns the new state.
 * [fleet] is the whole fleet, which both players share. Only deductions of spec 5 are made: a sunk ship and its edge
 * neighbours are known to hold no other ship, a diagonal cell is not.
 */
internal class ShotKnowledge(
    val board: BotBoard,
    val fleet: List<Int>,
    val missSet: Set<Position> = emptySet(),
    val hitSet: Set<Position> = emptySet(),
    val sunkShipList: List<ShipPlacement> = emptyList(),
) {
    /** The fleet without one ship of the size of each sunk ship. */
    val remainingSizeList: List<Int> = sunkShipList.fold(fleet) { remaining, ship -> remaining - ship.size }

    /** Cells covered by sunk ships. */
    val sunkCellSet: Set<Position> = sunkShipList.flatMap(board::shipCellList).toSet()

    /** Cells where no unsunk ship can be: misses, sunk cells and the edge neighbours of sunk cells. */
    val blockedCellSet: Set<Position> = missSet + sunkCellSet + sunkCellSet.flatMap(board::edgeNeighbourList)

    /** Hit cells that belong to no sunk ship. */
    val unsunkHitSet: Set<Position> = hitSet - sunkCellSet

    /**
     * The state after [shot]. A `SUNK` shot whose ship is missing, does not lie on the board, does not contain the shot
     * or is already known as sunk counts as a hit only: the bot does not trust what it cannot check (spec 4.2).
     */
    fun after(shot: Shot): ShotKnowledge = when (shot.result) {
        ShotResult.MISS -> ShotKnowledge(board, fleet, missSet + shot.position, hitSet, sunkShipList)
        ShotResult.HIT -> ShotKnowledge(board, fleet, missSet, hitSet + shot.position, sunkShipList)
        ShotResult.SUNK -> ShotKnowledge(
            board,
            fleet,
            missSet,
            hitSet + shot.position,
            sunkShipList + listOfNotNull(shot.sunkShip?.takeIf { isNewSunkShip(shot.position, it) }),
        )
    }

    private fun isNewSunkShip(position: Position, ship: ShipPlacement): Boolean {
        val cellList: List<Position> = board.shipCellList(ship)

        return ship !in sunkShipList && position in cellList && cellList.all(board::isOnBoard)
    }
}

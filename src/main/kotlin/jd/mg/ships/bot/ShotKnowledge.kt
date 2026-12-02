package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot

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
    /** The state after [shot]. A `SUNK` shot without a `sunkShip` counts as a hit only. */
    fun after(shot: Shot): ShotKnowledge = TODO()

    /** The fleet without one ship of the size of each sunk ship. */
    val remainingSizeList: List<Int>
        get() = TODO()

    /** Cells covered by sunk ships. */
    val sunkCellSet: Set<Position>
        get() = TODO()

    /** Cells where no unsunk ship can be: misses, sunk cells and the edge neighbours of sunk cells. */
    val blockedCellSet: Set<Position>
        get() = TODO()

    /** Hit cells that belong to no sunk ship. */
    val unsunkHitSet: Set<Position>
        get() = TODO()
}

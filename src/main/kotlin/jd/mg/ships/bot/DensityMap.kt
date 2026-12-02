package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement

/**
 * The probability density of ADR 0006: how many placements of the unsunk ships cover each cell. The board is the one
 * of the [ShotKnowledge] that is passed in.
 */
internal class DensityMap {
    /**
     * For every unsunk ship, counted by how many of each size remain, and every placement that is possible, one is
     * added to each cell it covers. Cells with count 0 are absent from the map.
     */
    fun countMap(knowledge: ShotKnowledge): Map<Position, Int> = TODO()

    /**
     * A placement is possible unless it covers a blocked cell, or one of its cells is edge-adjacent to an unsunk hit
     * that the placement does not cover (that hit would belong to a ship touching this one by an edge, spec 3.2).
     * It does not check the size against the remaining sizes.
     */
    fun isPossible(placement: ShipPlacement, knowledge: ShotKnowledge): Boolean = TODO()
}

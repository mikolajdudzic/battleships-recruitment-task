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
    fun countMap(knowledge: ShotKnowledge): Map<Position, Int> = weightedCountMap(knowledge, hitCovering = false)

    /**
     * The target density of ADR 0006: like [countMap], but only the possible placements that cover at least one unsunk
     * hit are counted. The map is empty when there is no unsunk hit or no possible placement covers one.
     */
    fun targetCountMap(knowledge: ShotKnowledge): Map<Position, Int> = weightedCountMap(knowledge, hitCovering = true)

    /**
     * A placement is possible unless it lies off the board, covers a blocked cell, or one of its cells is
     * edge-adjacent to an unsunk hit that the placement does not cover (that hit would belong to a ship touching this
     * one by an edge, spec 3.2). It does not check the size against the remaining sizes.
     */
    fun isPossible(placement: ShipPlacement, knowledge: ShotKnowledge): Boolean {
        val board: BotBoard = knowledge.board
        val cellList: List<Position> = board.shipCellList(placement)

        return cellList.all(board::isOnBoard) &&
            cellList.none { it in knowledge.blockedCellSet } &&
            !touchesUncoveredHit(cellList, knowledge)
    }

    private fun touchesUncoveredHit(cellList: List<Position>, knowledge: ShotKnowledge): Boolean =
        cellList.flatMap(knowledge.board::edgeNeighbourList).any { it in knowledge.unsunkHitSet && it !in cellList }

    private fun weightedCountMap(knowledge: ShotKnowledge, hitCovering: Boolean): Map<Position, Int> {
        val shipCountMap: Map<Int, Int> = knowledge.remainingSizeList.groupingBy { it }.eachCount()
        val countMapList: List<Map<Position, Int>> = shipCountMap.map { (size, count) ->
            countMap(knowledge, size, hitCovering).mapValues { it.value * count }
        }

        return countMapList.flatMap { it.entries }.groupingBy { it.key }.fold(0) { sum, entry -> sum + entry.value }
    }

    /**
     * How many possible placements of one ship of [size] cover each cell; with [hitCovering] only the placements that
     * cover an unsunk hit are counted.
     */
    private fun countMap(knowledge: ShotKnowledge, size: Int, hitCovering: Boolean): Map<Position, Int> {
        val placementList: List<ShipPlacement> = knowledge.board.placementList(size)
        val candidateList: List<ShipPlacement> =
            if (hitCovering) placementList.filter { coversUnsunkHit(it, knowledge) } else placementList
        val countedList: List<ShipPlacement> = candidateList.filter { isPossible(it, knowledge) }

        return countedList.flatMap(knowledge.board::shipCellList).groupingBy { it }.eachCount()
    }

    private fun coversUnsunkHit(placement: ShipPlacement, knowledge: ShotKnowledge): Boolean =
        knowledge.board.shipCellList(placement).any { it in knowledge.unsunkHitSet }
}

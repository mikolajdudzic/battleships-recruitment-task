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
    fun countMap(knowledge: ShotKnowledge): Map<Position, Int> {
        val shipCountMap: Map<Int, Int> = knowledge.remainingSizeList.groupingBy { it }.eachCount()
        val countMapList: List<Map<Position, Int>> = shipCountMap.map { (size, count) ->
            countMap(knowledge, size).mapValues { it.value * count }
        }

        return countMapList.flatMap { it.entries }.groupingBy { it.key }.fold(0) { sum, entry -> sum + entry.value }
    }

    /**
     * The target density of ADR 0006: like [countMap], but only the possible placements that cover at least one unsunk
     * hit are counted. The map is empty when there is no unsunk hit or no possible placement covers one.
     */
    @Suppress("UnusedParameter") // skeleton: removed with the logic
    fun targetCountMap(knowledge: ShotKnowledge): Map<Position, Int> = TODO()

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

    /** How many possible placements of one ship of [size] cover each cell. */
    private fun countMap(knowledge: ShotKnowledge, size: Int): Map<Position, Int> {
        val possibleList: List<ShipPlacement> =
            knowledge.board.placementList(size).filter { isPossible(it, knowledge) }

        return possibleList.flatMap(knowledge.board::shipCellList).groupingBy { it }.eachCount()
    }
}

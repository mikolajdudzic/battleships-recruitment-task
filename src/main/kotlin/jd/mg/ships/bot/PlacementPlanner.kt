package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.random.Random

/**
 * Plans the placement of the whole fleet (ADR 0006, Placement; spec 3.3), so that a dense board cannot dead-end it.
 *
 * - The first call plans every remaining ship by randomised backtracking: each ship is drawn uniformly from the
 *   placements that are still free, the search backs up from a dead end and stops after [RANDOM_NODE_LIMIT] tries.
 *   Later calls return the next ship of that plan as long as the engine's `ownFleet` is part of it.
 * - A call whose `ownFleet` the plan does not contain (the engine disagrees with our model) plans again from
 *   `ownFleet` by a deterministic search: no random draws, the candidates in the fixed order of [BotBoard], at most
 *   [DETERMINISTIC_NODE_LIMIT] tries. The same holds when the first plan fails.
 * - A call with the same `ownFleet` as the call before is a retry (spec 7): its last answer was rejected. That
 *   answer is excluded from this and every later plan, so no answer repeats.
 * - If no complete plan is found, the answer is any valid placement of a remaining size, and if there is none, a
 *   placement that the engine will reject. There is no fixed fallback layout.
 *
 * Ships touch by corners only (spec 3.2): a ship is free when none of its cells is a cell of an earlier ship or an
 * edge neighbour of one. Never throws.
 *
 * The search is the only place that works on an array: it counts, per cell, the placed ships that block it, and gives
 * the count back when it backs up. The cells of every placement are computed once per plan, so a try costs a few
 * array reads and the worst case (no complete fleet exists) stays far under the 50 ms of spec 7.
 */
internal class PlacementPlanner(private val board: BotBoard, private val random: Random) {
    /** The planned fleet: the ships of `ownFleet` when planned, then the planned ships; empty if there is no plan. */
    private var plan: List<ShipPlacement> = emptyList()
    private var hasPlanned: Boolean = false
    private var lastFleetSet: Set<ShipPlacement>? = null
    private var lastAnswer: ShipPlacement? = null
    private var rejectedSet: Set<ShipPlacement> = emptySet()

    /**
     * The next ship to place, given the ships the engine accepted so far and the sizes still to be placed.
     * `ownFleet` is taken as a set, the order of [remainingShipSizes] is not relied on (spec 3.3).
     */
    fun next(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement {
        val fleetSet: Set<ShipPlacement> = ownFleet.toSet()
        val previous: ShipPlacement? = lastAnswer
        val isRetry: Boolean = fleetSet == lastFleetSet

        if (isRetry && previous != null) rejectedSet = rejectedSet + previous

        val answer: ShipPlacement = if (!isRetry && continuesPlan(fleetSet, remainingShipSizes)) {
            plan.first { it !in fleetSet }
        } else {
            replan(ownFleet, remainingShipSizes)
        }

        lastFleetSet = fleetSet
        lastAnswer = answer
        return answer
    }

    /** The plan holds every accepted ship, and what it has left is exactly what the engine still wants placed. */
    private fun continuesPlan(fleetSet: Set<ShipPlacement>, remainingShipSizes: List<Int>): Boolean {
        val openList: List<ShipPlacement> = plan.filter { it !in fleetSet }
        val openSizeList: List<Int> = openList.map { it.size }

        return remainingShipSizes.isNotEmpty() &&
            plan.containsAll(fleetSet) &&
            openSizeList.sorted() == remainingShipSizes.sorted()
    }

    private fun replan(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement {
        val sizeList: List<Int> = remainingShipSizes.sortedDescending()
        val workspace = Workspace(sizeList, ownFleet)
        val newList: List<ShipPlacement>? = searchList(workspace, sizeList)

        hasPlanned = true
        plan = if (newList == null) emptyList() else ownFleet + newList
        return newList?.firstOrNull() ?: anyValidPlacement(workspace, sizeList)
    }

    /** Ships for [sizeList] (largest first): randomised the first time, deterministic after. */
    private fun searchList(workspace: Workspace, sizeList: List<Int>): List<ShipPlacement>? {
        val randomList: List<ShipPlacement>? = if (hasPlanned) {
            null
        } else {
            Search(workspace, RANDOM_NODE_LIMIT, randomised = true).extendList(sizeList, 0)
        }

        return randomList ?: Search(workspace, DETERMINISTIC_NODE_LIMIT, randomised = false).extendList(sizeList, 0)
    }

    /** The second to last resort: any unrejected valid placement of a remaining size, even with no completion. */
    private fun anyValidPlacement(workspace: Workspace, sizeList: List<Int>): ShipPlacement {
        val candidateList: List<Candidate> = sizeList.distinct().flatMap { workspace.candidateMap.getValue(it) }
        val freeList: List<Candidate> = candidateList.filter {
            it.isFreeIn(workspace.blockCountArray) && it.placement !in rejectedSet
        }

        return freeList.randomOrNull(random)?.placement ?: lastResort(sizeList)
    }

    /**
     * Nothing valid is left: a placement on the board that the engine will reject, one that was not rejected before
     * while there is such a one (spec 7), or any placement if none fits.
     */
    private fun lastResort(sizeList: List<Int>): ShipPlacement {
        val size: Int = sizeList.firstOrNull() ?: 1
        val allList: List<ShipPlacement> = board.placementList(size)
        val unrejectedList: List<ShipPlacement> = allList.filter { it !in rejectedSet }
        val fallback = ShipPlacement(size, Position(0, 0), Direction.HORIZONTAL)

        return unrejectedList.ifEmpty { allList }.randomOrNull(random) ?: fallback
    }

    /**
     * The placements of every size that is to be placed, with their cells as indices (`y * width + x`), and how many
     * ships of `ownFleet` block each cell. Read-only once built; a [Search] works on a copy of the counts.
     */
    private inner class Workspace(sizeList: List<Int>, ownFleet: List<ShipPlacement>) {
        val candidateMap: Map<Int, List<Candidate>> = sizeList.distinct().associateWith(::candidateList)
        val blockCountArray: IntArray = IntArray(board.width * board.height)

        init {
            for (ship in ownFleet) {
                for (index in blockedIndexArray(ship)) blockCountArray[index]++
            }
        }

        private fun candidateList(size: Int): List<Candidate> = board.placementList(size).mapIndexed { order, ship ->
            Candidate(order, ship, indexArray(board.shipCellList(ship)), blockedIndexArray(ship))
        }

        /** The cells that no other ship may use once [ship] is placed: its cells and their edge neighbours. */
        private fun blockedIndexArray(ship: ShipPlacement): IntArray {
            val cellList: List<Position> = board.shipCellList(ship)

            return indexArray(cellList + cellList.flatMap(board::edgeNeighbourList))
        }

        private fun indexArray(positionList: List<Position>): IntArray =
            positionList.filter(board::isOnBoard).map { it.y * board.width + it.x }.distinct().toIntArray()
    }

    /**
     * One depth-first search for a complete fleet. [randomised] draws the candidates of a ship in a random order;
     * otherwise they come in the order of [BotBoard.placementList] and equal sizes are placed in that order only, so
     * a fleet is not tried again in every order of its equal ships. Every try of a candidate counts against
     * [nodeLimit]; when it is spent the search fails.
     */
    private inner class Search(
        private val workspace: Workspace,
        private val nodeLimit: Int,
        private val randomised: Boolean,
    ) {
        private val blockCountArray: IntArray = workspace.blockCountArray.copyOf()
        private var nodeCount: Int = 0

        /** Ships for [sizeList] in the free cells, or `null`; the candidates of the first size start at [fromIndex]. */
        fun extendList(sizeList: List<Int>, fromIndex: Int): List<ShipPlacement>? {
            if (sizeList.isEmpty()) return emptyList()

            val allList: List<Candidate> = workspace.candidateMap.getValue(sizeList.first())
            val freeList: List<Candidate> = allList.drop(fromIndex).filter {
                it.isFreeIn(blockCountArray) && it.placement !in rejectedSet
            }
            val orderedList: List<Candidate> = if (randomised) freeList.shuffled(random) else freeList

            return orderedList.firstNotNullOfOrNull { tryCandidateList(sizeList, it) }
        }

        private fun tryCandidateList(sizeList: List<Int>, candidate: Candidate): List<ShipPlacement>? {
            if (nodeCount >= nodeLimit) return null

            nodeCount++
            for (index in candidate.blockArray) blockCountArray[index]++

            val sameSizeNext: Boolean = !randomised && sizeList.getOrNull(1) == sizeList.first()
            val restList: List<ShipPlacement>? =
                extendList(sizeList.drop(1), if (sameSizeNext) candidate.order + 1 else 0)

            for (index in candidate.blockArray) blockCountArray[index]--
            return restList?.let { listOf(candidate.placement) + it }
        }
    }

    private companion object {
        const val RANDOM_NODE_LIMIT = 300
        const val DETERMINISTIC_NODE_LIMIT = 2_000
    }
}

/** A placement with the indices of its cells and of the cells it blocks; [order] is its place among its size. */
private class Candidate(
    val order: Int,
    val placement: ShipPlacement,
    private val cellArray: IntArray,
    val blockArray: IntArray,
) {
    fun isFreeIn(blockCountArray: IntArray): Boolean = cellArray.all { blockCountArray[it] == 0 }
}

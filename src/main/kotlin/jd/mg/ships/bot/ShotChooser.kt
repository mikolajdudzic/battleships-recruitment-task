package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.Shot
import kotlin.random.Random

/**
 * Chooses the shots of the tournament bot (ADR 0006, hunt and target): the available cell of the highest density, ties
 * broken at random. While a hit is unsunk the density counts only the placements that cover an unsunk hit (target);
 * when it gives no available cell a positive count (an inconsistent state), the density of all placements is used
 * (hunt). A call is a retry when the last answer is still available (spec 7); then every answer rejected in this turn
 * is excluded and a random remaining cell is returned. Never throws.
 */
internal class ShotChooser(board: BotBoard, fleet: List<Int>, private val random: Random) {
    private val density = DensityMap()
    private var knowledge = ShotKnowledge(board, fleet)
    private var lastAnswer: Position? = null
    private val rejectedSet: MutableSet<Position> = mutableSetOf()

    /** Returns a member of [availablePositions]; `(0, 0)` if there is none. */
    fun choose(availablePositions: List<Position>): Position {
        val previous: Position? = lastAnswer

        if (previous != null && previous in availablePositions) rejectedSet.add(previous) else rejectedSet.clear()

        val answer: Position = when {
            availablePositions.isEmpty() -> Position(0, 0)
            rejectedSet.isEmpty() -> shoot(availablePositions)
            else -> retry(availablePositions)
        }

        lastAnswer = answer
        return answer
    }

    /** Learns the result of an own shot. */
    fun record(shot: Shot) {
        knowledge = knowledge.after(shot)
    }

    /** The target density if it favours an available cell, else the hunt density; see [highest]. */
    private fun shoot(availablePositions: List<Position>): Position {
        val targetMap: Map<Position, Int> =
            if (knowledge.unsunkHitSet.isEmpty()) emptyMap() else density.targetCountMap(knowledge)
        val countMap: Map<Position, Int> =
            if (availablePositions.any { (targetMap[it] ?: 0) > 0 }) targetMap else density.countMap(knowledge)

        return highest(countMap, availablePositions)
    }

    /** A cell of the highest count among [availablePositions], a random one of them on a tie. */
    private fun highest(countMap: Map<Position, Int>, availablePositions: List<Position>): Position {
        val best: Int = availablePositions.maxOf { countMap[it] ?: 0 }
        val bestList: List<Position> = availablePositions.filter { (countMap[it] ?: 0) == best }

        return bestList.random(random)
    }

    /** A random available cell that was not rejected in this turn; the only one left is returned again. */
    private fun retry(availablePositions: List<Position>): Position {
        val remainingList: List<Position> = availablePositions - rejectedSet

        return remainingList.ifEmpty { availablePositions }.random(random)
    }
}

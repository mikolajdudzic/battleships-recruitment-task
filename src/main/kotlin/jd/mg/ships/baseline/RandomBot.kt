package jd.mg.ships.baseline

import jd.mg.ships.rules.Geometry
import jd.mg.ships.rules.PlacementValidation
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.random.Random

/**
 * The baseline opponent (plan step 5): places its ships at random and shoots at random.
 *
 * - [placeShip] returns a random valid placement. A dense board can dead-end a greedy random fleet (spec 3), so
 *   each call first plans the whole rest of the fleet at random, tries again when a plan dead-ends, and answers
 *   with a ship of a plan that is complete. The search is bounded by [MAX_PLAN_COUNT] tries, so a complete fleet
 *   is very likely, not guaranteed; if every try dead-ends, any valid placement is returned.
 * - [chooseShot] returns a random one of the available positions and ignores every result.
 * - Neither method throws (spec 7). If nothing valid exists (which the engine never asks for), the answer is a
 *   fixed placement or position that the engine rejects.
 */
class RandomBot(config: RulesConfig = RulesConfig.DEFAULT, private val random: Random = Random.Default) : Bot {
    private val validation = PlacementValidation(config)
    private val positionList: List<Position> = Geometry(config).allPositionList()

    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement {
        val sizeList: List<Int> = remainingShipSizes.sortedDescending()
        val plan: List<ShipPlacement>? = (1..MAX_PLAN_COUNT).firstNotNullOfOrNull { planList(ownFleet, sizeList) }

        return plan?.firstOrNull() ?: anyValidPlacement(ownFleet, sizeList)
    }

    override fun chooseShot(availablePositions: List<Position>): Position =
        availablePositions.randomOrNull(random) ?: Position(0, 0)

    /** Ships for [sizeList], each a random valid placement after the earlier ones, or `null` on a dead end. */
    private fun planList(accepted: List<ShipPlacement>, sizeList: List<Int>): List<ShipPlacement>? {
        if (sizeList.isEmpty()) return emptyList()

        val candidateList: List<ShipPlacement> = validPlacementList(accepted, sizeList.first())

        return if (candidateList.isEmpty()) null else planAfterList(accepted, sizeList, candidateList.random(random))
    }

    private fun planAfterList(
        accepted: List<ShipPlacement>,
        sizeList: List<Int>,
        placement: ShipPlacement,
    ): List<ShipPlacement>? {
        val rest: List<ShipPlacement>? = planList(accepted + placement, sizeList.drop(1))

        return rest?.let { listOf(placement) + it }
    }

    private fun anyValidPlacement(accepted: List<ShipPlacement>, sizeList: List<Int>): ShipPlacement =
        sizeList.distinct().flatMap { validPlacementList(accepted, it) }.randomOrNull(random)
            ?: ShipPlacement(sizeList.firstOrNull() ?: 1, Position(0, 0), Direction.HORIZONTAL)

    private fun validPlacementList(accepted: List<ShipPlacement>, size: Int): List<ShipPlacement> {
        val candidateList: List<ShipPlacement> = positionList.flatMap { directionCandidateList(size, it) }

        return candidateList.filter { validation.validatePlacement(accepted, it) }
    }

    private fun directionCandidateList(size: Int, position: Position): List<ShipPlacement> =
        Direction.entries.map { ShipPlacement(size, position, it) }

    private companion object {
        const val MAX_PLAN_COUNT = 100
    }
}

package jd.mg.ships.bot

import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.random.Random

/**
 * Plans the placement of the whole fleet (ADR 0006, Placement; spec 3.3). Skeleton: the logic comes after the tests.
 */
internal class PlacementPlanner(board: BotBoard, random: Random) {
    /**
     * The next ship to place, given the ships the engine accepted so far and the sizes still to be placed.
     * Never throws; a repeated [ownFleet] means the last answer was rejected and the answer is another one.
     */
    fun next(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement = TODO()
}

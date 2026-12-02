package jd.mg.ships.baseline

import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import kotlin.random.Random

/**
 * The baseline opponent (plan step 5): places its ships at random and shoots at random.
 *
 * - [placeShip] returns a random valid placement. The placement is planned for the whole fleet first, so a
 *   random choice never leaves a size that cannot be placed any more (spec 3, invariant for the bot).
 * - [chooseShot] returns a random position out of the available ones and ignores every result.
 */
class RandomBot(
    private val config: RulesConfig = RulesConfig.DEFAULT,
    private val random: Random = Random.Default,
) : Bot {
    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement = TODO()

    override fun chooseShot(availablePositions: List<Position>): Position = TODO()
}

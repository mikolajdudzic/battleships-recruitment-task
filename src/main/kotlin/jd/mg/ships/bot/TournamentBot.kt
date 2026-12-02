package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import kotlin.random.Random

/**
 * The tournament bot (ADR 0006, D10): plans its placement, learns the fleet at the first [placeShip] and hunts with
 * a probability density. Skeleton: the logic comes after the tests.
 *
 * It has a public no-argument constructor (spec 7). The constructor with a [Random] and a board is for tests.
 */
class TournamentBot internal constructor(board: BotBoard, random: Random) : Bot {
    constructor() : this(BotBoard(), Random.Default)

    constructor(random: Random) : this(BotBoard(), random)

    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement = TODO()

    override fun chooseShot(availablePositions: List<Position>): Position = TODO()

    override fun onShotResult(shot: Shot): Unit = TODO()
}

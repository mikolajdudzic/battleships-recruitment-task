package jd.mg.ships.bot.simulation

import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import kotlin.random.Random

/**
 * A stronger opponent than `RandomBot` for the measurements of ADR 0006: the usual hand-written baseline.
 * It hides its ships at random, hunts on the cells of one colour of a checkerboard and, after a hit, finishes the
 * ship along its axis. It does not use the sizes of the ships that are left.
 */
internal class ParityHuntBot(config: RulesConfig = RulesConfig.DEFAULT, random: Random = Random.Default) : Bot {
    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement = TODO()

    override fun chooseShot(availablePositions: List<Position>): Position = TODO()

    override fun onShotResult(shot: Shot): Unit = TODO()
}

package jd.mg.ships.log

import jd.mg.ships.engine.Done
import jd.mg.ships.engine.Failed
import jd.mg.ships.engine.Player
import jd.mg.ships.engine.ReportAnswer
import jd.mg.ships.engine.ShipAnswer
import jd.mg.ships.engine.ShipChosen
import jd.mg.ships.engine.ShotAnswer
import jd.mg.ships.engine.ShotChosen
import jd.mg.ships.rules.Geometry
import jd.mg.ships.rules.PlacementValidation
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import kotlin.random.Random

/**
 * A test player that picks a random valid ship and a random available position. With probability [mistakeChance]
 * a call is answered with [Failed] instead, so a game can end in a forfeit. A player with no valid placement left
 * (a dead end of random placement) also answers [Failed].
 */
internal class RandomPlayer(
    private val config: RulesConfig,
    private val random: Random,
    private val mistakeChance: Double = 0.0,
) : Player {
    private val validation = PlacementValidation(config)
    private val positionList: List<Position> = Geometry(config).allPositionList()

    override fun chooseShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipAnswer {
        val candidateList: List<ShipPlacement> = validCandidateList(ownFleet, remainingShipSizes)

        if (candidateList.isEmpty() || isMistake()) return Failed
        return ShipChosen(candidateList.random(random))
    }

    override fun chooseShot(availablePositions: List<Position>): ShotAnswer {
        if (isMistake()) return Failed
        return ShotChosen(availablePositions.random(random))
    }

    override fun onShotResult(shot: Shot): ReportAnswer = Done

    private fun isMistake(): Boolean = random.nextDouble() < mistakeChance

    private fun validCandidateList(ownFleet: List<ShipPlacement>, sizeList: List<Int>): List<ShipPlacement> {
        val allCandidateList: List<ShipPlacement> = sizeList.distinct().flatMap(::candidateList)

        return allCandidateList.filter { validation.validatePlacement(ownFleet, it) }
    }

    private fun candidateList(size: Int): List<ShipPlacement> = positionList.flatMap { directionList(size, it) }

    private fun directionList(size: Int, position: Position): List<ShipPlacement> =
        Direction.entries.map { ShipPlacement(size, position, it) }
}

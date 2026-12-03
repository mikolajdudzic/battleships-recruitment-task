package jd.mg.ships.bot.simulation

import jd.mg.ships.baseline.RandomBot
import jd.mg.ships.rules.Geometry
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import jd.mg.ships.tournament.api.ShotResult
import kotlin.random.Random

/**
 * A stronger opponent than `RandomBot` for the measurements of ADR 0006: the usual hand-written baseline.
 * It hides its ships at random (like `RandomBot`), hunts on the cells of one colour of a checkerboard and, after a
 * hit, finishes the ship along its axis. It does not use the sizes of the ships that are left.
 *
 * - Hunt: a random available cell with `(x + y)` even; every ship of size 2 or more covers such a cell. When none is
 *   available, any available cell.
 * - Target: while a hit is not sunk, a random available neighbour of the hits. Two or more hits in one row (column)
 *   limit the neighbours to that row (column). When no neighbour is available, it hunts.
 * - A `SUNK` result removes the cells of the sunk ship from the hits; the other hits stay.
 */
internal class ParityHuntBot(config: RulesConfig = RulesConfig.DEFAULT, private val random: Random = Random.Default) :
    Bot {
    private val geometry = Geometry(config)
    private val placer = RandomBot(config, random)
    private var hitList: List<Position> = emptyList()

    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement =
        placer.placeShip(ownFleet, remainingShipSizes)

    override fun chooseShot(availablePositions: List<Position>): Position {
        val targetList: List<Position> = targetPositionList(availablePositions)
        val huntList: List<Position> = availablePositions.filter { (it.x + it.y) % 2 == 0 }
        val candidateList: List<Position> = targetList.ifEmpty { huntList.ifEmpty { availablePositions } }

        return candidateList.randomOrNull(random) ?: Position(0, 0)
    }

    override fun onShotResult(shot: Shot) {
        val sunkShip: ShipPlacement? = shot.sunkShip

        hitList = when {
            shot.result == ShotResult.MISS -> hitList
            shot.result == ShotResult.SUNK && sunkShip != null -> hitList - geometry.shipCellList(sunkShip).toSet()
            else -> hitList + shot.position
        }
    }

    /** The available neighbours to try next, or an empty list when there is no unsunk hit or no free neighbour. */
    private fun targetPositionList(availableList: List<Position>): List<Position> {
        val neighbourList: List<Position> = axisNeighbourList().ifEmpty { allNeighbourList() }

        return neighbourList.filter { it in availableList }.distinct()
    }

    private fun axisNeighbourList(): List<Position> = when {
        hitList.size < 2 -> emptyList()
        hitList.map { it.y }.distinct().size == 1 -> hitList.flatMap(::rowNeighbourList)
        hitList.map { it.x }.distinct().size == 1 -> hitList.flatMap(::columnNeighbourList)
        else -> emptyList()
    }

    private fun rowNeighbourList(position: Position): List<Position> =
        listOf(position.copy(x = position.x - 1), position.copy(x = position.x + 1))

    private fun columnNeighbourList(position: Position): List<Position> =
        listOf(position.copy(y = position.y - 1), position.copy(y = position.y + 1))

    private fun allNeighbourList(): List<Position> = hitList.flatMap(geometry::edgeNeighbourList)
}

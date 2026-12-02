package jd.mg.ships.bot

import jd.mg.ships.rules.PlacementValidation
import jd.mg.ships.rules.RulesConfig
import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot

/**
 * Wraps [inner] and checks every answer against the rules of [config] (spec 3.2, 4.1): the number of invalid
 * placements and shots, the number of calls and the slowest call. An exception of [inner] is not caught.
 */
internal class CheckedBot(private val inner: Bot, config: RulesConfig) : Bot {
    private val validation = PlacementValidation(config)

    var invalidPlacementCount: Int = 0
        private set

    var invalidShotCount: Int = 0
        private set

    var placeCallCount: Int = 0
        private set

    var shotCallCount: Int = 0
        private set

    /** The longest time of one call of [inner], in nanoseconds. */
    var slowestCallNanos: Long = 0
        private set

    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement {
        val start: Long = System.nanoTime()
        val answer: ShipPlacement = inner.placeShip(ownFleet, remainingShipSizes)

        noteTime(start)
        placeCallCount++
        if (!validation.validatePlacement(ownFleet, answer)) invalidPlacementCount++
        return answer
    }

    override fun chooseShot(availablePositions: List<Position>): Position {
        val start: Long = System.nanoTime()
        val answer: Position = inner.chooseShot(availablePositions)

        noteTime(start)
        shotCallCount++
        if (answer !in availablePositions) invalidShotCount++
        return answer
    }

    override fun onShotResult(shot: Shot) {
        val start: Long = System.nanoTime()

        inner.onShotResult(shot)
        noteTime(start)
    }

    private fun noteTime(start: Long) {
        slowestCallNanos = maxOf(slowestCallNanos, System.nanoTime() - start)
    }
}

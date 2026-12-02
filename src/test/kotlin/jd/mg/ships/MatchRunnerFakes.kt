package jd.mg.ships

import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Direction
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement

/** The default fleet laid out by hand on a 10x10 board, in the order of the configuration (5, 4, 4, 3, 3, 3, 2, 2, 2, 2). */
internal val HAND_MADE_FLEET: List<ShipPlacement> = listOf(
    ShipPlacement(5, Position(0, 0), Direction.HORIZONTAL),
    ShipPlacement(4, Position(0, 2), Direction.HORIZONTAL),
    ShipPlacement(4, Position(5, 2), Direction.HORIZONTAL),
    ShipPlacement(3, Position(0, 4), Direction.HORIZONTAL),
    ShipPlacement(3, Position(4, 4), Direction.HORIZONTAL),
    ShipPlacement(3, Position(0, 6), Direction.HORIZONTAL),
    ShipPlacement(2, Position(4, 6), Direction.HORIZONTAL),
    ShipPlacement(2, Position(7, 6), Direction.HORIZONTAL),
    ShipPlacement(2, Position(0, 8), Direction.HORIZONTAL),
    ShipPlacement(2, Position(3, 8), Direction.HORIZONTAL),
)

/** Places [HAND_MADE_FLEET] ship after ship and shoots at the first available position. */
internal class HandMadeBot : Bot {
    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement =
        HAND_MADE_FLEET[ownFleet.size]

    override fun chooseShot(availablePositions: List<Position>): Position = availablePositions.first()
}

/** Throws on every call: three invalid moves in a row forfeit the game without any waiting. */
internal class ThrowingBot : Bot {
    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement =
        error("a bot that always fails")

    override fun chooseShot(availablePositions: List<Position>): Position = error("a bot that always fails")
}

/** Never answers in time: every call sleeps for [sleepMillis], far longer than the move time limit. */
internal class HangingBot(private val sleepMillis: Long) : Bot {
    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement {
        Thread.sleep(sleepMillis)
        return HAND_MADE_FLEET.first()
    }

    override fun chooseShot(availablePositions: List<Position>): Position {
        Thread.sleep(sleepMillis)
        return availablePositions.first()
    }
}

package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.Shot
import kotlin.random.Random

/**
 * Chooses the shots of the tournament bot (ADR 0006, hunt): the available cell of the highest density, ties broken at
 * random. A call is a retry when the last answer is still available (spec 7); then every answer rejected in this turn
 * is excluded and a random remaining cell is returned. Never throws.
 */
internal class ShotChooser(board: BotBoard, fleet: List<Int>, private val random: Random) {
    /** Returns a member of [availablePositions]; `(0, 0)` if there is none. */
    fun choose(availablePositions: List<Position>): Position = TODO()

    /** Learns the result of an own shot. */
    fun record(shot: Shot) {
        TODO()
    }
}

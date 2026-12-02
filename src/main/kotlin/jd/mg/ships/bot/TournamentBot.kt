package jd.mg.ships.bot

import jd.mg.ships.tournament.api.Bot
import jd.mg.ships.tournament.api.Position
import jd.mg.ships.tournament.api.ShipPlacement
import jd.mg.ships.tournament.api.Shot
import kotlin.random.Random

/**
 * The tournament bot (ADR 0006, D10).
 *
 * - [placeShip] returns the next ship of a plan for the whole fleet ([PlacementPlanner]), so a dense board cannot
 *   dead-end it, and re-plans from `ownFleet` when the engine disagrees or rejects an answer.
 * - The bot learns the fleet at its first [placeShip] (the own ships plus the remaining sizes) and builds the
 *   [ShotChooser] from it; [chooseShot] and [onShotResult] go to that chooser. Before the first [placeShip] there is
 *   no fleet: [chooseShot] then returns a random available position and [onShotResult] is ignored. The engine
 *   never asks in that order.
 * - It never throws, does no I/O, starts no threads and keeps no static state (spec 7).
 *
 * It has a public no-argument constructor (spec 7). The constructors with a [Random] and with a board are for tests;
 * the board has the constants of ADR 0002 unless a test gives another one.
 */
class TournamentBot internal constructor(private val board: BotBoard, private val random: Random) : Bot {
    constructor() : this(BotBoard(), Random.Default)

    constructor(random: Random) : this(BotBoard(), random)

    private val planner = PlacementPlanner(board, random)
    private var fleet: List<Int>? = null
    private var chooser: ShotChooser? = null

    override fun placeShip(ownFleet: List<ShipPlacement>, remainingShipSizes: List<Int>): ShipPlacement {
        if (fleet == null) fleet = ownFleet.map { it.size } + remainingShipSizes

        return planner.next(ownFleet, remainingShipSizes)
    }

    override fun chooseShot(availablePositions: List<Position>): Position =
        learnedChooser()?.choose(availablePositions) ?: availablePositions.randomOrNull(random) ?: Position(0, 0)

    override fun onShotResult(shot: Shot) {
        learnedChooser()?.record(shot)
    }

    /** The chooser of the fleet learned in [placeShip], built when the first shot needs it; `null` before that. */
    private fun learnedChooser(): ShotChooser? {
        val learned: List<Int>? = fleet

        if (chooser == null && learned != null) chooser = ShotChooser(board, learned, random)
        return chooser
    }
}
